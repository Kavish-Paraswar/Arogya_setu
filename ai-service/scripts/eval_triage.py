"""Evaluate live triage against tests/eval/triage_cases.json.

Usage (from ai-service/, with GEMINI_API_KEY set in the environment or .env):
    python scripts/eval_triage.py

Prints specialization accuracy, urgency accuracy (at or above the labelled minimum) and the
number of under-triaged cases (predicted urgency below the labelled minimum). Under-triage is
the number that matters most for safety.
"""
import asyncio
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from app.core.config import get_settings  # noqa: E402
from app.schemas.triage import TriageRequest  # noqa: E402
from app.services.gemini_triage_service import GeminiTriageService  # noqa: E402

ORDER = {"LOW": 0, "MEDIUM": 1, "HIGH": 2, "EMERGENCY": 3}
CASES_FILE = Path(__file__).resolve().parents[1] / "tests" / "eval" / "triage_cases.json"


async def main() -> int:
    settings = get_settings()
    if not settings.gemini_api_key:
        print("GEMINI_API_KEY is not set; nothing to evaluate (the offline red-flag tests run in pytest).")
        return 1

    data = json.loads(CASES_FILE.read_text(encoding="utf-8"))
    service = GeminiTriageService(settings)
    specialization_hits = urgency_hits = under_triage = 0
    for case in data["cases"]:
        result = await service.triage(TriageRequest(
            symptoms=case["symptoms"], allowedSpecializations=data["allowedSpecializations"], language=case["language"]))
        predicted = result.urgency.value
        specialization_ok = result.recommendedSpecialization in case["acceptable"]
        urgency_ok = ORDER[predicted] >= ORDER[case["minUrgency"]]
        specialization_hits += specialization_ok
        urgency_hits += urgency_ok
        under_triage += not urgency_ok
        marker = "ok " if specialization_ok and urgency_ok else "MISS"
        print(f"{marker} {case['id']:6} urgency={predicted:9} (min {case['minUrgency']:9}) "
              f"specialization={result.recommendedSpecialization}")

    total = len(data["cases"])
    print(f"\nSpecialization accuracy: {specialization_hits}/{total} ({100 * specialization_hits / total:.0f}%)")
    print(f"Urgency at or above label: {urgency_hits}/{total} ({100 * urgency_hits / total:.0f}%)")
    print(f"Under-triaged cases: {under_triage}")
    return 0 if under_triage == 0 else 2


if __name__ == "__main__":
    raise SystemExit(asyncio.run(main()))
