"""Offline readiness report. Prints missing setting names only; never credentials or phone numbers.
Does not call a provider, enable calling, alter consent, or validate account eligibility.
"""
import json
import os
from pathlib import Path
from urllib.parse import urlsplit

root=Path(__file__).resolve().parents[1]
def settings(path):
    data={}
    if path.exists():
        for line in path.read_text(encoding="utf-8-sig").splitlines():
            if line.strip() and not line.lstrip().startswith("#") and "=" in line:
                key,value=line.split("=",1);data[key.strip()]=value.strip().strip("\"'")
    return {**data,**os.environ}

backend=settings(root/".env")
agent=settings(root/"ai-service/.env")
required_backend=["TWILIO_ACCOUNT_SID","TWILIO_AUTH_TOKEN","TWILIO_FROM_NUMBER","PUBLIC_BASE_URL","VOICE_AGENT_SECRET","VOICE_RELAY_URL"]
required_agent=["VOICE_AGENT_SECRET","VOICE_AGENT_PUBLIC_URL","VOICE_AGENT_TWILIO_AUTH_TOKEN","VOICE_AGENT_TWILIO_ACCOUNT_SID","VOICE_AGENT_MODEL","VOICE_AGENT_GEMINI_API_KEY"]
missing={"backend":[k for k in required_backend if not backend.get(k)],"agent":[k for k in required_agent if not agent.get(k)]}
checks={"public_https":urlsplit(backend.get("PUBLIC_BASE_URL","")).scheme=="https",
        "relay_wss":urlsplit(backend.get("VOICE_RELAY_URL","")).scheme=="wss",
        "relay_urls_match":bool(backend.get("VOICE_RELAY_URL")) and backend.get("VOICE_RELAY_URL")==agent.get("VOICE_AGENT_PUBLIC_URL"),
        "strong_matching_service_secret":len(backend.get("VOICE_AGENT_SECRET",""))>=32 and backend.get("VOICE_AGENT_SECRET")==agent.get("VOICE_AGENT_SECRET")}
report={"offline_only":True,"missing":missing,"checks":checks,"configured":not any(missing.values()) and all(checks.values()),"live_authorization":"NOT_REQUESTED_OR_EXECUTED","account_and_speech_capability":"NOT_VERIFIED"}
print(json.dumps(report,indent=2))
