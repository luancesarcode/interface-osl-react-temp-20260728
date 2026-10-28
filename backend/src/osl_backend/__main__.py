from __future__ import annotations

import argparse
import json
import logging
from logging.handlers import RotatingFileHandler
import os
from pathlib import Path
import sys
import threading
import traceback
from typing import Any

from . import __version__
from .service import BackendFault, BackendService

# Métodos que falam com a API RAD pela rede e por isso rodam fora da fila principal.
NETWORK_METHODS = {"auth.login", "auth.verify_mfa", "rad.sync_now"}


def _force_utf8_stdio() -> None:
    """Garante UTF-8 no canal JSON-RPC mesmo no executável PyInstaller.

    No Windows o exe empacotado ignora PYTHONIOENCODING e usa a página de
    códigos local (ex.: cp1252), o que corrompe acentos para o Electron,
    que sempre decodifica stdout/stdin como UTF-8.
    """
    for name in ("stdin", "stdout", "stderr"):
        stream = getattr(sys, name, None)
        reconfigure = getattr(stream, "reconfigure", None)
        if callable(reconfigure):
            reconfigure(encoding="utf-8", errors="replace")


class JsonRpcServer:
    def __init__(self, data_root: Path, transport: str, port: str):
        self._write_lock = threading.RLock()
        self._workers: list[threading.Thread] = []
        self.service = BackendService(
            data_root,
            self.emit,
            transport_kind=transport,
            default_port=port,
        )

    def send(self, payload: dict[str, Any]) -> None:
        encoded = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
        with self._write_lock:
            sys.stdout.write(encoded + "\n")
            sys.stdout.flush()

    def emit(self, method: str, params: dict[str, Any]) -> None:
        self.send({"jsonrpc": "2.0", "method": "event", "params": {"name": method, "data": params}})

    def run(self) -> None:
        self.emit(
            "backend.ready",
            {
                "backend_version": __version__,
                "api_version": self.service.API_VERSION,
                "transport": self.service.transport_kind,
                "capabilities": self.service.get_status()["capabilities"],
            },
        )
        for line in sys.stdin:
            line = line.strip()
            if not line:
                continue
            try:
                request = json.loads(line)
            except ValueError:
                continue
            if isinstance(request, dict) and request.get("method") in NETWORK_METHODS:
                # Chamadas à API RAD podem levar segundos; a fila principal (inclusive
                # cycle.stop) continua respondendo enquanto elas rodam.
                worker = threading.Thread(target=self.handle, args=(request,), daemon=True)
                self._workers = [thread for thread in self._workers if thread.is_alive()] + [worker]
                worker.start()
            else:
                self.handle(request)
        # Logins e sincronizações em andamento terminam antes de o banco fechar; o envio
        # é avisado primeiro para não começar outro registro durante o encerramento.
        self.service.auth.sync.request_stop()
        for worker in self._workers:
            worker.join(timeout=20)
        self.service.close()

    def handle(self, request: Any) -> None:
        request_id: Any = None
        try:
            if not isinstance(request, dict):
                raise BackendFault("INVALID_REQUEST", "a requisição deve ser um objeto")
            request_id = request.get("id")
            if request.get("jsonrpc") != "2.0":
                raise BackendFault("INVALID_REQUEST", "jsonrpc deve ser '2.0'")
            method = request.get("method")
            if not isinstance(method, str):
                raise BackendFault("INVALID_REQUEST", "method é obrigatório")
            params = request.get("params") or {}
            if not isinstance(params, dict):
                raise BackendFault("INVALID_PARAMS", "params deve ser um objeto")
            result = self.service.dispatch(method, params)
            if request_id is not None:
                self.send({"jsonrpc": "2.0", "id": request_id, "result": result})
        except BackendFault as exc:
            if request_id is not None:
                self.send(
                    {
                        "jsonrpc": "2.0",
                        "id": request_id,
                        "error": {
                            "code": exc.code,
                            "message": str(exc),
                            "data": exc.data,
                        },
                    }
                )
        except Exception as exc:
            logging.getLogger("osl_backend.rpc").exception("erro interno")
            if request_id is not None:
                self.send(
                    {
                        "jsonrpc": "2.0",
                        "id": request_id,
                        "error": {
                            "code": "INTERNAL_ERROR",
                            "message": str(exc),
                        },
                    }
                )


def configure_logging(data_root: Path) -> None:
    log_dir = data_root / "logs"
    log_dir.mkdir(parents=True, exist_ok=True)
    handler = RotatingFileHandler(
        log_dir / "osl-backend.log",
        maxBytes=2_000_000,
        backupCount=5,
        encoding="utf-8",
    )
    stderr_handler = logging.StreamHandler(sys.stderr)
    formatter = logging.Formatter("%(asctime)s %(levelname)s %(name)s %(message)s")
    handler.setFormatter(formatter)
    stderr_handler.setFormatter(formatter)
    logging.basicConfig(level=logging.INFO, handlers=[handler, stderr_handler])


def main() -> None:
    _force_utf8_stdio()
    parser = argparse.ArgumentParser(description="Backend local do OSLMeter3001A")
    parser.add_argument(
        "--data-dir",
        default=os.environ.get("OSL_DATA_DIR", str(Path.cwd() / ".runtime")),
    )
    parser.add_argument(
        "--transport",
        choices=("simulator", "serial"),
        default=os.environ.get("OSL_TRANSPORT", "serial"),
    )
    parser.add_argument(
        "--port",
        default=os.environ.get("OSL_SERIAL_PORT", "COM7"),
    )
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    data_root = Path(args.data_dir).resolve()
    configure_logging(data_root)
    if args.self_test:
        from .protocol import IncrementalFrameParser

        frames = IncrementalFrameParser().feed(b"noise#L1%A000012845&#L1%B000013910&")
        if frames != ["#L1%A000012845&", "#L1%B000013910&"]:
            raise SystemExit("falha no parser")
        sys.stderr.write("OK: backend self-test\n")
        return
    JsonRpcServer(data_root, args.transport, args.port).run()


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        pass
    except Exception:
        traceback.print_exc(file=sys.stderr)
        raise
