"""Рекомендации: профиль пользователя из истории событий и MMR-переранжирование."""

from dataclasses import replace

import numpy as np

from app.schemas import HistoryItem
from app.store import Hit, VectorStore

EVENT_WEIGHTS = {"view": 1.0, "like": 3.0, "purchase": 5.0}
MIN_CANDIDATES = 30
CANDIDATE_FACTOR = 5


def event_weight(event: str, age_days: float, half_life_days: float) -> float:
    """Вес события: базовый вес по типу, который убывает вдвое каждые half_life_days."""
    return EVENT_WEIGHTS[event] * 0.5 ** (age_days / half_life_days)


def user_profile(
    history: list[HistoryItem], vectors: dict[int, np.ndarray], half_life_days: float
) -> np.ndarray | None:
    """Нормированная взвешенная сумма векторов книг из истории; None, если ни одной нет в индексе."""
    weighted = [
        event_weight(item.event, item.age_days, half_life_days) * vectors[item.book_id]
        for item in history
        if item.book_id in vectors
    ]
    if not weighted:
        return None
    profile = np.sum(weighted, axis=0)
    return profile / np.linalg.norm(profile)


def mmr(candidates: list[Hit], profile: np.ndarray, limit: int, relevance_weight: float) -> list[Hit]:
    """Maximal Marginal Relevance: жадно выбирает книги, балансируя близость к профилю и непохожесть на уже выбранные.

    relevance_weight=1 даёт обычное ранжирование по сходству; чем меньше, тем разнообразнее выдача.
    В результате score равен косинусному сходству с профилем.
    """
    matrix = np.stack([candidate.vector for candidate in candidates])
    relevance = matrix @ profile
    selected: list[int] = []
    remaining = list(range(len(candidates)))
    while remaining and len(selected) < limit:
        redundancy = (matrix[remaining] @ matrix[selected].T).max(axis=1) if selected else 0.0
        scores = relevance_weight * relevance[remaining] - (1 - relevance_weight) * redundancy
        best = remaining[int(np.argmax(scores))]
        selected.append(best)
        remaining.remove(best)
    return [replace(candidates[i], score=float(relevance[i])) for i in selected]


def recommend(
    store: VectorStore, history: list[HistoryItem], limit: int, diversity: float, half_life_days: float
) -> list[Hit]:
    """Персональные рекомендации; пустой список, если по истории нельзя построить профиль."""
    profile = user_profile(history, store.vectors({item.book_id for item in history}), half_life_days)
    if profile is None:
        return []
    seen = {item.book_id for item in history}
    candidates = store.search(profile, max(limit * CANDIDATE_FACTOR, MIN_CANDIDATES), exclude=seen, with_vectors=True)
    return mmr(candidates, profile, limit, 1 - diversity) if candidates else []
