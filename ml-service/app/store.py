"""Wrapper over Qdrant: storing book vectors and nearest-neighbor search."""

import time
from collections.abc import Collection, Iterable
from dataclasses import dataclass, field

import numpy as np
from qdrant_client import QdrantClient, models


@dataclass(frozen=True, eq=False)
class Hit:
    """Search result: book identifier, cosine similarity, book fields and optionally the vector."""

    id: int
    score: float
    payload: dict = field(default_factory=dict)
    vector: np.ndarray | None = None


def wait_until_ready(client: QdrantClient, attempts: int = 30) -> None:
    """Waits until the Qdrant server starts responding; re-raises the error after the last attempt."""
    for attempt in range(attempts):
        try:
            client.get_collections()
            return
        except Exception:
            if attempt == attempts - 1:
                raise
            time.sleep(1)


class VectorStore:
    """Book collection in Qdrant with the cosine metric; the point identifier equals the book id."""

    def __init__(self, client: QdrantClient, collection: str, dim: int) -> None:
        self._client = client
        self._collection = collection
        if not client.collection_exists(collection):
            client.create_collection(
                collection, vectors_config=models.VectorParams(size=dim, distance=models.Distance.COSINE)
            )

    def upsert(self, ids: list[int], vectors: np.ndarray, payloads: list[dict]) -> None:
        """Adds or updates books."""
        points = [
            models.PointStruct(id=book_id, vector=vector.tolist(), payload=payload)
            for book_id, vector, payload in zip(ids, vectors, payloads)
        ]
        self._client.upsert(self._collection, points=points, wait=True)

    def delete(self, book_id: int) -> None:
        """Deletes a book; a missing book is not an error."""
        self._client.delete(self._collection, points_selector=models.PointIdsList(points=[book_id]), wait=True)

    def search(
        self, vector: np.ndarray, limit: int, exclude: Collection[int] = (), with_vectors: bool = False
    ) -> list[Hit]:
        """Books nearest to the vector, except those listed in exclude."""
        query_filter = models.Filter(must_not=[models.HasIdCondition(has_id=list(exclude))]) if exclude else None
        response = self._client.query_points(
            self._collection,
            query=vector.tolist(),
            query_filter=query_filter,
            limit=limit,
            with_payload=True,
            with_vectors=with_vectors,
        )
        return [
            Hit(
                id=point.id,
                score=point.score,
                payload=point.payload or {},
                vector=np.asarray(point.vector, dtype=np.float32) if with_vectors else None,
            )
            for point in response.points
        ]

    def vectors(self, ids: Iterable[int]) -> dict[int, np.ndarray]:
        """Vectors of indexed books; unknown identifiers are skipped."""
        ids = list(ids)
        if not ids:
            return {}
        points = self._client.retrieve(self._collection, ids=ids, with_vectors=True, with_payload=False)
        return {point.id: np.asarray(point.vector, dtype=np.float32) for point in points}

    def similar(self, book_id: int, limit: int) -> list[Hit] | None:
        """Books similar to the given one; None if it is not indexed."""
        vector = self.vectors([book_id]).get(book_id)
        return None if vector is None else self.search(vector, limit, exclude=[book_id])

    def count(self) -> int:
        """Number of indexed books."""
        return self._client.count(self._collection).count
