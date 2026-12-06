"""Генератор синтетических пользователей: у каждого 1–2 любимых жанра, события растянуты по времени."""

import json
import random
from dataclasses import dataclass
from pathlib import Path

BOOKS_FILE = Path(__file__).resolve().parent.parent / "data" / "books.json"
EVENT_KINDS = ("view", "like", "purchase")
EVENT_PROBABILITIES = (0.6, 0.25, 0.15)
FAVORITE_SHARE = 0.8
HISTORY_DAYS = 60


@dataclass(frozen=True)
class Event:
    """Событие пользователя; book — индекс книги в списке каталога, age_days — давность."""

    user: str
    book: int
    kind: str
    age_days: float


def load_books() -> list[dict]:
    """Читает демонстрационный каталог."""
    return json.loads(BOOKS_FILE.read_text(encoding="utf-8"))


def generate(books: list[dict], users: int = 200, seed: int = 42) -> tuple[list[Event], dict[str, list[str]]]:
    """Возвращает события (по пользователям, от старых к новым) и любимые жанры каждого пользователя.

    Книги внутри жанра выбираются с тяжёлым хвостом популярности, поэтому в каталоге есть хиты.
    """
    rng = random.Random(seed)
    by_genre: dict[str, list[int]] = {}
    for index, book in enumerate(books):
        by_genre.setdefault(book["genre"], []).append(index)
    genres = list(by_genre)
    popularity = [rng.paretovariate(1.5) for _ in books]
    events: list[Event] = []
    favorites: dict[str, list[str]] = {}
    for number in range(users):
        user = f"u{number:04d}"
        favorites[user] = rng.sample(genres, rng.randint(1, 2))
        user_events = []
        for _ in range(rng.randint(8, 20)):
            genre = rng.choice(favorites[user]) if rng.random() < FAVORITE_SHARE else rng.choice(genres)
            book = rng.choices(by_genre[genre], weights=[popularity[i] for i in by_genre[genre]])[0]
            kind = rng.choices(EVENT_KINDS, EVENT_PROBABILITIES)[0]
            user_events.append(Event(user, book, kind, rng.uniform(0, HISTORY_DAYS)))
        events.extend(sorted(user_events, key=lambda event: -event.age_days))
    return events, favorites
