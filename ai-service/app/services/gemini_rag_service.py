import json
import logging
from functools import lru_cache

from google import genai

from app.core.config import Settings, get_settings
from app.services.gemini_client import GeminiUnavailable, generate_json, log_unavailable, shared_client
from app.prompts.rag_prompt import RAG_SYSTEM_PROMPT
from app.schemas.rag import RAG_RESPONSE_SCHEMA, RagQueryResponse, RagSource


logger = logging.getLogger(__name__)
NOT_AVAILABLE = "This information is not available in the patient's medical records."


class GeminiRagService:
    def __init__(self, settings: Settings):
        self.settings = settings
        self._client: genai.Client | None = None

    async def answer(self, question: str, retrieved_context: list[dict]) -> RagQueryResponse:
        if not self.settings.gemini_api_key:
            logger.warning("Gemini API key is not configured; using medical-record excerpt fallback")
            return self._fallback_response(retrieved_context)

        try:
            return await generate_json(
                self.client,
                model=self.settings.gemini_model,
                system=RAG_SYSTEM_PROMPT,
                input=self._build_prompt(question, retrieved_context),
                schema=RAG_RESPONSE_SCHEMA,
                model_cls=RagQueryResponse,
                timeout=self.settings.gemini_timeout_seconds,
                label="RAG",
                settings=self.settings,
            )
        except GeminiUnavailable as failure:
            log_unavailable("RAG", failure, "using medical-record excerpt fallback")
            return self._fallback_response(retrieved_context)

    def ensure_configured(self) -> None:
        if not self.settings.gemini_api_key:
            logger.warning("Gemini API key is not configured; RAG will use excerpt fallback")

    @staticmethod
    def _build_prompt(question: str, retrieved_context: list[dict]) -> str:
        payload = {
            "question": question,
            "retrievedMedicalContext": retrieved_context,
        }
        return json.dumps(payload, ensure_ascii=False)

    @staticmethod
    def _fallback_response(retrieved_context: list[dict]) -> RagQueryResponse:
        if not retrieved_context:
            return RagQueryResponse(answer=NOT_AVAILABLE, sources=[], retrievedChunks=0, source="fallback")

        snippets = []
        sources: list[RagSource] = []
        seen_sources = set()
        for item in retrieved_context[:3]:
            source = item.get("source") or {}
            try:
                rag_source = RagSource.model_validate(source)
                source_key = (rag_source.recordType, rag_source.recordId)
                if source_key not in seen_sources:
                    sources.append(rag_source)
                    seen_sources.add(source_key)
            except Exception:
                pass

            text = " ".join(str(item.get("text") or "").split())
            if text:
                snippets.append(text[:450])

        if not snippets:
            return RagQueryResponse(answer=NOT_AVAILABLE, sources=[], retrievedChunks=len(retrieved_context),
                                    source="fallback")

        answer = "Relevant information from the patient's records: " + " ".join(snippets)
        return RagQueryResponse(answer=answer[:2000], sources=sources, retrievedChunks=len(retrieved_context),
                                source="fallback")

    @property
    def client(self) -> genai.Client:
        if self._client is None:
            self._client = shared_client(self.settings.gemini_api_key)
        return self._client


@lru_cache
def _get_cached_gemini_rag_service() -> GeminiRagService:
    return GeminiRagService(get_settings())


def get_gemini_rag_service() -> GeminiRagService:
    return _get_cached_gemini_rag_service()
