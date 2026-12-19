"""Signature and threshold rules plus an anomaly model trained on normal traffic."""
import json
from pathlib import Path
from urllib.parse import unquote_plus

import pandas as pd
import yaml
from sklearn.ensemble import IsolationForest

COLUMNS = ["ts", "ip", "method", "path", "query", "status", "duration_ms", "user_agent"]
RULES_PATH = Path(__file__).with_name("rules.yml")


def load_rules(path=RULES_PATH):
    with open(path, encoding="utf-8") as f:
        return yaml.safe_load(f)


def parse(lines):
    """Broken lines are skipped: the log may be read while it is being written."""
    rows = []
    for line in lines:
        try:
            row = json.loads(line)
            rows.append({c: row[c] for c in COLUMNS})
        except (json.JSONDecodeError, KeyError, TypeError):
            continue
    frame = pd.DataFrame(rows, columns=COLUMNS)
    frame["ts"] = pd.to_datetime(frame["ts"], utc=True, format="ISO8601")
    return frame.sort_values("ts", kind="stable").reset_index(drop=True)


def _alert(rule, ip, group):
    return dict(rule=rule["id"], mitre=rule["mitre"], severity=rule["severity"], ip=ip,
                first_seen=group["ts"].min().to_pydatetime(), last_seen=group["ts"].max().to_pydatetime(),
                events=len(group))


def _peak(group, window):
    return pd.Series(1, index=pd.DatetimeIndex(group["ts"])).rolling(f"{window}s").sum().max()


def _peak_distinct(group, window):
    seen, best, start = {}, 0, 0
    times, paths = list(group["ts"]), list(group["path"])
    for end, path in enumerate(paths):
        seen[path] = seen.get(path, 0) + 1
        while times[end] - times[start] >= pd.Timedelta(seconds=window):
            seen[paths[start]] -= 1
            if not seen[paths[start]]:
                del seen[paths[start]]
            start += 1
        best = max(best, len(seen))
    return best


def detect(events, rules):
    alerts = []
    if events.empty:
        return alerts
    window = rules["window_seconds"]
    target = (events["path"] + "?" + events["query"]).map(unquote_plus)
    path = events["path"].map(unquote_plus)
    for rule in rules["signatures"]:
        where = path if rule["regex"].startswith("^") else target
        hits = events[where.str.contains(rule["regex"], case=False, regex=True)]
        alerts += [_alert(rule, ip, g) for ip, g in hits.groupby("ip")]
    for rule in rules["thresholds"]:
        hits = events
        if "min_status" in rule:
            hits = hits[hits["status"] >= rule["min_status"]]
        if "path_regex" in rule:
            hits = hits[hits["path"].str.contains(rule["path_regex"], regex=True)]
        for ip, group in hits.groupby("ip"):
            if "distinct_paths" in rule:
                fired = _peak_distinct(group, window) >= rule["distinct_paths"]
            else:
                fired = _peak(group, window) >= rule["count"]
            if fired:
                alerts.append(_alert(rule, ip, group))
    return alerts


def features(events):
    span = events.groupby("ip")["ts"].agg(lambda s: max((s.max() - s.min()).total_seconds(), 1))
    table = events.groupby("ip").agg(
        requests=("ts", "size"),
        paths=("path", "nunique"),
        error_share=("status", lambda s: float((s >= 400).mean())),
        write_share=("method", lambda s: float((s != "GET").mean())),
        query_len=("query", lambda s: float(s.str.len().mean())),
    )
    table["rate"] = table["requests"] / span
    return table


class AnomalyModel:
    """The threshold is the worst score among normal clients in the baseline traffic."""

    def __init__(self, baseline):
        table = features(baseline)
        if len(table) < 20:
            raise ValueError("training requires at least 20 distinct IPs")
        self.model = IsolationForest(n_estimators=200, random_state=42).fit(table)
        self.threshold = (-self.model.score_samples(table)).max()

    def detect(self, events):
        if events.empty:
            return []
        table = features(events)
        scores = -self.model.score_samples(table)
        rule = dict(id="anomaly", mitre="-", severity="low")
        return [_alert(rule, ip, events[events["ip"] == ip])
                for ip, score in zip(table.index, scores) if score > self.threshold]
