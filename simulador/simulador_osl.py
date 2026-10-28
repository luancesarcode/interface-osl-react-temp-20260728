"""Equipamento OSLMeter3001A simulado para bancada.

Este processo Tkinter/headless é executado separadamente da aplicação. Ele
ocupa uma ponta da porta serial virtual e responde ao backend exatamente pelo
mesmo protocolo usado pelo equipamento físico. O Electron nunca o inicia.
"""

from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import queue
import random
import sys
import threading
import time
import tkinter as tk
from tkinter import messagebox, ttk
from typing import Callable

PROJECT_ROOT = Path(__file__).resolve().parents[1]
BACKEND_SRC = PROJECT_ROOT / "backend" / "src"
if str(BACKEND_SRC) not in sys.path:
    sys.path.insert(0, str(BACKEND_SRC))

from osl_backend.protocol import IncrementalFrameParser
from osl_backend.simulator import SCENARIOS, SimulatorEngine, list_scenarios

try:
    import serial
    from serial.tools import list_ports
except ImportError:  # pragma: no cover - depende do ambiente da bancada
    serial = None
    list_ports = None


DEFAULT_PORT = "COM6"
DEFAULT_BAUD = 115200
DEFAULT_TOWER_QUANTITY = 10
DEFAULT_NEED_ERASE_PERCENT = 25


def serial_timestamp() -> str:
    return datetime.now().astimezone().strftime("%H:%M:%S.%f")[:-3]


def generate_dosimeter_ids(quantity: int, seed: int) -> list[str]:
    if not 1 <= quantity <= 500:
        raise ValueError("A quantidade da torre deve estar entre 1 e 500.")
    generator = random.Random(seed ^ 0x3001A)
    identifiers: list[str] = []
    used: set[str] = set()
    while len(identifiers) < quantity:
        identifier = f"008{generator.randrange(10_000_000):07d}"
        if identifier in used:
            continue
        used.add(identifier)
        identifiers.append(identifier)
    return identifiers


def dosimeter_needs_erase(identifier: str, percentage: int) -> bool:
    """Distribui o perfil de forma determinística, sem variar entre ciclos."""
    if not 0 <= percentage <= 100:
        raise ValueError("A porcentagem Need to Erase deve estar entre 0 e 100.")
    return int(identifier) % 100 < percentage


def dosimeter_profile(identifier: str, scenario: str, percentage: int) -> str:
    if scenario in {"precisa_zerar", "somente_zeramento", "saturacao"}:
        return "Need to Erase"
    if scenario in {"normal", "normal_rapido"} and dosimeter_needs_erase(
        identifier, percentage
    ):
        return "Need to Erase"
    return "Ready to Use"


class DosimeterTower:
    def __init__(
        self,
        on_change: Callable[[list[str], str | None], None],
    ):
        self.on_change = on_change
        self._items: list[str] = []
        self._current: str | None = None
        self._lock = threading.RLock()

    def load(self, identifiers: list[str]) -> None:
        if not identifiers:
            raise ValueError("A torre deve conter ao menos um dosímetro.")
        if len(identifiers) > 500:
            raise ValueError("A torre aceita no máximo 500 dosímetros.")
        if any(not identifier.isdigit() or not 7 <= len(identifier) <= 10 for identifier in identifiers):
            raise ValueError("Todos os IDs devem conter de 7 a 10 dígitos.")
        if len(set(identifiers)) != len(identifiers):
            raise ValueError("Os IDs da torre devem ser únicos.")
        with self._lock:
            self._items = list(identifiers)
            self._current = None
        self._notify()

    def next_id(self) -> str | None:
        with self._lock:
            return self._items[0] if self._items else None

    def mark_current(self, identifier: str) -> None:
        with self._lock:
            self._current = identifier
        self._notify()

    def complete(self, identifier: str) -> None:
        with self._lock:
            if self._items and self._items[0] == identifier:
                self._items.pop(0)
            self._current = None
        self._notify()

    def release(self) -> None:
        with self._lock:
            self._current = None
        self._notify()

    def snapshot(self) -> tuple[list[str], str | None]:
        with self._lock:
            return list(self._items), self._current

    def _notify(self) -> None:
        items, current = self.snapshot()
        self.on_change(items, current)


class SessionRecorder:
    def __init__(self, output: Path | None = None):
        self.output = output
        self._lock = threading.RLock()

    def add(self, direction: str, raw: str) -> None:
        if self.output is None:
            return
        entry = {
            "time": datetime.now(timezone.utc).isoformat(timespec="milliseconds"),
            "direction": direction,
            "raw": raw,
        }
        with self._lock:
            self.output.parent.mkdir(parents=True, exist_ok=True)
            with self.output.open("a", encoding="utf-8") as stream:
                stream.write(json.dumps(entry, ensure_ascii=False) + "\n")


class SerialBridge:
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
            raise RuntimeError(
                "pyserial não está instalado. Execute: python -m pip install -r simulador/requirements.txt"
            )
        self.connection = serial.Serial(
            port=self.port,
            baudrate=self.baud,
            bytesize=serial.EIGHTBITS,
            parity=serial.PARITY_NONE,
            stopbits=serial.STOPBITS_ONE,
            timeout=0.05,
            write_timeout=1,
        )
        self._stop.clear()
        self._thread = threading.Thread(
            target=self._read_loop,
            name="osl-simulator-serial",
            daemon=True,
        )
        self._thread.start()

    def close(self) -> None:
        self._stop.set()
        connection, self.connection = self.connection, None
        if connection is not None:
            connection.close()
        self.parser.reset()

    def send(self, data: bytes) -> None:
        if not self.is_open:
            return
        assert self.connection is not None
        with self._write_lock:
            self.connection.write(data)
            self.connection.flush()

    def _read_loop(self) -> None:
        connection = self.connection
        while (
            not self._stop.is_set()
            and connection is not None
            and connection.is_open
        ):
            try:
                data = connection.read(connection.in_waiting or 1)
            except Exception as exc:
                if not self._stop.is_set():
                    self.on_event("error", str(exc))
                return
            for raw in self.parser.feed(data):
                self.on_event("rx", raw)
                self.on_command(raw)


class SimulatorRuntime:
    def __init__(
        self,
        *,
        port: str,
        baud: int,
        scenario: str,
        seed: int,
        speed: float | None,
        hp10: int | None,
        hp007: int | None,
        need_erase_percent: int,
        tower_ids: list[str],
        recorder: SessionRecorder,
        on_event: Callable[[str, str], None],
        on_tower: Callable[[list[str], str | None], None],
    ):
        self.recorder = recorder
        self.on_event = on_event
        self.bridge = SerialBridge(port, baud, self._on_command, on_event)
        self.tower = DosimeterTower(on_tower)
        self.tower.load(tower_ids)
        self._scenario = scenario
        self._seed = seed
        self._speed = speed
        self._hp10 = hp10
        self._hp007 = hp007
        self._need_erase_percent = need_erase_percent
        self.engine = SimulatorEngine(
            self._on_machine_data,
            self._on_disconnect,
            scenario=scenario,
            seed=seed,
            barcode_provider=self.tower.next_id,
            on_cycle_started=self._on_cycle_started,
            on_cycle_finished=self.tower.complete,
        )
        self.configure(
            scenario,
            seed,
            speed,
            hp10,
            hp007,
            need_erase_percent,
        )

    def configure(
        self,
        scenario: str,
        seed: int,
        speed: float | None,
        hp10: int | None,
        hp007: int | None,
        need_erase_percent: int,
    ) -> None:
        if not 0 <= need_erase_percent <= 100:
            raise ValueError("A porcentagem Need to Erase deve estar entre 0 e 100.")
        self._scenario = scenario
        self._seed = seed
        self._speed = speed
        self._hp10 = hp10
        self._hp007 = hp007
        self._need_erase_percent = need_erase_percent
        self.engine.set_scenario(scenario, seed=seed)
        self._apply_base_profile()
        self.on_event(
            "info",
            (
                f"cenário={scenario}; seed={seed}; "
                f"Need to Erase={need_erase_percent}%"
            ),
        )

    def _apply_base_profile(self) -> None:
        profile: dict[str, int | float] = {}
        if self._speed is not None:
            profile["speed"] = self._speed
        if self._hp10 is not None:
            profile["hp10_counts"] = self._hp10
        if self._hp007 is not None:
            profile["hp007_counts"] = self._hp007
        if profile:
            self.engine.configure_profile(**profile)

    def _on_cycle_started(self, identifier: str) -> None:
        # Restaura o cenário-base a cada cartucho para que uma leitura de alta
        # dose não contamine o próximo dosímetro da torre.
        self.engine.set_scenario(self._scenario)
        self._apply_base_profile()
        profile_name = dosimeter_profile(
            identifier,
            self._scenario,
            self._need_erase_percent,
        )
        if profile_name == "Need to Erase" and self._scenario in {
            "normal",
            "normal_rapido",
        }:
            self.engine.configure_profile(
                hp10_counts=12845,
                hp007_counts=13910,
            )
        self.tower.mark_current(identifier)
        self.on_event(
            "info",
            f"dosímetro={identifier}; perfil={profile_name}",
        )

    def connect(self) -> None:
        self.bridge.open()
        self.engine.connect()
        self.on_event("info", "ponte serial conectada")

    def close(self) -> None:
        self.engine.close()
        self.tower.release()
        self.bridge.close()

    def load_tower(self, identifiers: list[str]) -> None:
        if self.engine.running:
            raise RuntimeError("Aguarde o ciclo terminar antes de recarregar a torre.")
        self.tower.load(identifiers)

    def _on_command(self, raw: str) -> None:
        self.recorder.add("RX", raw)
        self.engine.handle_command(raw)
        if raw in {"#S1%C0010&", "#S1%C1010&", "#S1%SC1010&"}:
            self.tower.release()

    def _on_machine_data(self, data: bytes) -> None:
        raw = data.decode("ascii", errors="replace")
        self.recorder.add("TX", raw)
        self.bridge.send(data)
        self.on_event("tx", raw)

    def _on_disconnect(self, reason: str) -> None:
        self.on_event("disconnect", reason)
        self.tower.release()
        self.bridge.close()


class SimulatorApp:
    def __init__(self, root: tk.Tk, args: argparse.Namespace):
        self.root = root
        self.args = args
        self.runtime: SimulatorRuntime | None = None
        self.events: queue.Queue[tuple[str, str, str]] = queue.Queue()
        self.tower_events: queue.Queue[tuple[list[str], str | None]] = queue.Queue()
        self.tower_ids = generate_dosimeter_ids(args.quantity, args.seed)
        self.root.title("OSLMeter3001A — simulador de bancada")
        self.root.geometry("1040x760")
        self.root.minsize(900, 680)
        self._build()
        self.root.after(80, self._drain)
        self.root.protocol("WM_DELETE_WINDOW", self.close)
        if args.auto_connect:
            self.root.after(300, self.connect)

    def _build(self) -> None:
        panel = ttk.Frame(self.root, padding=14)
        panel.pack(fill="both", expand=True)
        ttk.Label(
            panel,
            text="Simulador OSLMeter3001A",
            font=("Segoe UI", 18, "bold"),
        ).pack(anchor="w")
        ttk.Label(
            panel,
            text="Equipamento externo via serial — não é iniciado pelo Electron",
        ).pack(anchor="w", pady=(0, 12))

        controls = ttk.LabelFrame(panel, text="Configuração", padding=10)
        controls.pack(fill="x")
        self.port = tk.StringVar(value=self.args.port)
        self.baud = tk.StringVar(value=str(self.args.baud))
        self.scenario = tk.StringVar(value=self.args.scenario)
        self.seed = tk.StringVar(value=str(self.args.seed))
        self.speed = tk.StringVar(
            value="" if self.args.speed is None else str(self.args.speed)
        )
        self.hp10 = tk.StringVar(
            value="" if self.args.hp10 is None else str(self.args.hp10)
        )
        self.hp007 = tk.StringVar(
            value="" if self.args.hp007 is None else str(self.args.hp007)
        )
        self.need_erase_percent = tk.StringVar(
            value=str(self.args.need_erase_percent)
        )
        self.quantity = tk.StringVar(value=str(self.args.quantity))

        fields = [
            ("Porta", self.port),
            ("Baud", self.baud),
            ("Seed", self.seed),
            ("Velocidade", self.speed),
            ("HP(10)", self.hp10),
            ("HP(0,07)", self.hp007),
        ]
        for index, (label, variable) in enumerate(fields):
            ttk.Label(controls, text=label).grid(
                row=(index // 3) * 2,
                column=index % 3,
                sticky="w",
                padx=4,
            )
            ttk.Entry(controls, textvariable=variable, width=18).grid(
                row=(index // 3) * 2 + 1,
                column=index % 3,
                sticky="ew",
                padx=4,
                pady=(0, 8),
            )
        ttk.Label(controls, text="Cenário").grid(
            row=4, column=0, sticky="w", padx=4
        )
        ttk.Combobox(
            controls,
            textvariable=self.scenario,
            values=tuple(SCENARIOS),
            state="readonly",
            width=28,
        ).grid(row=5, column=0, columnspan=2, sticky="ew", padx=4)
        ttk.Label(controls, text="Need to Erase (%)").grid(
            row=4, column=2, sticky="w", padx=4
        )
        ttk.Spinbox(
            controls,
            from_=0,
            to=100,
            textvariable=self.need_erase_percent,
            width=18,
        ).grid(row=5, column=2, sticky="ew", padx=4)
        for column in range(3):
            controls.columnconfigure(column, weight=1)

        tower = ttk.LabelFrame(panel, text="Torre de dosímetros", padding=10)
        tower.pack(fill="x", pady=(10, 0))
        tower_controls = ttk.Frame(tower)
        tower_controls.pack(side="left", fill="y", padx=(0, 12))
        ttk.Label(tower_controls, text="Quantidade").grid(
            row=0, column=0, sticky="w"
        )
        ttk.Spinbox(
            tower_controls,
            from_=1,
            to=500,
            textvariable=self.quantity,
            width=10,
        ).grid(row=1, column=0, sticky="w", pady=(2, 8))
        ttk.Button(
            tower_controls,
            text="Gerar e carregar IDs",
            command=self.generate_tower,
        ).grid(row=2, column=0, sticky="ew")
        ttk.Label(
            tower_controls,
            text="IDs únicos de 10 dígitos\ngerados a partir da seed.",
            foreground="#555555",
        ).grid(row=3, column=0, sticky="w", pady=(8, 0))
        self.tower_summary = ttk.Label(
            tower_controls,
            text="",
            font=("Segoe UI", 10, "bold"),
        )
        self.tower_summary.grid(row=4, column=0, sticky="w", pady=(12, 0))
        self.tower_current = ttk.Label(tower_controls, text="")
        self.tower_current.grid(row=5, column=0, sticky="w", pady=(3, 0))

        tower_list = ttk.Frame(tower)
        tower_list.pack(side="left", fill="both", expand=True)
        self.tower_tree = ttk.Treeview(
            tower_list,
            columns=("position", "identifier", "profile", "status"),
            show="headings",
            height=6,
        )
        self.tower_tree.heading("position", text="#")
        self.tower_tree.heading("identifier", text="ID do dosímetro")
        self.tower_tree.heading("profile", text="Perfil")
        self.tower_tree.heading("status", text="Situação")
        self.tower_tree.column("position", width=45, minwidth=45, anchor="center")
        self.tower_tree.column("identifier", width=180, minwidth=140, anchor="center")
        self.tower_tree.column("profile", width=130, minwidth=115, anchor="center")
        self.tower_tree.column("status", width=130, minwidth=110, anchor="center")
        tower_scroll = ttk.Scrollbar(
            tower_list,
            orient="vertical",
            command=self.tower_tree.yview,
        )
        self.tower_tree.configure(yscrollcommand=tower_scroll.set)
        self.tower_tree.pack(side="left", fill="both", expand=True)
        tower_scroll.pack(side="right", fill="y")
        self._render_tower(self.tower_ids, None)

        actions = ttk.Frame(panel)
        actions.pack(fill="x", pady=10)
        ttk.Button(actions, text="Atualizar portas", command=self.refresh_ports).pack(
            side="left"
        )
        ttk.Button(actions, text="Conectar", command=self.connect).pack(
            side="left", padx=6
        )
        ttk.Button(actions, text="Desconectar", command=self.disconnect).pack(
            side="left"
        )
        ttk.Button(actions, text="Aplicar perfil", command=self.apply_profile).pack(
            side="left", padx=6
        )

        ttk.Label(
            panel,
            text="Horário          Fluxo       Dados seriais",
            font=("Consolas", 9, "bold"),
        ).pack(anchor="w")
        self.log = tk.Text(
            panel,
            height=13,
            wrap="none",
            state="disabled",
            font=("Consolas", 10),
        )
        self.log.pack(fill="both", expand=True)

    def _values(
        self,
    ) -> tuple[str, int, float | None, int | None, int | None, int]:
        optional_float = (
            float(self.speed.get().replace(",", ".")) if self.speed.get() else None
        )
        return (
            self.scenario.get(),
            int(self.seed.get()),
            optional_float,
            int(self.hp10.get()) if self.hp10.get() else None,
            int(self.hp007.get()) if self.hp007.get() else None,
            int(self.need_erase_percent.get()),
        )

    def _queue_event(self, kind: str, value: str) -> None:
        self.events.put((serial_timestamp(), kind, value))

    def generate_tower(self) -> None:
        try:
            quantity = int(self.quantity.get())
            seed = int(self.seed.get())
            identifiers = generate_dosimeter_ids(quantity, seed)
            if self.runtime:
                self.runtime.load_tower(identifiers)
            else:
                self._render_tower(identifiers, None)
            self.tower_ids = identifiers
            self._queue_event(
                "info",
                f"torre carregada com {quantity} dosímetro(s)",
            )
        except Exception as exc:
            messagebox.showerror("Torre inválida", str(exc))

    def _render_tower(
        self,
        identifiers: list[str],
        current: str | None,
    ) -> None:
        for item in self.tower_tree.get_children():
            self.tower_tree.delete(item)
        for position, identifier in enumerate(identifiers, start=1):
            if identifier == current:
                status = "EM LEITURA"
            elif position == 1:
                status = "PRÓXIMO"
            else:
                status = "AGUARDANDO"
            self.tower_tree.insert(
                "",
                "end",
                values=(
                    position,
                    identifier,
                    dosimeter_profile(
                        identifier,
                        self.scenario.get(),
                        int(self.need_erase_percent.get()),
                    ),
                    status,
                ),
            )
        remaining = len(identifiers)
        self.tower_summary.configure(
            text=f"{remaining} dosímetro(s) na torre"
            if remaining
            else "Torre vazia"
        )
        self.tower_current.configure(
            text=f"Em leitura: {current}" if current else "Em leitura: —"
        )

    def connect(self) -> None:
        if self.runtime:
            return
        try:
            scenario, seed, speed, hp10, hp007, need_erase_percent = self._values()
            self.runtime = SimulatorRuntime(
                port=self.port.get(),
                baud=int(self.baud.get()),
                scenario=scenario,
                seed=seed,
                speed=speed,
                hp10=hp10,
                hp007=hp007,
                need_erase_percent=need_erase_percent,
                tower_ids=self.tower_ids,
                recorder=SessionRecorder(
                    Path(self.args.record).resolve() if self.args.record else None
                ),
                on_event=self._queue_event,
                on_tower=lambda items, current: self.tower_events.put(
                    (items, current)
                ),
            )
            self.runtime.connect()
        except Exception as exc:
            self.runtime = None
            messagebox.showerror("Falha ao conectar", str(exc))

    def disconnect(self) -> None:
        if self.runtime:
            self.runtime.close()
            self.runtime = None
            self._queue_event("info", "desconectado")

    def apply_profile(self) -> None:
        if not self.runtime:
            messagebox.showinfo("Simulador", "Conecte a ponte serial primeiro.")
            return
        try:
            self.runtime.configure(*self._values())
        except Exception as exc:
            messagebox.showerror("Perfil inválido", str(exc))

    def refresh_ports(self) -> None:
        ports = [item.device for item in list_ports.comports()] if list_ports else []
        self._queue_event(
            "info",
            f"portas disponíveis: {', '.join(ports) or 'nenhuma'}",
        )

    def _drain(self) -> None:
        while True:
            try:
                identifiers, current = self.tower_events.get_nowait()
            except queue.Empty:
                break
            self.tower_ids = identifiers
            self._render_tower(identifiers, current)
        while True:
            try:
                timestamp, kind, value = self.events.get_nowait()
            except queue.Empty:
                break
            self.log.configure(state="normal")
            self.log.insert(
                "end",
                f"{timestamp:<16} {kind.upper():<10} {value}\n",
            )
            self.log.see("end")
            self.log.configure(state="disabled")
        self.root.after(80, self._drain)

    def close(self) -> None:
        self.disconnect()
        self.root.destroy()


def run_headless(args: argparse.Namespace) -> None:
    tower_ids = generate_dosimeter_ids(args.quantity, args.seed)
    runtime = SimulatorRuntime(
        port=args.port,
        baud=args.baud,
        scenario=args.scenario,
        seed=args.seed,
        speed=args.speed,
        hp10=args.hp10,
        hp007=args.hp007,
        need_erase_percent=args.need_erase_percent,
        tower_ids=tower_ids,
        recorder=SessionRecorder(Path(args.record).resolve() if args.record else None),
        on_event=lambda kind, value: print(
            f"{serial_timestamp():<16} {kind.upper():<10} {value}",
            flush=True,
        ),
        on_tower=lambda items, current: print(
            (
                f"{serial_timestamp():<16} TORRE      "
                f"restantes={len(items)}; atual={current or '-'}; "
                f"próximo={items[0] if items else '-'}"
            ),
            flush=True,
        ),
    )
    runtime.connect()
    print("Simulador headless ativo. Pressione Ctrl+C para encerrar.", flush=True)
    try:
        while True:
            time.sleep(0.5)
    except KeyboardInterrupt:
        pass
    finally:
        runtime.close()


def self_test() -> None:
    received: list[bytes] = []
    parser = IncrementalFrameParser()
    tower_updates: list[tuple[list[str], str | None]] = []
    tower = DosimeterTower(
        lambda items, current: tower_updates.append((items, current))
    )
    identifiers = generate_dosimeter_ids(2, 3001)
    tower.load(identifiers)
    engine = SimulatorEngine(
        received.append,
        scenario="frames_fragmentados",
        seed=3001,
        barcode_provider=tower.next_id,
        on_cycle_started=tower.mark_current,
        on_cycle_finished=tower.complete,
    )
    engine.configure_profile(speed=0.01)
    engine.connect()
    engine.handle_command("#S1%M1G4L00800P4Z01500Q4&")
    engine.handle_command("#S1%C1001&")
    engine.handle_command("#S1%C0001&")

    frames: list[str] = []
    index = 0

    def wait_for(expected: str, timeout: float = 3.0) -> None:
        nonlocal index
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            while index < len(received):
                frames.extend(parser.feed(received[index]))
                index += 1
            if expected in frames:
                return
            time.sleep(0.01)
        raise AssertionError(f"frame não recebido: {expected}; últimos={frames[-8:]}")

    wait_for(f"#L1%CS{identifiers[0]}&")
    wait_for("#L1%I0000100&")
    engine.handle_command("#S1%C0110&")
    wait_for("#L1%I0000101&")
    engine.handle_command("#S1%C0100&")
    wait_for("#L1%I0001011&")
    assert any(frame.startswith("#L1%A") for frame in frames)
    assert any(frame.startswith("#L1%B") for frame in frames)
    remaining, current = tower.snapshot()
    assert remaining == identifiers[1:]
    assert current is None
    assert tower_updates
    assert len(list_scenarios()) >= 15
    assert dosimeter_needs_erase("0080000000", 100)
    assert not dosimeter_needs_erase("0080000000", 0)
    assert dosimeter_profile("0080000000", "precisa_zerar", 0) == "Need to Erase"
    engine.close()
    print(
        (
            "OK: torre, IDs, motor compartilhado, parser fragmentado e "
            f"{len(list_scenarios())} cenários validados"
        )
    )


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Simulador de bancada do OSLMeter3001A"
    )
    parser.add_argument("--port", default=DEFAULT_PORT)
    parser.add_argument("--baud", type=int, default=DEFAULT_BAUD)
    parser.add_argument("--scenario", choices=tuple(SCENARIOS), default="normal")
    parser.add_argument("--seed", type=int, default=3001)
    parser.add_argument("--speed", type=float)
    parser.add_argument("--hp10", type=int)
    parser.add_argument("--hp007", type=int)
    parser.add_argument(
        "--need-erase-percent",
        type=int,
        default=DEFAULT_NEED_ERASE_PERCENT,
        help="percentual determinístico de dosímetros Need to Erase (0 a 100)",
    )
    parser.add_argument(
        "--quantity",
        type=int,
        default=DEFAULT_TOWER_QUANTITY,
        help="quantidade de dosímetros na torre (1 a 500)",
    )
    parser.add_argument("--record")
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
    if args.headless:
        run_headless(args)
        return

    root = tk.Tk()
    SimulatorApp(root, args)
    root.mainloop()


if __name__ == "__main__":
    for stream in (sys.stdout, sys.stderr):
        reconfigure = getattr(stream, "reconfigure", None)
        if callable(reconfigure):
            reconfigure(encoding="utf-8", errors="replace")
    main()
