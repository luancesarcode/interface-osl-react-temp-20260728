from __future__ import annotations

import csv
from datetime import datetime, timedelta, timezone
import hashlib
import hmac
from pathlib import Path
import re
import shutil
import sqlite3
import threading
import secrets
from typing import Any
from uuid import uuid4


def utc_now() -> str:
    return datetime.now(timezone.utc).isoformat(timespec="milliseconds")


def utc_after(**delta: float) -> str:
    return (datetime.now(timezone.utc) + timedelta(**delta)).isoformat(timespec="milliseconds")


PBKDF2_ITERATIONS = 310_000
MAX_FAILED_LOGINS = 5
LOCKOUT_MINUTES = 5
OFFLINE_LOGIN_DAYS = 7
MAX_SYNC_ATTEMPTS = 5
ROLES = ("admin", "operator")
USERNAME_PATTERN = re.compile(r"[a-z0-9][a-z0-9._-]{2,31}")
USER_COLUMNS = (
    "username, display_name, role, source, email, active, must_change_password, "
    "last_login_at, created_at, updated_at"
)


class AccountError(ValueError):
    """Violação de regra de conta: mensagem pronta para o operador."""

    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code


def _derive(password: str, salt: bytes, iterations: int) -> str:
    return hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, iterations).hex()


def validate_password(password: str, username: str = "") -> None:
    if not isinstance(password, str) or not 8 <= len(password) <= 128:
        raise AccountError("PASSWORD_POLICY", "A senha deve ter de 8 a 128 caracteres.")
    if not any(c.isalpha() for c in password) or not any(c.isdigit() for c in password):
        raise AccountError("PASSWORD_POLICY", "A senha deve conter letras e números.")
    if username and password.lower() == username.lower():
        raise AccountError("PASSWORD_POLICY", "A senha não pode ser igual ao usuário.")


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

CREATE TABLE IF NOT EXISTS rad_link (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    base_url TEXT NOT NULL,
    account_email TEXT,
    rad_user_id TEXT,
    token_id TEXT,
    token_secret TEXT,
    token_expires_at TEXT,
    linked_at TEXT,
    sync_history INTEGER NOT NULL DEFAULT 0 CHECK (sync_history IN (0, 1)),
    sync_simulated INTEGER NOT NULL DEFAULT 0 CHECK (sync_simulated IN (0, 1)),
    last_sync_at TEXT,
    last_error TEXT,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS reading_sync (
    reading_id TEXT PRIMARY KEY,
    rad_record_id TEXT,
    synced_at TEXT,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error TEXT,
    updated_at TEXT NOT NULL,
    FOREIGN KEY (reading_id) REFERENCES readings(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_readings_time ON readings(time DESC);
CREATE INDEX IF NOT EXISTS idx_readings_dosimeter ON readings(dosimeter_id);
CREATE INDEX IF NOT EXISTS idx_readings_reader ON readings(reader_id);
CREATE INDEX IF NOT EXISTS idx_readings_status ON readings(status);
"""


class Database:
    def __init__(self, path: Path, *, default_simulated: bool = True):
        self.path = path
        self.default_simulated = default_simulated
        # Usuário da sessão atual, gravado na auditoria; definido pelo AuthManager.
        self.actor: str | None = None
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
            self._migrate_v3()

    def _columns(self, table: str) -> set[str]:
        return {row["name"] for row in self.connection.execute(f"PRAGMA table_info({table})")}

    def _migrate_v3(self) -> None:
        """Contas com papéis, bloqueio por tentativas, login RAD e autoria das leituras."""
        applied = self.connection.execute(
            "SELECT 1 FROM schema_migrations WHERE version = 3"
        ).fetchone()
        user_columns = self._columns("users")
        for name, ddl in (
            ("display_name", "TEXT"),
            ("role", "TEXT NOT NULL DEFAULT 'operator'"),
            ("source", "TEXT NOT NULL DEFAULT 'local'"),
            ("email", "TEXT"),
            ("rad_user_id", "TEXT"),
            ("failed_attempts", "INTEGER NOT NULL DEFAULT 0"),
            ("locked_until", "TEXT"),
            ("last_login_at", "TEXT"),
            ("offline_valid_until", "TEXT"),
        ):
            if name not in user_columns:
                self.connection.execute(f"ALTER TABLE users ADD COLUMN {name} {ddl}")
        if "operator" not in self._columns("readings"):
            self.connection.execute("ALTER TABLE readings ADD COLUMN operator TEXT")
        rad_link_columns = self._columns("rad_link")
        for name, ddl in (
            ("linked_at", "TEXT"),
            ("sync_history", "INTEGER NOT NULL DEFAULT 0"),
        ):
            if name not in rad_link_columns:
                self.connection.execute(f"ALTER TABLE rad_link ADD COLUMN {name} {ddl}")
        if "actor" not in self._columns("audit_log"):
            self.connection.execute("ALTER TABLE audit_log ADD COLUMN actor TEXT")
        if not applied:
            # A conta histórica "admin" passa a ser explicitamente administradora.
            self.connection.execute(
                "UPDATE users SET role = 'admin', display_name = COALESCE(display_name, 'Administrador') "
                "WHERE username = 'admin'"
            )
            self.connection.execute(
                "INSERT INTO schema_migrations(version, applied_at) VALUES(3, ?)",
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
            initial_dosimeters = [
                ("1000002345", 1.0234, 0.9871),
                ("1000002346", 0.9642, 1.0155),
                ("0080019824", 1.0, 1.0),
            ]
            for dosimeter_id, ecc_hp10, ecc_hp007 in initial_dosimeters:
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
                self.connection.execute(
                    """
                    INSERT INTO users(
                        username, password_hash, salt, iterations, active,
                        must_change_password, display_name, role, source, created_at, updated_at
                    ) VALUES('admin', ?, ?, ?, 1, 1, 'Administrador', 'admin', 'local', ?, ?)
                    """,
                    (_derive("rad3001", salt, PBKDF2_ITERATIONS), salt.hex(), PBKDF2_ITERATIONS, now, now),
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
            "operator",
            "created_at",
        ]
        payload = {
            **value,
            "id": reading_id,
            "time": value.get("time") or created_at,
            "simulated": int(bool(value.get("simulated", self.default_simulated))),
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
                (
                    identifier,
                    utc_now(),
                    reader_id,
                    outcome,
                    values_json,
                    int(self.default_simulated),
                ),
            )
        return identifier

    # ------------------------------------------------------------------ contas

    def _check_password(self, row: sqlite3.Row | None, password: str, *, offline: bool = False) -> tuple[bool, bool, bool]:
        """Confere a senha com bloqueio após 5 falhas seguidas.

        Retorna (login válido, conta bloqueada, senha correta mas conta desativada).
        """
        # Executa uma derivação também para usuário ausente, reduzindo diferença
        # de tempo observável sem registrar a senha.
        salt = bytes.fromhex(row["salt"]) if row else b"\0" * 16
        iterations = int(row["iterations"]) if row else PBKDF2_ITERATIONS
        expected = row["password_hash"] if row else "0" * 64
        actual = _derive(password, salt, iterations)
        now = utc_now()
        locked = bool(row and row["locked_until"] and row["locked_until"] > now)
        usable = bool(row and (not offline or (row["offline_valid_until"] or "") > now))
        matches = usable and not locked and hmac.compare_digest(actual, expected)
        if row is None:
            return False, False, False
        valid = matches and bool(row["active"])
        username = row["username"]
        with self._lock, self.connection:
            if valid:
                self.connection.execute(
                    "UPDATE users SET failed_attempts = 0, locked_until = NULL, last_login_at = ? WHERE username = ?",
                    (now, username),
                )
            elif not locked and not matches:
                attempts = int(row["failed_attempts"] or 0) + 1
                lock_until = utc_after(minutes=LOCKOUT_MINUTES) if attempts >= MAX_FAILED_LOGINS else None
                self.connection.execute(
                    "UPDATE users SET failed_attempts = ?, locked_until = ? WHERE username = ?",
                    (0 if lock_until else attempts, lock_until, username),
                )
                if lock_until:
                    self._audit("account_locked", "user", username, None)
                    locked = True
        return valid, locked, matches and not valid

    def authenticate(self, username: str, password: str) -> dict[str, Any]:
        """Login de conta local. Após 5 falhas seguidas a conta fica bloqueada por 5 minutos."""
        normalized = username.strip().lower()
        with self._lock:
            row = self.connection.execute(
                "SELECT * FROM users WHERE username = ? AND source = 'local'",
                (normalized,),
            ).fetchone()
        valid, locked, disabled = self._check_password(row, password)
        self.audit("login_success" if valid else "login_failure", "user", normalized or None,
                   "locked" if locked else "disabled" if disabled else None)
        if not valid:
            result: dict[str, Any] = {"authenticated": False}
            if locked:
                result["locked"] = True
            if disabled:
                result["disabled"] = True
            return result
        user = self.get_user(normalized)
        assert user is not None
        return {
            "authenticated": True,
            "username": user["username"],
            "must_change_password": user["must_change_password"],
            "user": user,
        }

    def authenticate_offline(self, email: str, password: str) -> dict[str, Any]:
        """Login de conta RAD sem rede, válido por 7 dias após o último login online."""
        normalized = email.strip().lower()
        with self._lock:
            row = self.connection.execute(
                "SELECT * FROM users WHERE username = ? AND source = 'rad'", (normalized,)
            ).fetchone()
        valid, locked, disabled = self._check_password(row, password, offline=True)
        self.audit("login_success" if valid else "login_failure", "user", normalized or None, "rad-offline")
        # Com verificador offline válido, uma falha é senha errada, não falta de rede.
        has_verifier = bool(row and row["password_hash"] and (row["offline_valid_until"] or "") > utc_now())
        return {
            "authenticated": valid,
            "locked": locked,
            "disabled": disabled,
            "has_verifier": has_verifier,
            "user": self.get_user(normalized) if valid else None,
        }

    def get_user(self, username: str) -> dict[str, Any] | None:
        with self._lock:
            row = self.connection.execute(
                f"SELECT {USER_COLUMNS} FROM users WHERE username = ?",
                (username.strip().lower(),),
            ).fetchone()
        return self._public_user(dict(row)) if row else None

    def list_users(self) -> list[dict[str, Any]]:
        with self._lock:
            rows = self.connection.execute(
                f"SELECT {USER_COLUMNS} FROM users ORDER BY role, username"
            ).fetchall()
        return [self._public_user(dict(row)) for row in rows]

    def create_user(
        self,
        username: str,
        display_name: str,
        password: str,
        role: str = "operator",
    ) -> dict[str, Any]:
        normalized = username.strip().lower()
        if not USERNAME_PATTERN.fullmatch(normalized):
            raise AccountError(
                "INVALID_USERNAME",
                "O usuário deve ter de 3 a 32 caracteres: letras minúsculas, números, ponto, hífen ou sublinhado.",
            )
        name = self._display_name(display_name)
        if role not in ROLES:
            raise AccountError("INVALID_ROLE", "Perfil inválido.")
        validate_password(password, normalized)
        salt = secrets.token_bytes(16)
        now = utc_now()
        with self._lock, self.connection:
            if self.connection.execute("SELECT 1 FROM users WHERE username = ?", (normalized,)).fetchone():
                raise AccountError("USER_EXISTS", "Já existe um usuário com esse nome.")
            self.connection.execute(
                """
                INSERT INTO users(
                    username, password_hash, salt, iterations, active, must_change_password,
                    display_name, role, source, created_at, updated_at
                ) VALUES(?, ?, ?, ?, 1, 1, ?, ?, 'local', ?, ?)
                """,
                (normalized, _derive(password, salt, PBKDF2_ITERATIONS), salt.hex(),
                 PBKDF2_ITERATIONS, name, role, now, now),
            )
            self._audit("create", "user", normalized, role)
        user = self.get_user(normalized)
        assert user is not None
        return user

    def update_user(self, username: str, changes: dict[str, Any], *, acting_user: str) -> dict[str, Any]:
        normalized = username.strip().lower()
        current = self.get_user(normalized)
        if current is None:
            raise AccountError("USER_NOT_FOUND", "Usuário não encontrado.")
        update: dict[str, Any] = {}
        if "display_name" in changes:
            update["display_name"] = self._display_name(changes["display_name"])
        if "role" in changes:
            if changes["role"] not in ROLES:
                raise AccountError("INVALID_ROLE", "Perfil inválido.")
            update["role"] = changes["role"]
        if "active" in changes:
            update["active"] = int(bool(changes["active"]))
        if not update:
            return current
        removes_admin = current["role"] == "admin" and current["active"] and (
            update.get("role", "admin") != "admin" or update.get("active", 1) == 0
        )
        if normalized == acting_user and (removes_admin or update.get("active", 1) == 0):
            raise AccountError("SELF_LOCKOUT", "Você não pode desativar nem rebaixar a própria conta.")
        update["updated_at"] = utc_now()
        with self._lock, self.connection:
            if removes_admin:
                admins = self.connection.execute(
                    "SELECT COUNT(*) FROM users WHERE role = 'admin' AND active = 1"
                ).fetchone()[0]
                if admins <= 1:
                    raise AccountError("LAST_ADMIN", "É necessário manter pelo menos um administrador ativo.")
            assignments = ", ".join(f"{key} = ?" for key in update)
            self.connection.execute(
                f"UPDATE users SET {assignments} WHERE username = ?",
                (*update.values(), normalized),
            )
            self._audit("update", "user", normalized, ",".join(k for k in update if k != "updated_at"))
        user = self.get_user(normalized)
        assert user is not None
        return user

    def set_password(self, username: str, password: str, *, must_change: bool) -> None:
        """Define a senha de uma conta local (redefinição pelo administrador ou troca pelo usuário)."""
        normalized = username.strip().lower()
        validate_password(password, normalized)
        salt = secrets.token_bytes(16)
        with self._lock, self.connection:
            cursor = self.connection.execute(
                """
                UPDATE users SET password_hash = ?, salt = ?, iterations = ?, must_change_password = ?,
                    failed_attempts = 0, locked_until = NULL, updated_at = ?
                WHERE username = ? AND source = 'local'
                """,
                (_derive(password, salt, PBKDF2_ITERATIONS), salt.hex(), PBKDF2_ITERATIONS,
                 int(must_change), utc_now(), normalized),
            )
            if cursor.rowcount == 0:
                raise AccountError("USER_NOT_FOUND", "Conta local não encontrada.")
            self._audit("password_reset" if must_change else "password_changed", "user", normalized, None)

    def change_password(self, username: str, current: str, new: str) -> None:
        normalized = username.strip().lower()
        with self._lock:
            row = self.connection.execute(
                "SELECT password_hash, salt, iterations FROM users WHERE username = ? AND source = 'local'",
                (normalized,),
            ).fetchone()
        if row is None:
            raise AccountError("USER_NOT_FOUND", "A senha de contas RAD é alterada no console RAD.")
        derived = _derive(current, bytes.fromhex(row["salt"]), int(row["iterations"]))
        if not hmac.compare_digest(derived, row["password_hash"]):
            raise AccountError("WRONG_CURRENT_PASSWORD", "A senha atual não confere.")
        if current == new:
            raise AccountError("PASSWORD_POLICY", "Escolha uma senha diferente da atual.")
        self.set_password(normalized, new, must_change=False)

    def register_rad_user(self, email: str, display_name: str, rad_user_id: str) -> dict[str, Any]:
        """Primeiro acesso de uma conta RAD: fica inativa até um administrador desta estação liberar."""
        normalized = email.strip().lower()
        now = utc_now()
        name = (display_name or normalized).strip()[:100] or normalized
        with self._lock, self.connection:
            self.connection.execute(
                """
                INSERT INTO users(
                    username, password_hash, salt, iterations, active, must_change_password,
                    display_name, role, source, email, rad_user_id, created_at, updated_at
                ) VALUES(?, '', '', ?, 0, 0, ?, 'operator', 'rad', ?, ?, ?, ?)
                """,
                (normalized, PBKDF2_ITERATIONS, name, normalized, rad_user_id, now, now),
            )
            self._audit("create", "user", normalized, "rad-pending")
        user = self.get_user(normalized)
        assert user is not None
        return user

    def refresh_rad_user(self, email: str, display_name: str, rad_user_id: str, password: str) -> dict[str, Any]:
        """Login online de conta RAD liberada: atualiza dados e o verificador do acesso offline.

        O perfil (admin/operador) é definido apenas pelo administrador desta estação.
        """
        normalized = email.strip().lower()
        salt = secrets.token_bytes(16)
        now = utc_now()
        name = (display_name or normalized).strip()[:100] or normalized
        with self._lock, self.connection:
            self.connection.execute(
                """
                UPDATE users SET password_hash = ?, salt = ?, iterations = ?, display_name = ?,
                    rad_user_id = ?, last_login_at = ?, offline_valid_until = ?, failed_attempts = 0,
                    locked_until = NULL, updated_at = ?
                WHERE username = ? AND source = 'rad' AND active = 1
                """,
                (_derive(password, salt, PBKDF2_ITERATIONS), salt.hex(), PBKDF2_ITERATIONS, name,
                 rad_user_id, now, utc_after(days=OFFLINE_LOGIN_DAYS), now, normalized),
            )
            self._audit("login_success", "user", normalized, "rad")
        user = self.get_user(normalized)
        assert user is not None
        return user

    @staticmethod
    def _display_name(value: Any) -> str:
        name = str(value or "").strip()
        if not 2 <= len(name) <= 100 or any(ord(c) < 32 for c in name):
            raise AccountError("INVALID_NAME", "O nome deve ter entre 2 e 100 caracteres.")
        return name

    @staticmethod
    def _public_user(row: dict[str, Any]) -> dict[str, Any]:
        row["active"] = bool(row["active"])
        row["must_change_password"] = bool(row["must_change_password"])
        row["display_name"] = row.get("display_name") or row["username"]
        return row

    # ------------------------------------------------------ integração RAD

    def rad_link(self) -> dict[str, Any] | None:
        with self._lock:
            row = self.connection.execute("SELECT * FROM rad_link WHERE id = 1").fetchone()
        return dict(row) if row else None

    def save_rad_link(self, values: dict[str, Any]) -> dict[str, Any]:
        allowed = {
            "base_url", "account_email", "rad_user_id", "token_id", "token_secret",
            "token_expires_at", "linked_at", "sync_history", "sync_simulated",
            "last_sync_at", "last_error",
        }
        update = {key: value for key, value in values.items() if key in allowed}
        update["updated_at"] = utc_now()
        with self._lock, self.connection:
            if self.connection.execute("SELECT 1 FROM rad_link WHERE id = 1").fetchone():
                assignments = ", ".join(f"{key} = ?" for key in update)
                self.connection.execute(f"UPDATE rad_link SET {assignments} WHERE id = 1", tuple(update.values()))
            else:
                update.setdefault("base_url", "")
                columns = ", ".join(["id", *update])
                placeholders = ", ".join("?" for _ in range(len(update) + 1))
                self.connection.execute(
                    f"INSERT INTO rad_link({columns}) VALUES({placeholders})", (1, *update.values())
                )
            if "token_id" in values:
                self._audit("link" if values.get("token_id") else "unlink", "rad_link",
                            values.get("account_email"), None)
        link = self.rad_link()
        assert link is not None
        return link

    _SYNC_SCOPE = """
        FROM readings r LEFT JOIN reading_sync s ON s.reading_id = r.id
        WHERE (:simulated = 1 OR r.simulated = 0) AND (:since IS NULL OR r.time >= :since)
    """

    def pending_sync(self, *, include_simulated: bool, since: str | None, limit: int = 50) -> list[dict[str, Any]]:
        """Leituras ainda não enviadas; as que falharam várias vezes deixam de bloquear a fila."""
        with self._lock:
            rows = self.connection.execute(
                f"""
                SELECT r.* {self._SYNC_SCOPE}
                    AND s.rad_record_id IS NULL AND COALESCE(s.attempts, 0) < :max_attempts
                ORDER BY COALESCE(s.attempts, 0), r.time LIMIT :limit
                """,
                {"simulated": int(include_simulated), "since": since,
                 "max_attempts": MAX_SYNC_ATTEMPTS, "limit": limit},
            ).fetchall()
        return [self._normalize_row(dict(row)) for row in rows]

    def mark_synced(self, reading_id: str, rad_record_id: str) -> None:
        now = utc_now()
        with self._lock, self.connection:
            self.connection.execute(
                """
                INSERT INTO reading_sync(reading_id, rad_record_id, synced_at, attempts, last_error, updated_at)
                VALUES(?, ?, ?, 1, NULL, ?)
                ON CONFLICT(reading_id) DO UPDATE SET rad_record_id = excluded.rad_record_id,
                    synced_at = excluded.synced_at, attempts = attempts + 1, last_error = NULL,
                    updated_at = excluded.updated_at
                """,
                (reading_id, rad_record_id, now, now),
            )

    def mark_sync_failed(self, reading_id: str, error: str) -> None:
        now = utc_now()
        with self._lock, self.connection:
            self.connection.execute(
                """
                INSERT INTO reading_sync(reading_id, attempts, last_error, updated_at) VALUES(?, 1, ?, ?)
                ON CONFLICT(reading_id) DO UPDATE SET attempts = attempts + 1,
                    last_error = excluded.last_error, updated_at = excluded.updated_at
                """,
                (reading_id, error[:300], now),
            )

    def sync_counts(self, *, include_simulated: bool, since: str | None) -> dict[str, int]:
        with self._lock:
            row = self.connection.execute(
                f"""
                SELECT
                    COUNT(*) FILTER (WHERE s.rad_record_id IS NOT NULL) AS synced,
                    COUNT(*) FILTER (WHERE s.rad_record_id IS NULL
                                     AND COALESCE(s.attempts, 0) < :max_attempts) AS pending,
                    COUNT(*) FILTER (WHERE s.rad_record_id IS NULL
                                     AND COALESCE(s.attempts, 0) >= :max_attempts) AS failed
                {self._SYNC_SCOPE}
                """,
                {"simulated": int(include_simulated), "since": since, "max_attempts": MAX_SYNC_ATTEMPTS},
            ).fetchone()
        return {"synced": int(row["synced"]), "pending": int(row["pending"]), "failed": int(row["failed"])}

    def retry_failed_sync(self) -> None:
        """Devolve à fila as leituras que esgotaram as tentativas de envio."""
        with self._lock, self.connection:
            self.connection.execute(
                "UPDATE reading_sync SET attempts = 0, updated_at = ? WHERE rad_record_id IS NULL",
                (utc_now(),),
            )

    def audit(self, action: str, entity: str, entity_id: str | None, detail: str | None) -> None:
        with self._lock, self.connection:
            self._audit(action, entity, entity_id, detail)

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

    def reset_environment(self) -> Path:
        stamp = datetime.now().strftime("%Y%m%d_%H%M%S")
        backup = self.path.with_name(f"{self.path.stem}.before-reset-{stamp}.sqlite3")
        with self._lock:
            self.connection.commit()
            shutil.copy2(self.path, backup)
            self.connection.execute("DELETE FROM readings")
            self.connection.execute("DELETE FROM autotests")
            self.connection.execute("DELETE FROM audit_log")
            self.connection.commit()
        return backup

    def _audit(
        self,
        action: str,
        entity: str,
        entity_id: str | None,
        detail: str | None,
    ) -> None:
        self.connection.execute(
            "INSERT INTO audit_log(time, action, entity, entity_id, detail, actor) VALUES(?, ?, ?, ?, ?, ?)",
            (utc_now(), action, entity, entity_id, detail, self.actor),
        )

    @staticmethod
    def _normalize_row(row: dict[str, Any]) -> dict[str, Any]:
        for field in ("active", "simulated"):
            if field in row:
                row[field] = bool(row[field])
        return row
