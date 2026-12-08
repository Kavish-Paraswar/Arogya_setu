"""GET /status: what this AI service is running with, for operators. Protected by the shared secret.

Never returns secrets or provider error text: only booleans, setting values, outcome categories and timings.
?probe=true makes one tiny Gemini generation call and one embedding call to check the key, region and model.
"""
import sys
import time

from fastapi import APIRouter, Depends, Query
from fastapi.concurrency import run_in_threadpool
from pydantic import BaseModel

from app.core.config import Settings, get_settings
from app.services.gemini_client import (
    NOT_CONFIGURED, OK, GeminiUnavailable, classify, generate_json, recent_outcomes, shared_client,
)

router = APIRouter()
VERSION = "0.1.0"
_PROBE_SCHEMA = {"type": "object", "properties": {"ok": {"type": "boolean"}}, "required": ["ok"]}


class _Probe(BaseModel):
    ok: bool


def memory_mb() -> dict[str, float | None]:
    """Resident and peak memory in MB from /proc (Linux, as on Render); None where unavailable."""
    values: dict[str, float | None] = {"rss": None, "peak": None}
    try:
        with open("/proc/self/status", encoding="ascii") as status:
            for line in status:
                key, _, rest = line.partition(":")
                if key in ("VmRSS", "VmHWM"):
                    values["rss" if key == "VmRSS" else "peak"] = round(int(rest.split()[0]) / 1024, 1)
        return values
    except OSError:
        pass
    try:
        import resource

        peak = resource.getrusage(resource.RUSAGE_SELF).ru_maxrss  # KB on Linux, bytes on macOS
        values["peak"] = round(peak / (1024 * 1024 if sys.platform == "darwin" else 1024), 1)
    except (ImportError, OSError):
        pass
    return values


def describe(settings: Settings) -> dict:
    memory = memory_mb()
    return {
        "status": "ok",
        "version": VERSION,
        "commit": settings.git_commit[:12] or None,
        "geminiKeyConfigured": bool(settings.gemini_api_key),
        "geminiModel": settings.gemini_model,
        "engines": {
            "embeddings": settings.rag_embedding_engine,
            "voice": settings.voice_engine,
            "ocr": settings.prescription_ocr_engine,
        },
        "gemini": {
            "timeoutSeconds": settings.gemini_timeout_seconds,
            "retries": settings.gemini_retries,
            "retryBackoffSeconds": settings.gemini_retry_backoff_seconds,
            "retryBackoffMaxSeconds": settings.gemini_retry_backoff_max_seconds,
            "maxConcurrency": settings.gemini_max_concurrency,
            "mediaTimeoutSeconds": settings.media_timeout_seconds(),
            "mediaRetries": settings.media_retries(),
        },
        "rag": {
            "embeddingModel": (settings.rag_gemini_embedding_model if settings.rag_embedding_engine == "gemini"
                               else settings.rag_embedding_model),
            "embeddingDimensions": settings.rag_gemini_embedding_dimensions,
            "topK": settings.rag_top_k,
            "minScore": settings.rag_min_score,
            "hybrid": settings.rag_hybrid,
            "linkedChunks": settings.rag_linked_chunks,
            "chunkChars": settings.rag_chunk_chars,
            "maxDocuments": settings.rag_max_documents,
            "maxDocumentChars": settings.rag_max_document_chars,
        },
        "limits": {"ocrMaxImageBytes": settings.ocr_max_image_bytes,
                   "voiceMaxAudioBytes": settings.voice_max_audio_bytes},
        "featuresUsingFallback": settings.missing_key_features(),
        "memoryMb": memory["rss"],
        "peakMemoryMb": memory["peak"],
        "lastCalls": recent_outcomes(),
    }


async def probe_generation(settings: Settings) -> dict:
    if not settings.gemini_api_key:
        return {"outcome": NOT_CONFIGURED, "latencyMs": 0}
    started = time.monotonic()
    try:
        await generate_json(
            shared_client(settings.gemini_api_key), model=settings.gemini_model,
            system="Health check. Reply with the JSON object {\"ok\": true}.", input="ping",
            schema=_PROBE_SCHEMA, model_cls=_Probe, timeout=settings.gemini_timeout_seconds,
            label="probe", retries=0, settings=settings)
        outcome = OK
    except GeminiUnavailable as failure:
        outcome = failure.category
    return {"outcome": outcome, "latencyMs": int((time.monotonic() - started) * 1000)}


async def probe_embeddings(settings: Settings) -> dict:
    if settings.rag_embedding_engine != "gemini":
        return {"outcome": "skipped", "latencyMs": 0, "note": f"engine is {settings.rag_embedding_engine}"}
    if not settings.gemini_api_key:
        return {"outcome": NOT_CONFIGURED, "latencyMs": 0}
    from app.services.embedding_service import get_embedding_service

    service = get_embedding_service()
    started = time.monotonic()
    try:
        # A unique text so the embedding cache cannot answer instead of Gemini.
        await run_in_threadpool(service._gemini_embeddings, [f"status probe {time.time_ns()}"], None)
        outcome = OK
    except Exception as exception:
        outcome = classify(exception)
    return {"outcome": outcome, "latencyMs": int((time.monotonic() - started) * 1000)}


@router.get("/status")
async def status(probe: bool = Query(default=False), settings: Settings = Depends(get_settings)) -> dict:
    result = describe(settings)
    if probe:
        result["probe"] = {"generation": await probe_generation(settings),
                           "embeddings": await probe_embeddings(settings)}
    return result
