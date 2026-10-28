from __future__ import annotations

from dataclasses import dataclass, replace
import random
import re
import threading
from typing import Callable

from .protocol import build_reader_frame


@dataclass(frozen=True)
class Scenario:
    name: str
    hp10_counts: int = 2250
    hp007_counts: int = 2320
    blank_hp10_counts: int = 1950
    blank_hp007_counts: int = 1980
    autotest: str = "success"
    fault: str | None = None
    delivery: str = "normal"
    speed: float = 1.0
    jitter_ms: int = 0


# speed=1.0 reproduz o ritmo real do equipamento;
# valores menores aceleram o relógio para validações rápidas e testes.
SCENARIOS: dict[str, Scenario] = {
    "normal": Scenario("normal", speed=1.0),
    "normal_rapido": Scenario("normal_rapido", speed=0.15),
    "precisa_zerar": Scenario(
        "precisa_zerar",
        hp10_counts=12845,
        hp007_counts=13910,
        speed=1.0,
    ),
    "somente_zeramento": Scenario(
        "somente_zeramento",
        hp10_counts=9000,
        hp007_counts=9500,
        speed=1.0,
    ),
    "barcode_desconhecido": Scenario("barcode_desconhecido", fault="barcode", speed=1.0),
    "autoteste_alerta": Scenario("autoteste_alerta", autotest="warning", speed=1.0),
    "autoteste_falha": Scenario("autoteste_falha", autotest="failure", speed=1.0),
    "falha_mecanica": Scenario("falha_mecanica", fault="mechanical", speed=1.0),
    "timeout_hp10": Scenario("timeout_hp10", fault="timeout_hp10", speed=1.0),
    "timeout_hp007": Scenario("timeout_hp007", fault="timeout_hp007", speed=1.0),
    "desconexao_durante_ciclo": Scenario(
        "desconexao_durante_ciclo",
        fault="disconnect",
        speed=1.0,
    ),
    "frames_fragmentados": Scenario("frames_fragmentados", delivery="fragmented", speed=1.0),
    "frames_concatenados": Scenario("frames_concatenados", delivery="concatenated", speed=1.0),
    "frame_corrompido": Scenario("frame_corrompido", delivery="corrupted", speed=1.0),
    "frame_duplicado": Scenario("frame_duplicado", delivery="duplicate", speed=1.0),
    "frame_perdido": Scenario("frame_perdido", delivery="drop", speed=1.0),
    "frame_desconhecido": Scenario("frame_desconhecido", delivery="unknown", speed=1.0),
    "ruido_serial": Scenario("ruido_serial", delivery="noise", speed=1.0),
    "atraso_jitter": Scenario("atraso_jitter", speed=1.0, jitter_ms=180),
    "saturacao": Scenario(
        "saturacao",
        hp10_counts=999_999_999,
        hp007_counts=999_999_999,
        speed=1.0,
    ),
}


def list_scenarios() -> list[dict[str, object]]:
    return [
        {
            "name": item.name,
            "fault": item.fault,
            "delivery": item.delivery,
            "speed": item.speed,
            "hp10_counts": item.hp10_counts,
            "hp007_counts": item.hp007_counts,
            "blank_hp10_counts": item.blank_hp10_counts,
            "blank_hp007_counts": item.blank_hp007_counts,
            "jitter_ms": item.jitter_ms,
        }
        for item in SCENARIOS.values()
    ]


class SimulatorEngine:
    """Motor determinístico da leitora, independente de Tkinter e de COM."""

    def __init__(
        self,
        on_data: Callable[[bytes], None],
        on_disconnect: Callable[[str], None] | None = None,
        *,
        scenario: str = "normal",
        seed: int = 3001,
        barcode_provider: Callable[[], str | None] | None = None,
        on_cycle_started: Callable[[str], None] | None = None,
        on_cycle_finished: Callable[[str], None] | None = None,
    ):
        if scenario not in SCENARIOS:
            raise ValueError(f"cenário desconhecido: {scenario}")
        self.on_data = on_data
        self.on_disconnect = on_disconnect or (lambda _reason: None)
        self.scenario = SCENARIOS[scenario]
        self.random = random.Random(seed)
        self.reader_id = "3001A01"
        self.barcode_provider = barcode_provider
        self.on_cycle_started = on_cycle_started or (lambda _barcode: None)
        self.on_cycle_finished = on_cycle_finished or (lambda _barcode: None)
        self.active_barcode: str | None = None
        self.connected = False
        self.running = False
        self.waiting_barcode = False
        self.waiting_erase = False
        self.generation = 0
        self.mode = "1"
        self.gain = 4
        self.read_time_ms = 3000
        self.read_power = 4
        self.erase_time_ms = 5000
        self.erase_power = 4
        self._timers: list[threading.Timer] = []
        self._lock = threading.RLock()
        self._corruption_sent = False
        self._fault_delivery_sent = False

    def set_scenario(self, name: str, *, seed: int | None = None) -> None:
        if name not in SCENARIOS:
            raise ValueError(f"cenário desconhecido: {name}")
        with self._lock:
            self.scenario = SCENARIOS[name]
            if seed is not None:
                self.random.seed(seed)
            self._corruption_sent = False
            self._fault_delivery_sent = False

    def configure_profile(self, **values: object) -> None:
        allowed = {
            "hp10_counts",
            "hp007_counts",
            "blank_hp10_counts",
            "blank_hp007_counts",
            "speed",
            "jitter_ms",
        }
        unknown = set(values) - allowed
        if unknown:
            raise ValueError(f"campos de perfil inválidos: {sorted(unknown)}")
        self.scenario = replace(self.scenario, **values)

    def connect(self) -> None:
        with self._lock:
            self.connected = True
            self.generation += 1
        self._schedule(40, lambda: self._emit_many([
            build_reader_frame("R", self.reader_id),
            build_reader_frame("I", "0000000"),
        ]))

    def close(self) -> None:
        with self._lock:
            self.connected = False
            self.running = False
            self.active_barcode = None
            self.generation += 1
            timers, self._timers = self._timers, []
        for timer in timers:
            timer.cancel()

    def handle_command(self, raw: str) -> None:
        if not self.connected or not raw.startswith("#S1%") or not raw.endswith("&"):
            return
        body = raw[4:-1]
        if body.startswith("M"):
            self._configure(body)
            return
        handlers: dict[str, Callable[[], None]] = {
            "C1001": self._handshake,
            "C0001": self._start,
            "C0010": self._stop,
            "C0011": self._autotest,
            "C0110": self._confirm_barcode,
            "C0101": self._reject_barcode,
            "C1000": self._erase,
            "C0100": self._eject,
            "C1010": self._stop,
            "SC1001": self._technical_read,
            "SC1010": self._stop,
            "SC1011": self._technical_erase,
            "SC1100": lambda: self._emit(build_reader_frame("D", "000001250")),
        }
        handler = handlers.get(body)
        if handler:
            handler()

    def _schedule(self, delay_ms: int, callback: Callable[[], None]) -> None:
        generation = self.generation
        jitter = self.random.randint(0, max(0, self.scenario.jitter_ms))
        seconds = max(0.001, (delay_ms * self.scenario.speed + jitter) / 1000)

        def guarded() -> None:
            with self._lock:
                if not self.connected or generation != self.generation:
                    return
            callback()

        timer = threading.Timer(seconds, guarded)
        timer.daemon = True
        with self._lock:
            self._timers.append(timer)
        timer.start()

    def _emit(self, raw: str) -> None:
        if not self.connected:
            return
        encoded = raw.encode("ascii")
        delivery = self.scenario.delivery
        if delivery == "corrupted" and not self._corruption_sent and raw.startswith("#L1%A"):
            self._corruption_sent = True
            self.on_data(b"ruido#L1%A12X&")
            self._schedule(30, lambda: self.on_data(encoded))
            return
        if delivery == "duplicate" and not self._fault_delivery_sent and raw.startswith("#L1%A"):
            self._fault_delivery_sent = True
            self.on_data(encoded)
            self.on_data(encoded)
            return
        if delivery == "drop" and not self._fault_delivery_sent and raw.startswith("#L1%A"):
            self._fault_delivery_sent = True
            return
        if delivery == "unknown" and not self._fault_delivery_sent and raw.startswith("#L1%A"):
            self._fault_delivery_sent = True
            self.on_data(b"#L1%X0000001&")
            self.on_data(encoded)
            return
        if delivery == "noise" and not self._fault_delivery_sent and raw.startswith("#L1%A"):
            self._fault_delivery_sent = True
            self.on_data(b"\x00???RUIDO")
            self.on_data(encoded)
            return
        if delivery == "fragmented" and len(encoded) > 5:
            first = max(2, len(encoded) // 3)
            second = max(first + 1, (len(encoded) * 2) // 3)
            self.on_data(encoded[:first])
            self.on_data(encoded[first:second])
            self.on_data(encoded[second:])
            return
        self.on_data(encoded)

    def _emit_many(self, frames: list[str]) -> None:
        if self.scenario.delivery == "concatenated":
            self.on_data("".join(frames).encode("ascii"))
            return
        if self.scenario.delivery == "fragmented":
            payload = "".join(frames).encode("ascii")
            first = max(2, len(payload) // 3)
            second = max(first + 1, (len(payload) * 2) // 3)
            self.on_data(payload[:first])
            self.on_data(payload[first:second])
            self.on_data(payload[second:])
            return
        for index, raw in enumerate(frames):
            if index == 0:
                self._emit(raw)
            else:
                self._schedule(index * 15, lambda value=raw: self._emit(value))

    def _state(self, code: str) -> None:
        self._emit(build_reader_frame("I", code))

    def _configure(self, body: str) -> None:
        match = re.fullmatch(r"M([12])G(\d)L(\d{5})P(\d)Z(\d{5})Q(\d)", body)
        if match:
            self.mode = match.group(1)
            self.gain = int(match.group(2))
            self.read_time_ms = int(match.group(3))
            self.read_power = int(match.group(4))
            self.erase_time_ms = int(match.group(5))
            self.erase_power = int(match.group(6))
        self._schedule(20, lambda: self._emit_many([
            build_reader_frame("R", self.reader_id),
            build_reader_frame("L", f"{1240 + self.gain * 10:07d}"),
            build_reader_frame("E", f"{890 + self.read_power * 5:07d}"),
            build_reader_frame("F", f"{938 + self.erase_power * 5:07d}"),
            build_reader_frame("V", "0001039"),
            build_reader_frame("M", "0000000"),
        ]))

    def _handshake(self) -> None:
        self._emit_many([
            build_reader_frame("R", self.reader_id),
            build_reader_frame("I", "0000000"),
        ])

    def _start(self) -> None:
        if self.running:
            return
        barcode = (
            self.barcode_provider()
            if self.barcode_provider is not None
            else "0080019824"
        )
        if barcode is None:
            self._emit(build_reader_frame("T", "000000000"))
            self._schedule(80, lambda: self._state("0001011"))
            return
        if not re.fullmatch(r"\d{7,10}", barcode):
            raise ValueError(f"ID de dosímetro inválido na torre: {barcode}")
        self.generation += 1
        self.running = True
        self.active_barcode = barcode
        self.on_cycle_started(barcode)
        self.waiting_barcode = False
        self.waiting_erase = False
        if self.scenario.fault == "mechanical":
            self._schedule(2000, lambda: self._state("0001100"))
            return
        # Alimentação mecânica no ritmo do equipamento (~5 s até o barcode).
        self._schedule(300, lambda: self._state("0000000"))
        self._schedule(1200, lambda: self._state("0000001"))
        self._schedule(2400, lambda: self._state("0000010"))
        self._schedule(3600, lambda: self._state("0000011"))

        def barcode() -> None:
            self.waiting_barcode = True
            if self.active_barcode:
                marker = "S" if self.barcode_provider is not None else ""
                self._emit(
                    build_reader_frame("C", f"{marker}{self.active_barcode}")
                )
            self._state("0000100")

        self._schedule(4800, barcode)
        if self.scenario.fault == "disconnect":
            self._schedule(9000, self._disconnect_fault)

    def _confirm_barcode(self) -> None:
        if not self.running or not self.waiting_barcode:
            return
        self.waiting_barcode = False
        if self.scenario.fault == "barcode":
            self._schedule(800, self._reject_barcode)
            return
        self._schedule(800, self._read_automatic)

    def _read_automatic(self) -> None:
        # Cada canal respeita o tempo de leitura configurado (padrão 3000 ms),
        # como no hardware real.
        read_ms = max(800, self.read_time_ms)
        if self.scenario.fault == "timeout_hp10":
            self._schedule(read_ms // 2, lambda: self._state("0010010"))
            return
        hp10 = max(0, self.scenario.hp10_counts + self.random.randint(-12, 12))
        hp007 = max(0, self.scenario.hp007_counts + self.random.randint(-12, 12))
        self._schedule(read_ms, lambda: self._emit(build_reader_frame("A", f"{hp10:09d}")))
        self._schedule(read_ms + 300, lambda: self._state("0010000"))
        if self.scenario.fault == "timeout_hp007":
            self._schedule(read_ms + read_ms // 2, lambda: self._state("0010010"))
            return
        self._schedule(2 * read_ms, lambda: self._emit(build_reader_frame("B", f"{hp007:09d}")))
        self._schedule(2 * read_ms + 300, lambda: self._state("0010001"))

        def finished() -> None:
            self.waiting_erase = True
            self._state("0000101")

        self._schedule(2 * read_ms + 800, finished)

    def _erase(self) -> None:
        if not self.running:
            return
        self.waiting_erase = False
        self._state("0000110")
        erase_ms = max(1500, min(self.erase_time_ms, 8000))
        self._schedule(int(erase_ms * 0.7), lambda: self._state("0000111"))

        def reread() -> None:
            self._emit_many([
                build_reader_frame("A", f"{self.scenario.blank_hp10_counts:09d}"),
                build_reader_frame("B", f"{self.scenario.blank_hp007_counts:09d}"),
            ])
            self._schedule(400, lambda: self._state("0001000"))

        self._schedule(erase_ms, reread)

    def _eject(self) -> None:
        if not self.running:
            return
        self._state("0001001")
        self._schedule(900, lambda: self._state("0001010"))
        self._schedule(1500, self._finish)

    def _finish(self) -> None:
        completed_barcode = self.active_barcode
        self.running = False
        self.active_barcode = None
        self.waiting_barcode = False
        self.waiting_erase = False
        self._state("0001011")
        if completed_barcode:
            self.on_cycle_finished(completed_barcode)

    def _reject_barcode(self) -> None:
        if not self.running:
            return
        self.waiting_barcode = False
        self._schedule(500, lambda: self._state("0001001"))
        self._schedule(1400, lambda: self._state("0001010"))
        self._schedule(2000, self._finish)

    def _stop(self) -> None:
        self.generation += 1
        self.running = False
        self.active_barcode = None
        self.waiting_barcode = False
        self.waiting_erase = False
        if self.connected:
            self._schedule(1, lambda: self._state("0001101"))

    def _autotest(self) -> None:
        values = {
            "success": (1032, 897, 905, 12087, 0),
            "warning": (1011, 856, 894, 11432, 0),
            "failure": (812, 902, 388, 10214, 1),
        }[self.scenario.autotest]
        pmt, read_led, erase_led, light, motors = values
        self._state("0001110")
        frames = [
            build_reader_frame("V", f"{pmt:07d}"),
            build_reader_frame("E", f"{read_led:07d}"),
            build_reader_frame("F", f"{erase_led:07d}"),
            build_reader_frame("L", f"{light:07d}"),
            build_reader_frame("M", f"{motors:07d}"),
        ]
        for index, raw in enumerate(frames):
            self._schedule(400 + index * 500, lambda value=raw: self._emit(value))

    def _technical_read(self) -> None:
        self.generation += 1
        self.running = True
        sample_count = max(5, min(100, self.read_time_ms // 100 + 2))
        for index in range(sample_count):
            def sample(position: int = index) -> None:
                count = max(0, self.scenario.hp10_counts // sample_count + self.random.randint(-5, 5))
                current = 890 + self.random.randint(-8, 8)
                light = 380 + position * 3 + self.random.randint(-5, 5)
                frames = [
                    build_reader_frame("A", f"{count:09d}"),
                    build_reader_frame("B", f"{max(0, count // 2):09d}"),
                    build_reader_frame("E", f"{current:09d}"),
                    build_reader_frame("T", f"{position:09d}"),
                    build_reader_frame("D", f"{light:09d}"),
                ]
                self._emit_many(frames)

            self._schedule(index * 100, sample)
        self._schedule(sample_count * 100 + 20, self._technical_finish)

    def _technical_finish(self) -> None:
        self.running = False
        self._state("0000101")

    def _technical_erase(self) -> None:
        self.running = True
        self._state("0000110")
        self._schedule(max(500, min(self.erase_time_ms, 6000)), self._technical_finish)

    def _disconnect_fault(self) -> None:
        self.connected = False
        self.running = False
        self.generation += 1
        self.on_disconnect("Desconexão simulada durante o ciclo")
