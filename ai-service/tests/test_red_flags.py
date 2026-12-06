import asyncio

import pytest

from app.core.config import Settings
from app.schemas.triage import TriageRequest, TriageResponse, Urgency
from app.services.gemini_triage_service import GeminiTriageService
from app.services.red_flags import detect_red_flags

ENGLISH_EMERGENCIES = [
    "severe chest pain since morning",
    "I can't breathe properly",
    "my father is unconscious",
    "child having a seizure",
    "heavy bleeding from the wound",
    "face drooping and slurred speech",
    "my brother drank pesticide",
    "snake bite on the leg",
    "I want to kill myself",
    "pregnant and bleeding a little",
    "3 month old baby with high fever",
    "vomiting blood since night",
]
HINDI_EMERGENCIES = [
    "सीने में दर्द हो रहा है",
    "सीने में तेज दर्द और पसीना",
    "साँस नहीं ले पा रहा",
    "मेरे पिता बेहोश हो गए",
    "बच्चे को मिर्गी का दौरा पड़ा",
    "खून नहीं रुक रहा",
    "हाथ में लकवा मार गया",
    "उसने ज़हर पी लिया",
    "सांप ने काट लिया",
    "मैं आत्महत्या करना चाहता हूँ",
    "गर्भावस्था में खून आ रहा है",
    "seene mein dard aur pasina",
    "saans lene mein bahut dikkat",
]
MARATHI_EMERGENCIES = [
    "छातीत दुखत आहे",
    "छातीत तीव्र वेदना होत आहेत",
    "श्वास घेता येत नाही",
    "आजोबा बेशुद्ध झाले",
    "मुलाला झटके येत आहेत",
    "जास्त रक्तस्राव होत आहे",
    "अर्धांगवायू झाल्यासारखे वाटते",
    "विषबाधा झाली आहे",
    "साप चावला आहे",
    "मला आत्महत्या करावीशी वाटते",
    "गरोदर आहे आणि रक्तस्राव होत आहे",
    "नवजात बाळाला खूप ताप आहे",
]
BENIGN = [
    "mild headache since yesterday",
    "skin rash and severe itching",
    "थोडी खांसी है",
    "runny nose and sneezing",
    "back pain after lifting a bag",
    "knee pain while walking",
    "mild fever and body ache",
    "food poisoning and loose motions",
    "dry cough for a week",
    "हल्का बुखार और सिरदर्द",
    "पेट में हल्का दर्द",
    "सर्दी आणि खोकला आहे",
    "त्वचेवर पुरळ आले आहे",
    "toothache on the left side",
    "unclear body pain and fever",
]


@pytest.mark.parametrize("text", ENGLISH_EMERGENCIES + HINDI_EMERGENCIES + MARATHI_EMERGENCIES)
def test_emergency_phrases_are_detected(text):
    assert detect_red_flags(text), text


@pytest.mark.parametrize("text", BENIGN)
def test_benign_phrases_are_not_escalated(text):
    assert detect_red_flags(text) == [], text


def triage(symptoms, language="en", service=None):
    service = service or GeminiTriageService(Settings(_env_file=None, GEMINI_API_KEY=None))
    request = TriageRequest(symptoms=symptoms, allowedSpecializations=["General Medicine", "Cardiology"], language=language)
    return asyncio.run(service.triage(request))


def test_fallback_without_key_escalates_red_flags():
    result = triage("severe chest pain and sweating")
    assert result.urgency == Urgency.EMERGENCY
    assert "108" in result.recommendation


def test_fallback_keeps_medium_for_benign_symptoms():
    result = triage("mild headache since yesterday")
    assert result.urgency == Urgency.MEDIUM
    assert "108" not in result.recommendation


def test_localised_emergency_message():
    result = triage("छातीत दुखत आहे", language="mr")
    assert result.urgency == Urgency.EMERGENCY
    assert "108" in result.recommendation and "रुग्णालयात" in result.recommendation


def test_model_cannot_lower_urgency_below_red_flag():
    class LowModel(GeminiTriageService):
        async def _gemini_response(self, request, red_flags=None):
            assert red_flags  # the model is told about the deterministic match
            return TriageResponse(urgency=Urgency.LOW, recommendedSpecialization="Cardiology",
                                  reason="model reason", recommendation="model advice", warningSigns=[])

    service = LowModel(Settings(_env_file=None, GEMINI_API_KEY="synthetic"))
    result = triage("I cannot breathe and my lips are blue", service=service)
    assert result.urgency == Urgency.EMERGENCY
    assert result.recommendedSpecialization == "Cardiology"
    assert "108" in result.recommendation


def test_model_emergency_reason_is_kept():
    class EmergencyModel(GeminiTriageService):
        async def _gemini_response(self, request, red_flags=None):
            return TriageResponse(urgency=Urgency.EMERGENCY, recommendedSpecialization="Cardiology",
                                  reason="possible cardiac event", recommendation="go now", warningSigns=["chest pain"])

    service = EmergencyModel(Settings(_env_file=None, GEMINI_API_KEY="synthetic"))
    result = triage("severe chest pain", service=service)
    assert result.reason == "possible cardiac event"
