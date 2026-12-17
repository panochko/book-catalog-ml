"""python -m monitor watch logs/access.jsonl  |  list  |  close ID"""
import argparse
import os
import time
from datetime import timedelta

import pandas as pd

from .detect import AnomalyModel, detect, load_rules, parse
from .store import AlertStore

BUFFER = timedelta(minutes=10)


class Tail:
    """Отдаёт только новые полные строки и переживает ротацию файла."""

    def __init__(self, path):
        self.path, self.offset, self.inode = path, 0, None

    def read(self):
        try:
            stat = os.stat(self.path)
        except FileNotFoundError:
            return []
        if stat.st_ino != self.inode or stat.st_size < self.offset:
            self.inode, self.offset = stat.st_ino, 0
        with open(self.path, "rb") as f:
            f.seek(self.offset)
            data = f.read()
        complete = data[:data.rfind(b"\n") + 1]
        self.offset += len(complete)
        return complete.decode("utf-8", errors="replace").splitlines()


def cycle(tail, buffer, rules, store, model=None):
    fresh = parse(tail.read())
    if fresh.empty:
        return buffer, []
    buffer = fresh if buffer.empty else pd.concat([buffer, fresh], ignore_index=True)
    buffer = buffer[buffer["ts"] >= buffer["ts"].max() - BUFFER].sort_values("ts", kind="stable")
    found = detect(buffer, rules) + (model.detect(buffer) if model else [])
    return buffer, store.save(found)


def main(argv=None):
    p = argparse.ArgumentParser(prog="monitor")
    p.add_argument("--db", default=os.getenv("ALERTS_DB", "sqlite:///alerts.db"))
    sub = p.add_subparsers(dest="command", required=True)
    w = sub.add_parser("watch")
    w.add_argument("logfile")
    w.add_argument("--baseline", help="журнал обычного трафика для модели аномалий")
    w.add_argument("--once", action="store_true")
    sub.add_parser("list")
    sub.add_parser("close").add_argument("id", type=int)
    args = p.parse_args(argv)
    store = AlertStore(args.db)

    if args.command == "list":
        for a in store.list():
            print(f"#{a['id']} [{a['status']}] {a['severity']:6} {a['rule']:12} {a['ip']:15} "
                  f"events={a['events']} {a['mitre']}")
    elif args.command == "close":
        raise SystemExit(0 if store.close(args.id) else "алерт не найден")
    else:
        model = None
        if args.baseline:
            with open(args.baseline, encoding="utf-8") as f:
                model = AnomalyModel(parse(f))
        rules, tail, buffer = load_rules(), Tail(args.logfile), parse([])
        while True:
            buffer, new = cycle(tail, buffer, rules, store, model)
            for a in new:
                print(f"ALERT {a['severity']} {a['rule']} ip={a['ip']} events={a['events']}", flush=True)
            if args.once:
                break
            time.sleep(5)


if __name__ == "__main__":
    main()
