import asyncio
import io
from types import SimpleNamespace

import pytest
from fastapi import HTTPException, UploadFile
from starlette.datastructures import Headers

from app.core.config import Settings
from app.services.voice_transcription_service import VoiceTranscriptionService


def upload(content=b"RIFF....WAVEfmt ", content_type="audio/wav", name="clip.wav"):
    return UploadFile(file=io.BytesIO(content), filename=name, headers=Headers({"content-type": content_type}))


class Segment(SimpleNamespace):
    pass


def make_service(model):
    service = VoiceTranscriptionService(Settings(_env_file=None))
    service._model = model
    return service


def test_transcription_runtime_error_still_maps_to_503():
    class Broken:
        def transcribe(self, *args, **kwargs):
            raise RuntimeError("decoder failed")

    with pytest.raises(HTTPException) as error:
        asyncio.run(make_service(Broken()).transcribe(upload(), "en"))
    assert error.value.status_code == 503
    assert "clearer recording" in error.value.detail


def test_lazy_segment_errors_are_mapped_inside_the_worker_thread():
    class LazyBroken:
        def transcribe(self, *args, **kwargs):
            def segments():
                raise RuntimeError("fails during iteration")
                yield  # pragma: no cover
            return segments(), SimpleNamespace(language="en")

    with pytest.raises(HTTPException) as error:
        asyncio.run(make_service(LazyBroken()).transcribe(upload(), "en"))
    assert error.value.status_code == 503


def test_successful_transcription_unchanged():
    class Working:
        def transcribe(self, *args, **kwargs):
            return iter([Segment(text=" mujhe "), Segment(text="bukhar hai ")]), SimpleNamespace(language="hi")

    result = asyncio.run(make_service(Working()).transcribe(upload(), None))
    assert result.text == "mujhe bukhar hai"
    assert result.language == "hi"


def test_initial_prompt_only_sent_when_enabled():
    captured = []

    class Recording:
        def transcribe(self, path, **options):
            captured.append(options)
            return iter([Segment(text="bukhar")]), SimpleNamespace(language="hi")

    asyncio.run(make_service(Recording()).transcribe(upload(), "hi"))
    assert "initial_prompt" not in captured[-1]
    assert captured[-1] == {"language": "hi", "beam_size": 1, "vad_filter": True}

    enabled = VoiceTranscriptionService(Settings(_env_file=None, VOICE_INITIAL_PROMPT_ENABLED=True))
    enabled._model = Recording()
    asyncio.run(enabled.transcribe(upload(), "hi"))
    assert "बुखार" in captured[-1]["initial_prompt"]
