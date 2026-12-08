import json
import logging
from functools import lru_cache

from google import genai

from app.core.config import Settings, get_settings
from app.services.gemini_client import GeminiUnavailable, generate_json, log_unavailable, shared_client
from app.prompts.clinical_note_prompt import CLINICAL_NOTE_SYSTEM_PROMPT
from app.schemas.clinical_notes import (
    CLINICAL_NOTE_RESPONSE_SCHEMA,
    ClinicalNoteDraftResponse,
    ClinicalNoteGenerateRequest,
)


logger = logging.getLogger(__name__)


class ClinicalNoteService:
    def __init__(self, settings: Settings):
        self.settings = settings
        self._client: genai.Client | None = None

    async def generate(self, request: ClinicalNoteGenerateRequest) -> ClinicalNoteDraftResponse:
        if not self.settings.gemini_api_key:
            logger.warning("Gemini API key is not configured; using conservative clinical note fallback")
            return self._fallback_draft(request.roughNotes)

        try:
            return await generate_json(
                self.client,
                model=self.settings.gemini_model,
                system=CLINICAL_NOTE_SYSTEM_PROMPT,
                input=self._build_prompt(request.roughNotes),
                schema=CLINICAL_NOTE_RESPONSE_SCHEMA,
                model_cls=ClinicalNoteDraftResponse,
                timeout=self.settings.gemini_timeout_seconds,
                label="clinical note",
                settings=self.settings,
            )
        except GeminiUnavailable as failure:
            log_unavailable("clinical note", failure, "using conservative fallback")
            return self._fallback_draft(request.roughNotes)

    def ensure_configured(self) -> None:
        if not self.settings.gemini_api_key:
            logger.warning("Gemini API key is not configured; clinical notes will use conservative fallback")

    @staticmethod
    def _build_prompt(rough_notes: str) -> str:
        payload = {"roughNotes": rough_notes}
        return (
            "Create a draft for the existing Complete Visit form from these rough notes. "
            "Use empty strings for any missing field and do not add facts that are not present.\n\n"
            f"{json.dumps(payload, ensure_ascii=False)}"
        )

    @staticmethod
    def _fallback_draft(rough_notes: str) -> ClinicalNoteDraftResponse:
        return ClinicalNoteDraftResponse(
            source="fallback",
            diagnosis="",
            treatment="",
            medicines="",
            dosageInstructions="",
            notes=rough_notes[:1200],
        )

    @property
    def client(self) -> genai.Client:
        if self._client is None:
            self._client = shared_client(self.settings.gemini_api_key)
        return self._client


@lru_cache
def _get_cached_clinical_note_service() -> ClinicalNoteService:
    return ClinicalNoteService(get_settings())


def get_clinical_note_service() -> ClinicalNoteService:
    return _get_cached_clinical_note_service()
