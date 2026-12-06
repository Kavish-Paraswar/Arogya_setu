import asyncio
import json
import random
from types import SimpleNamespace

import pytest
from fastapi import HTTPException

from app.core.config import Settings
from app.schemas.insights import ExplainRequest, SummaryRequest
from app.schemas.ml import NoShowRequest
from app.schemas.rag import RagDocument
from app.services import no_show_service
from app.services.insights_service import InsightsService


def client_returning(payload, captured=None):
    async def create(**kwargs):
        if captured is not None:
            captured.update(kwargs)
        return SimpleNamespace(output_text=json.dumps(payload))
    return SimpleNamespace(aio=SimpleNamespace(interactions=SimpleNamespace(create=create)))


def docs():
    return SummaryRequest(documents=[
        RagDocument(id="medical-record-1", type="MEDICAL_RECORD", metadata={"medicalRecordId": 1, "visitDate": "2026-10-01"},
                    text="Medical Visit\nMedical Record ID: 1\nVisit Date: 2026-10-01\nDiagnosis: Hypertension\nTreatment: Diet"),
        RagDocument(id="prescription-4", type="PRESCRIPTION", metadata={"medicalRecordId": 2, "prescriptionId": 4, "visitDate": "2026-11-05"},
                    text="Prescription\nPrescription ID: 4\nVisit Date: 2026-11-05\nMedicines: Amlodipine 5mg\nDosage Instructions: Once daily"),
    ])


def test_explain_requires_key_and_content():
    service = InsightsService(Settings(_env_file=None, GEMINI_API_KEY=None))
    with pytest.raises(HTTPException) as error:
        asyncio.run(service.explain(ExplainRequest(kind="prescription", medicines="Paracetamol 500mg")))
    assert error.value.status_code == 503
    with pytest.raises(HTTPException) as error:
        asyncio.run(service.explain(ExplainRequest(kind="record")))
    assert error.value.status_code == 422


def test_explain_sends_only_clinical_fields_and_language():
    captured = {}
    service = InsightsService(Settings(_env_file=None, GEMINI_API_KEY="synthetic"))
    service._client = client_returning({"explanation": "दिन में दो बार एक गोली लें। कोई शंका हो तो डॉक्टर से पूछें।"}, captured)
    result = asyncio.run(service.explain(ExplainRequest(kind="prescription", medicines="Paracetamol 500mg",
                                                        dosageInstructions="Twice daily", language="hi")))
    assert "डॉक्टर" in result.explanation
    payload = json.loads(captured["input"])
    assert payload["responseLanguage"] == "hi"
    assert set(payload) == {"kind", "responseLanguage", "diagnosis", "treatment", "medicines", "dosageInstructions"}


def test_summary_fallback_without_key_is_newest_first():
    result = asyncio.run(InsightsService(Settings(_env_file=None, GEMINI_API_KEY=None)).summarize(docs()))
    assert result.generatedBy == "fallback"
    assert result.bullets == ["2026-11-05: medicines Amlodipine 5mg", "2026-10-01: diagnosis Hypertension"]
    assert [s.recordId for s in result.sources] == [4, 1]


def test_summary_ai_drops_invented_sources():
    service = InsightsService(Settings(_env_file=None, GEMINI_API_KEY="synthetic"))
    service._client = client_returning({"bullets": ["Hypertension on amlodipine since Nov 2026"],
                                        "sources": [{"recordType": "PRESCRIPTION", "recordId": 4},
                                                    {"recordType": "MEDICAL_RECORD", "recordId": 99}]})
    result = asyncio.run(service.summarize(docs()))
    assert result.generatedBy == "ai" and [s.recordId for s in result.sources] == [4]


def row(no_show=None, **overrides):
    base = {"leadDays": 3, "weekday": 2, "priorNoShowRate": 0.0, "priorCancelRate": 0.0, "firstVisit": False, "specializationId": 1}
    base.update(overrides)
    if no_show is not None:
        base["noShow"] = no_show
    return base


def test_no_show_uses_heuristic_with_little_history():
    request = NoShowRequest(history=[row(no_show=True)] * 10, upcoming=[{"id": 7, **row(priorNoShowRate=0.8, firstVisit=True)}])
    result = no_show_service.score(request)
    assert result.method == "heuristic" and result.trainedOn == 10
    assert result.scores[0].id == 7 and result.scores[0].level == "HIGH"


def test_no_show_trains_logistic_regression_with_enough_history():
    rng = random.Random(4)
    history = []
    for _ in range(200):
        rate = rng.random()
        history.append(row(no_show=rng.random() < rate, priorNoShowRate=rate, leadDays=rng.randint(0, 30)))
    request = NoShowRequest(history=history, upcoming=[{"id": 1, **row(priorNoShowRate=0.95)}, {"id": 2, **row(priorNoShowRate=0.02)}])
    result = no_show_service.score(request)
    assert result.method == "logistic_regression" and result.trainedOn == 200
    risky, safe = result.scores
    assert risky.risk > safe.risk
