"""Fills a running service with demo data: the catalog from data/books.json and synthetic user events.

Run from the ml-service directory: python -m tools.seed [--api http://localhost:8080] [--users 200] [--simulate-ab]

The --simulate-ab flag imitates user behavior on recommendations using a given taste model (a click on a book
of a favorite genre is more likely). This is a simulation for checking the experiment report, not a real A/B test.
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
    """JSON request to the API; an empty response is returned as None."""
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
    """A moment in ISO-8601 UTC format, as accepted by the API."""
    return moment.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def create_books(api: str, books: list[dict]) -> list[int]:
    """Creates books and returns their identifiers in catalog order."""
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
    """Uploads events with historical dates."""
    now = datetime.now(timezone.utc)
    for event in events:
        occurred = now - timedelta(days=event.age_days, minutes=1)
        body = {"userId": event.user, "bookId": ids[event.book], "type": event.kind.upper(), "occurredAt": iso(occurred)}
        call(api, "POST", "/api/interactions", body)


def simulate_ab(api: str, favorites: dict[str, list[str]], seed: int) -> None:
    """Requests recommendations for every user and simulates at most one click on them."""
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
            sys.exit("The catalog is not empty: demo data is only loaded into an empty database")
        books = load_books()
        ids = create_books(args.api, books)
        events, favorites = generate(books, args.users, args.seed)
        import_events(args.api, events, ids)
        print(f"Loaded: {len(ids)} books, {len(events)} events, {len(favorites)} users")
        try:
            print("Sent to the index:", call(args.api, "POST", "/api/admin/reindex")["indexed"])
        except urllib.error.HTTPError as error:
            print(f"Indexing failed (HTTP {error.code}): start the ML service and retry POST /api/admin/reindex")
        if args.simulate_ab:
            simulate_ab(args.api, favorites, args.seed)
            print("A/B simulation done: GET /api/experiments/recommendations")
    except urllib.error.URLError as error:
        sys.exit(f"API is unavailable at {args.api}: {error.reason}")


if __name__ == "__main__":
    main()
