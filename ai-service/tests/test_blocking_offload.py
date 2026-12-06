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
