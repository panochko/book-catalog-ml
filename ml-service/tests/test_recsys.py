import numpy as np
import pytest

from app.recsys import event_weight, mmr, recommend, user_profile
from app.schemas import HistoryItem
from app.store import Hit


def item(book_id, event="like", age_days=0.0) -> HistoryItem:
    return HistoryItem(book_id=book_id, event=event, age_days=age_days)


def unit(*values) -> np.ndarray:
    vector = np.array(values, dtype=np.float32)
    return vector / np.linalg.norm(vector)


def test_weight_halves_every_half_life_and_depends_on_event():
    assert event_weight("like", 30, 30) == pytest.approx(event_weight("like", 0, 30) / 2)
    assert event_weight("purchase", 0, 30) > event_weight("like", 0, 30) > event_weight("view", 0, 30)


def test_profile_is_normalized_and_ignores_unknown_books():
    vectors = {1: unit(1, 0), 2: unit(0, 1)}
    profile = user_profile([item(1), item(2, "view"), item(99)], vectors, 30)
    assert np.isclose(np.linalg.norm(profile), 1.0)
    assert profile[0] > profile[1]


def test_profile_prefers_fresh_events():
    vectors = {1: unit(1, 0), 2: unit(0, 1)}
    profile = user_profile([item(1, age_days=90), item(2, age_days=0)], vectors, 30)
    assert profile[1] > profile[0]


def test_profile_is_none_without_known_books():
    assert user_profile([item(99)], {1: unit(1, 0)}, 30) is None
    assert user_profile([], {}, 30) is None


def candidates() -> list[Hit]:
    return [Hit(i, 0.0, {}, unit(*v)) for i, v in enumerate([(1, 0), (0.995, 0.1), (0.6, 0.8)])]


def test_mmr_without_diversity_keeps_relevance_order():
    assert [h.id for h in mmr(candidates(), unit(1, 0), 2, 1.0)] == [0, 1]


def test_mmr_with_diversity_prefers_dissimilar_item():
    assert [h.id for h in mmr(candidates(), unit(1, 0), 2, 0.3)] == [0, 2]


def test_mmr_scores_are_relevance_to_profile():
    result = mmr(candidates(), unit(1, 0), 3, 0.7)
    assert {h.id: h.score for h in result} == pytest.approx({0: 1.0, 1: 0.995, 2: 0.6}, abs=0.01)


def test_recommend_excludes_history_and_follows_taste(store, books):
    history = [item(1), item(2), item(3)]
    hits = recommend(store, history, 3, 0.0, 30)
    assert {h.id for h in hits}.isdisjoint({1, 2, 3})
    assert [books[h.id - 1]["genre"] for h in hits].count("Программирование") >= 2


def test_recommend_returns_empty_for_cold_start(store):
    assert recommend(store, [], 5, 0.3, 30) == []
    assert recommend(store, [item(9999)], 5, 0.3, 30) == []


def test_recommend_respects_limit(store):
    assert len(recommend(store, [item(7)], 4, 0.3, 30)) == 4
