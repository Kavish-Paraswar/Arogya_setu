import os

import numpy as np

from app.core.config import Settings
from app.services.embedding_service import EmbeddingService


class BrokenModel:
    def encode(self, *args, **kwargs):
        raise RuntimeError("model unavailable")


def make_service(**overrides):
    return EmbeddingService(Settings(_env_file=None, **overrides))


def test_hashing_fallback_returns_normalised_384_dim_vectors():
    service = make_service()
    service._model = BrokenModel()

    vectors = service.embed(["fever and cough", "paracetamol 500 mg"])

    assert vectors.shape == (2, 384)
    assert vectors.dtype == np.float32
    assert np.allclose(np.linalg.norm(vectors, axis=1), 1.0, atol=1e-5)
    # Once the model fails, later calls go straight to the fallback.
    assert service.embed(["headache"]).shape == (1, 384)


def test_offline_flag_controls_hub_environment(monkeypatch):
    calls = {}

    class FakeSentenceTransformer:
        def __init__(self, name, local_files_only):
            calls["local_files_only"] = local_files_only

    import sentence_transformers

    monkeypatch.setattr(sentence_transformers, "SentenceTransformer", FakeSentenceTransformer)
    monkeypatch.delenv("HF_HUB_OFFLINE", raising=False)

    make_service(RAG_EMBEDDING_OFFLINE=False).model
    assert calls["local_files_only"] is False
    assert "HF_HUB_OFFLINE" not in os.environ

    make_service(RAG_EMBEDDING_OFFLINE=True).model
    assert calls["local_files_only"] is True
    assert os.environ.get("HF_HUB_OFFLINE") == "1"
