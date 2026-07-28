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


class JsonRpcServer:
    def __init__(self, data_root: Path, mode: str):
        self._write_lock = threading.RLock()
        self.service = BackendService(data_root, self.emit, initial_mode=mode)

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
                "mode": self.service.mode,
                "capabilities": self.service.get_status()["capabilities"],
            },
        )
        for line in sys.stdin:
            line = line.strip()
            if not line:
                continue
            request_id: Any = None
            try:
                request = json.loads(line)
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
        self.service.close()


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
    parser = argparse.ArgumentParser(description="Backend local do OSLMeter3001A")
    parser.add_argument(
        "--data-dir",
        default=os.environ.get("OSL_DATA_DIR", str(Path.cwd() / ".runtime")),
    )
    parser.add_argument(
        "--mode",
        choices=("demo", "hardware"),
        default=os.environ.get("OSL_DEFAULT_MODE", "demo"),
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
    JsonRpcServer(data_root, args.mode).run()


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        pass
    except Exception:
        traceback.print_exc(file=sys.stderr)
        raise

