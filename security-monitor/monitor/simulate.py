"""Labeled traffic: normal clients and five attack scenarios.

By default writes a synthetic log. With --url, sends requests only to a local test bench.
"""
import argparse
import json
import random
import sys
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone
from urllib.parse import quote, urlsplit


def normal(rng):
    for client in range(30):
        for _ in range(rng.randint(3, 25)):
            path, query = rng.choice([("/api/books", "page=0&size=20"), ("/api/books", "author=" + quote("Толстой")),
                                      (f"/api/books/{rng.randint(1, 50)}", "")])
            status = 404 if rng.random() < 0.03 else 200
            yield f"10.0.0.{client + 1}", path, query, status, rng.uniform(0, 300)


def attacks():
    payloads = {
        "203.0.113.1": [("/api/books", "author=" + quote("' OR '1"), 200)],
        "203.0.113.2": [("/api/books", "title=" + quote("../../etc/passwd"), 200)],
        "203.0.113.3": [(p, "", 404) for p in ("/.env", "/.git/config", "/wp-login.php")],
        "203.0.113.4": [(f"/api/books/{i}", "", 404 if i > 50 else 200) for i in range(1, 101)],
        "203.0.113.5": [("/api/books", "page=0", 200)] * 300,
    }
    for ip, requests in payloads.items():
        for i, (path, query, status) in enumerate(requests):
            yield ip, path, query, status, 100 + i * 40 / len(requests)


ATTACKERS = {f"203.0.113.{i}" for i in range(1, 6)}


def events(seed, with_attacks):
    rng = random.Random(seed)
    start = datetime(2026, 12, 1, 12, tzinfo=timezone.utc)
    rows = list(normal(rng)) + (list(attacks()) if with_attacks else [])
    for ip, path, query, status, offset in sorted(rows, key=lambda r: r[4]):
        yield dict(ts=(start + timedelta(seconds=offset)).isoformat(), ip=ip, method="GET", path=path,
                   query=query, status=status, duration_ms=rng.randint(1, 80), user_agent="sim")


def send(base):
    if urlsplit(base).hostname not in {"localhost", "127.0.0.1"}:
        sys.exit("the simulator only works with a local test bench")
    for _, path, query, _, _ in attacks():
        try:
            urllib.request.urlopen(f"{base}{quote(path)}?{query}", timeout=5).close()
        except urllib.error.HTTPError:
            pass


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--url")
    p.add_argument("--normal-only", action="store_true")
    p.add_argument("--seed", type=int, default=1)
    args = p.parse_args()
    if args.url:
        send(args.url)
    else:
        for event in events(args.seed, not args.normal_only):
            print(json.dumps(event, ensure_ascii=False))


if __name__ == "__main__":
    main()
