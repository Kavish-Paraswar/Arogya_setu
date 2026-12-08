"""Patient explanations and doctor pre-visit summaries (both opt-in features in the backend)."""
import json
from functools import lru_cache

from fastapi import HTTPException, status

from app.core.config import Settings, get_settings
from app.prompts.insights_prompt import EXPLAIN_SYSTEM_PROMPT, SUMMARY_SYSTEM_PROMPT
from app.schemas.insights import (
    EXPLAIN_RESPONSE_SCHEMA,
    SUMMARY_RESPONSE_SCHEMA,
    ExplainRequest,
    ExplainResponse,
    SummaryRequest,
    SummaryResponse,
)
from app.schemas.rag import RagSource
from app.services.gemini_client import GeminiUnavailable, generate_json, log_unavailable, shared_client

EXPLAIN_UNAVAILABLE = "AI explanation is temporarily unavailable."


class InsightsService:
    def __init__(self, settings: Settings):
        self.settings = settings
        self._client = None

    async def explain(self, request: ExplainRequest) -> ExplainResponse:
        if not any([request.diagnosis, request.treatment, request.medicines, request.dosageInstructions]):
            raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Nothing to explain.")
        if not self.settings.gemini_api_key:
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=EXPLAIN_UNAVAILABLE)
        payload = {
            "kind": request.kind,
            "responseLanguage": request.language,
            "diagnosis": request.diagnosis,
            "treatment": request.treatment,
            "medicines": request.medicines,
            "dosageInstructions": request.dosageInstructions,
        }
        try:
            return await self._generate(EXPLAIN_SYSTEM_PROMPT, payload, EXPLAIN_RESPONSE_SCHEMA, ExplainResponse, "explain")
        except GeminiUnavailable as failure:
            log_unavailable("explain", failure)
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=EXPLAIN_UNAVAILABLE) from failure

    async def summarize(self, request: SummaryRequest) -> SummaryResponse:
        valid_sources = {}
        for document in request.documents:
            source = self._source(document)
            if source:
                valid_sources[(source.recordType, source.recordId)] = source

        if self.settings.gemini_api_key:
            payload = {"records": [{"type": d.type, "metadata": d.metadata, "text": d.text} for d in request.documents]}
            try:
                result = await self._generate(SUMMARY_SYSTEM_PROMPT, payload, SUMMARY_RESPONSE_SCHEMA, SummaryResponse, "summary")
                kept = [valid_sources[key] for key in dict.fromkeys((s.recordType, s.recordId) for s in result.sources)
                        if key in valid_sources]
                bullets = [" ".join(b.split()) for b in result.bullets if b.strip()][:5]
                if bullets:
                    return SummaryResponse(bullets=bullets, sources=kept, generatedBy="ai")
            except GeminiUnavailable as failure:
                log_unavailable("summary", failure, "using record excerpt fallback")
        return self._fallback_summary(request, valid_sources)

    @staticmethod
    def _source(document) -> RagSource | None:
        metadata = document.metadata or {}
        key = "prescriptionId" if document.type == "PRESCRIPTION" else "medicalRecordId"
        try:
            record_id = int(metadata.get(key))
        except (TypeError, ValueError):
            return None
        date = metadata.get("visitDate")
        return RagSource(recordType=document.type, recordId=record_id, date=str(date) if date else None)

    def _fallback_summary(self, request: SummaryRequest, valid_sources: dict) -> SummaryResponse:
        """Deterministic summary: the most recent visits' diagnosis and medicine lines, newest first."""
        def line(text, prefix):
            return next((l.split(":", 1)[1].strip() for l in text.splitlines() if l.startswith(prefix)), "")

        ordered = sorted(request.documents, key=lambda d: str((d.metadata or {}).get("visitDate") or ""), reverse=True)
        bullets, sources = [], []
        for document in ordered:
            date = (document.metadata or {}).get("visitDate") or "Undated"
            if document.type == "PRESCRIPTION":
                detail = line(document.text, "Medicines")
                text = f"{date}: medicines {detail}" if detail and detail != "Not recorded" else ""
            else:
                detail = line(document.text, "Diagnosis")
                text = f"{date}: diagnosis {detail}" if detail and detail != "Not recorded" else ""
            if text and text not in bullets:
                bullets.append(text[:300])
                source = self._source(document)
                if source:
                    sources.append(source)
            if len(bullets) == 5:
                break
        return SummaryResponse(bullets=bullets, sources=sources, generatedBy="fallback")

    async def _generate(self, system, payload, schema, model_cls, label):
        return await generate_json(
            self.client,
            model=self.settings.gemini_model,
            system=system,
            input=json.dumps(payload, ensure_ascii=False),
            schema=schema,
            model_cls=model_cls,
            timeout=self.settings.gemini_timeout_seconds,
            label=label,
            settings=self.settings,
        )

    @property
    def client(self):
        if self._client is None:
            self._client = shared_client(self.settings.gemini_api_key)
        return self._client


@lru_cache
def _cached() -> InsightsService:
    return InsightsService(get_settings())


def get_insights_service() -> InsightsService:
    return _cached()
