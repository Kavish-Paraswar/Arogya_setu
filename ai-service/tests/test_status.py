import asyncio
import json

import pytest
from fastapi.testclient import TestClient

from app.core.config import Settings, get_settings
from app.main import create_app
from app.routes import status as status_route
from app.services import gemini_client
from app.services.gemini_client import GeminiUnavailable

SECRET = "s" * 40
FAKE_KEY = "AIza-test-key-not-real-0000"


@pytest.fixture(autouse=True)
def reset_settings():
    yield
    get_settings.cache_clear()


def client(monkeypatch, **env):
    monkeypatch.setenv("AI_SERVICE_SHARED_SECRET", SECRET)
    for key, value in env.items():
        monkeypatch.setenv(key, value)
    get_settings.cache_clear()
    return TestClient(create_app())


def test_status_requires_the_shared_secret(monkeypatch):
    test_client = client(monkeypatch)
    assert test_client.get("/status").status_code == 401
    assert test_client.get("/status", headers={"X-AI-Service-Key": "wrong"}).status_code == 401


def test_status_reports_configuration_without_secrets(monkeypatch):
    test_client = client(monkeypatch, GEMINI_API_KEY=FAKE_KEY, RAG_EMBEDDING_ENGINE="gemini", VOICE_ENGINE="gemini",
                         RAG_LINKED_CHUNKS="2", RENDER_GIT_COMMIT="abcdef1234567890")
    response = test_client.get("/status", headers={"X-AI-Service-Key": SECRET})
    assert response.status_code == 200
    body = response.json()
    assert body["geminiKeyConfigured"] is True
    assert body["engines"] == {"embeddings": "gemini", "voice": "gemini", "ocr": "tesseract"}
    assert body["rag"]["linkedChunks"] == 2 and body["rag"]["embeddingModel"] == "gemini-embedding-001"
    assert body["commit"] == "abcdef123456"
    assert body["featuresUsingFallback"] == []
    assert "probe" not in body
    text = json.dumps(body)
    assert FAKE_KEY not in text and SECRET not in text


def test_status_lists_fallback_features_without_a_key(monkeypatch):
    test_client = client(monkeypatch, GEMINI_API_KEY="")
    body = test_client.get("/status?probe=true", headers={"X-AI-Service-Key": SECRET}).json()
    assert body["geminiKeyConfigured"] is False
    assert body["featuresUsingFallback"]
    assert body["probe"]["generation"]["outcome"] == "not_configured"
    assert body["probe"]["embeddings"]["outcome"] in ("skipped", "not_configured")


def test_memory_reading_never_fails():
    values = status_route.memory_mb()
    assert set(values) == {"rss", "peak"}
    assert all(value is None or value > 0 for value in values.values())


@pytest.mark.parametrize("category", ["invalid_key", "location_blocked", "model_not_found", "timeout"])
def test_probe_reports_the_failure_category_only(monkeypatch, category):
    async def failing(*args, **kwargs):
        raise GeminiUnavailable("failed", "provider text that must not leak", category=category)

    monkeypatch.setattr(status_route, "generate_json", failing)
    monkeypatch.setattr(status_route, "shared_client", lambda key: object())
    result = asyncio.run(status_route.probe_generation(Settings(_env_file=None, GEMINI_API_KEY=FAKE_KEY)))
    assert result["outcome"] == category
    assert "provider text" not in json.dumps(result)


def test_probe_embedding_failure_is_classified(monkeypatch):
    from app.services import embedding_service

    class Failing:
        def _gemini_embeddings(self, texts, task_type):
            raise RuntimeError("User location is not supported for the API use.")

    monkeypatch.setattr(embedding_service, "get_embedding_service", lambda: Failing())
    settings = Settings(_env_file=None, GEMINI_API_KEY=FAKE_KEY, RAG_EMBEDDING_ENGINE="gemini")
    assert asyncio.run(status_route.probe_embeddings(settings))["outcome"] == "location_blocked"


def test_last_calls_record_metadata_only():
    gemini_client.record_outcome("triage", "timeout", 25000, attempts=2)
    recent = gemini_client.recent_outcomes()["triage"]
    assert recent["outcome"] == "timeout" and recent["attempts"] == 2 and recent["latencyMs"] == 25000
    assert set(recent) == {"outcome", "latencyMs", "attempts", "at"}


def test_embedding_outcomes_are_recorded(monkeypatch):
    from app.services.embedding_service import EmbeddingService

    service = EmbeddingService(Settings(_env_file=None, GEMINI_API_KEY="", RAG_EMBEDDING_ENGINE="gemini"))
    service.embed_for_retrieval(["a document"], "a query")  # no key: Gemini fails, hashing answers
    assert gemini_client.recent_outcomes()["embeddings"]["outcome"] != "ok"
