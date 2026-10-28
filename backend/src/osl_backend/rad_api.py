"""Cliente HTTP da plataforma RAD Instruments (https://api.radinstruments.com.br).

Usa somente a biblioteca padrão. O login reproduz o fluxo do console web:
GET /auth/session (cookie + token CSRF) → POST /auth/login → POST /auth/mfa/verify,
e depois cria um token pessoal de escrita para sincronizar leituras em /v1/records.
"""
from __future__ import annotations

from http.cookiejar import CookieJar
import json
from typing import Any
from urllib.error import HTTPError, URLError
from urllib.parse import urlsplit
from urllib.request import HTTPCookieProcessor, HTTPRedirectHandler, Request, build_opener

DEFAULT_BASE_URL = "https://api.radinstruments.com.br"
USER_AGENT = "RAD-OSLMeter/3.0"
_LOCAL_HOSTS = {"localhost", "127.0.0.1", "::1"}


class RadApiError(Exception):
    """Resposta de erro tratada pela API (JSON com error.code e error.message)."""

    def __init__(self, status: int, code: str, message: str):
        super().__init__(message)
        self.status = status
        self.code = code
        self.message = message


class RadUnavailable(RadApiError):
    """Servidor fora do ar, sem rede, timeout ou resposta que não é da API."""

    def __init__(self, message: str = "Servidor RAD indisponível.", status: int = 0):
        super().__init__(status, "rad_unavailable", message)


class _NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *_args: Any, **_kwargs: Any) -> None:
        return None


def normalize_base_url(value: str) -> str:
    url = value.strip().rstrip("/")
    parts = urlsplit(url)
    if parts.scheme not in {"https", "http"} or not parts.hostname or parts.path or parts.query:
        raise ValueError("Endereço da API RAD inválido. Use, por exemplo, https://api.radinstruments.com.br")
    # HTTP só para servidores de teste locais. A API real usa o cookie __Host-rad_session
    # (Secure), que o urllib só devolve por HTTPS.
    if parts.scheme == "http" and parts.hostname not in _LOCAL_HOSTS:
        raise ValueError("A API RAD exige HTTPS.")
    return url


class RadApiClient:
    def __init__(self, base_url: str = DEFAULT_BASE_URL, timeout: float = 15.0):
        self.base_url = normalize_base_url(base_url)
        self.timeout = timeout
        self.csrf_token: str | None = None
        self._opener = build_opener(HTTPCookieProcessor(CookieJar()), _NoRedirect())

    # --- transporte ---

    def _request(
        self,
        method: str,
        path: str,
        body: dict[str, Any] | None = None,
        *,
        token: str | None = None,
        csrf: bool = False,
        headers: dict[str, str] | None = None,
    ) -> dict[str, Any] | None:
        data = None
        request_headers = {"Accept": "application/json", "User-Agent": USER_AGENT}
        if body is not None:
            data = json.dumps(body, ensure_ascii=False).encode("utf-8")
            request_headers["Content-Type"] = "application/json; charset=utf-8"
        if token:
            request_headers["Authorization"] = f"Bearer {token}"
        if csrf and self.csrf_token:
            request_headers["X-CSRF-Token"] = self.csrf_token
        request_headers.update(headers or {})
        request = Request(self.base_url + path, data=data, method=method, headers=request_headers)
        try:
            with self._opener.open(request, timeout=self.timeout) as response:
                return self._decode(response.status, response.headers.get("Content-Type", ""), response.read())
        except HTTPError as exc:
            payload = exc.read()
            content_type = exc.headers.get("Content-Type", "") if exc.headers else ""
            if exc.code >= 500 or "json" not in content_type:
                raise RadUnavailable(f"Servidor RAD respondeu HTTP {exc.code}.", exc.code) from exc
            try:
                problem = json.loads(payload.decode("utf-8")).get("error", {})
            except (ValueError, AttributeError):
                problem = {}
            raise RadApiError(
                exc.code,
                str(problem.get("code") or "rad_error"),
                str(problem.get("message") or f"Erro HTTP {exc.code} na API RAD."),
            ) from exc
        except (URLError, TimeoutError, OSError) as exc:
            raise RadUnavailable("Não foi possível alcançar o servidor RAD. Verifique a conexão com a internet.") from exc

    @staticmethod
    def _decode(status: int, content_type: str, payload: bytes) -> dict[str, Any] | None:
        if status == 204 or not payload:
            return None
        if "json" not in content_type:
            # ModSecurity ou proxy podem responder HTML antes da API.
            raise RadUnavailable(f"Resposta inesperada do servidor RAD (HTTP {status}).", status)
        try:
            value = json.loads(payload.decode("utf-8"))
        except ValueError as exc:
            raise RadUnavailable("Resposta inválida do servidor RAD.", status) from exc
        if not isinstance(value, dict):
            raise RadUnavailable("Resposta inválida do servidor RAD.", status)
        return value

    # --- identidade (cookie de sessão + CSRF) ---

    def session(self) -> dict[str, Any]:
        snapshot = self._request("GET", "/auth/session") or {}
        token = snapshot.get("csrf_token")
        if not isinstance(token, str) or not token:
            raise RadUnavailable("A API RAD não retornou a sessão esperada.")
        self.csrf_token = token
        return snapshot

    def login(self, email: str, password: str) -> dict[str, Any]:
        if not self.csrf_token:
            self.session()
        snapshot = self._request("POST", "/auth/login", {"email": email, "password": password}, csrf=True) or {}
        self.csrf_token = snapshot.get("csrf_token") or self.csrf_token
        return snapshot

    def verify_mfa(self, code: str) -> dict[str, Any]:
        snapshot = self._request("POST", "/auth/mfa/verify", {"code": code}, csrf=True) or {}
        self.csrf_token = snapshot.get("csrf_token") or self.csrf_token
        return snapshot

    def create_token(self, name: str, expires_in_days: int, scope: str = "write") -> dict[str, Any]:
        response = self._request(
            "POST", "/v1/tokens",
            {"name": name, "scope": scope, "expires_in_days": expires_in_days},
            csrf=True,
        ) or {}
        data = response.get("data")
        if not isinstance(data, dict) or not isinstance(data.get("token"), str):
            raise RadUnavailable("A API RAD não retornou o token criado.")
        return data

    def revoke_token(self, token_id: str) -> None:
        self._request("DELETE", f"/v1/tokens/{token_id}", csrf=True)

    def logout(self) -> None:
        try:
            self._request("POST", "/auth/logout", {}, csrf=True)
        except RadApiError:
            pass

    # --- registros (token pessoal) ---

    def create_record(self, token: str, payload: dict[str, Any]) -> dict[str, Any]:
        response = self._request("POST", "/v1/records", payload, token=token) or {}
        data = response.get("data")
        if not isinstance(data, dict) or not isinstance(data.get("id"), str):
            raise RadUnavailable("A API RAD não retornou o registro criado.")
        return data
