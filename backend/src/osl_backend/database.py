from __future__ import annotations

import csv
from datetime import datetime, timezone
import hashlib
import hmac
from pathlib import Path
import shutil
import sqlite3
import threading
import secrets
from typing import Any
from uuid import uuid4


def utc_now() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="milliseconds")


SCHEMA = """
CREATE TABLE IF NOT EXISTS schema_migrations (
    version INTEGER PRIMARY KEY,
    applied_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS readers (
    id TEXT PRIMARY KEY,
    rcf REAL NOT NULL CHECK (rcf > 0),
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
    begin_date TEXT NOT NULL,
    end_date TEXT NOT NULL,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS dosimeters (
    id TEXT PRIMARY KEY,
    ecc_hp10 REAL NOT NULL CHECK (ecc_hp10 > 0),
    ecc_hp007 REAL NOT NULL CHECK (ecc_hp007 > 0),
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
    begin_date TEXT NOT NULL,
    end_date TEXT NOT NULL,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS readings (
    id TEXT PRIMARY KEY,
    cycle_id TEXT NOT NULL UNIQUE,
    time TEXT NOT NULL,
    dosimeter_id TEXT NOT NULL,
    reader_id TEXT NOT NULL,
    mode TEXT NOT NULL,
    hp10_counts INTEGER NOT NULL CHECK (hp10_counts >= 0),
    hp007_counts INTEGER NOT NULL CHECK (hp007_counts >= 0),
    reread_hp10_counts INTEGER,
    reread_hp007_counts INTEGER,
    hp10_msv REAL NOT NULL CHECK (hp10_msv >= 0),
    hp007_msv REAL NOT NULL CHECK (hp007_msv >= 0),
    baseline_hp10_counts INTEGER NOT NULL CHECK (baseline_hp10_counts >= 0),
    baseline_hp007_counts INTEGER NOT NULL CHECK (baseline_hp007_counts >= 0),
    ecc_hp10 REAL NOT NULL CHECK (ecc_hp10 > 0),
    ecc_hp007 REAL NOT NULL CHECK (ecc_hp007 > 0),
    reader_rcf REAL NOT NULL CHECK (reader_rcf > 0),
    status TEXT NOT NULL CHECK (status IN ('Ready to Use', 'Need to Erase')),
    simulated INTEGER NOT NULL DEFAULT 0 CHECK (simulated IN (0, 1)),
    created_at TEXT NOT NULL,
    FOREIGN KEY (dosimeter_id) REFERENCES dosimeters(id),
    FOREIGN KEY (reader_id) REFERENCES readers(id)
);

CREATE TABLE IF NOT EXISTS settings (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    mode TEXT NOT NULL,
    preset_name TEXT NOT NULL,
    pmt_gain INTEGER NOT NULL,
    read_time_ms INTEGER NOT NULL,
    read_led_power INTEGER NOT NULL,
    erase_time_ms INTEGER NOT NULL,
    erase_led_power INTEGER NOT NULL,
    baseline_hp10_counts INTEGER NOT NULL,
    baseline_hp007_counts INTEGER NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS autotests (
    id TEXT PRIMARY KEY,
    time TEXT NOT NULL,
    reader_id TEXT,
    outcome TEXT NOT NULL,
    values_json TEXT NOT NULL,
    simulated INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS users (
    username TEXT PRIMARY KEY,
    password_hash TEXT NOT NULL,
    salt TEXT NOT NULL,
    iterations INTEGER NOT NULL,
    active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
    must_change_password INTEGER NOT NULL DEFAULT 1 CHECK (must_change_password IN (0, 1)),
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS audit_log (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    time TEXT NOT NULL,
    action TEXT NOT NULL,
    entity TEXT NOT NULL,
    entity_id TEXT,
    detail TEXT
);

CREATE INDEX IF NOT EXISTS idx_readings_time ON readings(time DESC);
CREATE INDEX IF NOT EXISTS idx_readings_dosimeter ON readings(dosimeter_id);
CREATE INDEX IF NOT EXISTS idx_readings_reader ON readings(reader_id);
CREATE INDEX IF NOT EXISTS idx_readings_status ON readings(status);
"""


class Database:
    def __init__(self, path: Path, *, demo: bool):
        self.path = path
        self.demo = demo
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self.connection = sqlite3.connect(path, check_same_thread=False)
        self.connection.row_factory = sqlite3.Row
        self.connection.execute("PRAGMA foreign_keys = ON")
        self.connection.execute("PRAGMA journal_mode = WAL")
        self.connection.execute("PRAGMA synchronous = NORMAL")
        self._lock = threading.RLock()
        self._migrate()
        self._seed()

    def close(self) -> None:
        with self._lock:
            self.connection.close()

    def _migrate(self) -> None:
        with self._lock, self.connection:
            self.connection.executescript(SCHEMA)
            self.connection.execute(
                "INSERT OR IGNORE INTO schema_migrations(version, applied_at) VALUES(1, ?)",
                (utc_now(),),
            )
            self.connection.execute(
                "INSERT OR IGNORE INTO schema_migrations(version, applied_at) VALUES(2, ?)",
                (utc_now(),),
            )

    def _seed(self) -> None:
        now = utc_now()
        with self._lock, self.connection:
            self.connection.execute(
                """
                INSERT OR IGNORE INTO settings(
                    id, mode, preset_name, pmt_gain, read_time_ms, read_led_power,
                    erase_time_ms, erase_led_power, baseline_hp10_counts,
                    baseline_hp007_counts, updated_at
                ) VALUES(1, 'automatic', 'Padrão OSL', 4, 3000, 4, 5000, 4, 2000, 2000, ?)
                """,
                (now,),
            )
            self.connection.execute(
                """
                INSERT OR IGNORE INTO readers(
                    id, rcf, active, begin_date, end_date, created_at, updated_at
                ) VALUES('3001A01', 0.0000168, 1, '2025-01-01', '2035-12-31', ?, ?)
                """,
                (now, now),
            )
            demo_dosimeters = [
                ("1000002345", 1.0234, 0.9871),
                ("1000002346", 0.9642, 1.0155),
                ("0080019824", 1.0, 1.0),
            ]
            for dosimeter_id, ecc_hp10, ecc_hp007 in demo_dosimeters:
                self.connection.execute(
                    """
                    INSERT OR IGNORE INTO dosimeters(
                        id, ecc_hp10, ecc_hp007, active, begin_date, end_date, created_at, updated_at
                    ) VALUES(?, ?, ?, 1, '2025-01-01', '2035-12-31', ?, ?)
                    """,
                    (dosimeter_id, ecc_hp10, ecc_hp007, now, now),
                )
            user = self.connection.execute(
                "SELECT username FROM users WHERE username = 'admin'"
            ).fetchone()
            if user is None:
                salt = secrets.token_bytes(16)
                iterations = 310_000
                password = "demo3001" if self.demo else "rad3001"
                digest = hashlib.pbkdf2_hmac(
                    "sha256",
                    password.encode("utf-8"),
                    salt,
                    iterations,
                )
                self.connection.execute(
                    """
                    INSERT INTO users(
                        username, password_hash, salt, iterations, active,
                        must_change_password, created_at, updated_at
                    ) VALUES('admin', ?, ?, ?, 1, 1, ?, ?)
                    """,
                    (digest.hex(), salt.hex(), iterations, now, now),
                )

    def settings(self) -> dict[str, Any]:
        with self._lock:
            row = self.connection.execute("SELECT * FROM settings WHERE id = 1").fetchone()
        assert row is not None
        return dict(row)

    def update_settings(self, values: dict[str, Any]) -> dict[str, Any]:
        allowed = {
            "mode",
            "preset_name",
            "pmt_gain",
            "read_time_ms",
            "read_led_power",
            "erase_time_ms",
            "erase_led_power",
            "baseline_hp10_counts",
            "baseline_hp007_counts",
        }
        update = {key: value for key, value in values.items() if key in allowed}
        if not update:
            return self.settings()
        update["updated_at"] = utc_now()
        assignments = ", ".join(f"{key} = ?" for key in update)
        with self._lock, self.connection:
            self.connection.execute(
                f"UPDATE settings SET {assignments} WHERE id = 1",
                tuple(update.values()),
            )
            self._audit("update", "settings", "1", ",".join(update))
        return self.settings()

    def get_reader(self, reader_id: str) -> dict[str, Any]:
        with self._lock:
            row = self.connection.execute(
                "SELECT * FROM readers WHERE id = ?",
                (reader_id,),
            ).fetchone()
            if row is None:
                row = self.connection.execute(
                    "SELECT * FROM readers WHERE active = 1 ORDER BY id LIMIT 1"
                ).fetchone()
        if row is None:
            raise LookupError("nenhuma leitora cadastrada")
        return self._normalize_row(dict(row))

    def get_dosimeter(self, dosimeter_id: str) -> dict[str, Any]:
        with self._lock:
            row = self.connection.execute(
                "SELECT * FROM dosimeters WHERE id = ?",
                (dosimeter_id,),
            ).fetchone()
        if row is None:
            raise LookupError(f"dosímetro não cadastrado: {dosimeter_id}")
        return self._normalize_row(dict(row))

    def save_reading(self, value: dict[str, Any]) -> dict[str, Any]:
        reading_id = str(value.get("id") or uuid4())
        created_at = utc_now()
        columns = [
            "id",
            "cycle_id",
            "time",
            "dosimeter_id",
            "reader_id",
            "mode",
            "hp10_counts",
            "hp007_counts",
            "reread_hp10_counts",
            "reread_hp007_counts",
            "hp10_msv",
            "hp007_msv",
            "baseline_hp10_counts",
            "baseline_hp007_counts",
            "ecc_hp10",
            "ecc_hp007",
            "reader_rcf",
            "status",
            "simulated",
            "created_at",
        ]
        payload = {
            **value,
            "id": reading_id,
            "time": value.get("time") or created_at,
            "simulated": int(bool(value.get("simulated", self.demo))),
            "created_at": created_at,
        }
        placeholders = ", ".join("?" for _ in columns)
        with self._lock, self.connection:
            self.connection.execute(
                f"INSERT INTO readings({', '.join(columns)}) VALUES({placeholders})",
                tuple(payload.get(column) for column in columns),
            )
            self._audit("create", "reading", reading_id, payload["cycle_id"])
        return self.get_record("readings", reading_id)

    def save_autotest(
        self,
        reader_id: str | None,
        outcome: str,
        values_json: str,
    ) -> str:
        identifier = str(uuid4())
        with self._lock, self.connection:
            self.connection.execute(
                """
                INSERT INTO autotests(id, time, reader_id, outcome, values_json, simulated)
                VALUES(?, ?, ?, ?, ?, ?)
                """,
                (identifier, utc_now(), reader_id, outcome, values_json, int(self.demo)),
            )
        return identifier

    def authenticate(self, username: str, password: str) -> dict[str, Any]:
        normalized = username.strip().lower()
        with self._lock:
            row = self.connection.execute(
                """
                SELECT username, password_hash, salt, iterations, active, must_change_password
                FROM users WHERE username = ?
                """,
                (normalized,),
            ).fetchone()
        # Executa uma derivação também para usuário ausente, reduzindo diferença
        # de tempo observável sem registrar a senha.
        salt = bytes.fromhex(row["salt"]) if row else b"\0" * 16
        iterations = int(row["iterations"]) if row else 310_000
        expected = row["password_hash"] if row else "0" * 64
        actual = hashlib.pbkdf2_hmac(
            "sha256",
            password.encode("utf-8"),
            salt,
            iterations,
        ).hex()
        valid = bool(row and row["active"] and hmac.compare_digest(actual, expected))
        with self._lock, self.connection:
            self._audit(
                "login_success" if valid else "login_failure",
                "user",
                normalized or None,
                None,
            )
        if not valid:
            return {"authenticated": False}
        return {
            "authenticated": True,
            "username": row["username"],
            "must_change_password": bool(row["must_change_password"]),
        }

    def query(
        self,
        dataset: str,
        *,
        search: str = "",
        limit: int = 500,
        offset: int = 0,
    ) -> dict[str, Any]:
        limit = max(1, min(int(limit), 2000))
        offset = max(0, int(offset))
        term = f"%{search.strip()}%"
        if dataset in {"readings", "background"}:
            where = "WHERE dosimeter_id LIKE ?"
            params: list[Any] = [term]
            if dataset == "background":
                where += " AND status = 'Ready to Use'"
            query = f"SELECT * FROM readings {where} ORDER BY time DESC LIMIT ? OFFSET ?"
            count_query = f"SELECT COUNT(*) FROM readings {where}"
        elif dataset == "dosimeters":
            query = "SELECT * FROM dosimeters WHERE id LIKE ? ORDER BY id LIMIT ? OFFSET ?"
            count_query = "SELECT COUNT(*) FROM dosimeters WHERE id LIKE ?"
            params = [term]
        elif dataset == "readers":
            query = "SELECT * FROM readers WHERE id LIKE ? ORDER BY id LIMIT ? OFFSET ?"
            count_query = "SELECT COUNT(*) FROM readers WHERE id LIKE ?"
            params = [term]
        elif dataset == "autotests":
            query = "SELECT * FROM autotests WHERE COALESCE(reader_id, '') LIKE ? ORDER BY time DESC LIMIT ? OFFSET ?"
            count_query = "SELECT COUNT(*) FROM autotests WHERE COALESCE(reader_id, '') LIKE ?"
            params = [term]
        else:
            raise ValueError(f"dataset inválido: {dataset}")
        with self._lock:
            rows = self.connection.execute(query, (*params, limit, offset)).fetchall()
            total = self.connection.execute(count_query, tuple(params)).fetchone()[0]
        return {
            "items": [self._normalize_row(dict(row)) for row in rows],
            "total": total,
            "limit": limit,
            "offset": offset,
        }

    def get_record(self, dataset: str, identifier: str) -> dict[str, Any]:
        table = {
            "readings": "readings",
            "dosimeters": "dosimeters",
            "readers": "readers",
        }.get(dataset)
        if table is None:
            raise ValueError(f"dataset inválido: {dataset}")
        with self._lock:
            row = self.connection.execute(
                f"SELECT * FROM {table} WHERE id = ?",
                (identifier,),
            ).fetchone()
        if row is None:
            raise LookupError(f"registro não encontrado: {identifier}")
        return self._normalize_row(dict(row))

    def create_record(self, dataset: str, value: dict[str, Any]) -> dict[str, Any]:
        now = utc_now()
        if dataset == "dosimeters":
            identifier = str(value["id"]).strip()
            if not identifier:
                raise ValueError("ID do dosímetro é obrigatório")
            with self._lock, self.connection:
                self.connection.execute(
                    """
                    INSERT INTO dosimeters(
                        id, ecc_hp10, ecc_hp007, active, begin_date, end_date, created_at, updated_at
                    ) VALUES(?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        identifier,
                        float(value["ecc_hp10"]),
                        float(value["ecc_hp007"]),
                        int(bool(value.get("active", True))),
                        value["begin_date"],
                        value["end_date"],
                        now,
                        now,
                    ),
                )
                self._audit("create", dataset, identifier, None)
        elif dataset == "readers":
            identifier = str(value["id"]).strip()
            if not identifier:
                raise ValueError("ID da leitora é obrigatório")
            with self._lock, self.connection:
                self.connection.execute(
                    """
                    INSERT INTO readers(id, rcf, active, begin_date, end_date, created_at, updated_at)
                    VALUES(?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        identifier,
                        float(value["rcf"]),
                        int(bool(value.get("active", True))),
                        value["begin_date"],
                        value["end_date"],
                        now,
                        now,
                    ),
                )
                self._audit("create", dataset, identifier, None)
        else:
            raise ValueError("somente leitores e dosímetros podem ser criados manualmente")
        return self.get_record(dataset, identifier)

    def update_record(
        self,
        dataset: str,
        identifier: str,
        value: dict[str, Any],
    ) -> dict[str, Any]:
        if dataset == "dosimeters":
            allowed = {"ecc_hp10", "ecc_hp007", "active", "begin_date", "end_date"}
        elif dataset == "readers":
            allowed = {"rcf", "active", "begin_date", "end_date"}
        else:
            raise ValueError("dataset não editável")
        update = {key: value for key, value in value.items() if key in allowed}
        if "active" in update:
            update["active"] = int(bool(update["active"]))
        update["updated_at"] = utc_now()
        assignments = ", ".join(f"{key} = ?" for key in update)
        with self._lock, self.connection:
            cursor = self.connection.execute(
                f"UPDATE {dataset} SET {assignments} WHERE id = ?",
                (*update.values(), identifier),
            )
            if cursor.rowcount == 0:
                raise LookupError(f"registro não encontrado: {identifier}")
            self._audit("update", dataset, identifier, ",".join(update))
        return self.get_record(dataset, identifier)

    def delete_record(self, dataset: str, identifier: str) -> dict[str, bool]:
        if dataset not in {"dosimeters", "readers"}:
            raise ValueError("dataset não excluível")
        with self._lock, self.connection:
            cursor = self.connection.execute(
                f"DELETE FROM {dataset} WHERE id = ?",
                (identifier,),
            )
            if cursor.rowcount == 0:
                raise LookupError(f"registro não encontrado: {identifier}")
            self._audit("delete", dataset, identifier, None)
        return {"deleted": True}

    def backup(self, destination_dir: Path) -> Path:
        destination_dir.mkdir(parents=True, exist_ok=True)
        stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
        destination = destination_dir / f"{self.path.stem}_{stamp}.sqlite3"
        with self._lock:
            target = sqlite3.connect(destination)
            try:
                self.connection.backup(target)
            finally:
                target.close()
        return destination

    def export_csv(self, dataset: str, destination_dir: Path) -> Path:
        destination_dir.mkdir(parents=True, exist_ok=True)
        stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
        destination = destination_dir / f"{dataset}_{stamp}.csv"
        result = self.query(dataset, limit=2000)
        rows = result["items"]
        with destination.open("w", newline="", encoding="utf-8-sig") as stream:
            if rows:
                writer = csv.DictWriter(stream, fieldnames=list(rows[0]))
                writer.writeheader()
                writer.writerows(rows)
        return destination

    def reset_demo(self) -> None:
        if not self.demo:
            raise PermissionError("reset disponível somente no banco de demonstração")
        backup = self.path.with_suffix(".before-reset.sqlite3")
        with self._lock:
            self.connection.commit()
            shutil.copy2(self.path, backup)
            self.connection.execute("DELETE FROM readings")
            self.connection.execute("DELETE FROM autotests")
            self.connection.execute("DELETE FROM audit_log")
            self.connection.commit()

    def _audit(
        self,
        action: str,
        entity: str,
        entity_id: str | None,
        detail: str | None,
    ) -> None:
        self.connection.execute(
            "INSERT INTO audit_log(time, action, entity, entity_id, detail) VALUES(?, ?, ?, ?, ?)",
            (utc_now(), action, entity, entity_id, detail),
        )

    @staticmethod
    def _normalize_row(row: dict[str, Any]) -> dict[str, Any]:
        for field in ("active", "simulated"):
            if field in row:
                row[field] = bool(row[field])
        return row
