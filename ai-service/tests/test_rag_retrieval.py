import asyncio

import numpy as np

from app.core.config import Settings
from app.schemas.rag import RagDocument, RagQueryRequest, RagQueryResponse
from app.services.gemini_rag_service import NOT_AVAILABLE
from app.services.rag_service import RagService


class StubAnswer:
    async def answer(self, question, context):
        return RagQueryResponse(answer="ok", sources=[], retrievedChunks=len(context))


class MappedEmbeddings:
    """Deterministic vectors: each text maps to a fixed unit vector chosen by a keyword it contains."""

    def __init__(self, mapping, default):
        self.mapping = mapping
        self.default = default

    def embed(self, texts):
        rows = []
        for text in texts:
            vector = next((v for key, v in self.mapping.items() if key in text), self.default)
            vector = np.array(vector, dtype="float32")
            rows.append(vector / np.linalg.norm(vector))
        return np.vstack(rows)

    def embed_for_retrieval(self, documents, query):
        vectors = self.embed([*documents, query])
        return vectors[:-1], vectors[-1:]


def service(embeddings, **overrides):
    rag = RagService(embeddings, StubAnswer())
    rag.settings = Settings(_env_file=None, **overrides)
    return rag


def document(record_id, text):
    return RagDocument(id=f"medical-record-{record_id}", type="MEDICAL_RECORD", text=text,
                       metadata={"medicalRecordId": record_id, "visitDate": "2026-11-0%d" % record_id})


def test_default_settings_keep_one_chunk_per_document():
    rag = service(MappedEmbeddings({}, [1, 0]))
    long_text = "Medical Visit\nMedical Record ID: 5\n" + "\n".join(f"Note line {i} " * 5 for i in range(40))
    doc = document(5, long_text)
    chunks = rag._build_chunks([doc])
    assert len(chunks) == 1 and chunks[0].text == doc.text


def test_chunking_keeps_source_and_header():
    rag = service(MappedEmbeddings({}, [1, 0]), RAG_CHUNK_CHARS=200)
    long_text = "Medical Visit\nMedical Record ID: 5\nVisit Date: 2026-11-05\n" + "\n".join(
        f"Notes: observation number {i} recorded during the visit" for i in range(12))
    chunks = rag._build_chunks([document(5, long_text)])
    assert len(chunks) > 1
    assert {chunk.source.recordId for chunk in chunks} == {5}
    assert all("Medical Record ID: 5" in chunk.text and "Visit Date: 2026-11-05" in chunk.text for chunk in chunks)
    assert all(len(chunk.text) <= 260 for chunk in chunks)
    joined = "\n".join(chunk.text for chunk in chunks)
    assert all(f"observation number {i} " in joined for i in range(12))


def test_min_score_drops_unrelated_records():
    embeddings = MappedEmbeddings({"fever": [1, 0], "Which": [0, 1]}, [0.7, 0.7])
    docs = [document(1, "Medical Visit\nDiagnosis: fever")]
    question = "Which vaccine was given?"
    assert service(embeddings)._retrieve(question, service(embeddings)._build_chunks(docs))  # default: no cutoff
    strict = service(embeddings, RAG_MIN_SCORE=0.5)
    result = asyncio.run(strict.query(RagQueryRequest(patientId=1, question=question, documents=docs)))
    assert result.answer == NOT_AVAILABLE and result.retrievedChunks == 0


def test_hybrid_ranks_exact_medicine_name_first():
    # Dense similarity prefers the unrelated "cough" record; only keyword search knows about Azithromycin.
    # The question is matched on "When" first, so its vector is [1, 0].
    embeddings = MappedEmbeddings({"When": [1, 0], "cough": [1, 0.05], "Azithromycin": [0.2, 1]}, [0, 1])
    docs = [document(1, "Prescription\nMedicines: cough syrup"),
            document(2, "Prescription\nMedicines: Azithromycin 500mg once daily"),
            document(3, "Prescription\nMedicines: vitamin tablets")]
    question = "When was Azithromycin given?"

    dense_only = service(embeddings, RAG_TOP_K=1)
    assert dense_only._retrieve(question, dense_only._build_chunks(docs))[0].source.recordId == 1

    hybrid = service(embeddings, RAG_TOP_K=1, RAG_HYBRID=True)
    assert hybrid._retrieve(question, hybrid._build_chunks(docs))[0].source.recordId == 2
