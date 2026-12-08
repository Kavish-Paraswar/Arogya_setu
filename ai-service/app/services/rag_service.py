import logging
import math
import re
from collections import Counter
from dataclasses import dataclass
from functools import lru_cache

from fastapi import HTTPException, status
from starlette.concurrency import run_in_threadpool

from app.core.config import get_settings
from app.schemas.rag import RagDocument, RagQueryRequest, RagQueryResponse, RagSource
from app.services.embedding_service import EmbeddingService, get_embedding_service
from app.services.gemini_rag_service import NOT_AVAILABLE, GeminiRagService, get_gemini_rag_service


logger = logging.getLogger(__name__)
RRF_K = 60
_TOKEN = re.compile(r"\w+", re.UNICODE)
_HEADER_PREFIXES = ("Medical Record ID:", "Prescription ID:", "Visit Date:")


@dataclass(frozen=True)
class RagChunk:
    text: str
    source: RagSource
    metadata: dict


class RagService:
    def __init__(self, embedding_service: EmbeddingService, gemini_service: GeminiRagService):
        self.embedding_service = embedding_service
        self.gemini_service = gemini_service
        self.settings = get_settings()

    async def query(self, request: RagQueryRequest) -> RagQueryResponse:
        chunks = self._build_chunks(request.documents)
        if not chunks:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="No medical record documents were provided.",
            )

        try:
            # Embedding and FAISS search are CPU-bound; run them off the event loop.
            retrieved_chunks = await run_in_threadpool(self._retrieve, request.question, chunks)
        except Exception as exception:
            logger.exception("RAG retrieval failed")
            raise HTTPException(
                status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                detail="Medical record search is temporarily unavailable.",
            ) from exception

        if not retrieved_chunks:
            return RagQueryResponse(answer=NOT_AVAILABLE, sources=[], retrievedChunks=0)

        context = [self._context_payload(chunk) for chunk in retrieved_chunks]
        response = await self.gemini_service.answer(request.question, context)
        return self._normalize_response(response, retrieved_chunks)

    def _retrieve(self, question: str, chunks: list[RagChunk]) -> list[RagChunk]:
        import faiss

        # Documents and question are embedded together so a fallback always covers both (one vector space).
        chunk_embeddings, question_embedding = self.embedding_service.embed_for_retrieval(
            [chunk.text for chunk in chunks], question)
        index = faiss.IndexFlatIP(chunk_embeddings.shape[1])
        index.add(chunk_embeddings)

        top_k = min(self.settings.rag_top_k, len(chunks))
        min_score = self.settings.rag_min_score
        if not self.settings.rag_hybrid and min_score <= 0:
            # Default path, unchanged: plain dense top-k.
            _, indices = index.search(question_embedding, top_k)
            return self._with_linked([int(i) for i in indices[0] if i >= 0], chunks)

        scores, indices = index.search(question_embedding, len(chunks))
        dense = [int(i) for score, i in zip(scores[0], indices[0]) if i >= 0 and (min_score <= 0 or score >= min_score)]
        if not self.settings.rag_hybrid:
            return self._with_linked(dense[:top_k], chunks)

        # Keyword matches count even if their dense score is below the cutoff: an exact medicine name is strong evidence.
        keyword = self._keyword_ranking(question, chunks)
        fused: dict[int, float] = {}
        for ranking in (dense, keyword):
            for rank, i in enumerate(ranking):
                fused[i] = fused.get(i, 0.0) + 1.0 / (RRF_K + rank + 1)
        ordered = sorted(fused, key=lambda i: (-fused[i], i))
        return self._with_linked(ordered[:top_k], chunks)

    def _with_linked(self, selected: list[int], chunks: list[RagChunk]) -> list[RagChunk]:
        """Append up to RAG_LINKED_CHUNKS chunks from the same visits as the selected ones, in rank order."""
        limit = self.settings.rag_linked_chunks
        result = [chunks[i] for i in selected]
        if limit <= 0:
            return result
        visits = [(chunks[i].metadata or {}).get("medicalRecordId") for i in selected]
        chosen = set(selected)
        added = 0
        for visit in visits:
            if visit is None:
                continue
            for i, chunk in enumerate(chunks):
                if added >= limit:
                    return result
                if i not in chosen and (chunk.metadata or {}).get("medicalRecordId") == visit:
                    result.append(chunk)
                    chosen.add(i)
                    added += 1
        return result

    @staticmethod
    def _tokens(text: str) -> list[str]:
        return [token.casefold() for token in _TOKEN.findall(text)]

    def _keyword_ranking(self, question: str, chunks: list[RagChunk]) -> list[int]:
        """BM25 ranking of chunks for the question; chunks with no matching term are omitted."""
        documents = [self._tokens(chunk.text) for chunk in chunks]
        query_terms = set(self._tokens(question))
        if not query_terms:
            return []
        average_length = sum(len(doc) for doc in documents) / len(documents) or 1.0
        document_frequency = Counter(term for doc in documents for term in set(doc) if term in query_terms)
        k1, b = 1.5, 0.75
        scored = []
        for i, doc in enumerate(documents):
            counts = Counter(doc)
            score = 0.0
            for term in query_terms:
                frequency = counts.get(term, 0)
                if not frequency:
                    continue
                idf = math.log(1 + (len(documents) - document_frequency[term] + 0.5) / (document_frequency[term] + 0.5))
                score += idf * frequency * (k1 + 1) / (frequency + k1 * (1 - b + b * len(doc) / average_length))
            if score > 0:
                scored.append((score, i))
        return [i for _, i in sorted(scored, key=lambda item: (-item[0], item[1]))]

    def _build_chunks(self, documents: list[RagDocument]) -> list[RagChunk]:
        chunks: list[RagChunk] = []
        for document in documents:
            source = self._source_from_document(document)
            if source:
                for text in self._split(document.text, self.settings.rag_chunk_chars):
                    chunks.append(RagChunk(text=text, source=source, metadata=document.metadata))
        return chunks

    @staticmethod
    def _split(text: str, max_chars: int) -> list[str]:
        """Split on line boundaries into chunks of about max_chars, overlapping by one line.

        Identifying lines (record id, prescription id, visit date) are repeated at the top of every chunk
        so each chunk still says which record and date it belongs to. max_chars <= 0 keeps one chunk.
        """
        if max_chars <= 0 or len(text) <= max_chars:
            return [text]
        lines = text.splitlines()
        header = [line for index, line in enumerate(lines) if index == 0 or line.startswith(_HEADER_PREFIXES)]
        body = [line for line in lines if line not in header]
        header_text = "\n".join(header)
        chunks: list[str] = []
        current: list[str] = []
        for line in body:
            if current and len(header_text) + sum(len(item) + 1 for item in current) + len(line) > max_chars:
                chunks.append("\n".join([header_text, *current]))
                current = current[-1:]
            current.append(line)
        if current or not chunks:
            chunks.append("\n".join([header_text, *current]))
        return chunks

    @staticmethod
    def _source_from_document(document: RagDocument) -> RagSource | None:
        metadata = document.metadata or {}
        if document.type == "PRESCRIPTION":
            record_id = metadata.get("prescriptionId")
        else:
            record_id = metadata.get("medicalRecordId")

        try:
            parsed_id = int(record_id)
        except (TypeError, ValueError):
            return None

        visit_date = metadata.get("visitDate")
        return RagSource(recordType=document.type, recordId=parsed_id, date=str(visit_date) if visit_date else None)

    @staticmethod
    def _context_payload(chunk: RagChunk) -> dict:
        return {
            "source": chunk.source.model_dump(exclude_none=True),
            "metadata": chunk.metadata,
            "text": chunk.text,
        }

    @staticmethod
    def _normalize_response(response: RagQueryResponse, retrieved_chunks: list[RagChunk]) -> RagQueryResponse:
        valid_sources = {(chunk.source.recordType, chunk.source.recordId): chunk.source for chunk in retrieved_chunks}
        filtered_sources = []
        seen = set()
        for source in response.sources:
            key = (source.recordType, source.recordId)
            if key in valid_sources and key not in seen:
                filtered_sources.append(valid_sources[key])
                seen.add(key)

        if response.answer.strip() == NOT_AVAILABLE:
            filtered_sources = []
        elif not filtered_sources:
            filtered_sources = list(valid_sources.values())

        response.sources = filtered_sources
        response.retrievedChunks = len(retrieved_chunks)
        return response


@lru_cache
def _get_cached_rag_service() -> RagService:
    return RagService(get_embedding_service(), get_gemini_rag_service())


def get_rag_service() -> RagService:
    return _get_cached_rag_service()
