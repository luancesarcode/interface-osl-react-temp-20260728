from __future__ import annotations

from datetime import datetime, timezone
import json
import logging
from pathlib import Path
import re
import threading
from typing import Any, Callable
from uuid import uuid4

from .database import Database
from .domain import CalculationSnapshot, calculate_reading, determine_status
from .protocol import INFO_CODES, IncrementalFrameParser, explain_frame, parse_frame
from .reporting import write_pdf, write_xlsx
from .simulator import list_scenarios
from .transport import DemoTransport, EquipmentTransport, SerialTransport, available_serial_ports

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
        initial_mode: str = "demo",
    ):
        self.data_root = data_root
        self.data_root.mkdir(parents=True, exist_ok=True)
        self.emit = emit
        self.mode = initial_mode if initial_mode in {"demo", "hardware"} else "demo"
        self.scenario = "normal_rapido"
        self.transport: EquipmentTransport | None = None
        self.parser = IncrementalFrameParser()
        self.connection = "disconnected"
        self.port: str | None = None
        self.baud = 115200
        self.reader_id = "3001A01"
        self.cycle: dict[str, Any] | None = None
        self.last_fault: dict[str, Any] | None = None
        self.autotest_values: dict[str, Any] = {}
        self.autotest_active = False
        self._lock = threading.RLock()
        self._logger = logging.getLogger("osl_backend.service")
        self.db = self._open_database()

    def _open_database(self) -> Database:
        filename = "osl_demo.sqlite3" if self.mode == "demo" else "osl_production.sqlite3"
        return Database(self.data_root / "database" / filename, demo=self.mode == "demo")

    def close(self) -> None:
        self.disconnect()
        self.db.close()

    def dispatch(self, method: str, params: dict[str, Any] | None = None) -> Any:
        params = params or {}
        handlers: dict[str, Callable[[dict[str, Any]], Any]] = {
            "system.get_status": lambda _p: self.get_status(),
            "system.set_mode": self.set_mode,
            "serial.list_ports": lambda _p: {"items": available_serial_ports()},
            "serial.connect": self.connect,
            "serial.disconnect": lambda _p: self.disconnect(),
            "settings.get": lambda _p: self.db.settings(),
            "settings.update": self.update_settings,
            "auth.login": self.authenticate,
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
            "demo.list_scenarios": lambda _p: {"items": list_scenarios()},
            "demo.set_scenario": self.set_scenario,
            "demo.reset": lambda _p: self.reset_demo(),
        }
        handler = handlers.get(method)
        if handler is None:
            raise BackendFault("METHOD_NOT_FOUND", f"Método não suportado: {method}")
        return handler(params)

    def get_status(self) -> dict[str, Any]:
        return {
            "api_version": self.API_VERSION,
            "backend_version": "0.1.0",
            "mode": self.mode,
            "scenario": self.scenario,
            "connection": self.connection,
            "port": self.port,
            "baud": self.baud,
            "reader_id": self.reader_id,
            "cycle": self._cycle_public(),
            "last_fault": self.last_fault,
            "database_path": str(self.db.path),
            "capabilities": [
                "serial",
                "demo",
                "sqlite",
                "autotest",
                "maintenance",
                "backup",
                "export_csv",
            ],
        }

    def set_mode(self, params: dict[str, Any]) -> dict[str, Any]:
        mode = str(params.get("mode", ""))
        if mode not in {"demo", "hardware"}:
            raise BackendFault("INVALID_MODE", "Modo deve ser 'demo' ou 'hardware'")
        if self.connection != "disconnected" or self.cycle:
            raise BackendFault(
                "MODE_CHANGE_BLOCKED",
                "Desconecte e finalize o ciclo antes de trocar o modo",
            )
        if mode == self.mode:
            return self.get_status()
        self.db.close()
        self.mode = mode
        self.db = self._open_database()
        self.emit("system.mode_changed", {"mode": mode})
        return self.get_status()

    def connect(self, params: dict[str, Any]) -> dict[str, Any]:
        if self.connection == "connected":
            return self.get_status()
        self.connection = "connecting"
        self.emit("connection.changed", {"status": "connecting", "mode": self.mode})
        try:
            if self.mode == "demo":
                seed = int(params.get("seed", 3001))
                self.transport = DemoTransport(
                    self._on_bytes,
                    self._on_disconnect,
                    scenario=self.scenario,
                    seed=seed,
                )
                self.port = "SIMULADOR_INTERNO"
            else:
                port = str(params.get("port", "")).strip()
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
            self.transport.open()
            self.connection = "connected"
            self.emit(
                "connection.changed",
                {
                    "status": "connected",
                    "mode": self.mode,
                    "port": self.port,
                    "baud": self.baud,
                },
            )
            self._send(self._configuration_command())
            self._send("#S1%C1001&")
            return self.get_status()
        except BackendFault:
            self.connection = "disconnected"
            self.transport = None
            raise
        except Exception as exc:
            self.connection = "disconnected"
            self.transport = None
            raise BackendFault("SERIAL_CONNECT_FAILED", f"Falha ao conectar: {exc}") from exc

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
        self.parser.reset()
        self.emit("connection.changed", {"status": "disconnected", "mode": self.mode})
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
        result = self.db.authenticate(username, password)
        if not result["authenticated"]:
            raise BackendFault("INVALID_CREDENTIALS", "Usuário ou senha inválidos")
        return result

    def start_cycle(self, params: dict[str, Any]) -> dict[str, Any]:
        if self.connection != "connected" or not self.transport:
            raise BackendFault("NOT_CONNECTED", "Conecte a leitora antes de iniciar")
        if self.cycle is not None:
            raise BackendFault("CYCLE_BUSY", "Já existe um ciclo em andamento")
        mode = str(params.get("mode", "automatic"))
        if mode not in {"automatic", "calibration", "erase"}:
            raise BackendFault("INVALID_READING_MODE", "Modo de leitura inválido")
        barcode = str(params.get("barcode") or "0080019824").strip()
        if not re.fullmatch(r"\d{7,10}", barcode):
            raise BackendFault("INVALID_BARCODE", "Código de barras deve conter de 7 a 10 dígitos")
        try:
            dosimeter = self.db.get_dosimeter(barcode)
        except LookupError:
            if self.mode == "demo":
                raise BackendFault("DOSIMETER_NOT_FOUND", f"Dosímetro não cadastrado: {barcode}")
            raise
        cycle_id = str(uuid4())
        self.cycle = {
            "cycle_id": cycle_id,
            "mode": mode,
            "barcode": barcode,
            "stage": "feeding",
            "phase": "primary",
            "primary_counts": {"hp10": None, "hp007": None},
            "reread_counts": {"hp10": None, "hp007": None},
            "dosimeter": dosimeter,
            "started_at": datetime.now(timezone.utc).isoformat(timespec="milliseconds"),
            "stop_requested": False,
        }
        self.last_fault = None
        self.emit(
            "cycle.state_changed",
            {
                "cycle_id": cycle_id,
                "stage": "feeding",
                "barcode": barcode,
                "mode": mode,
            },
        )
        self._send(self._configuration_command())
        self._send("#S1%C0001&")
        return self._cycle_public() or {}

    def stop_cycle(self) -> dict[str, Any]:
        if not self.cycle:
            return {"stopped": False, "reason": "no_active_cycle"}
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
        rows = self.db.query(dataset, limit=2000)["items"]
        destination_dir = self.data_root / "exports"
        if output_format == "pdf":
            path = write_pdf(rows, dataset, destination_dir)
        else:
            path = write_xlsx(rows, dataset, destination_dir)
        return {"path": str(path), "format": output_format}

    def create_backup(self) -> dict[str, Any]:
        path = self.db.backup(self.data_root / "backups")
        return {"path": str(path)}

    def set_scenario(self, params: dict[str, Any]) -> dict[str, Any]:
        if self.mode != "demo":
            raise BackendFault("DEMO_ONLY", "Cenários existem somente no modo demonstração")
        if self.cycle:
            raise BackendFault("CYCLE_BUSY", "Finalize o ciclo antes de trocar o cenário")
        name = str(params.get("scenario", ""))
        known = {item["name"] for item in list_scenarios()}
        if name not in known:
            raise BackendFault("INVALID_SCENARIO", f"Cenário desconhecido: {name}")
        self.scenario = name
        if isinstance(self.transport, DemoTransport):
            self.transport.engine.set_scenario(name, seed=int(params.get("seed", 3001)))
        self.emit("demo.scenario_changed", {"scenario": name})
        return {"scenario": name}

    def reset_demo(self) -> dict[str, Any]:
        if self.connection != "disconnected":
            raise BackendFault("DISCONNECT_REQUIRED", "Desconecte antes de restaurar a demonstração")
        self.db.reset_demo()
        return {"reset": True}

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
            self.emit("reader.identified", {"reader_id": self.reader_id})
            return
        if frame.kind == "I":
            self._handle_info(frame.value)
            return
        if frame.kind in {"A", "B"}:
            self._handle_count(frame.kind, frame.value)
            return
        if frame.kind in {"L", "E", "F", "V", "M"}:
            self._handle_autotest(frame.kind, frame.value)

    def _handle_info(self, code: str) -> None:
        stage = STAGE_BY_INFO.get(code)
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
            self.emit(
                "barcode.received",
                {
                    "cycle_id": self.cycle["cycle_id"],
                    "barcode": self.cycle["barcode"],
                    "known": True,
                },
            )
            self._send("#S1%C0110&")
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
            self.emit(
                "cycle.state_changed",
                {"cycle_id": cycle_id, "stage": "idle", "interrupted": True},
            )
        elif code in {"0001100", "0010010"}:
            fault_code = "MECHANICAL_FAILURE" if code == "0001100" else "COMMUNICATION_TIMEOUT"
            self._raise_fault(fault_code, INFO_CODES[code], stage or "timeout")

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
                "simulated": self.mode == "demo",
            }
        )
        cycle_id = self.cycle["cycle_id"]
        stage = (
            "completed-erase"
            if calculated["status"] == "Need to Erase"
            else "completed-ready"
        )
        self.cycle = None
        self.emit(
            "cycle.completed",
            {
                "cycle_id": cycle_id,
                "stage": stage,
                "record": record,
            },
        )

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
        completed = kind == "M" and len(self.autotest_values) >= 5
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
        self._raise_fault("SERIAL_DISCONNECTED", reason, "timeout")
        self.emit(
            "connection.changed",
            {"status": "disconnected", "mode": self.mode, "reason": reason},
        )

    def _cycle_public(self) -> dict[str, Any] | None:
        if not self.cycle:
            return None
        return {
            key: value
            for key, value in self.cycle.items()
            if key not in {"dosimeter"}
        }
