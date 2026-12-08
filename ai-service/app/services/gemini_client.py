"""Shared Gemini access for the structured-JSON services.

Each service keeps its own fallback and HTTP error policy; this module owns the client, the timeout, the retry
policy, the per-process concurrency cap, response parsing, one log line per call, and one typed failure
(GeminiUnavailable) that services map as they wish.
"""
import asyncio
import logging
import time
import weakref
from functools import lru_cache
from typing import TypeVar

from google import genai
from google.genai import errors
from pydantic import BaseModel, ValidationError

from app.core.config import Settings, get_settings


logger = logging.getLogger(__name__)
ModelT = TypeVar("ModelT", bound=BaseModel)

# Outcome categories, shared by call logs and the /status probe. Never expose raw provider text to callers.
OK = "ok"
INVALID_KEY = "invalid_key"
LOCATION_BLOCKED = "location_blocked"
MODEL_NOT_FOUND = "model_not_found"
RATE_LIMITED = "rate_limited"
TIMEOUT = "timeout"
SERVER_ERROR = "server_error"
INVALID_OUTPUT = "invalid_output"
BUSY = "busy"
NOT_CONFIGURED = "not_configured"
OTHER = "other"


class GeminiUnavailable(Exception):
    """Gemini could not produce a valid structured answer.

    reason is one of: not_configured, timeout, invalid_output, api_error, failed, busy.
    category is one of the outcome constants above. detail is for server logs only and must never be
    returned to API callers.
    """

    def __init__(self, reason: str, detail: str = "", retryable: bool = False, category: str = OTHER,
                 retry_after: float | None = None):
        super().__init__(f"{reason}: {detail}" if detail else reason)
        self.reason = reason
        self.detail = detail
        self.retryable = retryable
        self.category = category
        self.retry_after = retry_after


@lru_cache
def shared_client(api_key: str) -> genai.Client:
    """One client per API key for the whole process."""
    return genai.Client(api_key=api_key)


def status_code_of(exception: BaseException) -> int | None:
    for attribute in ("code", "status_code"):
        value = getattr(exception, attribute, None)
        if isinstance(value, int):
            return value
    return None


def classify(exception: BaseException) -> str:
    """Map a provider exception to an outcome category from its status code and message."""
    if isinstance(exception, GeminiUnavailable):
        return exception.category
    if isinstance(exception, asyncio.TimeoutError):
        return TIMEOUT
    message = str(exception).lower()
    code = status_code_of(exception)
    if "location is not supported" in message:
        return LOCATION_BLOCKED
    if "api key not valid" in message or "api_key_invalid" in message or code in (401, 403):
        return INVALID_KEY
    if code == 404 or ("not found" in message and "model" in message):
        return MODEL_NOT_FOUND
    if code == 429 or "resource_exhausted" in message:
        return RATE_LIMITED
    if code is not None and code >= 500:
        return SERVER_ERROR
    return OTHER


def _retry_after_seconds(exception: BaseException) -> float | None:
    response = getattr(exception, "response", None)
    headers = getattr(response, "headers", None)
    if not headers:
        return None
    try:
        return max(0.0, float(headers.get("retry-after")))
    except (TypeError, ValueError):
        return None


# One semaphore per event loop: asyncio primitives are bound to the loop that first uses them.
_semaphores: "weakref.WeakKeyDictionary[asyncio.AbstractEventLoop, asyncio.Semaphore]" = weakref.WeakKeyDictionary()


def _semaphore(limit: int) -> asyncio.Semaphore:
    loop = asyncio.get_running_loop()
    semaphore = _semaphores.get(loop)
    if semaphore is None:
        semaphore = _semaphores[loop] = asyncio.Semaphore(limit)
    return semaphore


async def generate_json(
    client,
    *,
    model: str,
    system: str,
    input: str | list[dict],
    schema: dict,
    model_cls: type[ModelT],
    timeout: float | None,
    label: str,
    retries: int | None = None,
    settings: Settings | None = None,
) -> ModelT:
    """Ask Gemini for JSON matching schema and return it validated as model_cls.

    A timeout, rate limit or server error is retried (settings.gemini_retries times unless retries is given),
    because Gemini's latency is erratic and a second attempt usually answers quickly. A rate-limited or
    server-error attempt waits first (provider retry-after, else GEMINI_RETRY_BACKOFF_SECONDS, capped at
    GEMINI_RETRY_BACKOFF_MAX_SECONDS). Raises GeminiUnavailable for every failure.
    """
    settings = settings or get_settings()
    attempts = 1 + (settings.gemini_retries if retries is None else max(0, retries))
    started = time.monotonic()
    attempt = 0
    try:
        for attempt in range(1, attempts + 1):
            try:
                result = await _limited(settings, timeout, lambda: _generate_once(
                    client, model=model, system=system, input=input, schema=schema,
                    model_cls=model_cls, timeout=timeout, label=label))
                _log_call(label, model, attempt, started, OK)
                return result
            except GeminiUnavailable as failure:
                if attempt >= attempts or not failure.retryable:
                    raise
                delay = _backoff(failure, settings)
                logger.warning("Gemini %s attempt %d/%d failed (%s); retrying in %.1fs",
                               label, attempt, attempts, failure.category, delay)
                if delay:
                    await asyncio.sleep(delay)
    except GeminiUnavailable as failure:
        _log_call(label, model, attempt, started, failure.category)
        raise
    raise AssertionError("unreachable")


def _backoff(failure: GeminiUnavailable, settings: Settings) -> float:
    if failure.category not in (RATE_LIMITED, SERVER_ERROR):
        return 0.0  # a timeout already waited; retry at once
    wanted = failure.retry_after if failure.retry_after is not None else settings.gemini_retry_backoff_seconds
    return min(wanted, settings.gemini_retry_backoff_max_seconds)


async def _limited(settings: Settings, timeout: float | None, call):
    """Run call while holding a concurrency slot; waiting for a slot counts against the attempt's timeout."""
    semaphore = _semaphore(settings.gemini_max_concurrency)
    try:
        await (asyncio.wait_for(semaphore.acquire(), timeout=timeout) if timeout else semaphore.acquire())
    except asyncio.TimeoutError as exception:
        raise GeminiUnavailable("busy", f"no free Gemini slot within {timeout} seconds",
                                category=BUSY) from exception
    try:
        return await call()
    finally:
        semaphore.release()


async def _generate_once(client, *, model, system, input, schema, model_cls, timeout, label):
    request = client.aio.interactions.create(
        model=model,
        input=input,
        system_instruction=system,
        response_format={"type": "text", "mime_type": "application/json", "schema": schema},
    )
    try:
        interaction = await (asyncio.wait_for(request, timeout=timeout) if timeout else request)
        output_text = getattr(interaction, "output_text", None)
        if not output_text:
            raise ValueError(f"Gemini returned an empty {label} response.")
        return model_cls.model_validate_json(output_text)
    except (ValidationError, ValueError) as exception:
        raise GeminiUnavailable("invalid_output", str(exception), category=INVALID_OUTPUT) from exception
    except asyncio.TimeoutError as exception:
        raise GeminiUnavailable("timeout", f"after {timeout} seconds", retryable=True, category=TIMEOUT) from exception
    except errors.APIError as exception:
        category = classify(exception)
        raise GeminiUnavailable("api_error", f"{exception.code}: {exception.message}",
                                retryable=category in (RATE_LIMITED, SERVER_ERROR), category=category,
                                retry_after=_retry_after_seconds(exception)) from exception
    except Exception as exception:
        # The interactions API raises its own error classes (e.g. BadRequestError for an invalid API key),
        # which are not errors.APIError: keep the message so the server log says what actually went wrong.
        category = classify(exception)
        raise GeminiUnavailable("failed", f"{type(exception).__name__}: {str(exception)[:300]}",
                                retryable=category in (RATE_LIMITED, SERVER_ERROR), category=category,
                                retry_after=_retry_after_seconds(exception)) from exception


# Last call per feature, for GET /status. Metadata only, like the call log.
_recent_outcomes: dict[str, dict] = {}


def record_outcome(feature: str, outcome: str, latency_ms: int, attempts: int = 1) -> None:
    _recent_outcomes[feature] = {"outcome": outcome, "latencyMs": latency_ms, "attempts": attempts,
                                 "at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())}


def recent_outcomes() -> dict[str, dict]:
    return {feature: dict(values) for feature, values in sorted(_recent_outcomes.items())}


def _log_call(label: str, model: str, attempts: int, started: float, outcome: str) -> None:
    # Metadata only: never prompt text, record content or personal data.
    latency_ms = int((time.monotonic() - started) * 1000)
    logger.info("gemini_call feature=%s model=%s attempts=%d latency_ms=%d outcome=%s",
                label, model, attempts, latency_ms, outcome)
    record_outcome(label, outcome, latency_ms, attempts)


def log_unavailable(label: str, failure: GeminiUnavailable, fallback_note: str = "") -> None:
    suffix = f"; {fallback_note}" if fallback_note else ""
    logger.warning("Gemini %s unavailable (%s/%s): %s%s", label, failure.reason, failure.category, failure.detail,
                   suffix)
