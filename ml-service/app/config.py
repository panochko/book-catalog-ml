"""ML service settings from environment variables."""

from functools import lru_cache
from typing import Literal

from pydantic_settings import BaseSettings


class Settings(BaseSettings):
    """Service parameters; each field is read from the environment variable of the same name."""

    qdrant_url: str | None = None
    qdrant_collection: str = "books"
    embedder: Literal["hf", "hash"] = "hf"
    embedding_model: str = "intfloat/multilingual-e5-small"
    openai_api_key: str | None = None
    openai_base_url: str | None = None
    llm_model: str = "gpt-4o-mini"
    rag_top_k: int = 5
    rag_min_score: float = 0.0
    history_half_life_days: float = 30.0


@lru_cache
def get_settings() -> Settings:
    """Returns the single settings instance."""
    return Settings()
