import logging

from fastapi import Depends, FastAPI

from app.core.config import get_settings
from app.core.security import require_service_key, warn_if_unprotected
from app.routes.clinical_notes import router as clinical_notes_router
from app.routes.follow_up import router as follow_up_router
from app.routes.health import router as health_router
from app.routes.insights import router as insights_router
from app.routes.ml import router as ml_router
from app.routes.prescription_ocr import router as prescription_ocr_router
from app.routes.rag import router as rag_router
from app.routes.status import router as status_router
from app.routes.triage import router as triage_router
from app.routes.voice import router as voice_router
from app.routes.calling_agent import router as calling_agent_router


logger = logging.getLogger("app.main")


def configure_logging(level: str) -> None:
    """Send the app's own log lines (INFO call metrics, WARNING fallbacks) to stderr at LOG_LEVEL.

    uvicorn configures only its own loggers, so without this the app's INFO lines are dropped.
    """
    app_logger = logging.getLogger("app")
    app_logger.setLevel(level.upper())
    if not any(getattr(handler, "_arogya", False) for handler in app_logger.handlers):
        handler = logging.StreamHandler()
        handler.setFormatter(logging.Formatter("%(levelname)s %(name)s: %(message)s"))
        handler._arogya = True
        app_logger.addHandler(handler)


def create_app() -> FastAPI:
    settings = get_settings()
    configure_logging(settings.log_level)
    missing = settings.missing_key_features()
    if missing:
        logger.warning("GEMINI_API_KEY is not set; these features use their safe fallbacks: %s", ", ".join(missing))
    docs_enabled = settings.ai_service_expose_docs
    application = FastAPI(
        title="Arogya Rural AI Service",
        version="0.1.0",
        description="Gemini-backed triage, record Q&A, and clinical documentation drafting for Arogya Rural.",
        docs_url="/docs" if docs_enabled else None,
        redoc_url="/redoc" if docs_enabled else None,
        openapi_url="/openapi.json" if docs_enabled else None,
    )

    protected = [Depends(require_service_key)]
    # /health stays public for platform health checks; the voice-agent websocket has its own Twilio signature check.
    application.include_router(health_router)
    application.include_router(status_router, dependencies=protected)
    application.include_router(triage_router, dependencies=protected)
    application.include_router(rag_router, dependencies=protected)
    application.include_router(clinical_notes_router, dependencies=protected)
    application.include_router(prescription_ocr_router, dependencies=protected)
    application.include_router(voice_router, dependencies=protected)
    application.include_router(follow_up_router, dependencies=protected)
    application.include_router(insights_router, dependencies=protected)
    application.include_router(ml_router, dependencies=protected)
    application.include_router(calling_agent_router)
    warn_if_unprotected()
    return application


app = create_app()
