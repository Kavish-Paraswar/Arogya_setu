"""Evaluate record Q&A (RAG) against tests/eval/rag_cases.json.

Usage (from ai-service/):
    python scripts/eval_rag.py                    # retrieval + answers, with the configured engines
    python scripts/eval_rag.py --retrieval-only   # recall@k only (no answer generation)
    python scripts/eval_rag.py --sweep            # recall and context size for several RAG_TOP_K / RAG_MIN_SCORE
    python scripts/eval_rag.py --distractors      # every history padded with 15 unrelated visits (harder)
    python scripts/eval_rag.py --engine hashing   # force the offline hashing embedder (what Render falls back to)

Settings come from the environment / .env like the service itself, so set RAG_EMBEDDING_ENGINE=gemini,
GEMINI_API_KEY and the other RAG_* values to evaluate the Render configuration. No case contains real
patient data. Exit code 0 when recall@k and answer checks reach the targets, 2 otherwise.
"""
import argparse
import asyncio
import json
import statistics
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.core.config import Settings, get_settings  # noqa: E402
from app.schemas.rag import RagDocument, RagQueryRequest  # noqa: E402
from app.services.embedding_service import EmbeddingService  # noqa: E402
from app.services.gemini_rag_service import NOT_AVAILABLE  # noqa: E402
from app.services.rag_service import RagService  # noqa: E402

CASES_FILE = Path(__file__).resolve().parents[1] / "tests" / "eval" / "rag_cases.json"
RECALL_TARGET = 0.9
ANSWER_TARGET = 0.85


class HashingEmbeddings(EmbeddingService):
    """The hashing fallback on both sides: what retrieval degrades to when Gemini embeddings fail."""

    def embed(self, texts):
        return self._hash_embeddings(texts)

    def embed_for_retrieval(self, documents, query):
        vectors = self._hash_embeddings([*documents, query])
        return vectors[:-1], vectors[-1:]


def load_cases(path: Path = CASES_FILE, distractors: bool = False) -> dict:
    """Load the eval set; with distractors, every history also gets the unrelated older visits (a longer file)."""
    data = json.loads(path.read_text(encoding="utf-8"))
    if distractors:
        data["histories"] = {name: docs + data["distractors"] for name, docs in data["histories"].items()}
    return data


def documents_for(data: dict, history: str) -> list[RagDocument]:
    return [RagDocument(**document) for document in data["histories"][history]]


def case_recall(case: dict, retrieved: set[tuple[str, int]]) -> float | None:
    """Fraction of expected sources retrieved (all_of), or 1/0 for any_of. None when nothing is expected."""
    expected = case.get("expected_sources")
    if not expected:
        return None
    if "any_of" in expected:
        return 1.0 if any(tuple(source) in retrieved for source in expected["any_of"]) else 0.0
    wanted = [tuple(source) for source in expected["all_of"]]
    return sum(source in retrieved for source in wanted) / len(wanted)


def retrieved_sources(rag: RagService, case: dict, data: dict) -> set[tuple[str, int]]:
    chunks = rag._build_chunks(documents_for(data, case["history"]))
    return {(chunk.source.recordType, chunk.source.recordId) for chunk in rag._retrieve(case["question"], chunks)}


def retrieval_recall(rag: RagService, data: dict, cases: list[dict]) -> tuple[float, list[tuple[str, float]]]:
    per_case = []
    for case in cases:
        recall = case_recall(case, retrieved_sources(rag, case, data))
        if recall is not None:
            per_case.append((case["id"], recall))
    mean = sum(recall for _, recall in per_case) / len(per_case) if per_case else 0.0
    return mean, per_case


def answer_problems(case: dict, answer: str) -> list[str]:
    """Checks on the generated answer; an empty list means the case passed."""
    text = answer.casefold()
    if case.get("expect_not_available"):
        return [] if NOT_AVAILABLE.casefold() in text else ["expected the not-available answer"]
    problems = [f"missing one of {alternatives}" for alternatives in case.get("facts", [])
                if not any(option.casefold() in text for option in alternatives)]
    problems += [f"contains forbidden '{phrase}'" for phrase in case.get("must_not_contain", [])
                 if phrase.casefold() in text]
    if NOT_AVAILABLE.casefold() in text:
        problems.append("answered not-available although the records contain the answer")
    return problems


def build_service(settings: Settings, engine: str | None) -> RagService:
    from app.services.gemini_rag_service import GeminiRagService

    if engine == "hashing":
        embeddings = HashingEmbeddings(settings)
    else:
        if engine:
            settings = settings.model_copy(update={"rag_embedding_engine": engine})
        embeddings = EmbeddingService(settings)

    rag = RagService(embeddings, GeminiRagService(settings))
    rag.settings = settings
    return rag


def sweep(settings: Settings, engine: str | None, data: dict) -> None:
    """Recall and context size per configuration. One embedder is shared, so each text is embedded once."""
    cases = data["cases"]
    base = build_service(settings, engine)
    print(f"{'hybrid':>6} {'linked':>6} {'top_k':>5} {'min_score':>9} {'recall':>7} {'avg chunks':>10}")
    for hybrid in (False, True):
        for linked in (0, 2):
            for top_k in (3, 4, 5, 6):
                for min_score in (0.0, 0.3, 0.5):
                    rag = RagService(base.embedding_service, base.gemini_service)
                    rag.settings = base.settings.model_copy(update={
                        "rag_hybrid": hybrid, "rag_linked_chunks": linked, "rag_top_k": top_k,
                        "rag_min_score": min_score})
                    recall, _ = retrieval_recall(rag, data, cases)
                    sizes = [len(rag._retrieve(c["question"], rag._build_chunks(documents_for(data, c["history"]))))
                             for c in cases]
                    print(f"{hybrid!s:>6} {linked:>6} {top_k:>5} {min_score:>9.1f} {recall:>7.2f} "
                          f"{sum(sizes) / len(sizes):>10.1f}")


async def evaluate(settings: Settings, engine: str | None, data: dict, retrieval_only: bool) -> int:
    rag = build_service(settings, engine)
    s = rag.settings
    engine_name = "hashing" if isinstance(rag.embedding_service, HashingEmbeddings) else s.rag_embedding_engine
    print(f"engine={engine_name} top_k={s.rag_top_k} min_score={s.rag_min_score} "
          f"hybrid={s.rag_hybrid} chunk_chars={s.rag_chunk_chars}\n")

    recall, per_case = retrieval_recall(rag, data, data["cases"])
    for case_id, value in per_case:
        print(f"{'ok ' if value == 1 else 'MISS'} retrieval {case_id:28} recall={value:.2f}")
    print(f"\nrecall@{s.rag_top_k}: {recall:.2f} (target {RECALL_TARGET})")
    passed = recall >= RECALL_TARGET
    if retrieval_only:
        return 0 if passed else 2

    if not s.gemini_api_key:
        print("GEMINI_API_KEY is not set; skipping answer checks.")
        return 0 if passed else 2

    from app.services import gemini_client

    calls = {"generation_attempts": 0, "embedding_calls": 0}
    original_record = gemini_client.record_outcome

    def counting_record(feature, outcome, latency_ms, attempts=1):
        if feature == "embeddings":
            calls["embedding_calls"] += 1
        else:
            calls["generation_attempts"] += attempts
        original_record(feature, outcome, latency_ms, attempts)

    gemini_client.record_outcome = counting_record
    try:
        answered = fallbacks = 0
        latencies: list[float] = []
        by_category: dict[str, list[bool]] = {}
        for case in data["cases"]:
            started = time.monotonic()
            response = await rag.query(RagQueryRequest(
                patientId=1, question=case["question"], documents=documents_for(data, case["history"])))
            latencies.append(time.monotonic() - started)
            problems = answer_problems(case, response.answer)
            fallbacks += response.source == "fallback"
            answered += not problems
            by_category.setdefault(case["category"], []).append(not problems)
            print(f"{'ok ' if not problems else 'MISS'} answer    {case['id']:28} source={response.source} "
                  f"{latencies[-1]:5.1f}s" + (f"  {'; '.join(problems)}" if problems else ""))
    finally:
        gemini_client.record_outcome = original_record

    total = len(data["cases"])
    rate = answered / total
    ordered = sorted(latencies)
    p95 = ordered[min(len(ordered) - 1, max(0, round(0.95 * len(ordered)) - 1))]
    print(f"\nanswer checks: {answered}/{total} ({rate:.0%}, target {ANSWER_TARGET:.0%}); fallback answers: {fallbacks}")
    print("by category: " + ", ".join(f"{name} {sum(v)}/{len(v)}" for name, v in sorted(by_category.items())))
    print(f"latency p50 {statistics.median(latencies):.1f}s, p95 {p95:.1f}s; "
          f"Gemini generation attempts {calls['generation_attempts']}, embedding calls {calls['embedding_calls']}")
    return 0 if passed and rate >= ANSWER_TARGET and fallbacks == 0 else 2


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--retrieval-only", action="store_true")
    parser.add_argument("--sweep", action="store_true")
    parser.add_argument("--distractors", action="store_true", help="add unrelated older visits to every history")
    parser.add_argument("--engine", choices=["gemini", "local", "hashing"], help="override RAG_EMBEDDING_ENGINE")
    args = parser.parse_args()
    data = load_cases(distractors=args.distractors)
    settings = get_settings()
    if args.sweep:
        sweep(settings, args.engine, data)
        return 0
    return asyncio.run(evaluate(settings, args.engine, data, args.retrieval_only))


if __name__ == "__main__":
    raise SystemExit(main())
