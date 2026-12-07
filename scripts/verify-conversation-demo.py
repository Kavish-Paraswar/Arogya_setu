"""Synthetic events -> FastAPI -> mock intent model -> real Spring gateway -> isolated MySQL.
Run from repository root with ai-service/.venv-win/Scripts/python.exe.
Requires the voice-demo Spring profile on loopback:5002. Never places calls or uses Gemini.
"""
import json
import sys
import time
import uuid
from datetime import datetime, timezone, timedelta
from pathlib import Path
from unittest.mock import patch
import httpx
from fastapi import FastAPI
from fastapi.testclient import TestClient

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"ai-service"))
from app.routes import calling_agent as transport
from app.services.calling_agent import AgentSettings
from app.services.calling_copy import COPY

BASE="http://127.0.0.1:5002"
SECRET="synthetic-local-demo-agent-secret-2026"


def main():
    with httpx.Client(base_url=BASE,timeout=10) as api:
        def request(method,path,headers=None,body=None):
            r=api.request(method,path,headers=headers,json=body)
            r.raise_for_status()
            return r.json() if r.content else None
        def login(role):
            data=request("POST","/api/auth/login",body={"email":f"voice.{role}@example.test","password":"VoiceDemo2026!"})
            return {"Authorization":"Bearer "+data["token"]}
        patient=login("patient");doctor=login("doctor")
        overview=request("GET","/api/voice",patient)
        assert overview["mode"]=="mock" and overview["simulationAllowed"],"Refusing non-mock backend"
        prefs=request("GET","/api/voice/preferences",patient)
        language=next((arg.split("=",1)[1] for arg in sys.argv if arg.startswith("--language=")),"en")
        assert language in COPY
        request("PUT","/api/voice/preferences",patient,{"phone":prefs["phone"],"language":language,"timezone":"UTC","windowStart":"00:00","windowEnd":"23:59","consent":True})
        request("POST","/api/voice/preferences/simulate-verification",patient)
        proposal_mode="--proposal" in sys.argv
        source=None;slot=None
        if proposal_mode:
            source=next(a for a in request("GET","/api/appointments",patient) if a["status"]=="booked")
            target_day=(datetime.now(timezone.utc).date()+timedelta(days=3)).isoformat()
            target_time=datetime.now(timezone.utc).replace(hour=10)
            slot=request("POST","/api/availability",doctor,{"availableDate":target_day,"startTime":target_time.strftime("%H:%M:%S"),"endTime":(target_time+timedelta(minutes=20)).strftime("%H:%M:%S"),"state":"Synthetic State","district":"Synthetic District","taluka":"Synthetic Taluka","village":"Synthetic Clinic"})
        reminder={"patientId":prefs["patientId"],"followUpDate":datetime.now(timezone.utc).date().isoformat(),"reminderMessage":"Synthetic conversational verification "+str(uuid.uuid4()),"reason":"Synthetic test"}
        if source:reminder["sourceAppointmentId"]=source["id"]
        request("POST","/api/ai/follow-up/reminders",doctor,reminder)
        attempt=None
        for _ in range(25):
            overview=request("GET","/api/voice",patient)
            newest=max(overview["jobs"],key=lambda x:x["id"])
            attempt=next((a for a in newest["attempts"] if not a["endedAt"]),None)
            if attempt:break
            time.sleep(1)
        assert attempt,"No mock attempt: check calling windows, daily and concurrency limits"
        issued=request("POST",f"/api/voice/attempts/{attempt['id']}/conversation-session",patient)
        settings=AgentSettings(enabled=True,mode="mock",deployment="development",backend_url=BASE,secret=SECRET,enabled_languages=language,_env_file=None)
        app=FastAPI();app.include_router(transport.router)
        with patch.object(transport,"AgentSettings",return_value=settings),TestClient(app) as browser:
            with browser.websocket_connect("/voice-agent/relay",headers={"x-voice-agent-secret":SECRET}) as ws:
                ws.send_json({"type":"setup","callSid":issued["callSid"],"customParameters":{"token":issued["token"]}})
                def say(text):
                    ws.send_json({"type":"prompt","voicePrompt":text,"last":True})
                    return ws.receive_json()["token"]
                if proposal_mode:
                    assert "Available options" in say("available slots "+target_day)
                    assert "has not changed" in say("propose slot "+str(slot["id"]))
                    assert "has not changed" in say("confirm proposed change")
                    unchanged=next(a for a in request("GET","/api/appointments",patient) if a["id"]==source["id"])
                    assert unchanged["appointmentDate"]==source["appointmentDate"] and unchanged["appointmentTime"]==source["appointmentTime"]
                    proposal=request("GET","/api/voice/proposals",patient)[0]
                    denied=api.post(f"/api/voice/proposals/{proposal['proposalId']}/confirm",headers=doctor)
                    assert denied.status_code==403
                    result=request("POST",f"/api/voice/proposals/{proposal['proposalId']}/confirm",patient)
                    assert result["status"]=="CONFIRMED"
                    changed=next(a for a in request("GET","/api/appointments",patient) if a["id"]==source["id"])
                    assert changed["appointmentDate"]==target_day
                else:
                    phrase={"en":"call me back","hi":"क्लिनिक से कॉल करें","mr":"क्लिनिकने कॉल करावा"}[language]
                    assert COPY[language]["callback"] == say(phrase)
                    assert COPY[language]["callback"] == say(phrase)
                    baseline=initial_measured=overview.get("metrics",{}).get("mock",{}).get("measuredResponses",0)
                    for _ in range(20):
                        measured=request("GET","/api/voice",patient)["metrics"]["mock"].get("measuredResponses",0)
                        if measured>baseline:break
                        time.sleep(.1)
                    assert measured>initial_measured,"Response latency was not recorded"
        after=request("GET","/api/voice",doctor)
        callbacks=[c for c in after["callbacks"] if c["attemptId"]==attempt["id"]]
        if not proposal_mode:assert len(callbacks)==1,"Callback idempotency failed"
        headers={"X-Voice-Agent-Secret":SECRET,"X-Voice-Session":issued["token"]}
        replay=api.post("/api/voice-agent/connect",headers=headers,json={"callSid":issued["callSid"]})
        assert replay.status_code==403,"Disconnected session replay was accepted"
        if not proposal_mode:request("POST",f"/api/voice/callbacks/{callbacks[0]['id']}/resolve",doctor,{"value":"Synthetic conversational callback resolved."})
        print(json.dumps({"mode":"mock","language":language,"scenario":"authenticated proposal" if proposal_mode else "idempotent callback","conversationAttempt":attempt["id"],"gateway":"real Spring/MySQL","passed":True,"sessionReplayRejected":True,"realCalls":0,"paidModelRequests":0}))


if __name__=="__main__":main()
