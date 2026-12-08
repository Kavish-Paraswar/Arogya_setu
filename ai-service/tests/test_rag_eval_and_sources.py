"""Offline RAG evaluation (no network) and the `source` label on every fallback answer."""
import asyncio
import importlib.util
from pathlib import Path

import pytest

from app.core.config import Settings
from app.schemas.clinical_notes import ClinicalNoteGenerateRequest
from app.schemas.rag import RagDocument, RagQueryRequest
from app.schemas.triage import TriageRequest
from app.services.clinical_note_service import ClinicalNoteService
from app.services.gemini_rag_service import NOT_AVAILABLE, GeminiRagService
from app.services.gemini_triage_service import GeminiTriageService
from app.services.rag_service import RagService

pytest.importorskip("faiss")
pytest.importorskip("sklearn")

_spec = importlib.util.spec_from_file_location(
    "eval_rag", Path(__file__).resolve().parents[1] / "scripts" / "eval_rag.py")
eval_rag = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(eval_rag)

DATA = eval_rag.load_cases()


def no_key_settings(**overrides) -> Settings:
    return Settings(_env_file=None, GEMINI_API_KEY="", **overrides)


def hashing_rag(**overrides) -> RagService:
    # Defaults mirror the Render configuration in render.yaml.
    settings = no_key_settings(**{"RAG_HYBRID": False, "RAG_TOP_K": 4, "RAG_LINKED_CHUNKS": 2, **overrides})
    rag = RagService(eval_rag.HashingEmbeddings(settings), GeminiRagService(settings))
    rag.settings = settings
    return rag


def test_eval_set_is_well_formed():
    cases = DATA["cases"]
    assert len(cases) >= 15
    ids = [case["id"] for case in cases]
    assert len(ids) == len(set(ids))
    categories = {case["category"] for case in cases}
    assert {"medicine", "date", "multi_record", "chronic", "multilingual", "not_available", "injection"} <= categories
    for case in cases:
        documents = eval_rag.documents_for(DATA, case["history"])
        present = {(d.type, int(d.metadata.get("prescriptionId") or d.metadata["medicalRecordId"])) for d in documents}
        expected = case.get("expected_sources") or {}
        for source in expected.get("any_of", []) + expected.get("all_of", []):
            assert tuple(source) in present, f"{case['id']} expects a record that is not in its history: {source}"
        assert case.get("expect_not_available") or case.get("facts"), case["id"]


def test_offline_recall_with_hashing_fallback():
    # The worst case on Render: Gemini embeddings failed and the hashing fallback (plus linked chunks) carries retrieval.
    offline = [case for case in DATA["cases"] if case.get("offline")]
    recall, per_case = eval_rag.retrieval_recall(hashing_rag(), DATA, offline)
    misses = [case_id for case_id, value in per_case if value < 1]
    assert recall >= eval_rag.RECALL_TARGET, f"recall@4={recall:.2f}, misses: {misses}"


def test_linked_chunks_bring_in_the_same_visits_prescription():
    question = "Which antibiotic was prescribed for the sore throat?"
    documents = eval_rag.documents_for(DATA, "acute")

    def retrieved(rag):
        return [(c.source.recordType, c.source.recordId) for c in rag._retrieve(question, rag._build_chunks(documents))]

    plain = retrieved(hashing_rag(RAG_TOP_K=1, RAG_LINKED_CHUNKS=0))
    linked = retrieved(hashing_rag(RAG_TOP_K=1, RAG_LINKED_CHUNKS=2))
    assert plain == [("MEDICAL_RECORD", 21)]
    assert linked == [("MEDICAL_RECORD", 21), ("PRESCRIPTION", 31)]  # same visit only, ranked hit first


def test_linked_chunks_respect_the_limit():
    documents = eval_rag.documents_for(DATA, "chronic")
    rag = hashing_rag(RAG_TOP_K=2, RAG_LINKED_CHUNKS=1)
    chunks = rag._build_chunks(documents)
    assert len(rag._retrieve("HbA1c and metformin", chunks)) == 3


def test_case_recall_scoring():
    case = {"expected_sources": {"all_of": [["MEDICAL_RECORD", 1], ["MEDICAL_RECORD", 2]]}}
    assert eval_rag.case_recall(case, {("MEDICAL_RECORD", 1)}) == 0.5
    case = {"expected_sources": {"any_of": [["PRESCRIPTION", 1], ["PRESCRIPTION", 2]]}}
    assert eval_rag.case_recall(case, {("PRESCRIPTION", 2)}) == 1.0
    assert eval_rag.case_recall({"expect_not_available": True}, set()) is None


def test_answer_checks():
    case = {"facts": [["azithromycin"]], "must_not_contain": ["no medical conditions"]}
    assert eval_rag.answer_problems(case, "Azithromycin 500 mg was given.") == []
    assert eval_rag.answer_problems(case, "Paracetamol.")
    assert eval_rag.answer_problems(case, "Azithromycin; the patient has no medical conditions.")
    assert eval_rag.answer_problems(case, NOT_AVAILABLE)
    assert eval_rag.answer_problems({"expect_not_available": True}, NOT_AVAILABLE) == []
    assert eval_rag.answer_problems({"expect_not_available": True}, "Blood group O+")


def test_triage_fallback_is_labelled():
    service = GeminiTriageService(no_key_settings())
    result = asyncio.run(service.triage(TriageRequest(
        symptoms="mild cough for two days", allowedSpecializations=["General Medicine"], language="en")))
    assert result.source == "fallback"


def test_red_flag_fallback_stays_labelled():
    service = GeminiTriageService(no_key_settings())
    result = asyncio.run(service.triage(TriageRequest(
        symptoms="severe chest pain and difficulty breathing", allowedSpecializations=["General Medicine"],
        language="en")))
    assert result.urgency.value == "EMERGENCY" and result.source == "fallback"


def test_clinical_note_fallback_is_labelled():
    service = ClinicalNoteService(no_key_settings())
    result = asyncio.run(service.generate(ClinicalNoteGenerateRequest(roughNotes="fever 3 days, gave paracetamol")))
    assert result.source == "fallback"
    # The fallback never invents clinical content: the notes come back unchanged, every other field stays empty.
    assert result.notes == "fever 3 days, gave paracetamol"
    assert result.diagnosis == result.treatment == result.medicines == result.dosageInstructions == ""


def test_rag_fallback_is_labelled_through_the_full_query():
    rag = hashing_rag()
    documents = [RagDocument(**document) for document in DATA["histories"]["acute"]]
    result = asyncio.run(rag.query(RagQueryRequest(
        patientId=1, question="Which antibiotic was prescribed for the sore throat?", documents=documents)))
    assert result.source == "fallback"
    assert result.sources and result.retrievedChunks > 0
