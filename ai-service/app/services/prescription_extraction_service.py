import json
import logging
from functools import lru_cache

from fastapi import HTTPException, status
from google import genai

from app.core.config import Settings, get_settings
from app.services.gemini_client import GeminiUnavailable, generate_json, log_unavailable, shared_client
from app.prompts.prescription_ocr_prompt import PRESCRIPTION_OCR_SYSTEM_PROMPT
from app.schemas.prescription_ocr import PRESCRIPTION_OCR_RESPONSE_SCHEMA, PrescriptionOcrExtraction


logger = logging.getLogger(__name__)


class PrescriptionExtractionService:
    def __init__(self, settings: Settings):
        self.settings = settings
        self._client: genai.Client | None = None

    async def extract(self, raw_text: str) -> PrescriptionOcrExtraction:
        self.ensure_configured()

        try:
            return await generate_json(
                self.client,
                model=self.settings.gemini_model,
                system=PRESCRIPTION_OCR_SYSTEM_PROMPT,
                input=self._build_prompt(raw_text),
                schema=PRESCRIPTION_OCR_RESPONSE_SCHEMA,
                model_cls=PrescriptionOcrExtraction,
                timeout=self.settings.gemini_timeout_seconds,
                label="prescription OCR",
                settings=self.settings,
            )
        except GeminiUnavailable as failure:
            # Provider details stay in server logs; callers only ever see these fixed messages.
            log_unavailable("prescription OCR", failure)
            detail = "AI prescription extractor returned an invalid draft." if failure.reason == "invalid_output" else "AI prescription extractor is temporarily unavailable."
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=detail) from failure

    def ensure_configured(self) -> None:
        if not self.settings.gemini_api_key:
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Gemini API key is not configured.",
            )

    @staticmethod
    def _build_prompt(raw_text: str) -> str:
        payload = {"ocrText": raw_text}
        return (
            "Create a structured prescription draft from this OCR text. "
            "Use empty strings for missing or unclear fields.\n\n"
            f"{json.dumps(payload, ensure_ascii=False)}"
        )

    @property
    def client(self) -> genai.Client:
        if self._client is None:
            self._client = shared_client(self.settings.gemini_api_key)
        return self._client


@lru_cache
def _get_cached_prescription_extraction_service() -> PrescriptionExtractionService:
    return PrescriptionExtractionService(get_settings())


def get_prescription_extraction_service() -> PrescriptionExtractionService:
    return _get_cached_prescription_extraction_service()
