"""Guards against configuration drift: the timeout chain across browser, API and AI service, the Render build's
requirements, and settings that must be declared wherever the service is configured.

The chain, longest at the outside:
    AI service worst case (embeddings + retries + backoff)  <  API AI_SERVICE_READ_TIMEOUT  <  browser AI timeout
"""
import re
from pathlib import Path

import pytest

from app.core.config import Settings

yaml = pytest.importorskip("yaml")

ROOT = Path(__file__).resolve().parents[2]
AI = ROOT / "ai-service"
LOCAL_MODEL_PACKAGES = {"sentence-transformers", "faster-whisper"}


def render_env(service_name: str) -> dict[str, str]:
    blueprint = yaml.safe_load((ROOT / "render.yaml").read_text(encoding="utf-8"))
    service = next(item for item in blueprint["services"] if item["name"] == service_name)
    return {item["key"]: str(item["value"]) for item in service.get("envVars", []) if "value" in item}


def seconds(duration: str) -> float:
    match = re.fullmatch(r"(\d+(?:\.\d+)?)(ms|s|m)?", duration.strip())
    assert match, f"unparseable duration {duration!r}"
    value, unit = float(match.group(1)), match.group(2) or "ms"  # Spring Duration: bare number = milliseconds
    return value / 1000 if unit == "ms" else value * 60 if unit == "m" else value


def ai_worst_case(settings: Settings) -> float:
    """Slowest successful-or-failed AI request: the larger of
    RAG (two embedding calls, then the Gemini answer with retries) and a media call (OCR / voice) with its retries."""
    embeddings = 2 * settings.rag_gemini_embedding_timeout_seconds if settings.rag_embedding_engine == "gemini" else 0
    backoff = settings.gemini_retry_backoff_max_seconds
    text = embeddings + (settings.gemini_retries + 1) * settings.gemini_timeout_seconds + settings.gemini_retries * backoff
    media_retries = settings.media_retries()
    media = (media_retries + 1) * settings.media_timeout_seconds() + media_retries * backoff
    return max(text, media)


def spring_default(key: str) -> str:
    text = (ROOT / "backend-springboot/src/main/resources/application.properties").read_text(encoding="utf-8")
    match = re.search(rf"\${{{key}:([^}}]+)}}", text)
    assert match, f"{key} default not found in application.properties"
    return match.group(1)


def frontend_default_ms() -> float:
    match = re.search(r"DEFAULT_AI_TIMEOUT_MS = (\d+)", (ROOT / "frontend/src/api/ai.js").read_text(encoding="utf-8"))
    assert match, "DEFAULT_AI_TIMEOUT_MS not found in frontend/src/api/ai.js"
    return float(match.group(1))


def test_render_timeout_chain_holds():
    ai = Settings(_env_file=None, **render_env("arogya-setu-ai-us"))
    read_timeout = seconds(render_env("arogya-setu-api")["AI_SERVICE_READ_TIMEOUT"])
    browser = float(render_env("arogya-setu-web").get("VITE_AI_TIMEOUT_MS", frontend_default_ms())) / 1000
    assert ai_worst_case(ai) < read_timeout, (ai_worst_case(ai), read_timeout)
    assert read_timeout < browser, (read_timeout, browser)


def test_local_default_timeout_chain_holds():
    ai = Settings(_env_file=None)
    read_timeout = seconds(spring_default("AI_SERVICE_READ_TIMEOUT"))
    assert ai_worst_case(ai) < read_timeout < frontend_default_ms() / 1000


def test_media_settings_fall_back_to_the_text_settings():
    plain = Settings(_env_file=None, GEMINI_TIMEOUT_SECONDS=15, GEMINI_RETRIES=2)
    assert plain.media_timeout_seconds() == 15 and plain.media_retries() == 2
    media = Settings(_env_file=None, GEMINI_TIMEOUT_SECONDS=15, GEMINI_RETRIES=2,
                     GEMINI_MEDIA_TIMEOUT_SECONDS=35, GEMINI_MEDIA_RETRIES=0)
    assert media.media_timeout_seconds() == 35 and media.media_retries() == 0
    blank = Settings(_env_file=None, GEMINI_MEDIA_TIMEOUT_SECONDS="", GEMINI_MEDIA_RETRIES=" ")
    assert blank.media_timeout_seconds() == blank.gemini_timeout_seconds and blank.media_retries() == blank.gemini_retries


def test_render_build_drops_only_the_local_model_packages():
    def names(path: Path) -> set[str]:
        lines = (line.split("#")[0].strip() for line in path.read_text(encoding="utf-8").splitlines())
        return {re.split(r"[<>=!~\[ ;]", line, maxsplit=1)[0].lower() for line in lines if line}

    full, render = names(AI / "requirements.txt"), names(AI / "requirements-render.txt")
    assert render <= full, f"only in requirements-render.txt: {render - full}"
    assert full - render == LOCAL_MODEL_PACKAGES, f"unexpected difference: {full - render}"


def test_render_uses_the_slim_build_and_gemini_engines():
    blueprint = yaml.safe_load((ROOT / "render.yaml").read_text(encoding="utf-8"))
    service = next(item for item in blueprint["services"] if item["name"] == "arogya-setu-ai-us")
    assert "requirements-render.txt" in service["buildCommand"]
    env = render_env("arogya-setu-ai-us")
    assert env["RAG_EMBEDDING_ENGINE"] == "gemini" and env["VOICE_ENGINE"] == "gemini"
    assert env["PRESCRIPTION_OCR_ENGINE"] in {"gemini", "auto"}


def test_every_ai_setting_is_documented_in_env_example():
    example = (AI / ".env.example").read_text(encoding="utf-8")
    declared = set(re.findall(r"^#?\s*([A-Z][A-Z0-9_]+)=", example, flags=re.MULTILINE))
    aliases = {field.alias for field in Settings.model_fields.values() if field.alias}
    aliases.discard("RENDER_GIT_COMMIT")  # set by Render itself
    assert aliases <= declared, f"missing from ai-service/.env.example: {sorted(aliases - declared)}"
