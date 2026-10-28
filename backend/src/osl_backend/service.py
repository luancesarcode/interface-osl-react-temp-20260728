from __future__ import annotations

from datetime import datetime, timezone
import json
import logging
from pathlib import Path
import re
import shutil
import threading
import time
from typing import Any, Callable
from uuid import uuid4

from .auth import AuthFault, AuthManager, ClientFactory
from .database import AccountError, Database
from .domain import CalculationSnapshot, calculate_reading, determine_status
from .protocol import INFO_CODES, IncrementalFrameParser, explain_frame, parse_frame
from .reporting import write_pdf, write_xlsx
from .simulator import list_scenarios
from .transport import (
    EquipmentTransport,
    SerialTransport,
    SimulatorTransport,
    available_serial_ports,
)

EventCallback = Callable[[str, dict[str, Any]], None]

STAGE_BY_INFO = {
    "0000000": "idle",
    "0000001": "feeding",
    "0000010": "feeding",
    "0000011": "barcode",
    "0000100": "barcode",
    "0000101": "reading-hp007",
    "0000110": "erasing",
    "0000111": "rereading",
    "0001000": "rereading",
    "0001001": "ejecting",
    "0001010": "ejecting",
    "0001011": "idle",
    "0001100": "mechanical-error",
    "0001101": "idle",
    "0010000": "reading-hp10",
    "0010001": "reading-hp007",
    "0010010": "timeout",
}

# Métodos RPC acessíveis sem sessão. Parar o ciclo é uma ação de segurança e
# nunca depende de login.
PUBLIC_METHODS = {
    "system.get_status",
    "auth.status",
    "auth.login",
    "auth.verify_mfa",
    "auth.logout",
    "cycle.stop",
}
# Disponíveis enquanto a troca obrigatória de senha não foi feita.
PASSWORD_CHANGE_METHODS = {"auth.change_password"}
ADMIN_METHODS = {
    "settings.update",
    "maintenance.send_raw",
    "records.create",
    "records.update",
    "records.delete",
    "users.list",
    "users.create",
    "users.update",
    "users.reset_password",
    "rad.configure",
    "rad.unlink",
    "simulation.configure",
    "simulation.reset",
}


class BackendFault(RuntimeError):
    def __init__(self, code: str, message: str, data: dict[str, Any] | None = None):
        super().__init__(message)
        self.code = code
        self.data = data or {}


class BackendService:
    API_VERSION = "1.0"

    def __init__(
        self,
        data_root: Path,
        emit: EventCallback,
        *,
        transport_kind: str = "serial",
        default_port: str = "COM7",
        rad_client_factory: ClientFactory | None = None,
    ):
        self.data_root = data_root
        self.data_root.mkdir(parents=True, exist_ok=True)
        self.emit = emit
        self.transport_kind = (
            transport_kind if transport_kind in {"simulator", "serial"} else "serial"
        )
        self.default_port = default_port
        self.scenario = "normal"
        self.simulation_seed = 3001
        self.simulation_profile: dict[str, int | float] = {}
        self.transport: EquipmentTransport | None = None
        self.parser = IncrementalFrameParser()
        self.connection = "disconnected"
        self.port: str | None = None
        self.baud = 115200
        self.reader_id = "3001A01"
        self.cycle: dict[str, Any] | None = None
        self.batch: dict[str, Any] | None = None
        self.last_fault: dict[str, Any] | None = None
        self.autotest_values: dict[str, Any] = {}
        self.autotest_active = False
        self._handshake_received = threading.Event()
        self._lock = threading.RLock()
        self._logger = logging.getLogger("osl_backend.service")
        self.db = self._open_database()
        self.auth = AuthManager(
            self.db,
            self.emit,
            keepalive=lambda: self.cycle is not None or self.batch is not None,
            client_factory=rad_client_factory,
        )
        self.auth.start()

    def _open_database(self) -> Database:
        database_dir = self.data_root / "database"
        database_dir.mkdir(parents=True, exist_ok=True)
        path = database_dir / "oslmeter.sqlite3"
        if not path.exists():
            for legacy_name in ("osl_production.sqlite3", "osl_demo.sqlite3"):
                legacy = database_dir / legacy_name
                if legacy.exists():
                    shutil.copy2(legacy, path)
                    break
        return Database(
            path,
            default_simulated=self.transport_kind == "simulator",
        )

    def close(self) -> None:
        self.auth.stop()
        self.disconnect()
        self.db.close()

    def dispatch(self, method: str, params: dict[str, Any] | None = None) -> Any:
        params = params or {}
        handlers: dict[str, Callable[[dict[str, Any]], Any]] = {
            "system.get_status": lambda _p: self.get_status(),
            "serial.list_ports": lambda _p: {"items": available_serial_ports()},
            "equipment.connect": self.connect,
            "equipment.disconnect": lambda _p: self.disconnect(),
            "settings.get": lambda _p: self.db.settings(),
            "settings.update": self.update_settings,
            "auth.status": lambda _p: self.auth.status(),
            "auth.login": self.authenticate,
            "auth.verify_mfa": lambda p: self.auth.verify_mfa(str(p.get("code", ""))),
            "auth.logout": lambda _p: self.auth.logout(),
            "auth.change_password": lambda p: self.auth.change_password(
                str(p.get("current_password", "")), str(p.get("new_password", ""))
            ),
            "users.list": lambda _p: {"items": self.db.list_users()},
            "users.create": self.create_user,
            "users.update": self.update_user,
            "users.reset_password": self.reset_user_password,
            "rad.status": lambda _p: self.auth.sync.status(),
            "rad.sync_now": lambda _p: self.auth.sync.sync_now(),
            "rad.configure": lambda p: self.auth.sync.configure(p),
            "rad.unlink": lambda _p: self.auth.sync.unlink(),
            "cycle.start": self.start_cycle,
            "cycle.stop": lambda _p: self.stop_cycle(),
            "cycle.confirm_barcode": self.confirm_barcode,
            "autotest.start": lambda _p: self.start_autotest(),
            "maintenance.send_raw": self.send_raw_request,
            "records.query": self.query_records,
            "records.create": self.create_record,
            "records.update": self.update_record,
            "records.delete": self.delete_record,
            "export.xlsx": lambda p: self.export_records(p, "xlsx"),
            "export.pdf": lambda p: self.export_records(p, "pdf"),
            "backup.create": lambda _p: self.create_backup(),
            "simulation.list_scenarios": lambda _p: {"items": list_scenarios()},
            "simulation.configure": self.configure_simulation,
            "simulation.reset": lambda _p: self.reset_simulation(),
        }
        handler = handlers.get(method)
        if handler is None:
            raise BackendFault("METHOD_NOT_FOUND", f"Método não suportado: {method}")
        if method.startswith("simulation.") and self.transport_kind != "simulator":
            raise BackendFault("NOT_SIMULATOR", "Disponível apenas com o simulador de bancada.")
        try:
            if method not in PUBLIC_METHODS:
                self.auth.require(
                    admin=method in ADMIN_METHODS,
                    allow_password_change=method in PASSWORD_CHANGE_METHODS,
                )
            return handler(params)
        except AuthFault as exc:
            raise BackendFault(exc.code, str(exc), exc.data) from exc
        except AccountError as exc:
            raise BackendFault(exc.code, str(exc)) from exc

    def get_status(self) -> dict[str, Any]:
        status: dict[str, Any] = {
            "api_version": self.API_VERSION,
            "backend_version": "0.1.0",
            "transport": self.transport_kind,
            "connection": self.connection,
            "port": self.port,
            "baud": self.baud,
            "reader_id": self.reader_id,
            "cycle": self._cycle_public(),
            "batch": dict(self.batch) if self.batch else None,
            "last_fault": self.last_fault,
            "database_path": str(self.db.path),
            "capabilities": [
                "serial",
                "sqlite",
                "autotest",
                "maintenance",
                "backup",
                "export_csv",
                "accounts",
                "rad_sync",
            ],
        }
        if self.transport_kind == "simulator":
            status.update(
                {
                    "scenario": self.scenario,
                    "simulation_seed": self.simulation_seed,
                    "simulation_profile": dict(self.simulation_profile),
                }
            )
            status["capabilities"].append("simulator")
        return status

    def connect(self, params: dict[str, Any]) -> dict[str, Any]:
        if self.connection == "connected":
            return self.get_status()
        self.connection = "connecting"
        self.emit(
            "connection.changed",
            {"status": "connecting", "transport": self.transport_kind},
        )
        try:
            if self.transport_kind == "simulator":
                self.transport = SimulatorTransport(
                    self._on_bytes,
                    self._on_disconnect,
                    scenario=self.scenario,
                    seed=self.simulation_seed,
                )
                if self.simulation_profile:
                    self.transport.engine.configure_profile(**self.simulation_profile)
                self.port = "SIMULADOR_PYTHON"
            else:
                port = str(params.get("port") or self.default_port).strip()
                if not port:
                    raise BackendFault("PORT_REQUIRED", "Selecione uma porta serial")
                self.baud = int(params.get("baud", 115200))
                self.port = port
                self.transport = SerialTransport(
                    port,
                    self.baud,
                    self._on_bytes,
                    self._on_disconnect,
                )
            self.parser.reset()
            self._handshake_received.clear()
            self.transport.open()
            # O Arduino Mega reinicia ao abrir a USB/COM por causa do DTR.
            # Aguarde o bootloader terminar antes de enviar os primeiros
            # frames; sem isso o handshake pode ser perdido na inicializacao.
            if self.transport_kind == "serial":
                time.sleep(2.2)
            self._send(self._configuration_command())
            self._send("#S1%C1001&")
            if self.transport_kind == "serial" and not self._handshake_received.wait(4.0):
                raise BackendFault(
                    "EQUIPMENT_HANDSHAKE_TIMEOUT",
                    (
                        f"Nenhuma resposta do equipamento em {self.port}. "
                        "Confirme a porta e inicie o simulador de bancada."
                    ),
                )
            self.connection = "connected"
            self.emit(
                "connection.changed",
                {
                    "status": "connected",
                    "transport": self.transport_kind,
                    "port": self.port,
                    "baud": self.baud,
                },
            )
            return self.get_status()
        except BackendFault as exc:
            self._close_failed_connection()
            self.connection = "disconnected"
            self.emit(
                "connection.changed",
                {
                    "status": "disconnected",
                    "transport": self.transport_kind,
                    "reason": str(exc),
                    "code": exc.code,
                },
            )
            raise
        except Exception as exc:
            self._close_failed_connection()
            self.connection = "disconnected"
            self.emit(
                "connection.changed",
                {
                    "status": "disconnected",
                    "transport": self.transport_kind,
                    "reason": str(exc),
                    "code": "EQUIPMENT_CONNECT_FAILED",
                },
            )
            raise BackendFault("EQUIPMENT_CONNECT_FAILED", f"Falha ao conectar: {exc}") from exc

    def _close_failed_connection(self) -> None:
        transport, self.transport = self.transport, None
        if transport:
            try:
                transport.close()
            except Exception:
                self._logger.exception("falha ao fechar transporte após erro de conexão")
        self.port = None
        self.parser.reset()

    def disconnect(self) -> dict[str, Any]:
        transport, self.transport = self.transport, None
        if transport:
            try:
                transport.close()
            except Exception:
                self._logger.exception("falha ao fechar transporte")
        self.connection = "disconnected"
        self.port = None
        self.cycle = None
        self.batch = None
        self.parser.reset()
        self.emit(
            "connection.changed",
            {"status": "disconnected", "transport": self.transport_kind},
        )
        return self.get_status()

    def update_settings(self, params: dict[str, Any]) -> dict[str, Any]:
        settings = self.db.update_settings(params)
        if self.connection == "connected":
            self._send(self._configuration_command(settings))
        return settings

    def authenticate(self, params: dict[str, Any]) -> dict[str, Any]:
        username = str(params.get("username", ""))
        password = str(params.get("password", ""))
        if not username or not password:
            raise BackendFault("INVALID_CREDENTIALS", "Usuário e senha são obrigatórios")
        return self.auth.login(username, password)

    def create_user(self, params: dict[str, Any]) -> dict[str, Any]:
        return self.db.create_user(
            str(params.get("username", "")),
            str(params.get("display_name", "")),
            str(params.get("password", "")),
            str(params.get("role", "operator")),
        )

    def update_user(self, params: dict[str, Any]) -> dict[str, Any]:
        changes = {key: params[key] for key in ("display_name", "role", "active") if key in params}
        user = self.db.update_user(
            str(params.get("username", "")),
            changes,
            acting_user=self.auth.current_username() or "",
        )
        self.auth.refresh_user()
        return user

    def reset_user_password(self, params: dict[str, Any]) -> dict[str, Any]:
        username = str(params.get("username", ""))
        self.db.set_password(username, str(params.get("password", "")), must_change=True)
        return {"reset": True, "username": username.strip().lower()}

    def start_cycle(self, params: dict[str, Any]) -> dict[str, Any]:
        if self.connection != "connected" or not self.transport:
            raise BackendFault("NOT_CONNECTED", "Conecte a leitora antes de iniciar")
        if self.cycle is not None or self.batch is not None:
            raise BackendFault("CYCLE_BUSY", "Já existe um ciclo em andamento")
        mode = str(params.get("mode", "automatic"))
        if mode not in {"automatic", "calibration", "erase"}:
            raise BackendFault("INVALID_READING_MODE", "Modo de leitura inválido")
        continuous = bool(params.get("continuous")) and mode == "automatic"
        barcode = str(params.get("barcode") or "0080019824").strip()
        if not re.fullmatch(r"\d{7,10}", barcode):
            raise BackendFault("INVALID_BARCODE", "Código de barras deve conter de 7 a 10 dígitos")
        try:
            dosimeter = self.db.get_dosimeter(barcode)
        except LookupError as exc:
            raise BackendFault(
                "DOSIMETER_NOT_FOUND",
                f"Dosímetro não cadastrado: {barcode}",
            ) from exc
        if continuous:
            self.batch = {
                "batch_id": str(uuid4()),
                "mode": mode,
                "completed_count": 0,
                "last_stage": None,
                "stop_requested": False,
                "started_at": datetime.now(timezone.utc).isoformat(timespec="milliseconds"),
            }
        self._create_cycle(mode, barcode, dosimeter)
        self.last_fault = None
        self._start_current_cycle()
        return self._cycle_public() or {}

    def _create_cycle(
        self,
        mode: str,
        barcode: str,
        dosimeter: dict[str, Any],
    ) -> None:
        cycle_id = str(uuid4())
        self.cycle = {
            "cycle_id": cycle_id,
            "batch_id": self.batch["batch_id"] if self.batch else None,
            "mode": mode,
            "barcode": barcode,
            "stage": "feeding",
            "phase": "primary",
            "primary_counts": {"hp10": None, "hp007": None},
            "reread_counts": {"hp10": None, "hp007": None},
            "dosimeter": dosimeter,
            "barcode_announced": False,
            "simulated": self.transport_kind == "simulator",
            "started_at": datetime.now(timezone.utc).isoformat(timespec="milliseconds"),
            "stop_requested": False,
            "operator": self.auth.current_username(),
        }
        self.emit(
            "cycle.state_changed",
            {
                "cycle_id": cycle_id,
                "batch_id": self.cycle["batch_id"],
                "stage": "feeding",
                "barcode": barcode,
                "mode": mode,
                "completed_count": (
                    self.batch["completed_count"] if self.batch else 0
                ),
            },
        )

    def _start_current_cycle(self) -> None:
        if not self.cycle or self.connection != "connected":
            return
        self._send(self._configuration_command())
        self._send("#S1%C0001&")

    def _continue_automatic_batch(self, batch_id: str, cycle_id: str) -> None:
        with self._lock:
            if (
                not self.batch
                or self.batch["batch_id"] != batch_id
                or self.batch.get("stop_requested")
                or not self.cycle
                or self.cycle["cycle_id"] != cycle_id
                or self.connection != "connected"
            ):
                return
            try:
                self._start_current_cycle()
            except Exception as exc:
                self._logger.exception("falha ao iniciar o próximo dosímetro")
                self._raise_fault(
                    "AUTOMATIC_SEQUENCE_FAILED",
                    f"Falha ao iniciar o próximo dosímetro: {exc}",
                    "timeout",
                )

    def stop_cycle(self) -> dict[str, Any]:
        if not self.cycle:
            return {"stopped": False, "reason": "no_active_cycle"}
        if self.batch:
            self.batch["stop_requested"] = True
        self.cycle["stop_requested"] = True
        self.cycle["stage"] = "stopping"
        self.emit(
            "cycle.state_changed",
            {
                "cycle_id": self.cycle["cycle_id"],
                "stage": "stopping",
                "barcode": self.cycle["barcode"],
            },
        )
        self._send("#S1%C0010&")
        return {"stopped": True}

    def confirm_barcode(self, params: dict[str, Any]) -> dict[str, Any]:
        if not self.cycle:
            raise BackendFault("NO_ACTIVE_CYCLE", "Nenhum ciclo ativo")
        barcode = str(params.get("barcode") or self.cycle["barcode"])
        if barcode != self.cycle["barcode"]:
            self.cycle["barcode"] = barcode
            self.cycle["dosimeter"] = self.db.get_dosimeter(barcode)
        self._send("#S1%C0110&")
        return {"confirmed": True, "barcode": barcode}

    def start_autotest(self) -> dict[str, Any]:
        if self.connection != "connected":
            raise BackendFault("NOT_CONNECTED", "Conecte a leitora antes do autoteste")
        if self.cycle:
            raise BackendFault("CYCLE_BUSY", "Finalize o ciclo antes do autoteste")
        self.autotest_values = {}
        self.autotest_active = False
        self.emit("autotest.updated", {"status": "running", "results": []})

        def begin() -> None:
            if self.connection != "connected" or self.cycle:
                return
            self.autotest_values = {}
            self.autotest_active = True
            try:
                self._send("#S1%C0011&")
            except Exception:
                self._logger.exception("falha ao iniciar autoteste")

        timer = threading.Timer(0.08, begin)
        timer.daemon = True
        timer.start()
        return {"started": True}

    def send_raw_request(self, params: dict[str, Any]) -> dict[str, Any]:
        raw = str(params.get("command", "")).strip()
        if not re.fullmatch(r"#S1%[ -~]+&", raw) or len(raw) > 128:
            raise BackendFault("INVALID_COMMAND", "Comando serial inválido")
        self._send(raw)
        return {"sent": True, "command": raw}

    def query_records(self, params: dict[str, Any]) -> dict[str, Any]:
        return self.db.query(
            str(params.get("dataset", "readings")),
            search=str(params.get("search", "")),
            limit=int(params.get("limit", 500)),
            offset=int(params.get("offset", 0)),
        )

    def create_record(self, params: dict[str, Any]) -> dict[str, Any]:
        return self.db.create_record(str(params["dataset"]), dict(params["value"]))

    def update_record(self, params: dict[str, Any]) -> dict[str, Any]:
        return self.db.update_record(
            str(params["dataset"]),
            str(params["id"]),
            dict(params["value"]),
        )

    def delete_record(self, params: dict[str, Any]) -> dict[str, Any]:
        return self.db.delete_record(str(params["dataset"]), str(params["id"]))

    def export_records(self, params: dict[str, Any], output_format: str) -> dict[str, Any]:
        dataset = str(params.get("dataset", "readings"))
        requested_rows = params.get("rows")
        if requested_rows is None:
            rows = self.db.query(dataset, limit=2000)["items"]
        elif isinstance(requested_rows, list) and all(isinstance(row, dict) for row in requested_rows):
            rows = [dict(row) for row in requested_rows]
        else:
            raise BackendFault("INVALID_EXPORT_ROWS", "As linhas da exportação são inválidas")
        requested_headers = params.get("headers")
        if requested_headers is None:
            headers = None
        elif isinstance(requested_headers, list) and all(isinstance(header, str) for header in requested_headers):
            headers = list(requested_headers)
        else:
            raise BackendFault("INVALID_EXPORT_HEADERS", "As colunas da exportação são inválidas")
        destination_dir = self.data_root / "exports"
        requested_destination = str(params.get("destination", "")).strip()
        destination = Path(requested_destination) if requested_destination else None
        if destination is not None and destination.suffix.lower() != f".{output_format}":
            raise BackendFault(
                "INVALID_EXPORT_DESTINATION",
                f"O arquivo de exportação deve usar a extensão .{output_format}",
            )
        if output_format == "pdf":
            path = write_pdf(rows, dataset, destination_dir, destination=destination, headers=headers)
        else:
            path = write_xlsx(rows, dataset, destination_dir, destination=destination, headers=headers)
        return {"path": str(path), "format": output_format}

    def create_backup(self) -> dict[str, Any]:
        path = self.db.backup(self.data_root / "backups")
        return {"path": str(path)}

    def configure_simulation(self, params: dict[str, Any]) -> dict[str, Any]:
        if self.cycle:
            raise BackendFault("CYCLE_BUSY", "Finalize o ciclo antes de trocar o cenário")
        name = str(params.get("scenario", self.scenario))
        known = {item["name"] for item in list_scenarios()}
        if name not in known:
            raise BackendFault("INVALID_SCENARIO", f"Cenário desconhecido: {name}")
        seed = int(params.get("seed", self.simulation_seed))
        profile_fields = {
            "speed": float,
            "hp10_counts": int,
            "hp007_counts": int,
            "blank_hp10_counts": int,
            "blank_hp007_counts": int,
            "jitter_ms": int,
        }
        profile: dict[str, int | float] = {}
        for field, cast in profile_fields.items():
            value = params.get(field)
            if value is not None:
                profile[field] = cast(value)
        if "speed" in profile and not 0.01 <= float(profile["speed"]) <= 5:
            raise BackendFault("INVALID_PROFILE", "Velocidade deve estar entre 0,01 e 5")
        for field in (
            "hp10_counts",
            "hp007_counts",
            "blank_hp10_counts",
            "blank_hp007_counts",
            "jitter_ms",
        ):
            if field in profile and int(profile[field]) < 0:
                raise BackendFault("INVALID_PROFILE", f"{field} não pode ser negativo")
        self.scenario = name
        self.simulation_seed = seed
        self.simulation_profile = profile
        if isinstance(self.transport, SimulatorTransport):
            self.transport.engine.set_scenario(name, seed=seed)
            if profile:
                self.transport.engine.configure_profile(**profile)
        result = {"scenario": name, "seed": seed, "profile": dict(profile)}
        self.emit("simulation.configuration_changed", result)
        return result

    def reset_simulation(self) -> dict[str, Any]:
        if self.connection != "disconnected":
            raise BackendFault(
                "DISCONNECT_REQUIRED",
                "Desconecte antes de restaurar o ambiente de simulação",
            )
        backup = self.db.reset_environment()
        self.scenario = "normal"
        self.simulation_seed = 3001
        self.simulation_profile = {}
        self.emit(
            "simulation.configuration_changed",
            {"scenario": self.scenario, "seed": self.simulation_seed, "profile": {}},
        )
        return {"reset": True, "backup_path": str(backup)}

    def _configuration_command(self, settings: dict[str, Any] | None = None) -> str:
        settings = settings or self.db.settings()
        mode = "2" if settings["mode"] == "calibration" else "1"
        return (
            f"#S1%M{mode}"
            f"G{int(settings['pmt_gain'])}"
            f"L{int(settings['read_time_ms']):05d}"
            f"P{int(settings['read_led_power'])}"
            f"Z{int(settings['erase_time_ms']):05d}"
            f"Q{int(settings['erase_led_power'])}&"
        )

    def _send(self, raw: str) -> None:
        if not self.transport or not self.transport.is_open:
            raise BackendFault("NOT_CONNECTED", "Transporte do equipamento desconectado")
        self.emit(
            "console.line",
            {
                "time": datetime.now().strftime("%H:%M:%S"),
                "type": "tx",
                "raw": raw,
                "meaning": explain_frame(raw),
            },
        )
        self.transport.write(raw)

    def _on_bytes(self, data: bytes) -> None:
        frames = self.parser.feed(data)
        if self.parser.discarded_bytes:
            self.emit(
                "console.line",
                {
                    "time": datetime.now().strftime("%H:%M:%S"),
                    "type": "warn",
                    "raw": f"{self.parser.discarded_bytes} byte(s) descartado(s)",
                    "meaning": "Ruído ou frame inválido recuperado pelo parser",
                },
            )
            self.parser.discarded_bytes = 0
        for raw in frames:
            self.emit(
                "console.line",
                {
                    "time": datetime.now().strftime("%H:%M:%S"),
                    "type": "rx",
                    "raw": raw,
                    "meaning": explain_frame(raw),
                },
            )
            try:
                self._handle_frame(raw)
            except Exception:
                self._logger.exception("falha ao processar frame %s", raw)

    def _handle_frame(self, raw: str) -> None:
        frame = parse_frame(raw)
        if frame.source != "L":
            return
        if frame.kind == "R":
            self.reader_id = frame.value
            self._handshake_received.set()
            self.emit("reader.identified", {"reader_id": self.reader_id})
            return
        if frame.kind == "I":
            self._handle_info(frame.value)
            return
        if frame.kind == "C":
            self._handle_barcode(frame.value)
            return
        if frame.kind == "T" and frame.value == "000000000":
            self._handle_empty_tower()
            return
        if frame.kind in {"A", "B"}:
            self._handle_count(frame.kind, frame.value)
            return
        if frame.kind in {"L", "E", "F", "V", "M"}:
            self._handle_autotest(frame.kind, frame.value)

    def _handle_info(self, code: str) -> None:
        stage = STAGE_BY_INFO.get(code)
        # O equipamento emite "inicialização/pronto" (0000000) logo após
        # aceitar o Start e "aguardando recarga" (0001011) antes do evento de
        # conclusão. Esses frames não podem fazer a UI regredir visualmente
        # para a etapa 1 enquanto existe um ciclo ativo.
        if self.cycle and code in {"0000000", "0001011"}:
            stage = None
        if self.cycle and stage:
            self.cycle["stage"] = stage
            self.emit(
                "cycle.state_changed",
                {
                    "cycle_id": self.cycle["cycle_id"],
                    "stage": stage,
                    "info_code": code,
                    "message": INFO_CODES.get(code, code),
                    "barcode": self.cycle["barcode"],
                },
            )
        if code == "0000100" and self.cycle:
            if not self.cycle.get("barcode_announced"):
                self.emit(
                    "barcode.received",
                    {
                        "cycle_id": self.cycle["cycle_id"],
                        "barcode": self.cycle["barcode"],
                        "known": self.cycle.get("dosimeter") is not None,
                    },
                )
            if self.cycle.get("dosimeter") is not None:
                self._send("#S1%C0110&")
            else:
                self._send("#S1%C0101&")
        elif code == "0000101" and self.cycle:
            status = self._current_status()
            if self.cycle["mode"] in {"erase", "calibration"} or status == "Need to Erase":
                self.cycle["phase"] = "reread"
                self._send("#S1%C1000&")
            else:
                self._send("#S1%C0100&")
        elif code == "0000111" and self.cycle:
            self.cycle["phase"] = "reread"
        elif code == "0001000" and self.cycle:
            self._send("#S1%C0100&")
        elif code == "0001011" and self.cycle:
            self._complete_cycle()
        elif code == "0001101" and self.cycle:
            cycle_id = self.cycle["cycle_id"]
            self.cycle = None
            self.batch = None
            self.emit(
                "cycle.state_changed",
                {"cycle_id": cycle_id, "stage": "idle", "interrupted": True},
            )
        elif code in {"0001100", "0010010"}:
            fault_code = "MECHANICAL_FAILURE" if code == "0001100" else "COMMUNICATION_TIMEOUT"
            self._raise_fault(fault_code, INFO_CODES[code], stage or "timeout")

    def _handle_barcode(self, raw_value: str) -> None:
        if not self.cycle:
            return
        simulated_source = raw_value.startswith("S")
        barcode = raw_value[1:] if simulated_source else raw_value
        if not re.fullmatch(r"\d{7,10}", barcode):
            self.cycle["dosimeter"] = None
            self.cycle["barcode_announced"] = True
            self.emit(
                "barcode.received",
                {
                    "cycle_id": self.cycle["cycle_id"],
                    "barcode": barcode,
                    "known": False,
                },
            )
            self._raise_fault(
                "INVALID_BARCODE",
                f"Código de barras inválido recebido: {barcode}",
                "barcode",
            )
            return
        try:
            dosimeter = self.db.get_dosimeter(barcode)
        except LookupError:
            if simulated_source:
                today = datetime.now(timezone.utc).date().isoformat()
                dosimeter = self.db.create_record(
                    "dosimeters",
                    {
                        "id": barcode,
                        "ecc_hp10": 1.0,
                        "ecc_hp007": 1.0,
                        "active": True,
                        "begin_date": today,
                        "end_date": "2099-12-31",
                    },
                )
            else:
                dosimeter = None
        self.cycle["barcode"] = barcode
        self.cycle["dosimeter"] = dosimeter
        self.cycle["simulated"] = simulated_source
        self.cycle["barcode_announced"] = True
        self.emit(
            "barcode.received",
            {
                "cycle_id": self.cycle["cycle_id"],
                "barcode": barcode,
                "known": dosimeter is not None,
                "simulated": simulated_source,
            },
        )

    def _handle_empty_tower(self) -> None:
        if not self.cycle or self.cycle.get("stage") not in {
            "idle",
            "feeding",
            "barcode",
        }:
            return
        cycle_id = self.cycle["cycle_id"]
        if self.batch and self.batch["completed_count"] > 0:
            batch = self.batch
            stage = str(batch["last_stage"] or "completed-ready")
            self.cycle = None
            self.batch = None
            self.emit(
                "cycle.state_changed",
                {
                    "cycle_id": cycle_id,
                    "batch_id": batch["batch_id"],
                    "stage": stage,
                    "completed_count": batch["completed_count"],
                },
            )
            self.emit(
                "batch.completed",
                {
                    "batch_id": batch["batch_id"],
                    "stage": stage,
                    "total_readings": batch["completed_count"],
                    "started_at": batch["started_at"],
                    "completed_at": datetime.now(timezone.utc).isoformat(
                        timespec="milliseconds"
                    ),
                },
            )
            return
        self._raise_fault(
            "TOWER_EMPTY",
            "A torre do equipamento está sem dosímetros.",
            "idle",
        )
        self.cycle = None
        self.batch = None
        self.emit(
            "cycle.state_changed",
            {
                "cycle_id": cycle_id,
                "stage": "idle",
                "interrupted": True,
                "reason": "tower_empty",
            },
        )

    def _handle_count(self, kind: str, raw_value: str) -> None:
        try:
            value = max(0, int(raw_value))
        except ValueError:
            self._raise_fault("INVALID_COUNT", f"Contagem inválida: {raw_value}", "timeout")
            return
        if not self.cycle:
            return
        channel = "hp10" if kind == "A" else "hp007"
        target = (
            self.cycle["reread_counts"]
            if self.cycle["phase"] == "reread"
            else self.cycle["primary_counts"]
        )
        target[channel] = value
        if self.cycle["phase"] == "reread":
            dose_msv = 0.0
            stage = "rereading"
        else:
            calculated = self._calculate_current()
            dose_msv = (
                calculated["hp10_msv"]
                if channel == "hp10"
                else calculated["hp007_msv"]
            )
            stage = "reading-hp10" if channel == "hp10" else "reading-hp007"
        self.cycle["stage"] = stage
        self.emit(
            "sample.received",
            {
                "cycle_id": self.cycle["cycle_id"],
                "channel": channel,
                "counts": value,
                "dose_msv": dose_msv,
                "phase": self.cycle["phase"],
                "stage": stage,
            },
        )

    def _calculate_current(self) -> dict[str, Any]:
        if not self.cycle:
            raise BackendFault("NO_ACTIVE_CYCLE", "Nenhum ciclo ativo")
        settings = self.db.settings()
        dosimeter = self.cycle["dosimeter"]
        reader = self.db.get_reader(self.reader_id)
        counts = self.cycle["primary_counts"]
        snapshot = CalculationSnapshot(
            baseline_hp10_counts=int(settings["baseline_hp10_counts"]),
            baseline_hp007_counts=int(settings["baseline_hp007_counts"]),
            ecc_hp10=float(dosimeter["ecc_hp10"]),
            ecc_hp007=float(dosimeter["ecc_hp007"]),
            reader_rcf=float(reader["rcf"]),
        )
        reading = calculate_reading(
            int(counts["hp10"] or 0),
            int(counts["hp007"] or 0),
            snapshot,
        )
        return reading.to_dict()

    def _current_status(self) -> str:
        if not self.cycle:
            return "Ready to Use"
        settings = self.db.settings()
        counts = self.cycle["primary_counts"]
        return determine_status(
            int(counts["hp10"] or 0),
            int(counts["hp007"] or 0),
            int(settings["baseline_hp10_counts"]),
            int(settings["baseline_hp007_counts"]),
        )

    def _complete_cycle(self) -> None:
        if not self.cycle:
            return
        if (
            self.cycle["primary_counts"]["hp10"] is None
            and self.cycle["primary_counts"]["hp007"] is None
        ):
            cycle_id = self.cycle["cycle_id"]
            self.cycle = None
            self.batch = None
            self._raise_fault(
                "BARCODE_REJECTED",
                "Ciclo encerrado sem leitura; confirme o cadastro do código de barras",
                "idle",
            )
            self.emit(
                "cycle.state_changed",
                {"cycle_id": cycle_id, "stage": "idle", "interrupted": True},
            )
            return
        if self.cycle["primary_counts"]["hp10"] is None:
            self.cycle["primary_counts"]["hp10"] = 0
        if self.cycle["primary_counts"]["hp007"] is None:
            self.cycle["primary_counts"]["hp007"] = 0
        calculated = self._calculate_current()
        record = self.db.save_reading(
            {
                "cycle_id": self.cycle["cycle_id"],
                "time": datetime.now(timezone.utc).isoformat(timespec="milliseconds"),
                "dosimeter_id": self.cycle["barcode"],
                "reader_id": self.reader_id,
                "mode": self.cycle["mode"],
                "hp10_counts": calculated["hp10_counts"],
                "hp007_counts": calculated["hp007_counts"],
                "reread_hp10_counts": self.cycle["reread_counts"]["hp10"],
                "reread_hp007_counts": self.cycle["reread_counts"]["hp007"],
                "hp10_msv": calculated["hp10_msv"],
                "hp007_msv": calculated["hp007_msv"],
                "baseline_hp10_counts": calculated["baseline_hp10_counts"],
                "baseline_hp007_counts": calculated["baseline_hp007_counts"],
                "ecc_hp10": calculated["ecc_hp10"],
                "ecc_hp007": calculated["ecc_hp007"],
                "reader_rcf": calculated["reader_rcf"],
                "status": calculated["status"],
                "simulated": bool(
                    self.cycle.get("simulated")
                    or self.transport_kind == "simulator"
                ),
                "operator": self.cycle.get("operator"),
            }
        )
        self.auth.sync.trigger()
        cycle_id = self.cycle["cycle_id"]
        stage = (
            "completed-erase"
            if calculated["status"] == "Need to Erase"
            else "completed-ready"
        )
        batch = self.batch
        if batch and batch["batch_id"] == self.cycle.get("batch_id"):
            batch["completed_count"] += 1
            batch["last_stage"] = stage
        batch_active = bool(batch and not batch.get("stop_requested"))
        self.cycle = None
        self.emit(
            "cycle.completed",
            {
                "cycle_id": cycle_id,
                "stage": stage,
                "record": record,
                "batch_id": batch["batch_id"] if batch else None,
                "batch_active": batch_active,
                "completed_count": batch["completed_count"] if batch else 1,
            },
        )
        if batch and not batch_active:
            self.batch = None
        if batch_active and batch:
            try:
                dosimeter = self.db.get_dosimeter(record["dosimeter_id"])
            except LookupError:
                self.batch = None
                self._raise_fault(
                    "DOSIMETER_NOT_FOUND",
                    f"Dosímetro não cadastrado: {record['dosimeter_id']}",
                    "idle",
                )
                return
            self._create_cycle(str(batch["mode"]), str(record["dosimeter_id"]), dosimeter)
            assert self.cycle is not None
            next_cycle_id = self.cycle["cycle_id"]
            timer = threading.Timer(
                0.15,
                self._continue_automatic_batch,
                args=(str(batch["batch_id"]), next_cycle_id),
            )
            timer.daemon = True
            timer.start()

    def _handle_autotest(self, kind: str, value: str) -> None:
        if not self.autotest_active:
            return
        key_by_kind = {
            "V": "pmt",
            "E": "read_led",
            "F": "erase_led",
            "L": "ref_light",
            "M": "motors",
        }
        key = key_by_kind[kind]
        try:
            numeric = int(value)
        except ValueError:
            numeric = 0
        self.autotest_values[key] = numeric
        results = self._diagnostic_results()
        # Timers muito acelerados podem ser entregues fora da ordem nominal no
        # Windows. A conclusão depende do conjunto completo, não do último tipo.
        completed = len(self.autotest_values) >= 5
        outcome = self._diagnostic_outcome(results) if completed else None
        self.emit(
            "autotest.updated",
            {
                "status": "completed" if completed else "running",
                "outcome": outcome,
                "results": results,
            },
        )
        if completed:
            self.autotest_active = False
            self.db.save_autotest(
                self.reader_id,
                outcome or "failure",
                json.dumps(self.autotest_values, ensure_ascii=False),
            )

    def _diagnostic_results(self) -> list[dict[str, Any]]:
        definitions = {
            "pmt": ("Tensão do PMT", "mV", 950, 1100),
            "read_led": ("Corrente LED de leitura", "mA", 870, 950),
            "erase_led": ("Corrente LED de zeramento", "mA", 870, 980),
            "ref_light": ("Integral de luz de referência", "integral", 11000, 13000),
            "motors": ("Motores", "", 0, 0),
        }
        results: list[dict[str, Any]] = []
        for key, (name, unit, minimum, maximum) in definitions.items():
            value = self.autotest_values.get(key)
            if value is None:
                status = "running"
            elif minimum <= value <= maximum:
                status = "ok"
            elif key != "motors" and minimum * 0.9 <= value <= maximum * 1.1:
                status = "warning"
            else:
                status = "fail"
            results.append(
                {
                    "key": key,
                    "name": name,
                    "value": value,
                    "unit": unit,
                    "reference": f"{minimum}–{maximum}" if minimum != maximum else "0 = OK",
                    "status": status,
                }
            )
        return results

    @staticmethod
    def _diagnostic_outcome(results: list[dict[str, Any]]) -> str:
        statuses = {item["status"] for item in results}
        if "fail" in statuses:
            return "failure"
        if "warning" in statuses:
            return "warning"
        return "success"

    def _raise_fault(self, code: str, message: str, stage: str) -> None:
        cycle_id = self.cycle["cycle_id"] if self.cycle else None
        self.last_fault = {
            "code": code,
            "message": message,
            "stage": stage,
            "cycle_id": cycle_id,
        }
        self.emit("fault.raised", self.last_fault)

    def _on_disconnect(self, reason: str) -> None:
        self.connection = "disconnected"
        self.transport = None
        self.cycle = None
        self.batch = None
        self._raise_fault("SERIAL_DISCONNECTED", reason, "timeout")
        self.emit(
            "connection.changed",
            {
                "status": "disconnected",
                "transport": self.transport_kind,
                "reason": reason,
            },
        )

    def _cycle_public(self) -> dict[str, Any] | None:
        if not self.cycle:
            return None
        return {
            key: value
            for key, value in self.cycle.items()
            if key not in {"dosimeter"}
        }
