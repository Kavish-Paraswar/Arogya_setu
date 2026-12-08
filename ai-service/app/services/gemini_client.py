"""Shared Gemini access for the structured-JSON services.

Each service keeps its own fallback and HTTP error policy; this module only owns the client, the
timeout, response parsing and one typed failure (GeminiUnavailable) that services map as they wish.
"""
import asyncio
import logging
from functools import lru_cache
from typing import TypeVar

from google import genai
from google.genai import errors
from pydantic import BaseModel, ValidationError


logger = logging.getLogger(__name__)
ModelT = TypeVar("ModelT", bound=BaseModel)


class GeminiUnavailable(Exception):
    """Gemini could not produce a valid structured answer.

    reason is one of: not_configured, timeout, invalid_output, api_error, failed.
    detail is for server logs only and must never be returned to API callers.
    """

    def __init__(self, reason: str, detail: str = ""):
        super().__init__(f"{reason}: {detail}" if detail else reason)
        self.reason = reason
        self.detail = detail


@lru_cache
def shared_client(api_key: str) -> genai.Client:
    """One client per API key for the whole process."""
    return genai.Client(api_key=api_key)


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
) -> ModelT:
    """Ask Gemini for JSON matching schema and return it validated as model_cls.

    Raises GeminiUnavailable for every failure, so callers need a single except clause.
    """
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
        raise GeminiUnavailable("invalid_output", str(exception)) from exception
    except asyncio.TimeoutError as exception:
        raise GeminiUnavailable("timeout", f"after {timeout} seconds") from exception
    except errors.APIError as exception:
        raise GeminiUnavailable("api_error", f"{exception.code}: {exception.message}") from exception
    except Exception as exception:
        # The interactions API raises its own error classes (e.g. BadRequestError for an invalid API key),
        # which are not errors.APIError: keep the message so the server log says what actually went wrong.
        raise GeminiUnavailable("failed", f"{type(exception).__name__}: {str(exception)[:300]}") from exception


def log_unavailable(label: str, failure: GeminiUnavailable, fallback_note: str = "") -> None:
    suffix = f"; {fallback_note}" if fallback_note else ""
    logger.warning("Gemini %s unavailable (%s): %s%s", label, failure.reason, failure.detail, suffix)
