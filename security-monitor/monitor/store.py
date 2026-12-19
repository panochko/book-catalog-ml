"""Alerts in the DB. A repeated trigger updates the open alert instead of creating a new one."""
from datetime import timedelta, timezone

from sqlalchemy import Column, DateTime, Integer, MetaData, String, Table, create_engine, insert, select, update

metadata = MetaData()
alerts = Table(
    "security_alerts", metadata,
    Column("id", Integer, primary_key=True),
    Column("rule", String(40), nullable=False),
    Column("mitre", String(10), nullable=False),
    Column("severity", String(10), nullable=False),
    Column("ip", String(64), nullable=False),
    Column("first_seen", DateTime(timezone=True), nullable=False),
    Column("last_seen", DateTime(timezone=True), nullable=False),
    Column("events", Integer, nullable=False),
    Column("status", String(10), nullable=False, default="open"),
)


def _utc(value):
    return value if value.tzinfo else value.replace(tzinfo=timezone.utc)


class AlertStore:
    def __init__(self, url, merge_within=timedelta(minutes=10)):
        self.engine = create_engine(url)
        self.merge_within = merge_within
        metadata.create_all(self.engine)

    def save(self, found):
        """Returns only new alerts."""
        new = []
        with self.engine.begin() as db:
            for a in found:
                last = db.execute(select(alerts).where(alerts.c.rule == a["rule"], alerts.c.ip == a["ip"])
                                  .order_by(alerts.c.last_seen.desc()).limit(1)).mappings().first()
                if last and a["first_seen"] - _utc(last["last_seen"]) <= self.merge_within:
                    db.execute(update(alerts).where(alerts.c.id == last["id"]).values(
                        last_seen=max(_utc(last["last_seen"]), a["last_seen"]),
                        events=max(last["events"], a["events"])))
                else:
                    db.execute(insert(alerts).values(**a, status="open"))
                    new.append(a)
        return new

    def list(self):
        with self.engine.connect() as db:
            return [dict(r) for r in db.execute(select(alerts).order_by(alerts.c.id)).mappings()]

    def close(self, alert_id):
        with self.engine.begin() as db:
            return db.execute(update(alerts).where(alerts.c.id == alert_id).values(status="closed")).rowcount == 1
