"""Gemini retry, Gemini embeddings and Gemini voice transcription: the low-memory engines used on Render."""
import asyncio
import io
from types import SimpleNamespace

import numpy as np
import pytest
from fastapi import HTTPException, UploadFile
from google.genai import errors
from pydantic import BaseModel
from starlette.datastructures import Headers

from app.core.config import Settings
from app.services import gemini_client
from app.services.embedding_service import EmbeddingService
from app.services.voice_transcription_service import VoiceTranscriptionService


class Answer(BaseModel):
    ok: bool


def fake_client(create):
    return SimpleNamespace(aio=SimpleNamespace(interactions=SimpleNamespace(create=create)))


def scripted(*outcomes):
    """A create() that plays outcomes in order: 'slow', an exception instance, or JSON text."""
    calls = []

    async def create(**kwargs):
        calls.append(kwargs)
        outcome = outcomes[len(calls) - 1]
        if outcome == "slow":
            await asyncio.sleep(5)
        if isinstance(outcome, Exception):
            raise outcome
        return SimpleNamespace(output_text=outcome)

    return create, calls


def generate(create, retries):
    return asyncio.run(gemini_client.generate_json(
        fake_client(create), model="m", system="s", input="i", schema={}, model_cls=Answer,
        timeout=0.05, label="test", retries=retries))


def test_timeout_is_retried_and_second_attempt_answers():
    create, calls = scripted("slow", '{"ok": true}')
    assert generate(create, retries=1).ok is True
    assert len(calls) == 2


def test_server_error_is_retried():
    create, calls = scripted(errors.APIError(503, {"error": {"code": 503, "message": "overloaded"}}), '{"ok": true}')
    assert generate(create, retries=1).ok is True
    assert len(calls) == 2


def test_client_error_is_not_retried():
    create, calls = scripted(errors.APIError(400, {"error": {"code": 400, "message": "bad key"}}), '{"ok": true}')
    with pytest.raises(gemini_client.GeminiUnavailable) as failure:
        generate(create, retries=1)
    assert failure.value.reason == "api_error"
    assert len(calls) == 1


def test_retries_zero_keeps_a_single_attempt():
    create, calls = scripted("slow", '{"ok": true}')
    with pytest.raises(gemini_client.GeminiUnavailable) as failure:
        generate(create, retries=0)
    assert failure.value.reason == "timeout"
    assert len(calls) == 1


def test_gives_up_after_the_last_retry():
    create, calls = scripted("slow", "slow")
    with pytest.raises(gemini_client.GeminiUnavailable):
        generate(create, retries=1)
    assert len(calls) == 2


class FakeModels:
    def __init__(self, fail=False):
        self.fail = fail
        self.calls = []

    def embed_content(self, model, contents, config):
        self.calls.append((model, list(contents), config))
        if self.fail:
            raise RuntimeError("network down")
        return SimpleNamespace(embeddings=[SimpleNamespace(values=[float(len(text)), 1.0] + [0.0] * 766) for text in contents])


def gemini_embedding_service(models):
    service = EmbeddingService(Settings(_env_file=None, GEMINI_API_KEY="synthetic", RAG_EMBEDDING_ENGINE="gemini"))
    service._gemini_client = SimpleNamespace(models=models)
    return service


def test_gemini_embeddings_are_normalised_rows_one_per_text():
    models = FakeModels()
    vectors = gemini_embedding_service(models).embed(["fever", "paracetamol 500 mg", "cough"])
    assert vectors.shape == (3, 768)
    assert vectors.dtype == np.float32
    assert np.allclose(np.linalg.norm(vectors, axis=1), 1.0)
    assert models.calls[0][0] == "gemini-embedding-001"
    assert models.calls[0][2]["output_dimensionality"] == 768
    assert models.calls[0][2]["http_options"] == {"timeout": 10000}


def test_gemini_embedding_failure_falls_back_per_request_not_forever():
    models = FakeModels(fail=True)
    service = gemini_embedding_service(models)
    assert service.embed(["fever", "cough"]).shape == (2, 384)  # hashing fallback, same space for both texts
    models.fail = False
    assert service.embed(["fever"]).shape == (1, 768)  # Gemini is tried again on the next request


def upload(content=b"RIFF....WAVE", content_type="audio/wav"):
    return UploadFile(file=io.BytesIO(content), filename="clip.wav", headers=Headers({"content-type": content_type}))


def voice_service(create):
    service = VoiceTranscriptionService(Settings(_env_file=None, GEMINI_API_KEY="synthetic", VOICE_ENGINE="gemini",
                                                 GEMINI_TIMEOUT_SECONDS=0.05, GEMINI_RETRIES=0))
    service._client = fake_client(create)
    return service


def test_gemini_voice_transcription_returns_text_and_language():
    create, calls = scripted('{"text": "  मुझे   बुखार है ", "language": "hi"}')
    response = asyncio.run(voice_service(create).transcribe(upload(content_type="video/webm"), None))
    assert response.text == "मुझे बुखार है"
    assert response.language == "hi"
    audio = calls[0]["input"][1]
    assert audio["type"] == "audio" and audio["mime_type"] == "audio/webm"


def test_gemini_voice_requested_language_wins_and_is_hinted():
    create, calls = scripted('{"text": "ताप आहे", "language": "hi"}')
    response = asyncio.run(voice_service(create).transcribe(upload(), "mr"))
    assert response.language == "mr"
    assert "Marathi" in calls[0]["input"][0]["text"]


def test_gemini_voice_no_speech_is_422():
    create, _ = scripted('{"text": "", "language": "other"}')
    with pytest.raises(HTTPException) as error:
        asyncio.run(voice_service(create).transcribe(upload(), None))
    assert error.value.status_code == 422


def test_gemini_voice_failure_is_generic_503():
    create, _ = scripted("slow")
    with pytest.raises(HTTPException) as error:
        asyncio.run(voice_service(create).transcribe(upload(), "en"))
    assert error.value.status_code == 503
    assert error.value.detail == "Voice transcription is temporarily unavailable."
