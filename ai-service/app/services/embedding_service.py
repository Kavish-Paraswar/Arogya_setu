import hashlib
import logging
import os
import time
import threading
from collections import OrderedDict
from functools import lru_cache

from app.core.config import Settings, get_settings


logger = logging.getLogger(__name__)
HASHING_DIMENSIONS = 384
TASK_DOCUMENT = "RETRIEVAL_DOCUMENT"
TASK_QUERY = "RETRIEVAL_QUERY"


class EmbeddingCache:
    """Thread-safe LRU of Gemini embedding vectors. Embedding runs in a thread pool, hence the lock.

    Keys include engine, model, dimensions and task type, so a vector is only reused for an identical request.
    Fallback (hashing) vectors are never stored here.
    """

    def __init__(self, max_entries: int):
        self.max_entries = max_entries
        self._entries: OrderedDict[tuple, list[float]] = OrderedDict()
        self._lock = threading.Lock()

    @staticmethod
    def key(model: str, dimensions: int, task_type: str, text: str) -> tuple:
        return ("gemini", model, dimensions, task_type, hashlib.sha256(text.encode("utf-8")).hexdigest())

    def get(self, key: tuple):
        if self.max_entries <= 0:
            return None
        with self._lock:
            vector = self._entries.get(key)
            if vector is not None:
                self._entries.move_to_end(key)
            return vector

    def put(self, key: tuple, vector: list[float]) -> None:
        if self.max_entries <= 0:
            return
        with self._lock:
            self._entries[key] = vector
            self._entries.move_to_end(key)
            while len(self._entries) > self.max_entries:
                self._entries.popitem(last=False)

    def __len__(self) -> int:
        return len(self._entries)


class EmbeddingService:
    def __init__(self, settings: Settings):
        self.settings = settings
        self._model = None
        self._hashing_vectorizer = None
        self._use_hashing_fallback = False
        self._gemini_client = None
        self.cache = EmbeddingCache(settings.rag_embedding_cache_size)

    def embed(self, texts: list[str]):
        """Embed texts as L2-normalised float32 rows, all in one vector space.

        A fallback inside a call applies to all its texts, so rows of one call are always comparable.
        """
        if not texts:
            raise ValueError("At least one text is required for embedding.")

        if self.settings.rag_embedding_engine == "gemini":
            try:
                return self._recorded(lambda: self._gemini_embeddings(texts, task_type=None))
            except Exception:
                # Per call, not permanent: a transient API error must not disable Gemini embeddings for good.
                logger.exception("Gemini embeddings failed; using hashing fallback for this request")
                return self._hash_embeddings(texts)

        return self._local_embeddings(texts)

    def embed_for_retrieval(self, documents: list[str], query: str):
        """Return (document vectors, query vector) guaranteed to share one vector space.

        With Gemini, documents and the query use their retrieval task types (two calls). If either call
        fails, BOTH sides are embedded with the hashing fallback, never a mix of the two spaces.
        """
        if not documents:
            raise ValueError("At least one document is required for embedding.")

        if self.settings.rag_embedding_engine == "gemini":
            try:
                return self._recorded(lambda: (self._gemini_embeddings(documents, task_type=TASK_DOCUMENT),
                                               self._gemini_embeddings([query], task_type=TASK_QUERY)))
            except Exception:
                logger.exception("Gemini embeddings failed; using hashing fallback for documents and query")
                vectors = self._hash_embeddings([*documents, query])
                return vectors[:-1], vectors[-1:]

        vectors = self._local_embeddings([*documents, query])
        return vectors[:-1], vectors[-1:]

    @staticmethod
    def _recorded(call):
        """Run a Gemini embedding call and record its outcome for GET /status (metadata only)."""
        from app.services.gemini_client import OK, classify, record_outcome

        started = time.monotonic()
        try:
            result = call()
        except Exception as exception:
            record_outcome("embeddings", classify(exception), int((time.monotonic() - started) * 1000))
            raise
        record_outcome("embeddings", OK, int((time.monotonic() - started) * 1000))
        return result

    def _local_embeddings(self, texts: list[str]):
        if self._use_hashing_fallback:
            return self._hash_embeddings(texts)

        try:
            embeddings = self.model.encode(
                texts,
                convert_to_numpy=True,
                normalize_embeddings=True,
                show_progress_bar=False,
            )
        except Exception:
            logger.exception("Local embedding model failed; using hashing fallback")
            self._use_hashing_fallback = True
            return self._hash_embeddings(texts)

        return embeddings.astype("float32")

    @property
    def model(self):
        if self._model is None:
            offline = self.settings.rag_embedding_offline
            try:
                if offline:
                    os.environ.setdefault("HF_HUB_OFFLINE", "1")
                    os.environ.setdefault("TRANSFORMERS_OFFLINE", "1")
                from sentence_transformers import SentenceTransformer
            except Exception:
                logger.exception("sentence-transformers is not installed or failed to import")
                raise

            self._model = SentenceTransformer(
                self.settings.rag_embedding_model,
                local_files_only=offline,
            )
        return self._model

    def _gemini_embeddings(self, texts: list[str], task_type: str | None):
        import numpy as np

        if not self.settings.gemini_api_key:
            raise RuntimeError("GEMINI_API_KEY is not configured.")
        if self._gemini_client is None:
            from app.services.gemini_client import shared_client

            self._gemini_client = shared_client(self.settings.gemini_api_key)

        model = self.settings.rag_gemini_embedding_model
        dimensions = self.settings.rag_gemini_embedding_dimensions
        keys = [EmbeddingCache.key(model, dimensions, task_type or "", text) for text in texts]
        vectors: list = [self.cache.get(key) for key in keys]
        missing = [index for index, vector in enumerate(vectors) if vector is None]

        config = {"output_dimensionality": dimensions,
                  "http_options": {"timeout": int(self.settings.rag_gemini_embedding_timeout_seconds * 1000)}}
        if task_type:
            config["task_type"] = task_type
        batch_size = self.settings.rag_gemini_embedding_batch
        for start in range(0, len(missing), batch_size):
            batch = missing[start:start + batch_size]
            response = self._gemini_client.models.embed_content(
                model=model, contents=[texts[index] for index in batch], config=config)
            # Some embedding models aggregate several inputs into one vector; that would silently break retrieval.
            if len(response.embeddings) != len(batch):
                raise RuntimeError(f"Expected {len(batch)} embeddings, got {len(response.embeddings)}.")
            for index, embedding in zip(batch, response.embeddings):
                values = list(embedding.values)
                if len(values) != dimensions:
                    raise RuntimeError(f"Expected {dimensions} dimensions, got {len(values)}.")
                vectors[index] = values
                self.cache.put(keys[index], values)

        matrix = np.asarray(vectors, dtype="float32")
        norms = np.linalg.norm(matrix, axis=1, keepdims=True)
        return matrix / np.where(norms == 0, 1.0, norms)

    def _hash_embeddings(self, texts: list[str]):
        if self._hashing_vectorizer is None:
            from sklearn.feature_extraction.text import HashingVectorizer

            self._hashing_vectorizer = HashingVectorizer(
                n_features=HASHING_DIMENSIONS,
                alternate_sign=False,
                norm="l2",
            )

        return self._hashing_vectorizer.transform(texts).toarray().astype("float32")


@lru_cache
def _get_cached_embedding_service() -> EmbeddingService:
    return EmbeddingService(get_settings())


def get_embedding_service() -> EmbeddingService:
    return _get_cached_embedding_service()
