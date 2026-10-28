"""Testes do login, contas, permissões RPC e integração com a API RAD (servidor falso local)."""
from __future__ import annotations

from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
import secrets
import socket
import sqlite3
import subprocess
import sys
import tempfile
import threading
import time
import unittest

ROOT = Path(__file__).resolve().parents[2]
BACKEND_SRC = ROOT / "backend" / "src"
if str(BACKEND_SRC) not in sys.path:
    sys.path.insert(0, str(BACKEND_SRC))

from osl_backend import secret_store
from osl_backend.auth import AuthManager
from osl_backend.database import Database
from osl_backend.rad_api import RadApiClient, normalize_base_url
from osl_backend.service import BackendFault, BackendService


class FakeRadApi:
    """Imita o contrato de api.radinstruments.com.br usado pelo app."""

    def __init__(self) -> None:
        self.users: dict[str, dict] = {}
        self.sessions: dict[str, dict] = {}
        self.tokens: dict[str, dict] = {}
        self.records: list[dict] = []
        self.revoked = False
        self.revoked_ids: list[str] = []
        self.reject_records_with: int | None = None
        self.token_expires_at = "2027-01-25 12:00:00"
        self.delay = 0.0
        self.mfa_code = "123456"
        server = self

        class Handler(BaseHTTPRequestHandler):
            def log_message(self, *_args) -> None:
                pass

            def _send(self, status: int, body: dict | None = None, cookie: str | None = None) -> None:
                payload = json.dumps(body).encode() if body is not None else b""
                self.send_response(status)
                if body is not None:
                    self.send_header("Content-Type", "application/json; charset=utf-8")
                if cookie:
                    self.send_header("Set-Cookie", f"rad_session={cookie}; Path=/; HttpOnly; SameSite=Lax")
                self.send_header("Content-Length", str(len(payload)))
                self.end_headers()
                self.wfile.write(payload)

            def _body(self) -> dict:
                length = int(self.headers.get("Content-Length") or 0)
                return json.loads(self.rfile.read(length) or b"{}")

            def _session(self) -> tuple[str | None, dict | None]:
                cookie = self.headers.get("Cookie", "")
                for part in cookie.split(";"):
                    name, _, value = part.strip().partition("=")
                    if name == "rad_session" and value in server.sessions:
                        return value, server.sessions[value]
                return None, None

            def _error(self, status: int, code: str, message: str) -> None:
                self._send(status, {"error": {"code": code, "message": message, "request_id": "x"}})

            def _snapshot(self, session: dict) -> dict:
                user = server.users.get(session.get("email") or "")
                return {
                    "user": user["public"] if user and session["level"] == "full" else None,
                    "csrf_token": session["csrf"],
                    "mfa_pending": session["level"] == "mfa",
                    "providers": {"google": False, "microsoft": False},
                    "mail_enabled": False,
                }

            def _csrf_ok(self, session: dict | None) -> bool:
                return bool(session) and self.headers.get("X-CSRF-Token") == session["csrf"]

            def do_DELETE(self) -> None:
                _key, session = self._session()
                if not self._csrf_ok(session) or not self.path.startswith("/v1/tokens/"):
                    self._error(403, "csrf_invalid", "Atualize a página e tente novamente.")
                    return
                token_id = self.path.rsplit("/", 1)[1]
                for token, info in list(server.tokens.items()):
                    if info["id"] == token_id:
                        del server.tokens[token]
                        server.revoked_ids.append(token_id)
                self._send(204)

            def do_GET(self) -> None:
                time.sleep(server.delay)
                if self.path == "/auth/session":
                    key, session = self._session()
                    if session is None:
                        key = secrets.token_urlsafe(16)
                        session = {"csrf": secrets.token_hex(32), "level": "guest", "email": None}
                        server.sessions[key] = session
                    self._send(200, self._snapshot(session), cookie=key)
                    return
                self._error(404, "not_found", "Rota não encontrada.")

            def do_POST(self) -> None:
                if self.path == "/v1/records":
                    auth = self.headers.get("Authorization", "")
                    token = auth.removeprefix("Bearer ")
                    if server.revoked or token not in server.tokens:
                        self._error(401, "unauthorized", "Token de acesso ausente ou inválido.")
                        return
                    body = self._body()
                    if server.reject_records_with:
                        self._error(server.reject_records_with, "validation_error", "Registro recusado.")
                        return
                    record = {"id": secrets.token_hex(8), "version": 1, **body}
                    server.records.append(record)
                    self._send(201, {"data": record})
                    return
                key, session = self._session()
                if not self._csrf_ok(session):
                    self._error(403, "csrf_invalid", "Atualize a página e tente novamente.")
                    return
                assert session is not None and key is not None
                body = self._body()
                if self.path == "/auth/login":
                    user = server.users.get(str(body.get("email", "")).lower())
                    if not user or user["password"] != body.get("password"):
                        self._error(401, "invalid_credentials", "E-mail ou senha inválidos.")
                        return
                    del server.sessions[key]
                    key = secrets.token_urlsafe(16)
                    session = {
                        "csrf": secrets.token_hex(32),
                        "level": "mfa" if user["public"]["mfa_enabled"] else "full",
                        "email": user["public"]["email"],
                    }
                    server.sessions[key] = session
                    self._send(200, self._snapshot(session), cookie=key)
                elif self.path == "/auth/mfa/verify":
                    if session["level"] != "mfa":
                        self._error(401, "mfa_required", "Entre novamente.")
                    elif body.get("code") != server.mfa_code:
                        self._error(401, "invalid_mfa_code", "Código do autenticador inválido ou expirado.")
                    else:
                        session["level"] = "full"
                        self._send(200, self._snapshot(session))
                elif self.path == "/v1/tokens":
                    user = server.users.get(session.get("email") or "")
                    if session["level"] != "full" or not user:
                        self._error(401, "authentication_required", "Autenticação necessária.")
                        return
                    if user["public"]["must_change_password"]:
                        self._error(403, "password_change_required", "Altere sua senha temporária para continuar.")
                        return
                    token = "rad_user_" + secrets.token_urlsafe(32)
                    token_id = secrets.token_hex(8)
                    server.tokens[token] = {"id": token_id, "email": user["public"]["email"], **body}
                    self._send(201, {"data": {"id": token_id, "name": body["name"],
                                              "scope": body["scope"], "expires_at": server.token_expires_at,
                                              "token": token}})
                elif self.path == "/auth/logout":
                    session.update(level="guest", email=None)
                    self._send(200, self._snapshot(session))
                else:
                    self._error(404, "not_found", "Rota não encontrada.")

        self.httpd = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        self.base_url = f"http://127.0.0.1:{self.httpd.server_address[1]}"
        threading.Thread(target=self.httpd.serve_forever, daemon=True).start()

    def add_user(self, email: str, password: str, *, role: str = "member", status: str = "active",
                 mfa: bool = False, must_change: bool = False) -> None:
        self.users[email] = {
            "password": password,
            "public": {
                "id": secrets.token_hex(18)[:36], "email": email, "display_name": email.split("@")[0].title(),
                "role": role, "status": status, "email_verified": True, "mfa_enabled": mfa,
                "must_change_password": must_change, "created_at": "2026-10-01T00:00:00Z",
            },
        }

    def close(self) -> None:
        self.httpd.shutdown()
        self.httpd.server_close()


def closed_port_url() -> str:
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    return f"http://127.0.0.1:{port}"


READING = {
    "cycle_id": "c-1", "dosimeter_id": "0080019824", "reader_id": "3001A01", "mode": "automatic",
    "hp10_counts": 1000, "hp007_counts": 1100, "reread_hp10_counts": None, "reread_hp007_counts": None,
    "hp10_msv": 0.0168, "hp007_msv": 0.0185, "baseline_hp10_counts": 2000, "baseline_hp007_counts": 2000,
    "ecc_hp10": 1.0, "ecc_hp007": 1.0, "reader_rcf": 0.0000168, "status": "Ready to Use",
}


class ServiceCase(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = tempfile.TemporaryDirectory()
        self.events: list[tuple[str, dict]] = []
        self.service = BackendService(Path(self.tmp.name), lambda n, d: self.events.append((n, d)))

    def tearDown(self) -> None:
        self.service.close()
        self.tmp.cleanup()

    def call(self, method: str, **params):
        return self.service.dispatch(method, params)

    def fault(self, method: str, **params) -> str:
        with self.assertRaises(BackendFault) as raised:
            self.call(method, **params)
        return raised.exception.code

    def login_admin(self) -> None:
        """Primeiro acesso do admin padrão, incluindo a troca obrigatória de senha."""
        result = self.call("auth.login", username="admin", password="rad3001")
        self.assertTrue(result["user"]["must_change_password"])
        self.call("auth.change_password", current_password="rad3001", new_password="NovaSenha2026")


class LocalAccountTests(ServiceCase):
    def test_anonymous_access_is_limited_to_public_methods(self) -> None:
        self.assertEqual(self.fault("settings.get"), "AUTH_REQUIRED")
        self.assertEqual(self.fault("records.query", dataset="readings"), "AUTH_REQUIRED")
        self.assertEqual(self.call("system.get_status")["connection"], "disconnected")
        self.assertFalse(self.call("auth.status")["authenticated"])
        self.assertEqual(self.call("cycle.stop")["stopped"], False)

    def test_first_admin_login_requires_password_change(self) -> None:
        self.call("auth.login", username="admin", password="rad3001")
        self.assertEqual(self.fault("settings.get"), "PASSWORD_CHANGE_REQUIRED")
        self.assertEqual(
            self.fault("auth.change_password", current_password="rad3001", new_password="curta1"),
            "PASSWORD_POLICY",
        )
        self.assertEqual(
            self.fault("auth.change_password", current_password="errada", new_password="NovaSenha2026"),
            "WRONG_CURRENT_PASSWORD",
        )
        changed = self.call("auth.change_password", current_password="rad3001", new_password="NovaSenha2026")
        self.assertFalse(changed["user"]["must_change_password"])
        self.assertIn("mode", self.call("settings.get"))
        self.call("auth.logout")
        self.assertEqual(self.fault("auth.login", username="admin", password="rad3001"), "INVALID_CREDENTIALS")
        self.assertTrue(self.call("auth.login", username="ADMIN", password="NovaSenha2026")["authenticated"])
        self.assertTrue(any(n == "auth.changed" for n, _ in self.events))

    def test_operator_cannot_use_admin_methods(self) -> None:
        self.login_admin()
        self.call("users.create", username="maria", display_name="Maria Silva", password="Operadora1", role="operator")
        self.call("auth.logout")
        self.call("auth.login", username="maria", password="Operadora1")
        self.call("auth.change_password", current_password="Operadora1", new_password="Operadora2026")
        self.assertIn("items", self.call("records.query", dataset="readings"))
        for method in ("settings.update", "maintenance.send_raw", "users.list", "rad.configure"):
            self.assertEqual(self.fault(method), "FORBIDDEN", method)

    def test_lockout_after_five_failures(self) -> None:
        for _ in range(4):
            self.assertEqual(self.fault("auth.login", username="admin", password="errada1"), "INVALID_CREDENTIALS")
        self.assertEqual(self.fault("auth.login", username="admin", password="errada1"), "ACCOUNT_LOCKED")
        self.assertEqual(self.fault("auth.login", username="admin", password="rad3001"), "ACCOUNT_LOCKED")
        self.service.db.connection.execute("UPDATE users SET locked_until = '2000-01-01' WHERE username = 'admin'")
        self.assertTrue(self.call("auth.login", username="admin", password="rad3001")["authenticated"])

    def test_user_management_rules(self) -> None:
        self.login_admin()
        self.assertEqual(
            self.fault("users.create", username="a b", display_name="X Y", password="Senha1234"), "INVALID_USERNAME"
        )
        self.assertEqual(
            self.fault("users.create", username="joao", display_name="João", password="semnumero"), "PASSWORD_POLICY"
        )
        user = self.call("users.create", username="Joao", display_name="João Souza", password="Senha1234")
        self.assertEqual((user["username"], user["role"], user["must_change_password"]), ("joao", "operator", True))
        self.assertEqual(
            self.fault("users.create", username="joao", display_name="Outro", password="Senha1234"), "USER_EXISTS"
        )
        self.assertEqual(self.fault("users.update", username="admin", role="operator"), "SELF_LOCKOUT")
        self.assertEqual(self.fault("users.update", username="admin", active=False), "SELF_LOCKOUT")
        promoted = self.call("users.update", username="joao", role="admin", display_name="João S.")
        self.assertEqual((promoted["role"], promoted["display_name"]), ("admin", "João S."))
        self.call("users.update", username="joao", active=False)
        self.call("users.reset_password", username="joao", password="Temporaria9")
        names = {item["username"]: item for item in self.call("users.list")["items"]}
        self.assertFalse(names["joao"]["active"])
        self.assertNotIn("password_hash", names["joao"])
        self.call("auth.logout")
        self.assertEqual(self.fault("auth.login", username="joao", password="Temporaria9"), "ACCOUNT_DISABLED")
        self.assertEqual(self.fault("auth.login", username="joao", password="Errada123"), "INVALID_CREDENTIALS")

    def test_last_admin_cannot_be_removed_and_disabled_session_ends(self) -> None:
        self.login_admin()
        self.call("users.create", username="chefe", display_name="Chefe", password="Chefe2026", role="admin")
        self.call("auth.logout")
        self.call("auth.login", username="chefe", password="Chefe2026")
        self.call("auth.change_password", current_password="Chefe2026", new_password="Chefe20261")
        self.call("users.update", username="admin", role="operator")
        self.assertEqual(self.fault("users.update", username="chefe", role="operator"), "SELF_LOCKOUT")
        db = self.service.db
        with self.assertRaises(Exception) as raised:
            db.update_user("chefe", {"active": False}, acting_user="outro")
        self.assertEqual(getattr(raised.exception, "code", ""), "LAST_ADMIN")
        # Desativar a conta da sessão atual por outra via encerra a sessão.
        db.connection.execute("UPDATE users SET active = 0 WHERE username = 'chefe'")
        self.service.auth.refresh_user()
        self.assertFalse(self.call("auth.status")["authenticated"])

    def test_reading_records_operator(self) -> None:
        self.login_admin()
        record = self.service.db.save_reading({**READING, "operator": "admin"})
        self.assertEqual(record["operator"], "admin")
        actor = self.service.db.connection.execute(
            "SELECT actor FROM audit_log WHERE entity = 'reading' ORDER BY id DESC LIMIT 1"
        ).fetchone()[0]
        self.assertEqual(actor, "admin")


class SessionTimeoutTests(unittest.TestCase):
    def test_idle_session_expires_unless_cycle_is_running(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            db = Database(Path(tmp) / "t.sqlite3")
            running = {"value": False}
            events: list[str] = []
            auth = AuthManager(db, lambda n, d: events.append(d.get("reason", "")),
                               keepalive=lambda: running["value"], idle_timeout=0.2)
            try:
                auth.login("admin", "rad3001")
                running["value"] = True
                time.sleep(0.3)
                auth.require(allow_password_change=True)
                running["value"] = False
                time.sleep(0.3)
                with self.assertRaises(Exception) as raised:
                    auth.require(allow_password_change=True)
                self.assertEqual(getattr(raised.exception, "code", ""), "AUTH_REQUIRED")
                self.assertIn("session_expired", events)
            finally:
                db.close()


class MigrationTests(unittest.TestCase):
    def test_v2_database_is_upgraded_in_place(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "old.sqlite3"
            connection = sqlite3.connect(path)
            connection.executescript(
                """
                CREATE TABLE users (username TEXT PRIMARY KEY, password_hash TEXT NOT NULL, salt TEXT NOT NULL,
                    iterations INTEGER NOT NULL, active INTEGER NOT NULL DEFAULT 1,
                    must_change_password INTEGER NOT NULL DEFAULT 1, created_at TEXT NOT NULL, updated_at TEXT NOT NULL);
                CREATE TABLE audit_log (id INTEGER PRIMARY KEY AUTOINCREMENT, time TEXT NOT NULL, action TEXT NOT NULL,
                    entity TEXT NOT NULL, entity_id TEXT, detail TEXT);
                CREATE TABLE schema_migrations (version INTEGER PRIMARY KEY, applied_at TEXT NOT NULL);
                INSERT INTO schema_migrations VALUES (1, 'x'), (2, 'x');
                """
            )
            salt = b"\x01" * 16
            import hashlib
            digest = hashlib.pbkdf2_hmac("sha256", b"Antiga123", salt, 1000).hex()
            connection.execute(
                "INSERT INTO users VALUES ('admin', ?, ?, 1000, 1, 0, 'x', 'x')", (digest, salt.hex())
            )
            connection.commit()
            connection.close()
            db = Database(path)
            try:
                result = db.authenticate("admin", "Antiga123")
                self.assertTrue(result["authenticated"])
                self.assertEqual(result["user"]["role"], "admin")
                self.assertFalse(result["user"]["must_change_password"])
                self.assertIn("operator", db._columns("readings"))
            finally:
                db.close()
            # Reabrir não reaplica a migração.
            Database(path).close()


class RadIntegrationTests(ServiceCase):
    def setUp(self) -> None:
        self.rad = FakeRadApi()
        super().setUp()
        self.service.auth.sync.configure({"base_url": self.rad.base_url})

    def tearDown(self) -> None:
        super().tearDown()
        self.rad.close()

    def approve(self, email: str, role: str = "operator") -> None:
        """Simula o administrador local liberando a conta RAD em Conta e acesso → Usuários."""
        self.service.db.update_user(email, {"active": True, "role": role}, acting_user="admin")

    def rad_login(self, email: str, password: str = "SenhaRad2026", role: str = "operator") -> dict:
        self.assertEqual(self.fault("auth.login", username=email, password=password), "ACCOUNT_NOT_APPROVED")
        self.approve(email, role)
        return self.call("auth.login", username=email, password=password)

    def test_new_rad_account_waits_for_local_approval(self) -> None:
        self.rad.add_user("ana@rad.com", "SenhaRad2026", role="admin", mfa=True)
        # A liberação local é conferida logo após a senha, antes do código MFA.
        self.assertEqual(self.fault("auth.login", username="Ana@rad.com", password="SenhaRad2026"), "ACCOUNT_NOT_APPROVED")
        self.assertEqual(self.fault("auth.verify_mfa", code="123456"), "MFA_EXPIRED")
        user = self.service.db.get_user("ana@rad.com")
        assert user is not None
        # Administrador na plataforma não vira administrador local automaticamente.
        self.assertEqual((user["active"], user["role"], user["source"]), (False, "operator", "rad"))
        self.assertFalse(self.service.auth.sync.status()["linked"])
        self.assertEqual(self.rad.tokens, {})

    def test_operator_rad_login_does_not_link_station(self) -> None:
        self.rad.add_user("ana@rad.com", "SenhaRad2026")
        result = self.rad_login("ana@rad.com")
        self.assertEqual((result["source"], result["user"]["role"]), ("rad", "operator"))
        self.assertNotIn("warnings", result)
        self.assertFalse(self.call("rad.status")["linked"])
        self.assertEqual(self.rad.tokens, {})
        self.assertEqual(self.fault("rad.configure", sync_simulated=True), "FORBIDDEN")

    def test_admin_rad_login_links_station_and_syncs_new_real_readings(self) -> None:
        db = self.service.db
        old = db.save_reading({**READING, "cycle_id": "antes", "simulated": False,
                               "time": "2026-01-01T00:00:00.000+00:00"})
        self.rad.add_user("chefe@rad.com", "SenhaRad2026", role="admin", mfa=True)
        self.assertEqual(self.fault("auth.login", username="chefe@rad.com", password="SenhaRad2026"), "ACCOUNT_NOT_APPROVED")
        self.approve("chefe@rad.com", "admin")
        self.assertTrue(self.call("auth.login", username="chefe@rad.com", password="SenhaRad2026")["mfa_required"])
        self.assertTrue(self.call("auth.status")["mfa_pending"])
        self.assertEqual(self.fault("auth.verify_mfa", code="000000"), "INVALID_MFA_CODE")
        done = self.call("auth.verify_mfa", code="123 456")
        self.assertEqual(done["user"]["role"], "admin")
        status = self.call("rad.status")
        self.assertTrue(status["linked"])
        self.assertEqual(status["account_email"], "chefe@rad.com")
        stored = db.rad_link()["token_secret"]
        self.assertNotIn("rad_user_", stored)
        self.assertTrue(secret_store.unprotect(stored).startswith("rad_user_"))

        real = db.save_reading({**READING, "cycle_id": "real", "simulated": False, "operator": "chefe@rad.com"})
        db.save_reading({**READING, "cycle_id": "sim", "simulated": True})
        # A sincronização automática pode ter enviado antes; o resultado final é o mesmo.
        synced = self.call("rad.sync_now")
        self.assertEqual((synced["synced"], synced["pending"]), (1, 0))
        self.assertEqual([r["data"]["reading_id"] for r in self.rad.records], [real["id"]])
        record = self.rad.records[0]
        self.assertEqual((record["data"]["type"], record["data"]["operator"]), ("osl_reading", "chefe@rad.com"))
        self.assertIn("0080019824", record["name"])
        # Leituras simuladas e anteriores ao vínculo só vão quando o administrador pede.
        self.call("rad.configure", sync_simulated=True, sync_history=True)
        self.assertEqual(self.call("rad.sync_now")["synced"], 3)
        self.assertIn(old["id"], [r["data"]["reading_id"] for r in self.rad.records])
        self.assertEqual(self.fault("auth.verify_mfa", code="123456"), "MFA_EXPIRED")

    def test_token_renewal_revokes_previous_token(self) -> None:
        # Membro na plataforma, administrador nesta estação: pode vincular.
        self.rad.add_user("chefe@rad.com", "SenhaRad2026")
        self.rad.token_expires_at = (datetime.now(timezone.utc) + timedelta(days=3)).strftime("%Y-%m-%d %H:%M:%S")
        self.rad_login("chefe@rad.com", role="admin")
        first = self.service.db.rad_link()["token_id"]
        self.call("auth.logout")
        self.rad.token_expires_at = "2027-01-25 12:00:00"
        self.call("auth.login", username="chefe@rad.com", password="SenhaRad2026")
        self.assertNotEqual(self.service.db.rad_link()["token_id"], first)
        self.assertEqual(self.rad.revoked_ids, [first])
        self.assertEqual(len(self.rad.tokens), 1)

    def test_restricted_rad_accounts(self) -> None:
        self.rad.add_user("pendente@rad.com", "SenhaRad2026", status="pending")
        self.rad.add_user("temp@rad.com", "SenhaRad2026", must_change=True)
        self.rad.add_user("semmfa@rad.com", "SenhaRad2026", role="admin")
        self.assertEqual(self.fault("auth.login", username="x@rad.com", password="SenhaRad2026"), "INVALID_CREDENTIALS")
        self.assertEqual(
            self.fault("auth.login", username="pendente@rad.com", password="SenhaRad2026"), "RAD_ACCOUNT_INACTIVE"
        )
        result = self.rad_login("temp@rad.com", role="admin")
        self.assertEqual(result["warnings"][0]["code"], "RAD_PASSWORD_CHANGE")
        self.assertEqual(self.fault("auth.change_password", current_password="a", new_password="b"), "RAD_ACCOUNT")
        self.call("auth.logout")
        result = self.rad_login("semmfa@rad.com", role="admin")
        self.assertEqual(result["warnings"][0]["code"], "RAD_MFA_REQUIRED")
        self.assertFalse(self.call("rad.status")["linked"])
        self.assertEqual(self.fault("rad.configure", base_url="http://exemplo.com"), "INVALID_PARAMS")

    def test_offline_login_after_online_validation(self) -> None:
        self.rad.add_user("ana@rad.com", "SenhaRad2026")
        self.rad_login("ana@rad.com")
        self.call("auth.logout")
        self.rad.close()
        offline = self.call("auth.login", username="ana@rad.com", password="SenhaRad2026")
        self.assertEqual(offline["source"], "rad-offline")
        self.assertEqual(offline["warnings"][0]["code"], "RAD_OFFLINE")
        self.call("auth.logout")
        self.assertEqual(self.fault("auth.login", username="novo@rad.com", password="SenhaRad2026"), "RAD_UNAVAILABLE")
        # Com verificador offline, senha errada é informada como tal e também bloqueia a conta.
        for _ in range(4):
            self.assertEqual(self.fault("auth.login", username="ana@rad.com", password="Errada2026"), "INVALID_CREDENTIALS")
        self.assertEqual(self.fault("auth.login", username="ana@rad.com", password="Errada2026"), "ACCOUNT_LOCKED")
        self.assertEqual(self.fault("auth.login", username="ana@rad.com", password="SenhaRad2026"), "ACCOUNT_LOCKED")
        self.service.db.connection.execute(
            "UPDATE users SET locked_until = NULL, offline_valid_until = '2000-01-01' WHERE username = 'ana@rad.com'"
        )
        self.assertEqual(self.fault("auth.login", username="ana@rad.com", password="SenhaRad2026"), "RAD_UNAVAILABLE")
        self.rad = FakeRadApi()  # tearDown fecha um servidor ativo

    def test_locally_disabled_rad_account_is_refused(self) -> None:
        self.rad.add_user("ana@rad.com", "SenhaRad2026")
        self.rad_login("ana@rad.com")
        self.call("auth.logout")
        self.service.db.connection.execute("UPDATE users SET active = 0 WHERE username = 'ana@rad.com'")
        self.assertEqual(self.fault("auth.login", username="ana@rad.com", password="SenhaRad2026"), "ACCOUNT_DISABLED")
        self.rad.close()
        self.assertEqual(self.fault("auth.login", username="ana@rad.com", password="SenhaRad2026"), "ACCOUNT_DISABLED")
        self.rad = FakeRadApi()  # tearDown fecha um servidor ativo

    def _linked_admin(self) -> None:
        self.rad.add_user("chefe@rad.com", "SenhaRad2026")
        self.rad_login("chefe@rad.com", role="admin")
        self.assertTrue(self.call("rad.status")["linked"])

    def test_revoked_token_unlinks_station(self) -> None:
        self._linked_admin()
        self.service.db.save_reading({**READING, "simulated": False})
        self.rad.revoked = True
        result = self.call("rad.sync_now")
        self.assertFalse(result["linked"])
        self.assertIn("revogado", result["last_error"])
        self.assertTrue(any(n == "rad.sync_changed" for n, _ in self.events))
        self.assertFalse(self.call("rad.unlink")["linked"])

    def test_rejected_readings_stop_blocking_the_queue(self) -> None:
        self._linked_admin()
        db = self.service.db
        bad = db.save_reading({**READING, "cycle_id": "ruim", "simulated": False})
        self.rad.reject_records_with = 422
        for _ in range(5):
            self.service.auth.sync.sync_now()
        self.rad.reject_records_with = None
        good = db.save_reading({**READING, "cycle_id": "boa", "simulated": False})
        result = self.service.auth.sync.sync_now()
        self.assertEqual([r["data"]["reading_id"] for r in self.rad.records], [good["id"]])
        # A leitura recusada sai da fila (falhou) até o administrador pedir nova tentativa.
        self.assertEqual((result["pending"], result["failed"]), (0, 1))
        self.call("rad.configure", retry_failed=True)
        self.assertEqual(self.service.auth.sync.status()["failed"], 0)
        self.assertNotEqual(bad["id"], good["id"])

    def test_station_linked_to_another_account_warns(self) -> None:
        self._linked_admin()
        self.call("auth.logout")
        self.rad.add_user("outro@rad.com", "SenhaRad2026")
        result = self.rad_login("outro@rad.com", role="admin")
        self.assertEqual(result["warnings"][0]["code"], "RAD_LINKED_OTHER")
        self.assertEqual(self.service.auth.sync.status()["account_email"], "chefe@rad.com")

    def test_logout_during_slow_login_wins(self) -> None:
        self.rad.add_user("ana@rad.com", "SenhaRad2026")
        self.assertEqual(self.fault("auth.login", username="ana@rad.com", password="SenhaRad2026"), "ACCOUNT_NOT_APPROVED")
        self.approve("ana@rad.com")
        self.rad.delay = 1.0
        outcome: dict = {}

        def slow_login() -> None:
            try:
                outcome["result"] = self.call("auth.login", username="ana@rad.com", password="SenhaRad2026")
            except BackendFault as exc:
                outcome["code"] = exc.code

        worker = threading.Thread(target=slow_login)
        worker.start()
        time.sleep(0.3)
        # Um segundo login simultâneo é recusado; a saída invalida o login em andamento.
        self.assertEqual(self.fault("auth.login", username="admin", password="rad3001"), "LOGIN_IN_PROGRESS")
        self.call("auth.logout")
        worker.join(10)
        self.assertEqual(outcome.get("code"), "LOGIN_SUPERSEDED")
        self.assertFalse(self.call("auth.status")["authenticated"])

    def test_logout_is_refused_during_a_cycle(self) -> None:
        self.login_admin()
        self.service.cycle = {"cycle_id": "x"}
        try:
            self.assertEqual(self.fault("auth.logout"), "CYCLE_ACTIVE")
        finally:
            self.service.cycle = None
        self.assertFalse(self.call("auth.logout")["authenticated"])

    def test_simulation_methods_are_admin_and_simulator_only(self) -> None:
        self.login_admin()
        self.assertEqual(self.fault("simulation.reset"), "NOT_SIMULATOR")
        self.assertIn("simulation.reset", __import__("osl_backend.service", fromlist=["x"]).ADMIN_METHODS)


class RpcConcurrencyTests(unittest.TestCase):
    def test_slow_rad_login_does_not_block_other_requests(self) -> None:
        rad = FakeRadApi()
        rad.delay = 2.5
        rad.add_user("ana@rad.com", "SenhaRad2026")
        try:
            with tempfile.TemporaryDirectory() as tmp:
                env = os.environ.copy()
                env["PYTHONPATH"] = str(BACKEND_SRC)
                env["OSL_RAD_API_URL"] = rad.base_url
                process = subprocess.Popen(
                    [sys.executable, "-u", "-m", "osl_backend", "--data-dir", tmp, "--transport", "simulator"],
                    stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
                    text=True, encoding="utf-8", env=env,
                )
                assert process.stdout and process.stdin
                json.loads(process.stdout.readline())  # backend.ready
                for request in (
                    {"jsonrpc": "2.0", "id": 1, "method": "auth.login",
                     "params": {"username": "ana@rad.com", "password": "SenhaRad2026"}},
                    {"jsonrpc": "2.0", "id": 2, "method": "cycle.stop", "params": {}},
                ):
                    process.stdin.write(json.dumps(request) + "\n")
                process.stdin.flush()
                order = []
                while len(order) < 2:
                    message = json.loads(process.stdout.readline())
                    if "id" in message:
                        order.append(message["id"])
                self.assertEqual(order, [2, 1])
                process.stdin.close()
                process.wait(timeout=10)
                process.stdout.close()
        finally:
            rad.close()


class RadClientTests(unittest.TestCase):
    def test_base_url_validation(self) -> None:
        self.assertEqual(normalize_base_url("https://api.radinstruments.com.br/"), "https://api.radinstruments.com.br")
        for bad in ("ftp://x", "http://api.radinstruments.com.br", "https://x/caminho", "nada"):
            with self.assertRaises(ValueError):
                normalize_base_url(bad)

    def test_unreachable_server_is_reported_as_unavailable(self) -> None:
        from osl_backend.rad_api import RadUnavailable

        with self.assertRaises(RadUnavailable):
            RadApiClient(closed_port_url(), timeout=2).login("a@b.com", "x")

    def test_secret_roundtrip(self) -> None:
        protected = secret_store.protect("rad_user_abc")
        self.assertNotIn("rad_user_abc", protected)
        self.assertEqual(secret_store.unprotect(protected), "rad_user_abc")


class RpcContractTests(unittest.TestCase):
    def test_electron_allowlist_matches_backend_methods(self) -> None:
        source = (ROOT / "src" / "main" / "index.ts").read_text(encoding="utf-8")
        for method in ("auth.status", "auth.verify_mfa", "auth.logout", "auth.change_password",
                       "users.list", "users.create", "users.update", "users.reset_password",
                       "rad.status", "rad.sync_now", "rad.configure", "rad.unlink"):
            self.assertIn(f"'{method}'", source, method)


if __name__ == "__main__":
    unittest.main()
