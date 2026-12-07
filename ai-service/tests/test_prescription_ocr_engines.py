import io

import pytest
from fastapi.testclient import TestClient
from fastapi import HTTPException

from app.core.config import Settings, get_settings
from app.main import create_app
from app.routes.prescription_ocr import get_ocr_service
from app.schemas.prescription_ocr import PrescriptionOcrExtraction, PrescriptionOcrMedicine
from app.services.ocr_service import OcrService
from app.services.prescription_extraction_service import get_prescription_extraction_service
from app.services.prescription_vision_service import get_prescription_vision_service

PNG = b"\x89PNG\r\n\x1a\n" + b"0" * 32


class FakeOcr(OcrService):
    def __init__(self, calls):
        super().__init__(Settings(_env_file=None))
        self.calls = calls

    async def text_from_bytes(self, content):
        self.calls.append("tesseract")
        return "Tab Paracetamol 500mg"


class FakeExtraction:
    def __init__(self, calls):
        self.calls = calls

    async def extract(self, raw_text):
        self.calls.append("structure-text")
        return PrescriptionOcrExtraction(medicines=[PrescriptionOcrMedicine(name="Paracetamol", dosage="500mg")])


class FakeVision:
    def __init__(self, calls, fail):
        self.calls = calls
        self.fail = fail

    async def extract(self, content, mime_type):
        self.calls.append("vision")
        if self.fail:
            raise HTTPException(status_code=503, detail="AI prescription reader is temporarily unavailable.")
        return "Tab Dolo 650", PrescriptionOcrExtraction(medicines=[PrescriptionOcrMedicine(name="Dolo", dosage="650")])


def post(engine, vision_fails=False):
    calls = []
    application = create_app()
    application.dependency_overrides[get_settings] = lambda: Settings(_env_file=None, PRESCRIPTION_OCR_ENGINE=engine)
    application.dependency_overrides[get_ocr_service] = lambda: FakeOcr(calls)
    application.dependency_overrides[get_prescription_extraction_service] = lambda: FakeExtraction(calls)
    application.dependency_overrides[get_prescription_vision_service] = lambda: FakeVision(calls, vision_fails)
    response = TestClient(application).post("/prescription-ocr/extract",
                                            files={"file": ("rx.png", io.BytesIO(PNG), "image/png")})
    return response, calls


@pytest.fixture(autouse=True)
def open_service(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_SHARED_SECRET", "")
    get_settings.cache_clear()
    yield
    get_settings.cache_clear()


def test_default_tesseract_engine_never_calls_vision():
    response, calls = post("tesseract")
    assert response.status_code == 200
    assert calls == ["tesseract", "structure-text"]
    assert response.json()["rawText"] == "Tab Paracetamol 500mg"


def test_gemini_engine_uses_vision_only():
    response, calls = post("gemini")
    assert response.status_code == 200 and calls == ["vision"]
    assert response.json()["rawText"] == "Tab Dolo 650"


def test_gemini_engine_failure_is_returned():
    response, calls = post("gemini", vision_fails=True)
    assert response.status_code == 503 and calls == ["vision"]


def test_auto_engine_falls_back_to_tesseract():
    response, calls = post("auto", vision_fails=True)
    assert response.status_code == 200
    assert calls == ["vision", "tesseract", "structure-text"]


def test_missing_language_pack_falls_back_to_english():
    import pytesseract

    seen = []

    class FakeTesseract:
        TesseractError = pytesseract.TesseractError

        @staticmethod
        def image_to_string(image, lang):
            seen.append(lang)
            if lang != "eng":
                raise pytesseract.TesseractError(1, "Failed loading language 'mar'")
            return "text"

    service = OcrService(Settings(_env_file=None, OCR_TESSERACT_LANGS="eng+hin+mar"))
    assert service._tesseract(FakeTesseract, object()) == "text"
    assert seen == ["eng+hin+mar", "eng"]


def test_vision_service_sends_image_and_cleans_transcription():
    import asyncio
    import json
    from types import SimpleNamespace
    from app.services.prescription_vision_service import PrescriptionVisionService

    captured = {}

    def client(transcription):
        async def create(**kwargs):
            captured.update(kwargs)
            return SimpleNamespace(output_text=json.dumps({
                "medicines": [{"name": "Dolo", "dosage": "650", "frequency": "", "duration": "", "instructions": ""}],
                "additionalInstructions": "", "verificationRequired": True, "qualityWarning": "",
                "transcription": transcription}))
        return SimpleNamespace(aio=SimpleNamespace(interactions=SimpleNamespace(create=create)))

    service = PrescriptionVisionService(Settings(_env_file=None, GEMINI_API_KEY="synthetic"))
    service._client = client("  Tab   Dolo 650 \n\n  1-0-1  ")
    raw, extraction = asyncio.run(service.extract(PNG, "image/png"))
    assert raw == "Tab Dolo 650\n1-0-1"
    assert extraction.medicines[0].name == "Dolo"
    image_parts = [part for part in captured["input"] if part["type"] == "image"]
    assert image_parts and image_parts[0]["mime_type"] == "image/png"

    service._client = client("   ")
    with pytest.raises(HTTPException) as error:
        asyncio.run(service.extract(PNG, "image/png"))
    assert error.value.status_code == 503
