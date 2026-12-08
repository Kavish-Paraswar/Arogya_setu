"""Prescription OCR with Gemini vision: Gemini reads the image and structures it in one step."""
import base64
import copy
import logging
from functools import lru_cache

from fastapi import HTTPException, status
from pydantic import Field

from app.core.config import Settings, get_settings
from app.prompts.prescription_ocr_prompt import PRESCRIPTION_VISION_SYSTEM_PROMPT
from app.schemas.prescription_ocr import PRESCRIPTION_OCR_RESPONSE_SCHEMA, PrescriptionOcrExtraction
from app.services.gemini_client import GeminiUnavailable, generate_json, log_unavailable, shared_client


logger = logging.getLogger(__name__)


class PrescriptionVisionExtraction(PrescriptionOcrExtraction):
    transcription: str = Field(default="", max_length=12000)


PRESCRIPTION_VISION_RESPONSE_SCHEMA = copy.deepcopy(PRESCRIPTION_OCR_RESPONSE_SCHEMA)
PRESCRIPTION_VISION_RESPONSE_SCHEMA["properties"]["transcription"] = {"type": "string", "maxLength": 12000}
PRESCRIPTION_VISION_RESPONSE_SCHEMA["required"] = [*PRESCRIPTION_OCR_RESPONSE_SCHEMA["required"], "transcription"]

UNAVAILABLE = "AI prescription reader is temporarily unavailable."


class PrescriptionVisionService:
    def __init__(self, settings: Settings):
        self.settings = settings
        self._client = None

    async def extract(self, content: bytes, mime_type: str) -> tuple[str, PrescriptionOcrExtraction]:
        """Return (transcribed text, structured draft). Raises HTTPException 503 on any failure."""
        if not self.settings.gemini_api_key:
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail="Gemini API key is not configured.")

        parts = [
            {"type": "text", "text": "Transcribe this prescription image, then create the structured prescription draft."},
            {"type": "image", "data": base64.b64encode(content).decode("ascii"), "mime_type": mime_type},
        ]
        try:
            result = await generate_json(
                self.client,
                model=self.settings.gemini_model,
                system=PRESCRIPTION_VISION_SYSTEM_PROMPT,
                input=parts,
                schema=PRESCRIPTION_VISION_RESPONSE_SCHEMA,
                model_cls=PrescriptionVisionExtraction,
                timeout=self.settings.media_timeout_seconds(),
                retries=self.settings.media_retries(),
                label="prescription vision",
                settings=self.settings,
            )
        except GeminiUnavailable as failure:
            log_unavailable("prescription vision", failure)
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=UNAVAILABLE) from failure

        lines = (" ".join(line.split()) for line in result.transcription.splitlines())
        transcription = "\n".join(line for line in lines if line)
        if not transcription:
            logger.warning("Gemini prescription vision returned no transcription")
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=UNAVAILABLE)
        extraction = PrescriptionOcrExtraction.model_validate(result.model_dump(exclude={"transcription"}))
        return transcription, extraction

    @property
    def client(self):
        if self._client is None:
            self._client = shared_client(self.settings.gemini_api_key)
        return self._client


@lru_cache
def _get_cached_prescription_vision_service() -> PrescriptionVisionService:
    return PrescriptionVisionService(get_settings())


def get_prescription_vision_service() -> PrescriptionVisionService:
    return _get_cached_prescription_vision_service()
