"""ConversationRelay transport with bounded work and Spring-owned authorization."""
import asyncio
import contextlib
import json
import secrets
import time

import httpx
from fastapi import APIRouter, WebSocket, WebSocketDisconnect
from app.services.calling_agent import AgentSettings, IntentModel, FALLBACK, CLARIFY, URGENT_MESSAGE, apparent_urgent_concern, result_text
from app.services.calling_copy import COPY

router = APIRouter()
active_connections = 0


def valid_handshake(ws, settings):
    if not settings.configured() or ws.url.query:
        return False
    if settings.mode == "mock":
        return ws.client is not None and ws.client.host in {"127.0.0.1", "::1", "testclient"} and secrets.compare_digest(
            ws.headers.get("x-voice-agent-secret", ""), settings.secret)
    from twilio.request_validator import RequestValidator
    # The external canonical URL is configured, never derived from forwarded headers.
    return RequestValidator(settings.twilio_auth_token).validate(
        settings.public_url, {}, ws.headers.get("x-twilio-signature", ""))


async def receive_bounded(ws, timeout):
    raw = await asyncio.wait_for(ws.receive_text(), timeout=timeout)
    if len(raw.encode("utf-8")) > 8192:
        raise ValueError("Message too large")
    value = json.loads(raw)
    if not isinstance(value, dict):
        raise ValueError("Invalid message")
    return value


@router.websocket("/voice-agent/relay")
async def relay(ws: WebSocket):
    global active_connections
    settings = AgentSettings()
    if not valid_handshake(ws, settings) or active_connections >= settings.max_connections:
        await ws.close(code=1008)
        return
    active_connections += 1
    task = None
    token = sid = None
    connected = False
    # No retries: a timeout on a mutation means unknown outcome, not permission to repeat it.
    async with httpx.AsyncClient(base_url=settings.backend_url, timeout=5, follow_redirects=False,
                                limits=httpx.Limits(max_connections=3)) as client:
        async def backend(operation, **extra):
            response = await client.post(f"/api/voice-agent/{operation}",
                headers={"X-Voice-Agent-Secret": settings.secret, "X-Voice-Session": token},
                json={"callSid": sid, **extra})
            response.raise_for_status()
            return response.json() if response.content else {}

        try:
            await ws.accept()
            setup = await receive_bounded(ws, 5)
            if setup.get("type") != "setup":
                raise ValueError("Setup required")
            if settings.mode != "mock" and setup.get("accountSid") != settings.twilio_account_sid:
                raise ValueError("Account mismatch")
            parameters = setup.get("customParameters")
            if not isinstance(parameters, dict) or set(parameters) != {"token"}:
                raise ValueError("Invalid setup parameters")
            token = parameters.get("token")
            sid = setup.get("callSid")
            if not isinstance(token, str) or len(token) != 43 or not isinstance(sid, str) or len(sid)>64:
                raise ValueError("Invalid call credentials")
            context = await backend("connect")
            connected = True
            language=context.get("language")
            if language not in COPY or language not in settings.enabled_languages.split(","):
                raise ValueError("Conversational language not configured")
            copy=COPY[language]
            model = IntentModel(settings)
            generation = 0
            latest = {}
            deadline = time.monotonic() + settings.max_duration
            clarifications = 0

            async def respond(turn, utterance):
                nonlocal latest, clarifications
                started = time.monotonic()
                try:
                    if apparent_urgent_concern(utterance):
                        # Stop routine scheduling; never promise emergency dispatch or a response time.
                        with contextlib.suppress(httpx.HTTPError):
                            await backend("tool", turn=turn, name="request_staff_callback", arguments={})
                        if turn == generation:
                            await ws.send_json({"type":"text", "token":copy["urgent"], "last":True})
                            await ws.send_json({"type":"end"})
                            await ws.close()
                        return
                    choice = await model.choose(utterance, latest)
                    if turn != generation:
                        return
                    if choice is None:
                        clarifications += 1
                        text = copy["clarify"]
                    else:
                        name, arguments = choice
                        result = await backend("tool", turn=turn, name=name, arguments=arguments)
                        if turn != generation:
                            return
                        latest = result
                        text = result_text(name, result, language)
                        if name == "opt_out_of_calls":
                            await ws.send_json({"type":"text", "token":text, "last":True})
                            await ws.send_json({"type":"end"})
                            return
                    if turn == generation:
                        await ws.send_json({"type":"text", "token":text[:1500], "last":True})
                        # Prompt-complete to text-response latency, excluding speech transport/TTS.
                        elapsed = min(60000, round((time.monotonic() - started) * 1000))
                        with contextlib.suppress(httpx.HTTPError):
                            await backend("metric", turn=turn, latencyMs=elapsed)
                        if clarifications >= 3:
                            await ws.send_json({"type":"end"})
                except asyncio.CancelledError:
                    raise
                except Exception:
                    # Do not log patient utterances, tokens, provider bodies, or exception messages.
                    if turn == generation:
                        await ws.send_json({"type":"text", "token":copy["fallback"], "last":True})

            while time.monotonic() < deadline:
                event = await receive_bounded(ws, min(30, max(.1, deadline-time.monotonic())))
                kind = event.get("type")
                if kind in {"interrupt", "prompt", "dtmf"}:
                    generation += 1
                    if task:
                        task.cancel()
                        with contextlib.suppress(asyncio.CancelledError):
                            await task
                    # Fence all earlier work at the backend before starting a new model request.
                    await backend("turn", turn=generation)
                    if kind == "prompt" and event.get("last") is True:
                        utterance = event.get("voicePrompt")
                        if not isinstance(utterance, str) or len(utterance)>2000:
                            raise ValueError("Invalid prompt")
                        task = asyncio.create_task(respond(generation, utterance))
                    elif kind == "dtmf" and event.get("digit") == "9":
                        task = asyncio.create_task(respond(generation, "stop calls"))
                elif kind == "error":
                    break
        except (WebSocketDisconnect, asyncio.TimeoutError, ValueError, httpx.HTTPError):
            pass
        finally:
            if task:
                task.cancel()
                with contextlib.suppress(asyncio.CancelledError, Exception):
                    await task
            if connected:
                with contextlib.suppress(Exception):
                    await backend("close")
            with contextlib.suppress(Exception):
                await ws.close()
            active_connections -= 1
