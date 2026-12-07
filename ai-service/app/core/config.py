from functools import lru_cache
from typing import Literal

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    gemini_api_key: str | None = Field(default=None, alias="GEMINI_API_KEY")
    gemini_model: str = Field(default="gemini-3.7-flash", alias="GEMINI_MODEL")
    rag_embedding_model: str = Field(
        default="sentence-transformers/all-MiniLM-L6-v2",
        alias="RAG_EMBEDDING_MODEL",
    )
    # True keeps today's behaviour: only load a locally cached model. Set false on fresh servers so it downloads once.
    rag_embedding_offline: bool = Field(default=True, alias="RAG_EMBEDDING_OFFLINE")
    rag_top_k: int = Field(default=4, alias="RAG_TOP_K", ge=1, le=12)
    # 0 = one chunk per document (default). >0 splits long documents into chunks of about this many characters.
    rag_chunk_chars: int = Field(default=0, alias="RAG_CHUNK_CHARS", ge=0, le=6000)
    # 0 = no cutoff (default). >0 drops dense matches with a lower cosine score.
    rag_min_score: float = Field(default=0.0, alias="RAG_MIN_SCORE", ge=0.0, le=1.0)
    # Combine dense and keyword (BM25) ranking with reciprocal rank fusion. Helps exact medicine names.
    rag_hybrid: bool = Field(default=False, alias="RAG_HYBRID")
    gemini_timeout_seconds: float = Field(default=8.0, alias="GEMINI_TIMEOUT_SECONDS", gt=0, le=60)
    # tesseract (default, local OCR then Gemini text structuring), gemini (Gemini reads the image), auto (gemini, then tesseract).
    prescription_ocr_engine: Literal["tesseract", "gemini", "auto"] = Field(default="tesseract", alias="PRESCRIPTION_OCR_ENGINE")
    # Tesseract language packs, e.g. "eng+hin+mar". Falls back to "eng" if a pack is missing.
    ocr_tesseract_langs: str = Field(default="eng", alias="OCR_TESSERACT_LANGS")
    voice_model: str = Field(default="base", alias="VOICE_MODEL")
    voice_device: str = Field(default="cpu", alias="VOICE_DEVICE")
    voice_compute_type: str = Field(default="int8", alias="VOICE_COMPUTE_TYPE")
    # Prime Whisper with common symptom words in the chosen language. Off by default.
    voice_initial_prompt_enabled: bool = Field(default=False, alias="VOICE_INITIAL_PROMPT_ENABLED")
    # Shared secret the Spring backend sends in X-AI-Service-Key. Empty keeps the service open (local development).
    ai_service_shared_secret: str = Field(default="", alias="AI_SERVICE_SHARED_SECRET")
    ai_service_expose_docs: bool = Field(default=True, alias="AI_SERVICE_EXPOSE_DOCS")

    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")


@lru_cache
def get_settings() -> Settings:
    return Settings()
