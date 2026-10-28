"""Sessão do operador, contas locais/RAD e sincronização de leituras com a API RAD.

Regras principais:
- Identificador sem "@" é conta local (SQLite). Com "@" é conta da plataforma RAD,
  validada online na API; sem rede, aceita o último login online por 7 dias.
- Uma conta RAD só entra depois que um administrador desta estação a libera em
  Conta e acesso → Usuários. O perfil (admin/operador) é sempre definido localmente.
- A sessão expira após 30 minutos sem uso, exceto durante um ciclo de leitura.
- A estação é vinculada a uma conta RAD quando um administrador local entra com
  ela. A partir daí, as leituras feitas depois do vínculo vão para /v1/records.
"""
from __future__ import annotations

from datetime import datetime, timezone
import logging
import os
import platform
import threading
import time
from typing import Any, Callable

from . import secret_store
from .database import Database, utc_after, utc_now
from .rad_api import DEFAULT_BASE_URL, RadApiClient, RadApiError, RadUnavailable, normalize_base_url

EventCallback = Callable[[str, dict[str, Any]], None]
ClientFactory = Callable[[str], RadApiClient]

IDLE_TIMEOUT_SECONDS = 30 * 60
IDLE_CHECK_SECONDS = 15
MFA_PENDING_SECONDS = 5 * 60
TOKEN_DAYS = 90
TOKEN_RENEW_DAYS = 7
SYNC_INTERVAL_SECONDS = 300
SYNC_BATCH = 50


class AuthFault(Exception):
    def __init__(self, code: str, message: str, data: dict[str, Any] | None = None):
        super().__init__(message)
        self.code = code
        self.data = data or {}


def _warning(code: str, message: str) -> dict[str, str]:
    """Aviso de login: o renderer traduz pelo código e usa a mensagem como alternativa."""
    return {"code": code, "message": message}


def _disabled() -> AuthFault:
    return AuthFault("ACCOUNT_DISABLED", "Conta desativada nesta estação. Fale com o administrador.")


def _parse(value: str | None) -> datetime | None:
    if not value:
        return None
    try:
        parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError:
        return None
    return parsed if parsed.tzinfo else parsed.replace(tzinfo=timezone.utc)


class AuthManager:
    def __init__(
        self,
        db: Database,
        emit: EventCallback,
        *,
        keepalive: Callable[[], bool] = lambda: False,
        client_factory: ClientFactory | None = None,
        idle_timeout: float = IDLE_TIMEOUT_SECONDS,
    ):
        self.db = db
        self.emit = emit
        self.keepalive = keepalive
        self.client_factory = client_factory or (lambda base_url: RadApiClient(base_url))
        self.idle_timeout = idle_timeout
        self.session: dict[str, Any] | None = None
        self._pending_mfa: dict[str, Any] | None = None
        self._lock = threading.RLock()
        # Um login por vez; logout e novos logins invalidam um login RAD ainda em andamento.
        self._login_flight = threading.Lock()
        self._generation = 0
        self._stop = threading.Event()
        self._watchdog: threading.Thread | None = None
        self._logger = logging.getLogger("osl_backend.auth")
        self.sync = RadSync(self)

    def start(self) -> None:
        self.sync.start()
        if self._watchdog is None:
            self._watchdog = threading.Thread(target=self._watch_idle, name="session-idle", daemon=True)
            self._watchdog.start()

    def stop(self) -> None:
        self._stop.set()
        self.sync.stop()

    def _watch_idle(self) -> None:
        # Encerra a sessão ociosa mesmo sem requisições: a tela volta ao login.
        while not self._stop.wait(min(IDLE_CHECK_SECONDS, self.idle_timeout)):
            with self._lock:
                self._expire_if_idle()

    # ------------------------------------------------------------ sessão

    def status(self) -> dict[str, Any]:
        with self._lock:
            self._expire_if_idle()
            session = self.session
            return {
                "authenticated": session is not None,
                "user": dict(session["user"]) if session else None,
                "source": session["source"] if session else None,
                "mfa_pending": self._mfa_pending() is not None,
                "rad": self.sync.status(),
            }

    def current_username(self) -> str | None:
        session = self.session
        return session["user"]["username"] if session else None

    def require(self, *, admin: bool = False, allow_password_change: bool = False) -> dict[str, Any]:
        with self._lock:
            self._expire_if_idle()
            if self.session is None:
                raise AuthFault("AUTH_REQUIRED", "Entre no sistema para continuar.")
            user = self.session["user"]
            if user["must_change_password"] and not allow_password_change:
                raise AuthFault("PASSWORD_CHANGE_REQUIRED", "Altere a senha temporária para continuar.")
            if admin and user["role"] != "admin":
                raise AuthFault("FORBIDDEN", "Acesso restrito a administradores.")
            self.session["last_activity"] = time.monotonic()
            return user

    def _expire_if_idle(self) -> None:
        if self.session is None:
            return
        if self.keepalive():
            self.session["last_activity"] = time.monotonic()
            return
        if time.monotonic() - self.session["last_activity"] > self.idle_timeout:
            self._logger.info("sessão de %s expirou por inatividade", self.session["user"]["username"])
            self._end_session("session_expired")

    def _start_session(self, user: dict[str, Any], source: str) -> dict[str, Any]:
        self._pending_mfa = None
        self.session = {
            "user": user,
            "source": source,
            "started_at": utc_now(),
            "last_activity": time.monotonic(),
        }
        self.db.actor = user["username"]
        self.emit("auth.changed", {"authenticated": True, "user": dict(user), "source": source})
        return {"authenticated": True, "user": dict(user), "source": source}

    def _end_session(self, reason: str) -> None:
        self.session = None
        self._pending_mfa = None
        self.db.actor = None
        self.emit("auth.changed", {"authenticated": False, "reason": reason})

    def logout(self) -> dict[str, Any]:
        with self._lock:
            if self.session is not None:
                # A tela de login esconderia os controles de um lote em andamento.
                if self.keepalive():
                    raise AuthFault("CYCLE_ACTIVE", "Pare o ciclo de leitura antes de sair da conta.")
                self.db.audit("logout", "user", self.session["user"]["username"], None)
            self._generation += 1
            self._end_session("logout")
        return {"authenticated": False}

    # ------------------------------------------------------------ login

    def _single_flight(self) -> None:
        if not self._login_flight.acquire(blocking=False):
            raise AuthFault("LOGIN_IN_PROGRESS", "Já existe um login em andamento. Aguarde a resposta.")

    def _start_if_current(self, generation: int, user: dict[str, Any], source: str) -> dict[str, Any]:
        """Inicia a sessão só se nenhum logout ou outro login aconteceu durante as chamadas HTTP."""
        with self._lock:
            if generation != self._generation:
                raise AuthFault("LOGIN_SUPERSEDED", "O login foi interrompido por outra ação. Entre novamente.")
            return self._start_session(user, source)

    def login(self, username: str, password: str) -> dict[str, Any]:
        identifier = username.strip().lower()
        if not identifier or not password:
            raise AuthFault("INVALID_CREDENTIALS", "Informe usuário e senha.")
        if len(identifier) > 254 or len(password) > 1024:
            raise AuthFault("INVALID_CREDENTIALS", "Usuário ou senha inválidos.")
        self._single_flight()
        try:
            with self._lock:
                self._generation += 1
                generation = self._generation
                self._pending_mfa = None
            if "@" in identifier:
                return self._login_rad(identifier, password, generation)
            return self._login_local(identifier, password, generation)
        finally:
            self._login_flight.release()

    def _login_local(self, identifier: str, password: str, generation: int) -> dict[str, Any]:
        with self._lock:
            result = self.db.authenticate(identifier, password)
            if result.get("locked"):
                raise AuthFault(
                    "ACCOUNT_LOCKED",
                    "Conta bloqueada temporariamente após tentativas inválidas. Aguarde 5 minutos.",
                )
            if result.get("disabled"):
                raise _disabled()
            if not result["authenticated"]:
                raise AuthFault("INVALID_CREDENTIALS", "Usuário ou senha inválidos.")
            return self._start_if_current(generation, result["user"], "local")

    def _login_rad(self, email: str, password: str, generation: int) -> dict[str, Any]:
        # As chamadas HTTP acontecem fora do lock: status e demais requisições seguem respondendo.
        client = self.client_factory(self.sync.base_url())
        try:
            snapshot = client.login(email, password)
        except RadUnavailable:
            return self._login_offline(email, password, generation)
        except RadApiError as exc:
            self.db.audit("login_failure", "user", email, "rad")
            raise self._rad_fault(exc) from exc
        if snapshot.get("mfa_pending"):
            # Senha já confirmada pela plataforma: avisa sobre a liberação local antes do código MFA.
            try:
                # Sem os dados do perfil antes do MFA: nome provisório até o primeiro login completo.
                self._require_approved(email, email.split("@")[0].replace(".", " ").title(), "")
            except AuthFault:
                client.logout()
                raise
            with self._lock:
                if generation != self._generation:
                    client.logout()
                    raise AuthFault("LOGIN_SUPERSEDED", "O login foi interrompido por outra ação. Entre novamente.")
                self._pending_mfa = {
                    "client": client,
                    "email": email,
                    "password": password,
                    "generation": generation,
                    "expires": time.monotonic() + MFA_PENDING_SECONDS,
                }
            return {"authenticated": False, "mfa_required": True}
        return self._finish_rad(client, snapshot, email, password, generation)

    def _login_offline(self, email: str, password: str, generation: int) -> dict[str, Any]:
        result = self.db.authenticate_offline(email, password)
        if result["locked"]:
            raise AuthFault(
                "ACCOUNT_LOCKED",
                "Conta bloqueada temporariamente após tentativas inválidas. Aguarde 5 minutos.",
            )
        if result["disabled"]:
            raise _disabled()
        if not result["authenticated"]:
            if result["has_verifier"]:
                raise AuthFault("INVALID_CREDENTIALS", "E-mail ou senha inválidos.")
            raise AuthFault(
                "RAD_UNAVAILABLE",
                "Não foi possível validar a conta no servidor RAD e não há acesso offline "
                "válido para ela. Verifique a internet.",
            )
        session = self._start_if_current(generation, result["user"], "rad-offline")
        session["warnings"] = [_warning(
            "RAD_OFFLINE", "Servidor RAD indisponível: acesso offline com a última validação online."
        )]
        return session

    def _mfa_pending(self) -> dict[str, Any] | None:
        pending = self._pending_mfa
        if pending is not None and pending["expires"] < time.monotonic():
            self._pending_mfa = pending = None
        return pending

    def verify_mfa(self, code: str) -> dict[str, Any]:
        self._single_flight()
        try:
            return self._verify_mfa(code)
        finally:
            self._login_flight.release()

    def _verify_mfa(self, code: str) -> dict[str, Any]:
        with self._lock:
            pending = self._mfa_pending()
        if pending is None:
            raise AuthFault("MFA_EXPIRED", "A confirmação expirou. Entre novamente.")
        normalized = code.strip().replace(" ", "")
        if not normalized or len(normalized) > 32:
            raise AuthFault("INVALID_MFA_CODE", "Informe o código do autenticador.")
        try:
            snapshot = pending["client"].verify_mfa(normalized)
        except RadUnavailable as exc:
            raise AuthFault(
                "RAD_CONNECTION_LOST",
                "A conexão com o servidor RAD caiu durante a confirmação. Verifique a internet e tente de novo.",
            ) from exc
        except RadApiError as exc:
            if exc.code == "invalid_mfa_code":
                raise AuthFault("INVALID_MFA_CODE", "Código do autenticador inválido ou expirado.") from exc
            with self._lock:
                self._pending_mfa = None
            if exc.code == "mfa_required":
                raise AuthFault("MFA_EXPIRED", "A confirmação expirou. Entre novamente.") from exc
            raise self._rad_fault(exc) from exc
        try:
            return self._finish_rad(pending["client"], snapshot, pending["email"], pending["password"],
                                    pending["generation"])
        except AuthFault:
            with self._lock:
                self._pending_mfa = None
            raise

    def _finish_rad(
        self, client: RadApiClient, snapshot: dict[str, Any], email: str, password: str, generation: int
    ) -> dict[str, Any]:
        try:
            rad_user = snapshot.get("user")
            if not isinstance(rad_user, dict):
                raise AuthFault("RAD_ERROR", "O servidor RAD não confirmou o login.")
            if rad_user.get("status") != "active":
                raise AuthFault(
                    "RAD_ACCOUNT_INACTIVE",
                    "A conta RAD ainda não está ativa. Confirme o e-mail ou aguarde a aprovação na plataforma.",
                )
            address = str(rad_user.get("email") or email).strip().lower()
            name = str(rad_user.get("display_name") or address)
            rad_id = str(rad_user.get("id") or "")
            self._require_approved(address, name, rad_id)
            user = self.db.refresh_rad_user(address, name, rad_id, password)
            if not user["active"]:
                raise _disabled()  # desativada por um administrador durante o login
            warnings = self.sync.link_from_login(client, rad_user) if user["role"] == "admin" else []
        finally:
            client.logout()
        result = self._start_if_current(generation, user, "rad")
        if warnings:
            result["warnings"] = warnings
        self.sync.trigger()
        return result

    def _require_approved(self, address: str, name: str, rad_id: str) -> None:
        """Conta RAD validada pela plataforma: registra no primeiro acesso e exige liberação local."""
        local = self.db.get_user(address)
        if local is not None and local["source"] != "rad":
            raise AuthFault("USER_EXISTS", "Já existe uma conta local com esse identificador.")
        if local is None:
            local = self.db.register_rad_user(address, name, rad_id)
        if local["active"]:
            return
        if local["last_login_at"]:
            raise _disabled()
        raise AuthFault(
            "ACCOUNT_NOT_APPROVED",
            "Conta RAD ainda não liberada nesta estação. Peça a um administrador para "
            "ativá-la em Conta e acesso → Usuários.",
        )

    @staticmethod
    def _rad_fault(exc: RadApiError) -> AuthFault:
        if exc.status == 401:
            return AuthFault("INVALID_CREDENTIALS", "E-mail ou senha inválidos.")
        if exc.status == 429:
            return AuthFault("RATE_LIMITED", "Muitas tentativas no servidor RAD. Aguarde alguns minutos.")
        return AuthFault("RAD_ERROR", exc.message)

    # ------------------------------------------------------------ contas

    def change_password(self, current: str, new: str) -> dict[str, Any]:
        with self._lock:
            user = self.require(allow_password_change=True)
            if user["source"] != "local":
                raise AuthFault("RAD_ACCOUNT", "A senha de contas RAD é alterada no console da plataforma RAD.")
            self.db.change_password(user["username"], current, new)
            fresh = self.db.get_user(user["username"])
            assert fresh is not None and self.session is not None
            self.session["user"] = fresh
            self.emit("auth.changed", {"authenticated": True, "user": dict(fresh), "source": self.session["source"]})
            return {"changed": True, "user": fresh}

    def refresh_user(self) -> None:
        """Reflete na sessão alterações feitas pelo administrador (nome, perfil, desativação)."""
        with self._lock:
            if self.session is None:
                return
            fresh = self.db.get_user(self.session["user"]["username"])
            if fresh is None or not fresh["active"]:
                self._end_session("account_disabled")
                return
            if fresh != self.session["user"]:
                self.session["user"] = fresh
                self.emit("auth.changed", {"authenticated": True, "user": dict(fresh),
                                           "source": self.session["source"]})


class RadSync:
    """Envia leituras locais para a API RAD como registros da conta vinculada."""

    def __init__(self, auth: AuthManager):
        self.auth = auth
        self.db = auth.db
        self._logger = logging.getLogger("osl_backend.rad_sync")
        self._wake = threading.Event()
        self._stop = threading.Event()
        self._running = threading.Lock()
        self._thread: threading.Thread | None = None

    # --- configuração ---

    def base_url(self) -> str:
        link = self.db.rad_link()
        if link and link.get("base_url"):
            return str(link["base_url"])
        return normalize_base_url(os.environ.get("OSL_RAD_API_URL", DEFAULT_BASE_URL))

    @staticmethod
    def _linked(link: dict[str, Any]) -> bool:
        expires = _parse(link.get("token_expires_at"))
        return bool(link.get("token_secret")) and bool(expires and expires > datetime.now(timezone.utc))

    @staticmethod
    def _since(link: dict[str, Any]) -> str | None:
        return None if link.get("sync_history") else link.get("linked_at")

    def status(self) -> dict[str, Any]:
        link = self.db.rad_link() or {}
        include_simulated = bool(link.get("sync_simulated"))
        return {
            "base_url": self.base_url(),
            "linked": self._linked(link),
            "account_email": link.get("account_email"),
            "token_expires_at": link.get("token_expires_at"),
            "linked_at": link.get("linked_at"),
            "sync_history": bool(link.get("sync_history")),
            "sync_simulated": include_simulated,
            "last_sync_at": link.get("last_sync_at"),
            "last_error": link.get("last_error"),
            **self.db.sync_counts(include_simulated=include_simulated, since=self._since(link)),
        }

    def configure(self, params: dict[str, Any]) -> dict[str, Any]:
        values: dict[str, Any] = {}
        if "base_url" in params:
            try:
                base_url = normalize_base_url(str(params["base_url"]))
            except ValueError as exc:
                raise AuthFault("INVALID_PARAMS", str(exc)) from exc
            if base_url != self.base_url():
                # Outro servidor: o token anterior não vale mais.
                values.update(base_url=base_url, token_id=None, token_secret=None,
                              token_expires_at=None, account_email=None, rad_user_id=None, linked_at=None)
        for flag in ("sync_simulated", "sync_history"):
            if flag in params:
                values[flag] = int(bool(params[flag]))
        if params.get("retry_failed"):
            self.db.retry_failed_sync()
            self.trigger()
        if values:
            values.setdefault("base_url", self.base_url())
            self.db.save_rad_link(values)
            self.trigger()
        return self.status()

    def unlink(self) -> dict[str, Any]:
        self.db.save_rad_link({
            "base_url": self.base_url(), "token_id": None, "token_secret": None, "token_expires_at": None,
            "account_email": None, "rad_user_id": None, "linked_at": None, "last_error": None,
        })
        self._emit_status()
        return self.status()

    def link_from_login(self, client: RadApiClient, rad_user: dict[str, Any]) -> list[dict[str, str]]:
        """Chamado no login RAD de um administrador local: cria ou renova o token de sincronização."""
        link = self.db.rad_link() or {}
        expires = _parse(link.get("token_expires_at"))
        same_account = bool(link.get("rad_user_id")) and link.get("rad_user_id") == rad_user.get("id")
        if self._linked(link):
            if not same_account:
                # Troca de conta só depois de desvincular, para não desviar leituras sem querer.
                return [_warning(
                    "RAD_LINKED_OTHER",
                    f"Esta estação já está vinculada à conta {link.get('account_email')}. "
                    "Desvincule em Conta e acesso → Integração RAD para trocar.",
                )]
            assert expires is not None
            if (expires - datetime.now(timezone.utc)).days >= TOKEN_RENEW_DAYS:
                return []
        if rad_user.get("must_change_password"):
            return [_warning("RAD_PASSWORD_CHANGE",
                             "Altere a senha temporária no console RAD para vincular esta estação.")]
        if rad_user.get("role") == "admin" and not rad_user.get("mfa_enabled"):
            return [_warning("RAD_MFA_REQUIRED",
                             "Ative a autenticação em duas etapas no console RAD para vincular esta estação.")]
        try:
            created = client.create_token(f"OSLMeter {platform.node() or 'estação'}"[:80], TOKEN_DAYS)
        except RadApiError as exc:
            self._logger.warning("token RAD não criado: %s", exc.code)
            return [_warning("RAD_LINK_FAILED", exc.message)]
        try:
            secret = secret_store.protect(created["token"])
        except OSError:
            self._revoke(client, created.get("id"))
            return [_warning("RAD_LINK_FAILED", "Não foi possível proteger o token neste computador.")]
        if same_account:
            # Renovação: o token anterior deixa de ocupar o limite de 25 tokens da conta.
            self._revoke(client, link.get("token_id"))
        else:
            # Nova conta vinculada: leituras que falharam na conta anterior ganham nova chance.
            self.db.retry_failed_sync()
        self.db.save_rad_link({
            "base_url": self.base_url(),
            "account_email": rad_user.get("email"),
            "rad_user_id": rad_user.get("id"),
            "token_id": created.get("id"),
            "token_secret": secret,
            "token_expires_at": self._expiry(created.get("expires_at")),
            "linked_at": link.get("linked_at") if same_account and link.get("linked_at") else utc_now(),
            "last_error": None,
        })
        self._emit_status()
        return []

    def _revoke(self, client: RadApiClient, token_id: Any) -> None:
        if not token_id:
            return
        try:
            client.revoke_token(str(token_id))
        except RadApiError as exc:
            self._logger.warning("token RAD anterior não revogado: %s", exc.code)

    @staticmethod
    def _expiry(value: Any) -> str:
        parsed = _parse(str(value).replace(" ", "T")) if value else None
        return parsed.isoformat(timespec="milliseconds") if parsed else utc_after(days=TOKEN_DAYS)

    # --- execução ---

    def start(self) -> None:
        if self._thread is None:
            self._thread = threading.Thread(target=self._loop, name="rad-sync", daemon=True)
            self._thread.start()

    def stop(self) -> None:
        self._stop.set()
        self._wake.set()
        if self._thread is not None and self._thread is not threading.current_thread():
            # Uma requisição em andamento termina em até 15 s; o banco só fecha depois.
            self._thread.join(timeout=30)

    def request_stop(self) -> None:
        """Pede o fim do envio sem esperar: o lote em andamento para no próximo registro."""
        self._stop.set()
        self._wake.set()

    def trigger(self) -> None:
        self._wake.set()

    def _loop(self) -> None:
        while not self._stop.is_set():
            self._wake.wait(SYNC_INTERVAL_SECONDS)
            self._wake.clear()
            if self._stop.is_set():
                return
            try:
                self.sync_now()
            except Exception:
                self._logger.exception("falha inesperada na sincronização RAD")

    def sync_now(self) -> dict[str, Any]:
        # Se a sincronização automática estiver em andamento, aguarda e envia o restante.
        if not self._running.acquire(timeout=10):
            return {**self.status(), "sent": 0, "running": True}
        try:
            return self._sync_batch()
        finally:
            self._running.release()

    def _sync_batch(self) -> dict[str, Any]:
        link = self.db.rad_link() or {}
        if not self._linked(link):
            return {**self.status(), "sent": 0}
        try:
            token = secret_store.unprotect(str(link["token_secret"]))
        except (OSError, ValueError):
            self.db.save_rad_link({"token_secret": None, "token_id": None,
                                   "last_error": "Token protegido ilegível nesta conta do Windows. "
                                                 "Um administrador precisa entrar novamente com a conta RAD."})
            self._emit_status()
            return {**self.status(), "sent": 0}
        client = self.auth.client_factory(str(link.get("base_url") or self.base_url()))
        sent = 0
        error: str | None = None
        pending = self.db.pending_sync(include_simulated=bool(link.get("sync_simulated")),
                                       since=self._since(link), limit=SYNC_BATCH)
        for reading in pending:
            if self._stop.is_set():
                break
            try:
                record = client.create_record(token, self._payload(reading))
            except RadUnavailable as exc:
                error = exc.message
                break
            except RadApiError as exc:
                if exc.status == 401:
                    error = "O token de sincronização foi revogado ou expirou. Um administrador precisa entrar novamente com a conta RAD."
                    self.db.save_rad_link({"token_secret": None, "token_id": None})
                    break
                if exc.status in (403, 429):
                    # Conta exige ação no console (senha/MFA) ou limite atingido: tenta de novo depois.
                    error = exc.message
                    break
                self.db.mark_sync_failed(reading["id"], exc.message)
                error = exc.message
                continue
            self.db.mark_synced(reading["id"], record["id"])
            sent += 1
        if not self._stop.is_set():
            self.db.save_rad_link({"last_sync_at": utc_now(), "last_error": error})
            self._emit_status()
        return {**self.status(), "sent": sent}

    @staticmethod
    def _payload(reading: dict[str, Any]) -> dict[str, Any]:
        keys = (
            "id", "cycle_id", "time", "dosimeter_id", "reader_id", "mode", "status",
            "hp10_msv", "hp007_msv", "hp10_counts", "hp007_counts",
            "reread_hp10_counts", "reread_hp007_counts",
            "baseline_hp10_counts", "baseline_hp007_counts",
            "ecc_hp10", "ecc_hp007", "reader_rcf", "operator", "simulated",
        )
        data = {key: reading.get(key) for key in keys}
        data["reading_id"] = data.pop("id")
        data["type"] = "osl_reading"
        data["source"] = "OSLMeter3001A"
        return {
            "name": f"Leitura OSL {reading['dosimeter_id']}"[:200],
            "description": (
                f"Leitora {reading['reader_id']} · {reading['time']} · "
                f"Hp(10) {reading['hp10_msv']:.4f} mSv · Hp(0,07) {reading['hp007_msv']:.4f} mSv · {reading['status']}"
            ),
            "data": data,
        }

    def _emit_status(self) -> None:
        self.auth.emit("rad.sync_changed", self.status())
