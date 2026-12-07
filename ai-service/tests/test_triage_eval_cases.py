"""Offline check of the labelled triage cases: the red-flag layer must catch every EMERGENCY case
and must not escalate any other case. The live model is evaluated by scripts/eval_triage.py."""
import json
from pathlib import Path

import pytest

from app.services.red_flags import detect_red_flags

CASES = json.loads((Path(__file__).parent / "eval" / "triage_cases.json").read_text(encoding="utf-8"))["cases"]


def test_case_set_is_large_and_multilingual():
    assert len(CASES) >= 30
    assert {case["language"] for case in CASES} == {"en", "hi", "mr"}


@pytest.mark.parametrize("case", CASES, ids=[case["id"] for case in CASES])
def test_red_flags_match_labels(case):
    flagged = bool(detect_red_flags(case["symptoms"]))
    assert flagged == (case["minUrgency"] == "EMERGENCY"), case["symptoms"]
