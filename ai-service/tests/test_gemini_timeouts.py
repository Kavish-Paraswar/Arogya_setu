import asyncio
from types import SimpleNamespace

import pytest
from fastapi import HTTPException
from google.genai import errors

from app.core.config import Settings
from app.schemas.follow_up import FollowUpAnalyzeRequest
from app.services.follow_up_service import FollowUpService
from app.services.prescription_extraction_service import PrescriptionExtractionService

PROVIDER_TEXT = "quota exhausted for project internal-123"


def fake_client(create):
    return SimpleNamespace(aio=SimpleNamespace(interactions=SimpleNamespace(create=create)))


async def slow_create(**kwargs):
    await asyncio.sleep(5)


async def failing_create(**kwargs):
    raise errors.APIError(429, {"error": {"code": 429, "message": PROVIDER_TEXT, "status": "RESOURCE_EXHAUSTED"}})


def settings():
    return Settings(_env_file=None, GEMINI_API_KEY="synthetic", GEMINI_TIMEOUT_SECONDS=0.05)


def run_follow_up(create):
    service = FollowUpService(settings())
    service._client = fake_client(create)
    request = FollowUpAnalyzeRequest.model_validate({"consultationNotes": "Review after two weeks for blood pressure."})
    return asyncio.run(service.analyze(request))


def run_prescription(create):
    service = PrescriptionExtractionService(settings())
    service._client = fake_client(create)
    return asyncio.run(service.extract("Tab Paracetamol 500mg twice daily"))


@pytest.mark.parametrize("runner", [run_follow_up, run_prescription])
def test_slow_gemini_times_out_with_generic_503(runner):
    with pytest.raises(HTTPException) as error:
        runner(slow_create)
    assert error.value.status_code == 503
    assert "temporarily unavailable" in error.value.detail


@pytest.mark.parametrize("runner", [run_follow_up, run_prescription])
def test_provider_error_text_is_not_returned(runner):
    with pytest.raises(HTTPException) as error:
        runner(failing_create)
    assert error.value.status_code == 503
    assert PROVIDER_TEXT not in error.value.detail
    assert "429" not in error.value.detail
