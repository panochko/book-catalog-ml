"""Обёртка над Qdrant: хранение векторов книг и поиск ближайших соседей."""

import time
from collections.abc import Collection, Iterable
from dataclasses import dataclass, field

import numpy as np
from qdrant_client import QdrantClient, models


@dataclass(frozen=True, eq=False)
class Hit:
    """Результат поиска: идентификатор книги, косинусное сходство, поля книги и опционально вектор."""

    id: int
    score: float
    payload: dict = field(default_factory=dict)
    vector: np.ndarray | None = None


def wait_until_ready(client: QdrantClient, attempts: int = 30) -> None:
    """Ждёт, пока сервер Qdrant начнёт отвечать; после последней попытки пробрасывает ошибку."""
    for attempt in range(attempts):
        try:
            client.get_collections()
            return
        except Exception:
            if attempt == attempts - 1:
                raise
            time.sleep(1)


class VectorStore:
    """Коллекция книг в Qdrant с косинусной метрикой; идентификатор точки равен id книги."""

    def __init__(self, client: QdrantClient, collection: str, dim: int) -> None:
        self._client = client
        self._collection = collection
        if not client.collection_exists(collection):
            client.create_collection(
                collection, vectors_config=models.VectorParams(size=dim, distance=models.Distance.COSINE)
            )

    def upsert(self, ids: list[int], vectors: np.ndarray, payloads: list[dict]) -> None:
        """Добавляет или обновляет книги."""
        points = [
            models.PointStruct(id=book_id, vector=vector.tolist(), payload=payload)
            for book_id, vector, payload in zip(ids, vectors, payloads)
        ]
        self._client.upsert(self._collection, points=points, wait=True)

    def delete(self, book_id: int) -> None:
        """Удаляет книгу; отсутствие книги не считается ошибкой."""
        self._client.delete(self._collection, points_selector=models.PointIdsList(points=[book_id]), wait=True)

    def search(
        self, vector: np.ndarray, limit: int, exclude: Collection[int] = (), with_vectors: bool = False
    ) -> list[Hit]:
        """Ближайшие к вектору книги, кроме перечисленных в exclude."""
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
        """Векторы проиндексированных книг; неизвестные идентификаторы пропускаются."""
        ids = list(ids)
        if not ids:
            return {}
        points = self._client.retrieve(self._collection, ids=ids, with_vectors=True, with_payload=False)
        return {point.id: np.asarray(point.vector, dtype=np.float32) for point in points}

    def similar(self, book_id: int, limit: int) -> list[Hit] | None:
        """Книги, похожие на заданную; None, если она не проиндексирована."""
        vector = self.vectors([book_id]).get(book_id)
        return None if vector is None else self.search(vector, limit, exclude=[book_id])

    def count(self) -> int:
        """Число проиндексированных книг."""
        return self._client.count(self._collection).count
