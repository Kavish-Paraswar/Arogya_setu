import logging

from fastapi import APIRouter, Depends, File, HTTPException, UploadFile

from app.core.config import Settings, get_settings
from app.schemas.prescription_ocr import PrescriptionOcrResponse
from app.services.ocr_service import OcrService
from app.services.prescription_extraction_service import (
    PrescriptionExtractionService,
    get_prescription_extraction_service,
)
from app.services.prescription_vision_service import PrescriptionVisionService, get_prescription_vision_service


logger = logging.getLogger(__name__)
router = APIRouter(prefix="/prescription-ocr", tags=["prescription-ocr"])


def get_ocr_service() -> OcrService:
    return OcrService()


@router.post("/extract", response_model=PrescriptionOcrResponse)
async def extract_prescription(
    file: UploadFile = File(...),
    ocr_service: OcrService = Depends(get_ocr_service),
    extraction_service: PrescriptionExtractionService = Depends(get_prescription_extraction_service),
    vision_service: PrescriptionVisionService = Depends(get_prescription_vision_service),
    settings: Settings = Depends(get_settings),
) -> PrescriptionOcrResponse:
    content = await ocr_service.read_image(file)
    engine = settings.prescription_ocr_engine

    if engine in ("gemini", "auto"):
        try:
            raw_text, extraction = await vision_service.extract(content, file.content_type or "image/jpeg")
            return PrescriptionOcrResponse(rawText=raw_text, **extraction.model_dump())
        except HTTPException:
            if engine == "gemini":
                raise
            logger.warning("Gemini prescription vision failed; falling back to Tesseract OCR")

    raw_text = await ocr_service.text_from_bytes(content)
    extraction = await extraction_service.extract(raw_text)
    return PrescriptionOcrResponse(rawText=raw_text, **extraction.model_dump())
