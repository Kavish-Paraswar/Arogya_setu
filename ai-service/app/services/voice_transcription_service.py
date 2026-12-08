import base64
import logging
import os
import tempfile
from functools import lru_cache
from pathlib import Path

from fastapi import HTTPException, UploadFile, status
from pydantic import BaseModel, Field
from starlette.concurrency import run_in_threadpool

from app.core.config import Settings, format_megabytes, get_settings
from app.schemas.voice import VoiceTranscriptionResponse
from app.services.gemini_client import GeminiUnavailable, generate_json, log_unavailable, shared_client


logger = logging.getLogger(__name__)

SUPPORTED_LANGUAGES = {"en", "hi", "mr"}
# Short domain vocabulary passed as Whisper's initial_prompt when VOICE_INITIAL_PROMPT_ENABLED is true.
SYMPTOM_VOCABULARY = {
    "en": "Patient symptoms: fever, cough, headache, stomach pain, vomiting, diarrhoea, chest pain, breathlessness, rash, dizziness.",
    "hi": "मरीज़ के लक्षण: बुखार, खांसी, सिरदर्द, पेट दर्द, उल्टी, दस्त, सीने में दर्द, सांस फूलना, चकत्ते, चक्कर।",
    "mr": "रुग्णाची लक्षणे: ताप, खोकला, डोकेदुखी, पोटदुखी, उलटी, जुलाब, छातीत दुखणे, धाप लागणे, पुरळ, चक्कर.",
}

SUPPORTED_AUDIO_TYPES = {
    "audio/webm",
    "video/webm",
    "audio/wav",
    "audio/x-wav",
    "audio/mpeg",
    "audio/mp3",
    "audio/mp4",
    "audio/m4a",
    "audio/ogg",
}

# Gemini wants a plain audio MIME type; browsers and phones send a few aliases.
GEMINI_AUDIO_MIME = {
    "video/webm": "audio/webm",
    "audio/x-wav": "audio/wav",
    "audio/mp3": "audio/mpeg",
    "audio/m4a": "audio/mp4",
}
GEMINI_TRANSCRIPTION_SYSTEM = (
    "You transcribe a patient describing their symptoms. Write exactly what is said, in the language and script "
    "it is spoken in (English, Hindi in Devanagari, or Marathi in Devanagari). Do not translate, summarise, "
    "correct or add anything. Return an empty text if there is no speech. Set language to the spoken language: "
    "en, hi, mr, or other."
)
GEMINI_TRANSCRIPTION_SCHEMA = {
    "type": "object",
    "properties": {
        "text": {"type": "string", "maxLength": 4000},
        "language": {"type": "string", "enum": ["en", "hi", "mr", "other"]},
    },
    "required": ["text", "language"],
}


class _GeminiTranscription(BaseModel):
    text: str = Field(default="", max_length=4000)
    language: str = "other"


class VoiceTranscriptionService:
    def __init__(self, settings: Settings):
        self.settings = settings
        self._model = None
        self._client = None

    async def transcribe(self, file: UploadFile, language: str | None = None) -> VoiceTranscriptionResponse:
        normalized_language = self._normalize_language(language)
        content_type = (file.content_type or "").split(";")[0].strip().lower()
        if content_type not in SUPPORTED_AUDIO_TYPES:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Unsupported audio type. Upload WEBM, WAV, MP3, M4A, or OGG audio.",
            )

        content = await file.read()
        if not content:
            raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Audio file is empty.")
        limit = self.settings.voice_max_audio_bytes
        if len(content) > limit:
            raise HTTPException(
                status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                detail=f"Audio file must be {format_megabytes(limit)} or smaller.",
            )

        if self.settings.voice_engine == "gemini":
            text, detected = await self._gemini_transcription(content, content_type, normalized_language)
            return self._response(text, normalized_language or detected)

        temp_path = self._write_temp_audio(file.filename, content)
        try:
            # Model loading and decoding are CPU-bound; run them off the event loop.
            text, info = await run_in_threadpool(self._run_transcription, temp_path, normalized_language)
        except RuntimeError as exception:
            logger.exception("Voice transcription model failed")
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Voice transcription failed. Please try again with a clearer recording.",
            ) from exception
        except Exception as exception:
            logger.exception("Voice transcription failed")
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Voice transcription is temporarily unavailable.",
            ) from exception
        finally:
            try:
                os.unlink(temp_path)
            except OSError:
                logger.debug("Could not remove temporary audio file: %s", temp_path)

        return self._response(text, normalized_language or getattr(info, "language", None) or "en")

    @staticmethod
    def _response(text: str, detected_language: str) -> VoiceTranscriptionResponse:
        cleaned_text = " ".join(text.split())
        if not cleaned_text:
            raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="No speech was detected.")
        if detected_language not in SUPPORTED_LANGUAGES:
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
                detail="Unsupported spoken language. Use English, Hindi, or Marathi.",
            )

        return VoiceTranscriptionResponse(text=cleaned_text[:4000], language=detected_language)

    async def _gemini_transcription(self, content: bytes, content_type: str, language: str | None) -> tuple[str, str]:
        """Transcribe with Gemini: no local model in memory. Returns (text, detected language)."""
        if not self.settings.gemini_api_key:
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                                detail="Voice transcription is temporarily unavailable.")
        hint = {"en": "English", "hi": "Hindi", "mr": "Marathi"}.get(language or "")
        instruction = f"Transcribe this recording. The patient speaks {hint}." if hint else "Transcribe this recording."
        parts = [
            {"type": "text", "text": instruction},
            {"type": "audio", "data": base64.b64encode(content).decode("ascii"),
             "mime_type": GEMINI_AUDIO_MIME.get(content_type, content_type)},
        ]
        try:
            result = await generate_json(
                self.client,
                model=self.settings.gemini_model,
                system=GEMINI_TRANSCRIPTION_SYSTEM,
                input=parts,
                schema=GEMINI_TRANSCRIPTION_SCHEMA,
                model_cls=_GeminiTranscription,
                timeout=self.settings.media_timeout_seconds(),
                retries=self.settings.media_retries(),
                label="voice transcription",
                settings=self.settings,
            )
        except GeminiUnavailable as failure:
            log_unavailable("voice transcription", failure)
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                                detail="Voice transcription is temporarily unavailable.") from failure
        return result.text, result.language

    @property
    def client(self):
        if self._client is None:
            self._client = shared_client(self.settings.gemini_api_key)
        return self._client

    def _run_transcription(self, temp_path: str, language: str | None):
        options = {"language": language, "beam_size": 1, "vad_filter": True}
        prompt = self._initial_prompt(language)
        if prompt:
            options["initial_prompt"] = prompt
        segments, info = self.model.transcribe(temp_path, **options)
        # segments is lazy: the actual decoding happens while it is consumed here.
        text = " ".join(segment.text.strip() for segment in segments if segment.text.strip())
        return text, info

    def _initial_prompt(self, language: str | None) -> str | None:
        if not self.settings.voice_initial_prompt_enabled:
            return None
        if language:
            return SYMPTOM_VOCABULARY.get(language)
        return " ".join(SYMPTOM_VOCABULARY.values())

    @property
    def model(self):
        if self._model is None:
            try:
                from faster_whisper import WhisperModel
            except Exception as exception:
                logger.exception("faster-whisper is not installed or failed to import")
                raise HTTPException(
                    status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                    detail="Local speech-to-text model is not available. Install faster-whisper.",
                ) from exception

            self._model = WhisperModel(
                self.settings.voice_model,
                device=self.settings.voice_device,
                compute_type=self.settings.voice_compute_type,
            )
        return self._model

    @staticmethod
    def _normalize_language(language: str | None) -> str | None:
        if language is None or not language.strip():
            return None
        normalized = language.strip().lower()
        if normalized not in SUPPORTED_LANGUAGES:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Unsupported language. Choose en, hi, or mr.",
            )
        return normalized

    @staticmethod
    def _write_temp_audio(filename: str | None, content: bytes) -> str:
        suffix = Path(filename or "").suffix
        if suffix.lower() not in {".webm", ".wav", ".mp3", ".m4a", ".ogg"}:
            suffix = ".webm"
        with tempfile.NamedTemporaryFile(delete=False, suffix=suffix) as temp_file:
            temp_file.write(content)
            return temp_file.name


@lru_cache
def _get_cached_voice_transcription_service() -> VoiceTranscriptionService:
    return VoiceTranscriptionService(get_settings())


def get_voice_transcription_service() -> VoiceTranscriptionService:
    return _get_cached_voice_transcription_service()
