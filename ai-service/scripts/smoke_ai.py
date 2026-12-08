"""Smoke-test every AI-service endpoint with synthetic data, locally or on Render.

Usage (from ai-service/):
    AI_SERVICE_SHARED_SECRET=... python scripts/smoke_ai.py --base-url http://127.0.0.1:8000
    AI_SERVICE_SHARED_SECRET=... python scripts/smoke_ai.py --base-url https://arogya-setu-ai-us.onrender.com

The secret is read from an environment variable (never a command-line argument, which would leak into shell
history and process lists). Prints one line per endpoint: status, latency, and whether the answer came from the
model ("ai") or a safe fallback. Exits 1 if any call fails, or if any answer is a fallback unless
--allow-fallback is given. All data is synthetic: no real patient appears in the requests or fixtures.
"""
import argparse
import os
import sys
import time
from pathlib import Path

import httpx

FIXTURES = Path(__file__).resolve().parents[1] / "tests" / "fixtures"

DOCUMENTS = [
    {"id": "medical-record-1", "type": "MEDICAL_RECORD", "metadata": {"medicalRecordId": 1, "visitDate": "2026-11-02"},
     "text": "Medical Visit\nMedical Record ID: 1\nVisit Date: 2026-11-02\nDiagnosis: Acute pharyngitis\n"
             "Treatment: Rest, warm fluids\nNotes: Throat red, no cough"},
    {"id": "prescription-1", "type": "PRESCRIPTION", "metadata": {"prescriptionId": 1, "medicalRecordId": 1,
                                                                   "visitDate": "2026-11-02"},
     "text": "Prescription\nPrescription ID: 1\nMedical Record ID: 1\nVisit Date: 2026-11-02\n"
             "Medicines: Paracetamol 500 mg\nDosage Instructions: Three times a day for 3 days"},
    {"id": "medical-record-2", "type": "MEDICAL_RECORD", "metadata": {"medicalRecordId": 2, "visitDate": "2026-11-20"},
     "text": "Medical Visit\nMedical Record ID: 2\nVisit Date: 2026-11-20\nDiagnosis: Type 2 diabetes follow-up\n"
             "Treatment: Metformin 500 mg twice daily continued\nNotes: HbA1c 7.4%"},
]
SPECIALIZATIONS = ["General Medicine", "Dermatology", "Cardiology", "Pediatrics", "Gastroenterology"]


def checks():
    """(label, method, path, request kwargs) for every endpoint. Built lazily so fixtures open only when used."""
    return [
        ("health", "GET", "/health", {}),
        ("status", "GET", "/status", {}),
        ("triage (en)", "POST", "/triage", {"json": {
            "symptoms": "skin rash and severe itching for two days", "language": "en",
            "allowedSpecializations": SPECIALIZATIONS}}),
        ("triage (hi)", "POST", "/triage", {"json": {
            "symptoms": "पेट में तेज दर्द और उल्टी हो रही है", "language": "hi",
            "allowedSpecializations": SPECIALIZATIONS}}),
        ("rag query", "POST", "/rag/query", {"json": {
            "patientId": 1, "question": "What medicines is this patient taking and why?", "documents": DOCUMENTS}}),
        ("clinical note", "POST", "/clinical-notes/generate", {"json": {
            "roughNotes": "fever 3 days, throat red, no cough, paracetamol 500 tds 3 days"}}),
        ("follow-up", "POST", "/follow-up/analyze", {"json": {
            "consultationNotes": "Fever 3 days, throat red. Paracetamol 500 mg TDS. Review in one week if fever persists."}}),
        ("explain (hi)", "POST", "/insights/explain", {"json": {
            "kind": "prescription", "medicines": "Paracetamol 500 mg",
            "dosageInstructions": "Three times a day for 3 days", "language": "hi"}}),
        ("summary", "POST", "/insights/summary", {"json": {"documents": DOCUMENTS}}),
        ("no-show", "POST", "/ml/no-show/score", {"json": {"history": [], "upcoming": [
            {"id": 1, "leadDays": 20, "weekday": 5, "priorNoShowRate": 0.5, "priorCancelRate": 0.0,
             "firstVisit": True}]}}),
        ("prescription OCR", "POST", "/prescription-ocr/extract", {"files": {
            "file": ("prescription.png", (FIXTURES / "smoke_prescription.png").read_bytes(), "image/png")}}),
        ("voice (webm)", "POST", "/voice/transcribe", {
            "files": {"file": ("symptoms.webm", (FIXTURES / "smoke_symptoms.webm").read_bytes(), "audio/webm")},
            "data": {"language": "en"}}),
    ]


def describe(label: str, body) -> tuple[str, str]:
    """Return (source, short summary). source is 'ai', 'fallback' or '-' (not a model answer)."""
    if not isinstance(body, dict):
        return "-", ""
    source = body.get("source") or ("-" if label in ("health", "status", "no-show") else "ai")
    summary = {
        "status": lambda b: f"model={b.get('geminiModel')} engines={b.get('engines')} rss={b.get('memoryMb')}MB",
        "triage (en)": lambda b: f"{b.get('urgency')} {b.get('recommendedSpecialization')}",
        "triage (hi)": lambda b: f"{b.get('urgency')} {b.get('recommendedSpecialization')}",
        "rag query": lambda b: f"{len(b.get('sources', []))} sources, {b.get('retrievedChunks')} chunks",
        "follow-up": lambda b: f"required={b.get('followUpRequired')} afterDays={b.get('afterDays')}",
        "no-show": lambda b: f"{b.get('method')} {[s.get('level') for s in b.get('scores', [])]}",
        "prescription OCR": lambda b: f"{len(b.get('medicines', []))} medicines",
        "voice (webm)": lambda b: repr(b.get("text", ""))[:60],
    }.get(label, lambda b: "")(body)
    return source, summary


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--base-url", default="http://127.0.0.1:8000")
    parser.add_argument("--secret-env", default="AI_SERVICE_SHARED_SECRET",
                        help="environment variable holding the shared secret")
    parser.add_argument("--timeout", type=float, default=120)
    parser.add_argument("--allow-fallback", action="store_true", help="do not fail on fallback answers")
    parser.add_argument("--only", nargs="*", help="labels to run (default: all)")
    args = parser.parse_args()

    secret = os.environ.get(args.secret_env, "").strip()
    headers = {"X-AI-Service-Key": secret} if secret else {}
    failures = 0
    with httpx.Client(base_url=args.base_url.rstrip("/"), headers=headers, timeout=args.timeout) as client:
        for label, method, path, kwargs in checks():
            if args.only and label not in args.only:
                continue
            started = time.monotonic()
            try:
                response = client.request(method, path, **kwargs)
                status, body = response.status_code, (response.json() if response.content else None)
            except Exception as exception:  # network error or non-JSON body
                status, body = "ERR", None
                print(f"{label:<18} ERR  {time.monotonic() - started:6.1f}s  {type(exception).__name__}")
                failures += 1
                continue
            elapsed = time.monotonic() - started
            source, summary = describe(label, body)
            ok = isinstance(status, int) and status < 300 and (source != "fallback" or args.allow_fallback)
            failures += 0 if ok else 1
            print(f"{label:<18} {status:<4} {elapsed:6.1f}s  {source:<8} {summary if status == 200 else str(body)[:120]}")
    print("PASS" if not failures else f"FAIL ({failures})")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
