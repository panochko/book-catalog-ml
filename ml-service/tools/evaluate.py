"""Offline evaluation of recommenders on synthetic data.

Run from the ml-service directory: python -m tools.evaluate [--embedder hash|hf] [--users 200] [--k 10]

For each user, the last "positive" book (like or purchase) is held out, recommendations are built
from the preceding history, and the metrics show how high the held-out book ranked in the results.
"""

import argparse
from collections import defaultdict

import numpy as np
from qdrant_client import QdrantClient

from app.config import Settings
from app.embedder import build_embedder
from app.recsys import EVENT_WEIGHTS, recommend
from app.schemas import HistoryItem
from app.store import VectorStore
from tools.synthetic import Event, generate, load_books

POSITIVE = {"like", "purchase"}
HALF_LIFE_DAYS = 30.0


def split(events: list[Event]) -> list[tuple[list[Event], Event]]:
    """(history, held-out event) pairs; users without a suitable held-out book are skipped."""
    by_user: dict[str, list[Event]] = defaultdict(list)
    for event in events:
        by_user[event.user].append(event)
    cases = []
    for user_events in by_user.values():
        positions = [i for i, event in enumerate(user_events) if event.kind in POSITIVE]
        if not positions or positions[-1] < 3:
            continue
        held_out = user_events[positions[-1]]
        history = user_events[: positions[-1]]
        if held_out.book not in {event.book for event in history}:
            cases.append((history, held_out))
    return cases


def popularity_ranking(events: list[Event], held_out: list[Event]) -> list[int]:
    """Books in descending order of total event weight, excluding held-out events."""
    hidden = set(map(id, held_out))
    scores: dict[int, float] = defaultdict(float)
    for event in events:
        if id(event) not in hidden:
            scores[event.book] += EVENT_WEIGHTS[event.kind]
    return sorted(scores, key=lambda book: -scores[book])


def to_history(history: list[Event], now_age: float) -> list[HistoryItem]:
    """Events in the API format; age is measured from the moment of the held-out event."""
    return [HistoryItem(book_id=e.book + 1, event=e.kind, age_days=max(e.age_days - now_age, 0.0)) for e in history]


def metrics(ranked: list[list[int]], targets: list[int], vectors: np.ndarray, catalog_size: int, k: int) -> dict:
    """HitRate@k, NDCG@k, catalog coverage and mean pairwise distance within the results."""
    hits, ndcg, diversity, seen = [], [], [], set()
    for items, target in zip(ranked, targets):
        items = items[:k]
        seen.update(items)
        position = items.index(target) if target in items else None
        hits.append(position is not None)
        ndcg.append(1 / np.log2(position + 2) if position is not None else 0.0)
        if len(items) > 1:
            sims = vectors[items] @ vectors[items].T
            diversity.append(1 - (sims.sum() - len(items)) / (len(items) * (len(items) - 1)))
    return {
        f"HitRate@{k}": np.mean(hits),
        f"NDCG@{k}": np.mean(ndcg),
        "Coverage": len(seen) / catalog_size,
        "Diversity": np.mean(diversity),
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--embedder", choices=["hash", "hf"], default="hash")
    parser.add_argument("--users", type=int, default=1000)
    parser.add_argument("--k", type=int, default=10)
    parser.add_argument("--seed", type=int, default=42)
    args = parser.parse_args()

    books = load_books()
    embedder = build_embedder(Settings(embedder=args.embedder))
    store = VectorStore(QdrantClient(":memory:"), "eval", embedder.dim)
    texts = [". ".join(filter(None, (b["title"], b["author"], b["genre"], b["description"]))) for b in books]
    vectors = embedder.embed_passages(texts)
    store.upsert(list(range(1, len(books) + 1)), vectors, [{"title": b["title"]} for b in books])

    events, _ = generate(books, args.users, args.seed)
    cases = split(events)
    held_out = [target for _, target in cases]
    popular = popularity_ranking(events, held_out)

    rankings = {
        "popularity": [[b for b in popular if b not in {e.book for e in history}] for history, _ in cases],
        "content": [
            [hit.id - 1 for hit in recommend(store, to_history(h, t.age_days), args.k, 0.0, HALF_LIFE_DAYS)]
            for h, t in cases
        ],
        "content+mmr": [
            [hit.id - 1 for hit in recommend(store, to_history(h, t.age_days), args.k, 0.3, HALF_LIFE_DAYS)]
            for h, t in cases
        ],
    }
    targets = [target.book for target in held_out]
    print(f"embedder={args.embedder} users={len(cases)}/{args.users} books={len(books)} k={args.k} seed={args.seed}")
    results = {name: metrics(ranked, targets, vectors, len(books), args.k) for name, ranked in rankings.items()}
    columns = list(next(iter(results.values())))
    print(f"{'model':<14}" + "".join(f"{column:>12}" for column in columns))
    for name, values in results.items():
        print(f"{name:<14}" + "".join(f"{values[column]:>12.3f}" for column in columns))


if __name__ == "__main__":
    main()
