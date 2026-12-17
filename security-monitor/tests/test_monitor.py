import json

import pytest

from monitor.__main__ import Tail, cycle
from monitor.detect import AnomalyModel, detect, load_rules, parse
from monitor.simulate import ATTACKERS, events, send
from monitor.store import AlertStore

RULES = load_rules()


def traffic(seed=1, with_attacks=True):
    return parse(json.dumps(e) for e in events(seed, with_attacks))


@pytest.mark.parametrize("seed", [1, 2, 3, 4, 5])
def test_rules_flag_attackers_only(seed):
    assert {a["ip"] for a in detect(traffic(seed), RULES)} == ATTACKERS


def test_every_scenario_has_its_rule():
    found = {(a["ip"][-1], a["rule"]) for a in detect(traffic(), RULES)}
    assert {("1", "sqli"), ("2", "traversal"), ("3", "probe"), ("4", "enumeration"), ("5", "flood")} <= found


def test_broken_lines_are_skipped():
    assert parse(["{", "null", "[]", '{"ts": 1}']).empty


def test_anomaly_model_flags_scanning_clients():
    model = AnomalyModel(traffic(7, with_attacks=False))
    assert {"203.0.113.3", "203.0.113.4"} <= {a["ip"] for a in model.detect(traffic())}


def test_no_duplicate_alerts_and_close(tmp_path):
    store = AlertStore(f"sqlite:///{tmp_path}/a.db")
    found = detect(traffic(), RULES)
    assert len(store.save(found)) == len(found)
    assert store.save(found) == []
    first = store.list()[0]["id"]
    assert store.close(first) and not store.close(10_000)


def test_tail_waits_for_full_line_and_cycle_alerts(tmp_path):
    log = tmp_path / "access.jsonl"
    store = AlertStore(f"sqlite:///{tmp_path}/a.db")
    tail = Tail(str(log))
    lines = [json.dumps(e) for e in events(1, True)]
    log.write_text("\n".join(lines[:-1]) + "\n" + lines[-1][:10])
    buffer, new = cycle(tail, parse([]), RULES, store)
    assert len(buffer) == len(lines) - 1 and new
    with log.open("a") as f:
        f.write(lines[-1][10:] + "\n")
    buffer, _ = cycle(tail, buffer, RULES, store)
    assert len(buffer) == len(lines)


def test_simulator_refuses_remote_hosts():
    with pytest.raises(SystemExit):
        send("http://example.com")
