import logging
import secrets

from fastapi import Header, HTTPException, status

from app.core.config import get_settings


logger = logging.getLogger(__name__)
SERVICE_KEY_HEADER = "X-AI-Service-Key"


def require_service_key(x_ai_service_key: str | None = Header(default=None, alias=SERVICE_KEY_HEADER)) -> None:
    """Reject callers without the shared secret. When no secret is configured, every caller is allowed."""
    # Trimmed on both sides, as the Spring backend trims before sending: a stray space or newline
    # pasted into a dashboard must not make every AI call fail with 401.
    expected = get_settings().ai_service_shared_secret.strip()
    if not expected:
        return
    received = (x_ai_service_key or "").strip()
    if not received or not secrets.compare_digest(received.encode("utf-8"), expected.encode("utf-8")):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid or missing AI service key.")


def warn_if_unprotected() -> None:
    if not get_settings().ai_service_shared_secret:
        logger.warning(
            "AI_SERVICE_SHARED_SECRET is not set; AI endpoints accept unauthenticated requests. "
            "Set it on both the AI service and the backend before exposing this service publicly."
        )
