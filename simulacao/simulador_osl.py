"""Simulador de bancada da leitora OSLMeter3001A.

Compartilha o motor determinístico usado pelo modo demonstração do backend.
Suporta GUI Tkinter, execução headless, porta serial virtual, cenários de
falha, seed reproduzível e gravação JSONL do protocolo.
"""

from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import queue
import sys
import threading
import time
import tkinter as tk
from tkinter import filedialog, messagebox, ttk
from typing import Callable

ROOT_DIR = Path(__file__).resolve().parents[1]
BACKEND_SRC = ROOT_DIR / "backend" / "src"
if str(BACKEND_SRC) not in sys.path:
    sys.path.insert(0, str(BACKEND_SRC))

from osl_backend.protocol import INFO_CODES, IncrementalFrameParser, explain_frame, parse_frame
from osl_backend.simulator import SCENARIOS, SimulatorEngine, list_scenarios

try:
    import serial
    from serial.tools import list_ports
except ImportError:  # pragma: no cover
    serial = None
    list_ports = None


DEFAULT_PORT = "COM6"
DEFAULT_BAUD = 115200


class SessionRecorder:
    def __init__(self, output: Path | None = None):
        self.output = output
        self.entries: list[dict[str, object]] = []
        self._lock = threading.RLock()

    def add(self, direction: str, raw: str, *, detail: str | None = None) -> dict[str, object]:
        entry: dict[str, object] = {
            "time": datetime.now(timezone.utc).isoformat(timespec="milliseconds"),
            "direction": direction,
            "raw": raw,
            "meaning": detail or explain_frame(raw),
        }
        with self._lock:
            self.entries.append(entry)
            if self.output:
                self.output.parent.mkdir(parents=True, exist_ok=True)
                with self.output.open("a", encoding="utf-8") as stream:
                    stream.write(json.dumps(entry, ensure_ascii=False) + "\n")
        return entry

    def export(self, output: Path) -> None:
        output.parent.mkdir(parents=True, exist_ok=True)
        with self._lock, output.open("w", encoding="utf-8") as stream:
            for entry in self.entries:
                stream.write(json.dumps(entry, ensure_ascii=False) + "\n")

    def clear(self) -> None:
        with self._lock:
            self.entries.clear()


class SerialBridge:
    """Ponta da máquina em um par de portas virtuais COM."""

    def __init__(
        self,
        port: str,
        baud: int,
        on_command: Callable[[str], None],
        on_event: Callable[[str, str], None],
    ):
        self.port = port
        self.baud = baud
        self.on_command = on_command
        self.on_event = on_event
        self.connection = None
        self.parser = IncrementalFrameParser()
        self._stop = threading.Event()
        self._thread: threading.Thread | None = None
        self._write_lock = threading.RLock()

    @property
    def is_open(self) -> bool:
        return bool(self.connection and self.connection.is_open)

    def open(self) -> None:
        if serial is None:
            raise RuntimeError("pyserial não está instalado. Execute: python -m pip install pyserial")
        self.connection = serial.Serial(
            port=self.port,
            baudrate=self.baud,
            bytesize=serial.EIGHTBITS,
            parity=serial.PARITY_NONE,
            stopbits=serial.STOPBITS_ONE,
            timeout=0.05,
            write_timeout=1,
            xonxoff=False,
            rtscts=False,
            dsrdtr=False,
        )
        self._stop.clear()
        self._thread = threading.Thread(target=self._read_loop, name="simulador-serial", daemon=True)
        self._thread.start()

    def close(self) -> None:
        self._stop.set()
        connection, self.connection = self.connection, None
        if connection is not None:
            try:
                connection.close()
            except Exception:
                pass
        self.parser.reset()

    def send(self, data: bytes) -> None:
        if not self.is_open:
            return
        assert self.connection is not None
        try:
            with self._write_lock:
                self.connection.write(data)
                self.connection.flush()
        except Exception as exc:
            self.on_event("error", f"Falha ao transmitir: {exc}")

    def _read_loop(self) -> None:
        connection = self.connection
        while not self._stop.is_set() and connection is not None and connection.is_open:
            try:
                data = connection.read(connection.in_waiting or 1)
            except Exception as exc:
                if not self._stop.is_set():
                    self.on_event("error", f"Falha na leitura serial: {exc}")
                return
            if not data:
                continue
            for raw in self.parser.feed(data):
                self.on_event("rx", raw)
                self.on_command(raw)
            if self.parser.discarded_bytes:
                self.on_event(
                    "warn",
                    f"{self.parser.discarded_bytes} byte(s) inválido(s) descartado(s)",
                )
                self.parser.discarded_bytes = 0


class SimulatorRuntime:
    def __init__(
        self,
        *,
        port: str,
        baud: int,
        scenario: str,
        seed: int,
        speed: float | None,
        recorder: SessionRecorder,
        on_event: Callable[[str, str], None],
    ):
        self.port = port
        self.baud = baud
        self.recorder = recorder
        self.on_event = on_event
        self.bridge = SerialBridge(port, baud, self._on_command, self._serial_event)
        self.engine = SimulatorEngine(
            self._on_machine_data,
            self._on_simulated_disconnect,
            scenario=scenario,
            seed=seed,
        )
        if speed is not None:
            self.engine.configure_profile(speed=speed)

    @property
    def connected(self) -> bool:
        return self.bridge.is_open and self.engine.connected

    def connect(self) -> None:
        self.bridge.open()
        self.engine.connect()
        self.on_event("info", f"Porta aberta: {self.port} @ {self.baud} 8N1")

    def close(self) -> None:
        self.engine.close()
        self.bridge.close()

    def set_scenario(self, scenario: str, seed: int, speed: float | None = None) -> None:
        self.engine.set_scenario(scenario, seed=seed)
        if speed is not None:
            self.engine.configure_profile(speed=speed)
        self.on_event("info", f"Cenário ativo: {scenario}; seed={seed}")

    def configure_counts(
        self,
        hp10_counts: int,
        hp007_counts: int,
        blank_hp10_counts: int,
        blank_hp007_counts: int,
    ) -> None:
        self.engine.configure_profile(
            hp10_counts=hp10_counts,
            hp007_counts=hp007_counts,
            blank_hp10_counts=blank_hp10_counts,
            blank_hp007_counts=blank_hp007_counts,
        )

    def inject_command(self, raw: str) -> None:
        self.recorder.add("RX", raw)
        self.on_event("rx", raw)
        self.engine.handle_command(raw)

    def _on_command(self, raw: str) -> None:
        self.recorder.add("RX", raw)
        self.engine.handle_command(raw)

    def _on_machine_data(self, data: bytes) -> None:
        text = data.decode("ascii", errors="ignore")
        self.recorder.add("TX", text, detail="Bloco transmitido pela máquina")
        self.on_event("tx", text)
        self.bridge.send(data)

    def _serial_event(self, kind: str, value: str) -> None:
        if kind in {"warn", "error"}:
            self.recorder.add(kind.upper(), value, detail=value)
        self.on_event(kind, value)

    def _on_simulated_disconnect(self, reason: str) -> None:
        self.recorder.add("ERROR", reason, detail=reason)
        self.on_event("disconnect", reason)
        self.bridge.close()


class SimulatorApp:
    def __init__(
        self,
        root: tk.Tk,
        *,
        port: str,
        baud: int,
        scenario: str,
        seed: int,
        speed: float | None,
        auto_connect: bool,
        record_path: Path | None,
    ):
        self.root = root
        self.root.title("OSLMeter3001A — simulador de bancada")
        self.root.geometry("1050x790")
        self.root.minsize(900, 700)
        self.events: queue.Queue[tuple[str, str]] = queue.Queue()
        self.recorder = SessionRecorder(record_path)
        self.runtime: SimulatorRuntime | None = None
        self._initial = {
            "port": port,
            "baud": baud,
            "scenario": scenario,
            "seed": seed,
            "speed": speed,
        }
        self._build_ui()
        self.root.after(60, self._drain_events)
        self.root.protocol("WM_DELETE_WINDOW", self.close)
        if auto_connect:
            self.root.after(300, self.connect)

    def _build_ui(self) -> None:
        style = ttk.Style()
        try:
            style.theme_use("vista")
        except tk.TclError:
            pass

        main = ttk.Frame(self.root, padding=12)
        main.pack(fill="both", expand=True)
        ttk.Label(main, text="Simulador OSLMeter3001A", font=("Segoe UI", 18, "bold")).pack(anchor="w")
        ttk.Label(
            main,
            text="Mesmo motor do backend • compatível com Java automático e comandos técnicos do Kivy",
            foreground="#555",
        ).pack(anchor="w", pady=(0, 10))

        connection = ttk.LabelFrame(main, text="Comunicação serial virtual", padding=8)
        connection.pack(fill="x")
        self.port_var = tk.StringVar(value=str(self._initial["port"]))
        self.baud_var = tk.StringVar(value=str(self._initial["baud"]))
        ttk.Label(connection, text="Porta da máquina:").grid(row=0, column=0, sticky="w")
        self.port_combo = ttk.Combobox(connection, textvariable=self.port_var, width=12)
        self.port_combo.grid(row=0, column=1, padx=5)
        ttk.Label(connection, text="Baud:").grid(row=0, column=2, sticky="w", padx=(14, 0))
        ttk.Combobox(
            connection,
            textvariable=self.baud_var,
            values=("9600", "19200", "38400", "57600", "115200"),
            width=10,
        ).grid(row=0, column=3, padx=5)
        ttk.Button(connection, text="Atualizar portas", command=self.refresh_ports).grid(row=0, column=4, padx=5)
        self.connect_button = ttk.Button(connection, text="Conectar", command=self.connect)
        self.connect_button.grid(row=0, column=5, padx=5)
        self.disconnect_button = ttk.Button(
            connection,
            text="Desconectar",
            command=self.disconnect,
            state="disabled",
        )
        self.disconnect_button.grid(row=0, column=6, padx=5)
        self.connection_status = tk.StringVar(value="Desconectado")
        ttk.Label(connection, textvariable=self.connection_status).grid(
            row=1,
            column=0,
            columnspan=7,
            sticky="w",
            pady=(7, 0),
        )

        profile = ttk.LabelFrame(main, text="Cenário e perfil reproduzível", padding=8)
        profile.pack(fill="x", pady=8)
        self.scenario_var = tk.StringVar(value=str(self._initial["scenario"]))
        self.seed_var = tk.StringVar(value=str(self._initial["seed"]))
        initial_speed = self._initial["speed"]
        self.speed_var = tk.StringVar(
            value=str(initial_speed if initial_speed is not None else SCENARIOS[self.scenario_var.get()].speed)
        )
        self.hp10_var = tk.StringVar(value="2250")
        self.hp007_var = tk.StringVar(value="2320")
        self.blank_hp10_var = tk.StringVar(value="1950")
        self.blank_hp007_var = tk.StringVar(value="1980")

        ttk.Label(profile, text="Cenário:").grid(row=0, column=0, sticky="w")
        scenario_combo = ttk.Combobox(
            profile,
            textvariable=self.scenario_var,
            values=tuple(SCENARIOS),
            state="readonly",
            width=25,
        )
        scenario_combo.grid(row=0, column=1, padx=5, sticky="w")
        scenario_combo.bind("<<ComboboxSelected>>", lambda _event: self.apply_profile())
        ttk.Label(profile, text="Seed:").grid(row=0, column=2, sticky="w", padx=(14, 0))
        ttk.Entry(profile, textvariable=self.seed_var, width=9).grid(row=0, column=3, padx=5)
        ttk.Label(profile, text="Velocidade:").grid(row=0, column=4, sticky="w", padx=(14, 0))
        ttk.Entry(profile, textvariable=self.speed_var, width=8).grid(row=0, column=5, padx=5)
        ttk.Button(profile, text="Aplicar cenário", command=self.apply_profile).grid(row=0, column=6, padx=5)
        ttk.Button(profile, text="Restaurar", command=self.restore_profile).grid(row=0, column=7, padx=5)

        labels = (
            ("HP(10)", self.hp10_var),
            ("HP(0,07)", self.hp007_var),
            ("Residual HP(10)", self.blank_hp10_var),
            ("Residual HP(0,07)", self.blank_hp007_var),
        )
        for index, (label, variable) in enumerate(labels):
            column = index * 2
            ttk.Label(profile, text=f"{label}:").grid(row=1, column=column, sticky="w", pady=(8, 0))
            ttk.Entry(profile, textvariable=variable, width=12).grid(
                row=1,
                column=column + 1,
                padx=5,
                pady=(8, 0),
                sticky="w",
            )

        actions = ttk.LabelFrame(main, text="Ações da máquina", padding=8)
        actions.pack(fill="x", pady=(0, 8))
        self.action_buttons: list[ttk.Button] = []
        commands = [
            ("Ciclo automático", "#S1%C0001&"),
            ("Confirmar barcode", "#S1%C0110&"),
            ("Zerar", "#S1%C1000&"),
            ("Ejetar", "#S1%C0100&"),
            ("Autoteste", "#S1%C0011&"),
            ("Leitura Kivy", "#S1%SC1001&"),
            ("Zeramento Kivy", "#S1%SC1011&"),
            ("Parar", "#S1%C0010&"),
        ]
        for label, raw in commands:
            button = ttk.Button(
                actions,
                text=label,
                command=lambda value=raw: self.inject(value),
                state="disabled",
            )
            button.pack(side="left", padx=3)
            self.action_buttons.append(button)

        state_frame = ttk.Frame(main)
        state_frame.pack(fill="x", pady=(0, 6))
        self.state_var = tk.StringVar(value="Estado: desconectado")
        self.expected_var = tk.StringVar(value="Próxima ação: conectar a porta virtual")
        ttk.Label(state_frame, textvariable=self.state_var, font=("Segoe UI", 10, "bold")).pack(side="left")
        ttk.Label(state_frame, textvariable=self.expected_var, foreground="#555").pack(side="right")

        monitor = ttk.LabelFrame(main, text="Monitor do protocolo", padding=6)
        monitor.pack(fill="both", expand=True)
        self.log_text = tk.Text(
            monitor,
            height=22,
            state="disabled",
            font=("Consolas", 9),
            wrap="none",
        )
        self.log_text.pack(side="left", fill="both", expand=True)
        scroll = ttk.Scrollbar(monitor, orient="vertical", command=self.log_text.yview)
        scroll.pack(side="right", fill="y")
        self.log_text.configure(yscrollcommand=scroll.set)

        footer = ttk.Frame(main)
        footer.pack(fill="x", pady=(6, 0))
        self.raw_var = tk.StringVar(value="#S1%C0001&")
        ttk.Label(footer, text="Injetar comando:").pack(side="left")
        ttk.Entry(footer, textvariable=self.raw_var, width=34).pack(side="left", padx=5)
        ttk.Button(footer, text="Enviar", command=lambda: self.inject(self.raw_var.get())).pack(side="left")
        ttk.Button(footer, text="Limpar monitor", command=self.clear_monitor).pack(side="right", padx=3)
        ttk.Button(footer, text="Exportar JSONL", command=self.export_jsonl).pack(side="right", padx=3)
        self.refresh_ports()
        self.restore_profile(apply=False)

    def refresh_ports(self) -> None:
        ports = [item.device for item in list_ports.comports()] if list_ports else []
        current = self.port_var.get()
        if current and current not in ports:
            ports.insert(0, current)
        self.port_combo["values"] = tuple(dict.fromkeys(ports))

    def _event(self, kind: str, value: str) -> None:
        self.events.put((kind, value))

    def connect(self) -> None:
        try:
            port = self.port_var.get().strip()
            baud = int(self.baud_var.get())
            seed = int(self.seed_var.get())
            speed = float(self.speed_var.get().replace(",", "."))
            runtime = SimulatorRuntime(
                port=port,
                baud=baud,
                scenario=self.scenario_var.get(),
                seed=seed,
                speed=speed,
                recorder=self.recorder,
                on_event=self._event,
            )
            runtime.configure_counts(
                int(self.hp10_var.get()),
                int(self.hp007_var.get()),
                int(self.blank_hp10_var.get()),
                int(self.blank_hp007_var.get()),
            )
            runtime.connect()
            self.runtime = runtime
        except Exception as exc:
            self.runtime = None
            self.connection_status.set(f"Falha: {exc}")
            messagebox.showerror("Simulador OSL", str(exc), parent=self.root)
            return
        self.connection_status.set(f"Conectado em {port} — {baud} 8N1")
        self.connect_button.configure(state="disabled")
        self.disconnect_button.configure(state="normal")
        for button in self.action_buttons:
            button.configure(state="normal")

    def disconnect(self) -> None:
        if self.runtime:
            self.runtime.close()
        self.runtime = None
        self.connection_status.set("Desconectado")
        self.state_var.set("Estado: desconectado")
        self.expected_var.set("Próxima ação: conectar a porta virtual")
        self.connect_button.configure(state="normal")
        self.disconnect_button.configure(state="disabled")
        for button in self.action_buttons:
            button.configure(state="disabled")

    def apply_profile(self) -> None:
        try:
            scenario = self.scenario_var.get()
            base = SCENARIOS[scenario]
            self.hp10_var.set(str(base.hp10_counts))
            self.hp007_var.set(str(base.hp007_counts))
            self.blank_hp10_var.set(str(base.blank_hp10_counts))
            self.blank_hp007_var.set(str(base.blank_hp007_counts))
            if not self.speed_var.get():
                self.speed_var.set(str(base.speed))
            seed = int(self.seed_var.get())
            speed = float(self.speed_var.get().replace(",", "."))
            if self.runtime:
                self.runtime.set_scenario(scenario, seed, speed)
                self.runtime.configure_counts(
                    int(self.hp10_var.get()),
                    int(self.hp007_var.get()),
                    int(self.blank_hp10_var.get()),
                    int(self.blank_hp007_var.get()),
                )
            self._append("INFO", f"Cenário aplicado: {scenario}; seed={seed}; velocidade={speed}")
        except Exception as exc:
            messagebox.showwarning("Perfil inválido", str(exc), parent=self.root)

    def restore_profile(self, apply: bool = True) -> None:
        scenario = self.scenario_var.get()
        base = SCENARIOS[scenario]
        self.seed_var.set("3001")
        self.speed_var.set(str(base.speed))
        self.hp10_var.set(str(base.hp10_counts))
        self.hp007_var.set(str(base.hp007_counts))
        self.blank_hp10_var.set(str(base.blank_hp10_counts))
        self.blank_hp007_var.set(str(base.blank_hp007_counts))
        if apply:
            self.apply_profile()

    def inject(self, raw: str) -> None:
        if not self.runtime:
            return
        if not raw.startswith("#S1%") or not raw.endswith("&"):
            messagebox.showwarning("Comando inválido", "Use um frame #S1%...&", parent=self.root)
            return
        self.runtime.inject_command(raw)

    def _append(self, direction: str, message: str) -> None:
        stamp = time.strftime("%H:%M:%S")
        self.log_text.configure(state="normal")
        self.log_text.insert("end", f"{stamp} {direction:>5}  {message}\n")
        self.log_text.see("end")
        self.log_text.configure(state="disabled")

    def _drain_events(self) -> None:
        while True:
            try:
                kind, value = self.events.get_nowait()
            except queue.Empty:
                break
            label = {
                "rx": "RX",
                "tx": "TX",
                "warn": "WARN",
                "error": "ERRO",
                "info": "INFO",
                "disconnect": "ERRO",
            }.get(kind, kind.upper())
            self._append(label, value)
            self._update_state(value)
            if kind in {"error", "disconnect"}:
                self.connection_status.set(value)
                if kind == "disconnect":
                    self.disconnect()
        self.root.after(60, self._drain_events)

    def _update_state(self, block: str) -> None:
        parser = IncrementalFrameParser()
        for raw in parser.feed(block):
            try:
                parsed = parse_frame(raw)
            except ValueError:
                continue
            if parsed.kind != "I":
                continue
            meaning = INFO_CODES.get(parsed.value, parsed.value)
            self.state_var.set(f"Estado: {meaning} ({parsed.value})")
            expected = {
                "0000000": "iniciar ciclo, autoteste ou leitura técnica",
                "0000100": "confirmar ou rejeitar o código de barras",
                "0000101": "zerar ou ejetar",
                "0001000": "ejetar o dosímetro",
                "0001011": "inserir novo cartucho",
                "0001100": "corrigir falha e reiniciar",
                "0010010": "verificar comunicação e reiniciar",
            }.get(parsed.value, "aguardar próximo estado")
            self.expected_var.set(f"Próxima ação: {expected}")

    def clear_monitor(self) -> None:
        self.log_text.configure(state="normal")
        self.log_text.delete("1.0", "end")
        self.log_text.configure(state="disabled")
        self.recorder.clear()

    def export_jsonl(self) -> None:
        destination = filedialog.asksaveasfilename(
            parent=self.root,
            title="Exportar sessão",
            defaultextension=".jsonl",
            filetypes=(("JSON Lines", "*.jsonl"), ("Todos os arquivos", "*.*")),
        )
        if destination:
            self.recorder.export(Path(destination))
            self._append("INFO", f"Sessão exportada: {destination}")

    def close(self) -> None:
        self.disconnect()
        self.root.destroy()


def run_headless(args: argparse.Namespace) -> None:
    recorder = SessionRecorder(Path(args.record).resolve() if args.record else None)

    def output(kind: str, value: str) -> None:
        stamp = time.strftime("%H:%M:%S")
        print(f"{stamp} {kind.upper():>5} {value}", flush=True)

    runtime = SimulatorRuntime(
        port=args.port,
        baud=args.baud,
        scenario=args.scenario,
        seed=args.seed,
        speed=args.speed,
        recorder=recorder,
        on_event=output,
    )
    runtime.connect()
    print("Simulador headless ativo. Pressione Ctrl+C para encerrar.", flush=True)
    try:
        while runtime.connected:
            time.sleep(0.2)
    except KeyboardInterrupt:
        pass
    finally:
        runtime.close()


def replay_session(path: Path, port: str, baud: int, speed: float) -> None:
    if serial is None:
        raise RuntimeError("pyserial não está instalado")
    entries: list[dict[str, object]] = []
    with path.open("r", encoding="utf-8") as stream:
        for line in stream:
            item = json.loads(line)
            if item.get("direction") == "TX":
                entries.append(item)
    if not entries:
        raise ValueError("a sessão não contém blocos TX")
    connection = serial.Serial(port, baud, timeout=0.05, write_timeout=1)
    previous: datetime | None = None
    try:
        for item in entries:
            current = datetime.fromisoformat(str(item["time"]))
            if previous is not None:
                delay = max(0.0, (current - previous).total_seconds() * speed)
                time.sleep(min(delay, 5.0))
            raw = str(item["raw"])
            connection.write(raw.encode("ascii", errors="ignore"))
            connection.flush()
            print(f"REPLAY TX {raw}", flush=True)
            previous = current
    finally:
        connection.close()


def self_test() -> None:
    received: list[bytes] = []
    engine = SimulatorEngine(received.append, scenario="frames_fragmentados", seed=3001)
    engine.connect()
    time.sleep(0.08)
    engine.handle_command("#S1%C1001&")
    time.sleep(0.08)
    combined = b"".join(received)
    parser = IncrementalFrameParser()
    frames = parser.feed(combined)
    assert any(frame.startswith("#L1%R3001A01") for frame in frames)
    assert any(frame == "#L1%I0000000&" for frame in frames)
    assert len(list_scenarios()) >= 15
    engine.close()
    print(f"OK: motor compartilhado e {len(list_scenarios())} cenários validados")


def main() -> None:
    parser = argparse.ArgumentParser(description="Simulador serial da leitora OSLMeter3001A")
    parser.add_argument("--port", default=DEFAULT_PORT, help=f"porta da máquina (padrão: {DEFAULT_PORT})")
    parser.add_argument("--baud", type=int, default=DEFAULT_BAUD, help=f"baud rate (padrão: {DEFAULT_BAUD})")
    parser.add_argument("--scenario", choices=tuple(SCENARIOS), default="normal_rapido")
    parser.add_argument("--seed", type=int, default=3001)
    parser.add_argument("--speed", type=float, help="multiplicador dos tempos; valores menores são mais rápidos")
    parser.add_argument("--record", help="arquivo JSONL para gravar a sessão")
    parser.add_argument("--replay", help="reproduz blocos TX de uma sessão JSONL na porta")
    parser.add_argument("--auto-connect", action="store_true")
    parser.add_argument("--headless", action="store_true")
    parser.add_argument("--list-scenarios", action="store_true")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()

    if args.list_scenarios:
        print(json.dumps(list_scenarios(), ensure_ascii=False, indent=2))
        return
    if args.self_test:
        self_test()
        return
    if args.replay:
        replay_session(
            Path(args.replay).resolve(),
            args.port,
            args.baud,
            args.speed if args.speed is not None else 1.0,
        )
        return
    if args.headless:
        run_headless(args)
        return

    root = tk.Tk()
    SimulatorApp(
        root,
        port=args.port,
        baud=args.baud,
        scenario=args.scenario,
        seed=args.seed,
        speed=args.speed,
        auto_connect=args.auto_connect,
        record_path=Path(args.record).resolve() if args.record else None,
    )
    root.mainloop()


if __name__ == "__main__":
    main()
