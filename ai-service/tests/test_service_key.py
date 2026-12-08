import pytest
from fastapi.testclient import TestClient

from app.core.config import get_settings
from app.main import create_app
from app.schemas.triage import TriageResponse, Urgency
from app.services.gemini_triage_service import get_triage_service


class StubTriage:
    async def triage(self, request):
        return TriageResponse(urgency=Urgency.LOW, recommendedSpecialization="General Medicine",
                              reason="r", recommendation="r", warningSigns=[])


BODY = {"symptoms": "mild headache today", "allowedSpecializations": ["General Medicine"], "language": "en"}


def client_with_secret(monkeypatch, secret):
    if secret is None:
        monkeypatch.delenv("AI_SERVICE_SHARED_SECRET", raising=False)
        monkeypatch.setenv("AI_SERVICE_SHARED_SECRET", "")
    else:
        monkeypatch.setenv("AI_SERVICE_SHARED_SECRET", secret)
    get_settings.cache_clear()
    application = create_app()
    application.dependency_overrides[get_triage_service] = lambda: StubTriage()
    return TestClient(application)


@pytest.fixture(autouse=True)
def reset_settings():
    yield
    get_settings.cache_clear()


def test_no_secret_configured_allows_requests(monkeypatch):
    client = client_with_secret(monkeypatch, None)
    assert client.post("/triage", json=BODY).status_code == 200


def test_wrong_or_missing_key_is_rejected(monkeypatch):
    client = client_with_secret(monkeypatch, "s" * 40)
    assert client.post("/triage", json=BODY).status_code == 401
    assert client.post("/triage", json=BODY, headers={"X-AI-Service-Key": "wrong"}).status_code == 401


def test_correct_key_is_accepted_and_health_stays_public(monkeypatch):
    client = client_with_secret(monkeypatch, "s" * 40)
    assert client.post("/triage", json=BODY, headers={"X-AI-Service-Key": "s" * 40}).status_code == 200
    assert client.get("/health").status_code == 200


def test_docs_can_be_disabled(monkeypatch):
    monkeypatch.setenv("AI_SERVICE_EXPOSE_DOCS", "false")
    client = client_with_secret(monkeypatch, None)
    assert client.get("/docs").status_code == 404
    assert client.get("/openapi.json").status_code == 404


def test_stray_whitespace_around_secret_is_ignored(monkeypatch):
    # The backend trims before sending; a trailing newline pasted into the dashboard must still match.
    client = client_with_secret(monkeypatch, "s" * 40 + "\n ")
    assert client.post("/triage", json=BODY, headers={"X-AI-Service-Key": "s" * 40}).status_code == 200
    assert client.post("/triage", json=BODY, headers={"X-AI-Service-Key": "wrong"}).status_code == 401
