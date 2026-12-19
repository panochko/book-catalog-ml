"""Embedding models: Hugging Face for production and a deterministic hashing one for tests."""

import re
import zlib
from typing import Protocol

import numpy as np

from app.config import Settings

TOKEN = re.compile(r"\w+")


class Embedder(Protocol):
    """Turns texts into L2-normalized vectors of a single dimension."""

    dim: int

    def embed_passages(self, texts: list[str]) -> np.ndarray:
        """Document embeddings, a (len(texts), dim) matrix."""

    def embed_query(self, text: str) -> np.ndarray:
        """Search query embedding, a (dim,) vector."""


class HashEmbedder:
    """Model-free embedder: signed hashing of words and character trigrams.

    Captures lexical similarity (including different forms of a word), but not meaning.
    Used for tests, CI and running without downloading weights.
    """

    def __init__(self, dim: int = 384) -> None:
        self.dim = dim

    def embed_passages(self, texts: list[str]) -> np.ndarray:
        vectors = [self._vector(text) for text in texts]
        return np.asarray(vectors, dtype=np.float32).reshape(len(texts), self.dim)

    def embed_query(self, text: str) -> np.ndarray:
        return self._vector(text)

    def _vector(self, text: str) -> np.ndarray:
        vector = np.zeros(self.dim, dtype=np.float32)
        for token in filter(lambda t: len(t) > 2, TOKEN.findall(text.lower())):
            padded = f"<{token}>"
            features = [(token, 2.0)] + [(padded[i:i + 3], 1.0) for i in range(len(padded) - 2)]
            for feature, weight in features:
                digest = zlib.crc32(feature.encode())
                vector[digest % self.dim] += weight if (digest >> 16) & 1 else -weight
        norm = np.linalg.norm(vector)
        return vector / norm if norm else vector


class HfEmbedder:
    """Embedder based on sentence-transformers.

    For e5 family models, the "query: " and "passage: " prefixes are added to queries and documents.
    """

    def __init__(self, model_name: str) -> None:
        from sentence_transformers import SentenceTransformer

        self._model = SentenceTransformer(model_name)
        self.dim = self._model.get_sentence_embedding_dimension()
        self._e5 = "e5" in model_name.lower()

    def embed_passages(self, texts: list[str]) -> np.ndarray:
        return self._encode(texts, "passage: ")

    def embed_query(self, text: str) -> np.ndarray:
        return self._encode([text], "query: ")[0]

    def _encode(self, texts: list[str], prefix: str) -> np.ndarray:
        prepared = [prefix + text for text in texts] if self._e5 else texts
        return self._model.encode(prepared, normalize_embeddings=True, batch_size=32).astype(np.float32)


def build_embedder(settings: Settings) -> Embedder:
    """Creates the embedder selected in the settings."""
    return HashEmbedder() if settings.embedder == "hash" else HfEmbedder(settings.embedding_model)
