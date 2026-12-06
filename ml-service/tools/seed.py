"""Заполняет запущенный сервис демо-данными: каталог из data/books.json и синтетические события пользователей.

Запуск из каталога ml-service: python -m tools.seed [--api http://localhost:8080] [--users 200] [--simulate-ab]

Флаг --simulate-ab имитирует поведение пользователей на рекомендациях по заданной модели вкуса (клик по книге
любимого жанра вероятнее). Это симуляция для проверки отчёта эксперимента, а не результат реального A/B-теста.
"""

import argparse
import json
import random
import sys
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone

from tools.synthetic import generate, load_books

CLICK_PROBABILITY = {True: 0.35, False: 0.05}
RECOMMENDATIONS_PER_USER = 5


def call(api: str, method: str, path: str, body: dict | None = None):
    """JSON-запрос к API; пустой ответ возвращается как None."""
    request = urllib.request.Request(
        api + path,
        method=method,
        headers={"Content-Type": "application/json"},
        data=None if body is None else json.dumps(body).encode(),
    )
    with urllib.request.urlopen(request, timeout=120) as response:
        raw = response.read()
    return json.loads(raw) if raw else None


def iso(moment: datetime) -> str:
    """Момент времени в формате ISO-8601 UTC, который принимает API."""
    return moment.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def create_books(api: str, books: list[dict]) -> list[int]:
    """Создаёт книги и возвращает их идентификаторы в порядке каталога."""
    ids = []
    for index, book in enumerate(books):
        payload = {
            "title": book["title"],
            "author": book["author"],
            "genre": book["genre"],
            "description": book["description"],
            "publicationYear": book["year"],
            "price": 350 + index * 37 % 900,
            "stock": 3 + index * 7 % 25,
        }
        ids.append(call(api, "POST", "/api/books", payload)["id"])
    return ids


def import_events(api: str, events: list, ids: list[int]) -> None:
    """Загружает события с исторической датой."""
    now = datetime.now(timezone.utc)
    for event in events:
        occurred = now - timedelta(days=event.age_days, minutes=1)
        body = {"userId": event.user, "bookId": ids[event.book], "type": event.kind.upper(), "occurredAt": iso(occurred)}
        call(api, "POST", "/api/interactions", body)


def simulate_ab(api: str, favorites: dict[str, list[str]], seed: int) -> None:
    """Запрашивает рекомендации у каждого пользователя и имитирует не более одного клика по ним."""
    rng = random.Random(seed)
    for user, genres in favorites.items():
        response = call(api, "GET", f"/api/recommendations?userId={user}&limit={RECOMMENDATIONS_PER_USER}")
        if response["variant"] is None:
            continue
        for item in response["items"]:
            if rng.random() < CLICK_PROBABILITY[item["book"]["genre"] in genres]:
                body = {
                    "userId": user,
                    "bookId": item["book"]["id"],
                    "type": "VIEW",
                    "source": "RECOMMENDATION",
                    "variant": response["variant"],
                }
                call(api, "POST", "/api/interactions", body)
                break


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--api", default="http://localhost:8080")
    parser.add_argument("--users", type=int, default=200)
    parser.add_argument("--seed", type=int, default=42)
    parser.add_argument("--simulate-ab", action="store_true")
    args = parser.parse_args()

    try:
        if call(args.api, "GET", "/api/books?size=1")["page"]["totalElements"]:
            sys.exit("Каталог не пуст: демо-данные загружаются только в пустую базу")
        books = load_books()
        ids = create_books(args.api, books)
        events, favorites = generate(books, args.users, args.seed)
        import_events(args.api, events, ids)
        print(f"Загружено: книг {len(ids)}, событий {len(events)}, пользователей {len(favorites)}")
        try:
            print("В индекс отправлено:", call(args.api, "POST", "/api/admin/reindex")["indexed"])
        except urllib.error.HTTPError as error:
            print(f"Индексация не удалась (HTTP {error.code}): запусти ML-сервис и повтори POST /api/admin/reindex")
        if args.simulate_ab:
            simulate_ab(args.api, favorites, args.seed)
            print("Симуляция A/B выполнена: GET /api/experiments/recommendations")
    except urllib.error.URLError as error:
        sys.exit(f"API недоступно по адресу {args.api}: {error.reason}")


if __name__ == "__main__":
    main()
