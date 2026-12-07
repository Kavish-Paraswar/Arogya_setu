"""Characterisation tests: pin the external behaviour of every Gemini-backed service.

They were written against the code before the shared Gemini helper refactor and must keep passing
after it. Each service is driven through five scenarios: no API key, timeout, invalid structured
output, provider API error, and success.
"""
import asyncio
import json
from types import SimpleNamespace

import pytest
from fastapi import HTTPException
from google.genai import errors

from app.core.config import Settings
from app.schemas.clinical_notes import ClinicalNoteGenerateRequest
from app.schemas.follow_up import FollowUpAnalyzeRequest
from app.schemas.triage import TriageRequest, Urgency
from app.services.clinical_note_service import ClinicalNoteService
from app.services.follow_up_service import FollowUpService
from app.services.gemini_rag_service import NOT_AVAILABLE, GeminiRagService
from app.services.gemini_triage_service import GeminiTriageService
from app.services.prescription_extraction_service import PrescriptionExtractionService


def settings(key="synthetic"):
    return Settings(_env_file=None, GEMINI_API_KEY=key, GEMINI_TIMEOUT_SECONDS=0.05)


def client_returning(text):
    async def create(**kwargs):
        return SimpleNamespace(output_text=text)
    return SimpleNamespace(aio=SimpleNamespace(interactions=SimpleNamespace(create=create)))


def client_sleeping():
    async def create(**kwargs):
        await asyncio.sleep(5)
    return SimpleNamespace(aio=SimpleNamespace(interactions=SimpleNamespace(create=create)))


def client_api_error():
    async def create(**kwargs):
        raise errors.APIError(500, {"error": {"code": 500, "message": "provider internal detail", "status": "INTERNAL"}})
    return SimpleNamespace(aio=SimpleNamespace(interactions=SimpleNamespace(create=create)))


SCENARIOS = {
    "timeout": client_sleeping,
    "invalid": lambda: client_returning("{not json"),
    "api_error": client_api_error,
}


def run(service, client, call):
    if client is not None:
        service._client = client
    return asyncio.run(call(service))


# ---------- triage: always falls back to a safe MEDIUM assessment ----------

def triage_call(service):
    return service.triage(TriageRequest(symptoms="mild headache since yesterday",
                                        allowedSpecializations=["General Medicine", "Cardiology"]))


def test_triage_no_key_falls_back():
    result = run(GeminiTriageService(settings(key=None)), None, triage_call)
    assert result.urgency == Urgency.MEDIUM and result.recommendedSpecialization == "General Medicine"


@pytest.mark.parametrize("scenario", SCENARIOS)
def test_triage_failures_fall_back(scenario):
    result = run(GeminiTriageService(settings()), SCENARIOS[scenario](), triage_call)
    assert result.urgency == Urgency.MEDIUM and result.recommendedSpecialization == "General Medicine"
    assert "qualified clinician" in result.reason


def test_triage_success_and_invented_specialization():
    good = json.dumps({"urgency": "LOW", "recommendedSpecialization": "cardiology", "reason": "r",
                       "recommendation": "see doctor", "warningSigns": []})
    result = run(GeminiTriageService(settings()), client_returning(good), triage_call)
    assert result.urgency == Urgency.LOW and result.recommendedSpecialization == "Cardiology"
    invented = good.replace("cardiology", "Astrology")
    result = run(GeminiTriageService(settings()), client_returning(invented), triage_call)
    assert result.recommendedSpecialization == "General Medicine" and result.urgency == Urgency.MEDIUM


# ---------- record Q&A answer: falls back to record excerpts ----------

CONTEXT = [{"source": {"recordType": "MEDICAL_RECORD", "recordId": 5, "date": "2026-11-01"},
            "metadata": {}, "text": "Diagnosis: Viral fever. Treatment: rest."}]


def rag_call(service):
    return service.answer("What was the diagnosis?", CONTEXT)


def test_rag_no_key_returns_excerpts():
    result = run(GeminiRagService(settings(key=None)), None, rag_call)
    assert result.answer.startswith("Relevant information") and result.sources[0].recordId == 5


@pytest.mark.parametrize("scenario", SCENARIOS)
def test_rag_failures_return_excerpts(scenario):
    result = run(GeminiRagService(settings()), SCENARIOS[scenario](), rag_call)
    assert result.answer.startswith("Relevant information") and result.retrievedChunks == 1


def test_rag_success():
    good = json.dumps({"answer": NOT_AVAILABLE, "sources": [], "retrievedChunks": 1})
    result = run(GeminiRagService(settings()), client_returning(good), rag_call)
    assert result.answer == NOT_AVAILABLE


# ---------- clinical notes: falls back to the rough notes ----------

def notes_call(service):
    return service.generate(ClinicalNoteGenerateRequest(roughNotes="fever 3 days, paracetamol 500 tds"))


def test_notes_no_key_returns_rough_notes():
    result = run(ClinicalNoteService(settings(key=None)), None, notes_call)
    assert result.notes == "fever 3 days, paracetamol 500 tds" and result.diagnosis == ""


@pytest.mark.parametrize("scenario", SCENARIOS)
def test_notes_failures_return_rough_notes(scenario):
    result = run(ClinicalNoteService(settings()), SCENARIOS[scenario](), notes_call)
    assert result.notes == "fever 3 days, paracetamol 500 tds" and result.medicines == ""


def test_notes_success():
    good = json.dumps({"diagnosis": "Viral fever", "treatment": "", "medicines": "Paracetamol 500 mg",
                       "dosageInstructions": "Three times a day", "notes": "Fever for 3 days"})
    result = run(ClinicalNoteService(settings()), client_returning(good), notes_call)
    assert result.diagnosis == "Viral fever"


# ---------- follow-up and prescription extraction: 503 errors ----------

def follow_up_call(service):
    return service.analyze(FollowUpAnalyzeRequest(consultationNotes="Review after two weeks."))


def prescription_call(service):
    return service.extract("Tab Paracetamol 500mg twice daily")


STRICT = [
    (FollowUpService, follow_up_call, "AI follow-up assistant returned an invalid analysis.",
     "AI follow-up assistant is temporarily unavailable.",
     {"followUpRequired": True, "afterDays": 14, "followUpDateText": "", "reason": "Review",
      "reminderMessage": "Visit again", "requiresReview": False, "reviewReason": ""}, "afterDays", 14),
    (PrescriptionExtractionService, prescription_call, "AI prescription extractor returned an invalid draft.",
     "AI prescription extractor is temporarily unavailable.",
     {"medicines": [{"name": "Paracetamol", "dosage": "500mg", "frequency": "twice daily", "duration": "",
                     "instructions": ""}], "additionalInstructions": "", "verificationRequired": True,
      "qualityWarning": ""}, "verificationRequired", True),
]


@pytest.mark.parametrize("cls,call,invalid,unavailable,good,field,value", STRICT)
def test_strict_services(cls, call, invalid, unavailable, good, field, value):
    with pytest.raises(HTTPException) as error:
        run(cls(settings(key=None)), None, call)
    assert error.value.status_code == 503 and error.value.detail == "Gemini API key is not configured."

    for scenario, expected in (("invalid", invalid), ("timeout", unavailable), ("api_error", unavailable)):
        with pytest.raises(HTTPException) as error:
            run(cls(settings()), SCENARIOS[scenario](), call)
        assert error.value.status_code == 503 and error.value.detail == expected, scenario

    result = run(cls(settings()), client_returning(json.dumps(good)), call)
    assert getattr(result, field) == value
