import json
import logging
from functools import lru_cache

from fastapi import HTTPException, status
from google import genai

from app.core.config import Settings, get_settings
from app.services.gemini_client import GeminiUnavailable, generate_json, log_unavailable, shared_client
from app.prompts.follow_up_prompt import FOLLOW_UP_SYSTEM_PROMPT
from app.schemas.follow_up import FOLLOW_UP_RESPONSE_SCHEMA, FollowUpAnalysisResponse, FollowUpAnalyzeRequest


logger = logging.getLogger(__name__)


class FollowUpService:
    def __init__(self, settings: Settings):
        self.settings = settings
        self._client: genai.Client | None = None

    async def analyze(self, request: FollowUpAnalyzeRequest) -> FollowUpAnalysisResponse:
        self.ensure_configured()

        try:
            return await generate_json(
                self.client,
                model=self.settings.gemini_model,
                system=FOLLOW_UP_SYSTEM_PROMPT,
                input=self._build_prompt(request.consultationNotes),
                schema=FOLLOW_UP_RESPONSE_SCHEMA,
                model_cls=FollowUpAnalysisResponse,
                timeout=self.settings.gemini_timeout_seconds,
                label="follow-up",
                settings=self.settings,
            )
        except GeminiUnavailable as failure:
            # Provider details stay in server logs; callers only ever see these fixed messages.
            log_unavailable("follow-up", failure)
            detail = "AI follow-up assistant returned an invalid analysis." if failure.reason == "invalid_output" else "AI follow-up assistant is temporarily unavailable."
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=detail) from failure

    def ensure_configured(self) -> None:
        if not self.settings.gemini_api_key:
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Gemini API key is not configured.",
            )

    @staticmethod
    def _build_prompt(consultation_notes: str) -> str:
        payload = {"consultationNotes": consultation_notes}
        return (
            "Extract only explicit follow-up instructions from these consultation notes. "
            "Return no follow-up if the instruction is not clearly present.\n\n"
            f"{json.dumps(payload, ensure_ascii=False)}"
        )

    @property
    def client(self) -> genai.Client:
        if self._client is None:
            self._client = shared_client(self.settings.gemini_api_key)
        return self._client


@lru_cache
def _get_cached_follow_up_service() -> FollowUpService:
    return FollowUpService(get_settings())


def get_follow_up_service() -> FollowUpService:
    return _get_cached_follow_up_service()
