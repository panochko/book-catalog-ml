"""Recommendations: a user profile from the event history and MMR re-ranking."""

from dataclasses import replace

import numpy as np

from app.schemas import HistoryItem
from app.store import Hit, VectorStore

EVENT_WEIGHTS = {"view": 1.0, "like": 3.0, "purchase": 5.0}
MIN_CANDIDATES = 30
CANDIDATE_FACTOR = 5


def event_weight(event: str, age_days: float, half_life_days: float) -> float:
    """Event weight: a base weight by type that halves every half_life_days."""
    return EVENT_WEIGHTS[event] * 0.5 ** (age_days / half_life_days)


def user_profile(
    history: list[HistoryItem], vectors: dict[int, np.ndarray], half_life_days: float
) -> np.ndarray | None:
    """Normalized weighted sum of the vectors of books in the history; None if none of them is in the index."""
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
    """Maximal Marginal Relevance: greedily picks books, balancing closeness to the profile and dissimilarity to those already picked.

    relevance_weight=1 gives plain ranking by similarity; the lower it is, the more diverse the results.
    The resulting score equals the cosine similarity to the profile.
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
    """Personalized recommendations; an empty list if no profile can be built from the history."""
    profile = user_profile(history, store.vectors({item.book_id for item in history}), half_life_days)
    if profile is None:
        return []
    seen = {item.book_id for item in history}
    candidates = store.search(profile, max(limit * CANDIDATE_FACTOR, MIN_CANDIDATES), exclude=seen, with_vectors=True)
    return mmr(candidates, profile, limit, 1 - diversity) if candidates else []
