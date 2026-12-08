from functools import lru_cache
from typing import Literal

from pydantic import Field, field_validator, model_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    gemini_api_key: str | None = Field(default=None, alias="GEMINI_API_KEY")
    gemini_model: str = Field(default="gemini-2.5-flash", alias="GEMINI_MODEL")
    rag_embedding_model: str = Field(
        default="sentence-transformers/all-MiniLM-L6-v2",
        alias="RAG_EMBEDDING_MODEL",
    )
    # local (default): sentence-transformers on this machine. gemini: Gemini embedding API, no local model in memory
    # (use on small servers such as Render's free 512 MB plan).
    rag_embedding_engine: Literal["local", "gemini"] = Field(default="local", alias="RAG_EMBEDDING_ENGINE")
    rag_gemini_embedding_model: str = Field(default="gemini-embedding-001", alias="RAG_GEMINI_EMBEDDING_MODEL")
    rag_gemini_embedding_dimensions: int = Field(default=768, alias="RAG_GEMINI_EMBEDDING_DIMENSIONS", ge=128, le=3072)
    # Per embedding request. Embeddings normally answer in about 1 s; this bounds a hung call (time budget).
    rag_gemini_embedding_timeout_seconds: float = Field(default=10.0, alias="RAG_GEMINI_EMBEDDING_TIMEOUT_SECONDS",
                                                        gt=0, le=60)
    rag_gemini_embedding_batch: int = Field(default=100, alias="RAG_GEMINI_EMBEDDING_BATCH", ge=1, le=100)
    # In-memory LRU of Gemini embedding vectors (about 3 KB each at 768 dimensions). 0 disables the cache.
    rag_embedding_cache_size: int = Field(default=2000, alias="RAG_EMBEDDING_CACHE_SIZE", ge=0, le=100000)
    # Request limits for /rag/query and /insights/summary. Keep equal to the backend's ai.rag.* limits.
    rag_max_documents: int = Field(default=200, alias="RAG_MAX_DOCUMENTS", ge=1, le=2000)
    rag_max_document_chars: int = Field(default=6000, alias="RAG_MAX_DOCUMENT_CHARS", ge=200, le=50000)
    # True keeps today's behaviour: only load a locally cached model. Set false on fresh servers so it downloads once.
    rag_embedding_offline: bool = Field(default=True, alias="RAG_EMBEDDING_OFFLINE")
    rag_top_k: int = Field(default=4, alias="RAG_TOP_K", ge=1, le=12)
    # 0 = one chunk per document (default). >0 splits long documents into chunks of about this many characters.
    rag_chunk_chars: int = Field(default=0, alias="RAG_CHUNK_CHARS", ge=0, le=6000)
    # 0 = no cutoff (default). >0 drops dense matches with a lower cosine score.
    rag_min_score: float = Field(default=0.0, alias="RAG_MIN_SCORE", ge=0.0, le=1.0)
    # Combine dense and keyword (BM25) ranking with reciprocal rank fusion. Helps exact medicine names.
    rag_hybrid: bool = Field(default=False, alias="RAG_HYBRID")
    # 0 = off (default). >0 adds up to this many chunks from the same visit as a retrieved chunk (a visit's
    # diagnosis and its prescription are separate documents; a question about one usually needs the other).
    rag_linked_chunks: int = Field(default=0, alias="RAG_LINKED_CHUNKS", ge=0, le=12)
    gemini_timeout_seconds: float = Field(default=8.0, alias="GEMINI_TIMEOUT_SECONDS", gt=0, le=60)
    # Extra attempts after a timeout, rate limit (429) or server error (5xx). Gemini latency is erratic: a slow call
    # often succeeds quickly on a second try. 0 (default) keeps local behaviour; Render sets 2. Worst case wait is
    # (1 + retries) x GEMINI_TIMEOUT_SECONDS + retries x GEMINI_RETRY_BACKOFF_MAX_SECONDS.
    gemini_retries: int = Field(default=0, alias="GEMINI_RETRIES", ge=0, le=3)
    # Wait before retrying a rate-limited (429) call when the provider gives no retry-after hint.
    gemini_retry_backoff_seconds: float = Field(default=2.0, alias="GEMINI_RETRY_BACKOFF_SECONDS", ge=0, le=30)
    # Upper bound for any wait before a retry, including a provider retry-after hint. Counts in the time budget.
    gemini_retry_backoff_max_seconds: float = Field(default=10.0, alias="GEMINI_RETRY_BACKOFF_MAX_SECONDS", ge=0, le=60)
    # Concurrent Gemini calls per process. Extra calls wait for a slot within their own time budget.
    gemini_max_concurrency: int = Field(default=4, alias="GEMINI_MAX_CONCURRENCY", ge=1, le=64)
    # Image (prescription OCR) and audio (voice) calls upload media and take longer than text calls. Unset = use
    # GEMINI_TIMEOUT_SECONDS / GEMINI_RETRIES. Lets text calls use a short timeout (a stuck call is retried sooner)
    # without cutting off slower media calls.
    gemini_media_timeout_seconds: float | None = Field(default=None, alias="GEMINI_MEDIA_TIMEOUT_SECONDS", gt=0, le=120)
    gemini_media_retries: int | None = Field(default=None, alias="GEMINI_MEDIA_RETRIES", ge=0, le=3)
    # tesseract (default, local OCR then Gemini text structuring), gemini (Gemini reads the image), auto (gemini, then tesseract).
    prescription_ocr_engine: Literal["tesseract", "gemini", "auto"] = Field(default="tesseract", alias="PRESCRIPTION_OCR_ENGINE")
    # Upload limits. Keep equal to the backend's ai.ocr.max-image-bytes and ai.voice.max-audio-bytes.
    ocr_max_image_bytes: int = Field(default=5 * 1024 * 1024, alias="OCR_MAX_IMAGE_BYTES", ge=1024, le=50 * 1024 * 1024)
    voice_max_audio_bytes: int = Field(default=15 * 1024 * 1024, alias="VOICE_MAX_AUDIO_BYTES", ge=1024, le=100 * 1024 * 1024)
    # Tesseract language packs, e.g. "eng+hin+mar". Falls back to "eng" if a pack is missing.
    ocr_tesseract_langs: str = Field(default="eng", alias="OCR_TESSERACT_LANGS")
    # local (default): faster-whisper on this machine. gemini: Gemini transcribes the audio, no local model in memory.
    voice_engine: Literal["local", "gemini"] = Field(default="local", alias="VOICE_ENGINE")
    voice_model: str = Field(default="base", alias="VOICE_MODEL")
    voice_device: str = Field(default="cpu", alias="VOICE_DEVICE")
    voice_compute_type: str = Field(default="int8", alias="VOICE_COMPUTE_TYPE")
    # Prime Whisper with common symptom words in the chosen language. Off by default.
    voice_initial_prompt_enabled: bool = Field(default=False, alias="VOICE_INITIAL_PROMPT_ENABLED")
    # No-show scoring: a logistic regression is trained once this many labelled rows with both outcomes exist;
    # below that a transparent heuristic is used. Defaults reproduce the original constants.
    no_show_min_training_rows: int = Field(default=50, alias="NO_SHOW_MIN_TRAINING_ROWS", ge=10, le=100000)
    no_show_high_threshold: float = Field(default=0.6, alias="NO_SHOW_HIGH_THRESHOLD", gt=0, lt=1)
    no_show_medium_threshold: float = Field(default=0.3, alias="NO_SHOW_MEDIUM_THRESHOLD", gt=0, lt=1)
    no_show_base_risk: float = Field(default=0.1, alias="NO_SHOW_BASE_RISK", ge=0, le=1)
    no_show_prior_no_show_weight: float = Field(default=0.5, alias="NO_SHOW_PRIOR_NO_SHOW_WEIGHT", ge=0, le=1)
    no_show_prior_cancel_weight: float = Field(default=0.2, alias="NO_SHOW_PRIOR_CANCEL_WEIGHT", ge=0, le=1)
    no_show_long_lead_days: int = Field(default=14, alias="NO_SHOW_LONG_LEAD_DAYS", ge=1, le=365)
    no_show_long_lead_weight: float = Field(default=0.1, alias="NO_SHOW_LONG_LEAD_WEIGHT", ge=0, le=1)
    no_show_first_visit_weight: float = Field(default=0.1, alias="NO_SHOW_FIRST_VISIT_WEIGHT", ge=0, le=1)
    no_show_max_risk: float = Field(default=0.95, alias="NO_SHOW_MAX_RISK", gt=0, le=1)
    log_level: Literal["DEBUG", "INFO", "WARNING", "ERROR"] = Field(default="INFO", alias="LOG_LEVEL")
    # Reported by /status. Render sets RENDER_GIT_COMMIT automatically.
    git_commit: str = Field(default="", alias="RENDER_GIT_COMMIT")
    # Shared secret the Spring backend sends in X-AI-Service-Key. Empty keeps the service open (local development).
    ai_service_shared_secret: str = Field(default="", alias="AI_SERVICE_SHARED_SECRET")
    ai_service_expose_docs: bool = Field(default=True, alias="AI_SERVICE_EXPOSE_DOCS")

    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")

    @field_validator("gemini_media_timeout_seconds", "gemini_media_retries", mode="before")
    @classmethod
    def blank_means_unset(cls, value):
        # "GEMINI_MEDIA_TIMEOUT_SECONDS=" (as in .env.example) means "use the text setting".
        return None if isinstance(value, str) and not value.strip() else value

    @model_validator(mode="after")
    def _check_consistency(self):
        if self.no_show_medium_threshold >= self.no_show_high_threshold:
            raise ValueError("NO_SHOW_MEDIUM_THRESHOLD must be lower than NO_SHOW_HIGH_THRESHOLD.")
        return self

    def media_timeout_seconds(self) -> float:
        return self.gemini_media_timeout_seconds or self.gemini_timeout_seconds

    def media_retries(self) -> int:
        return self.gemini_retries if self.gemini_media_retries is None else self.gemini_media_retries

    def missing_key_features(self) -> list[str]:
        """Features that fall back because GEMINI_API_KEY is missing (logged once at startup)."""
        if self.gemini_api_key:
            return []
        features = ["triage", "record Q&A answers", "clinical notes", "follow-up", "explain", "summary"]
        if self.rag_embedding_engine == "gemini":
            features.append("record search embeddings")
        if self.voice_engine == "gemini":
            features.append("voice transcription")
        if self.prescription_ocr_engine != "tesseract":
            features.append("prescription OCR")
        return features


def format_megabytes(size_bytes: int) -> str:
    """Human size for limit messages: 5242880 -> '5 MB', 1572864 -> '1.5 MB'."""
    megabytes = size_bytes / (1024 * 1024)
    return f"{megabytes:g} MB" if megabytes >= 1 else f"{size_bytes // 1024} KB"


@lru_cache
def get_settings() -> Settings:
    return Settings()
