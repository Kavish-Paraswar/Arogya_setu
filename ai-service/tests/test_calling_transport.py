import unittest
from unittest.mock import patch
import httpx
from fastapi import FastAPI
from fastapi.testclient import TestClient
from starlette.websockets import WebSocketDisconnect
from app.routes import calling_agent as transport
from app.services.calling_agent import AgentSettings


class CallingTransportTests(unittest.TestCase):
    def test_live_handshake_uses_exact_url_and_rejects_forwarded_spoofing(self):
        import base64, hashlib, hmac
        from types import SimpleNamespace
        config=AgentSettings(enabled=True,mode="gemini",secret="x"*32,public_url="wss://voice.example.test/voice-agent/relay",twilio_auth_token="synthetic",twilio_account_sid="AC"+"a"*32,model="configured-model",gemini_api_key="synthetic",_env_file=None)
        signature=base64.b64encode(hmac.new(b"synthetic",config.public_url.encode(),hashlib.sha1).digest()).decode()
        ws=SimpleNamespace(url=SimpleNamespace(query=""),headers={"x-twilio-signature":signature,"x-forwarded-host":"evil.example"})
        self.assertTrue(transport.valid_handshake(ws,config))
        ws.headers["x-twilio-signature"]="forged"
        self.assertFalse(transport.valid_handshake(ws,config))

    def setUp(self):
        self.settings=AgentSettings(enabled=True,mode="mock",deployment="development",secret="x"*32,_env_file=None)
        self.app=FastAPI();self.app.include_router(transport.router)
        self.requests=[]
        async def handler(request):
            import json
            body=json.loads(request.content);self.requests.append((request.url.path,body))
            if request.url.path.endswith("connect"):
                return httpx.Response(200,json={"language":"en"})
            if request.url.path.endswith("tool"):
                return httpx.Response(200,json={"callbackId":42,"status":"OPEN"})
            return httpx.Response(200,json={"status":"OK"})
        real_client=httpx.AsyncClient
        self.client_factory=lambda **kw: real_client(**kw,transport=httpx.MockTransport(handler))

    def test_unsigned_connection_never_reaches_gateway(self):
        with patch.object(transport,"AgentSettings",return_value=self.settings),TestClient(self.app) as client:
            with self.assertRaises(WebSocketDisconnect):
                with client.websocket_connect("/voice-agent/relay"):
                    pass
        self.assertEqual(self.requests,[])

    def test_setup_prompt_committed_result_and_disconnect(self):
        with patch.object(transport,"AgentSettings",return_value=self.settings),patch.object(transport.httpx,"AsyncClient",side_effect=self.client_factory),TestClient(self.app) as client:
            with client.websocket_connect("/voice-agent/relay",headers={"x-voice-agent-secret":"x"*32}) as ws:
                ws.send_json({"type":"setup","callSid":"MOCK-1","customParameters":{"token":"a"*43}})
                ws.send_json({"type":"prompt","voicePrompt":"call me back","last":True})
                response=ws.receive_json()
                self.assertIn("recorded",response["token"])
        operations=[x[0].rsplit("/",1)[-1] for x in self.requests]
        self.assertEqual([x for x in operations if x!="metric"],["connect","turn","tool","close"])
        tool=self.requests[2][1]
        self.assertEqual(tool,{"callSid":"MOCK-1","turn":1,"name":"request_staff_callback","arguments":{}})
        self.assertEqual(transport.active_connections,0)

    def test_model_failure_has_no_tool_side_effect(self):
        async def fail(*args):
            raise TimeoutError()
        with patch.object(transport,"AgentSettings",return_value=self.settings),patch.object(transport.httpx,"AsyncClient",side_effect=self.client_factory),patch.object(transport.IntentModel,"choose",side_effect=fail),TestClient(self.app) as client:
            with client.websocket_connect("/voice-agent/relay",headers={"x-voice-agent-secret":"x"*32}) as ws:
                ws.send_json({"type":"setup","callSid":"MOCK-1","customParameters":{"token":"a"*43}})
                ws.send_json({"type":"prompt","voicePrompt":"my appointment","last":True})
                self.assertIn("could not complete",ws.receive_json()["token"])
        self.assertFalse(any(path.endswith("tool") for path,_ in self.requests))

    def test_interruption_discards_pending_model_action(self):
        import asyncio
        async def slow(*args):
            await asyncio.sleep(10)
            return "request_staff_callback",{}
        with patch.object(transport,"AgentSettings",return_value=self.settings),patch.object(transport.httpx,"AsyncClient",side_effect=self.client_factory),patch.object(transport.IntentModel,"choose",side_effect=slow),TestClient(self.app) as client:
            with client.websocket_connect("/voice-agent/relay",headers={"x-voice-agent-secret":"x"*32}) as ws:
                ws.send_json({"type":"setup","callSid":"MOCK-1","customParameters":{"token":"a"*43}})
                ws.send_json({"type":"prompt","voicePrompt":"call me back","last":True})
                ws.send_json({"type":"interrupt"})
                ws.send_json({"type":"error"})
                with self.assertRaises(WebSocketDisconnect):
                    ws.receive_json()
        self.assertFalse(any(path.endswith("tool") for path,_ in self.requests))
