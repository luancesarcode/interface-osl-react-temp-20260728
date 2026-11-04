from __future__ import annotations

from abc import ABC, abstractmethod
import os
import threading
from typing import Callable

from .simulator import SimulatorEngine

try:
    import serial
    from serial.tools import list_ports
except ImportError:  # pragma: no cover
    serial = None
    list_ports = None


DataCallback = Callable[[bytes], None]
DisconnectCallback = Callable[[str], None]


def _extra_serial_ports() -> list[dict[str, object]]:
    """Portas extras (ex.: pares virtuais do socat no Linux), que o pyserial
    não detecta. Definidas em OSL_EXTRA_SERIAL_PORTS, separadas por os.pathsep."""
    raw = os.environ.get("OSL_EXTRA_SERIAL_PORTS", "")
    return [
        {"device": device, "description": "Porta virtual", "hwid": "virtual", "vid": None, "pid": None}
        for device in raw.split(os.pathsep)
        if device and os.path.exists(device)
    ]


def available_serial_ports() -> list[dict[str, object]]:
    extras = _extra_serial_ports()
    if list_ports is None:
        return extras
    return extras + [
        {
            "device": port.device,
            "description": port.description,
            "hwid": port.hwid,
            "vid": port.vid,
            "pid": port.pid,
        }
        for port in list_ports.comports()
    ]


class EquipmentTransport(ABC):
    @abstractmethod
    def open(self) -> None: ...

    @abstractmethod
    def close(self) -> None: ...

    @abstractmethod
    def write(self, raw: str) -> None: ...

    @property
    @abstractmethod
    def is_open(self) -> bool: ...


class SimulatorTransport(EquipmentTransport):
    def __init__(
        self,
        on_data: DataCallback,
        on_disconnect: DisconnectCallback,
        *,
        scenario: str,
        seed: int = 3001,
    ):
        self.engine = SimulatorEngine(
            on_data,
            on_disconnect,
            scenario=scenario,
            seed=seed,
        )

    @property
    def is_open(self) -> bool:
        return self.engine.connected

    def open(self) -> None:
        self.engine.connect()

    def close(self) -> None:
        self.engine.close()

    def write(self, raw: str) -> None:
        self.engine.handle_command(raw)


class SerialTransport(EquipmentTransport):
    """Serial idêntica ao Kivy: 115200 8N1, timeout curto e parser externo."""

    def __init__(
        self,
        port: str,
        baud: int,
        on_data: DataCallback,
        on_disconnect: DisconnectCallback,
    ):
        self.port = port
        self.baud = baud
        self.on_data = on_data
        self.on_disconnect = on_disconnect
        self.connection = None
        self._stop = threading.Event()
        self._thread: threading.Thread | None = None

    @property
    def is_open(self) -> bool:
        return bool(self.connection and self.connection.is_open)

    def open(self) -> None:
        if serial is None:
            raise RuntimeError("pyserial não está instalado")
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
        self._thread = threading.Thread(target=self._read_loop, name="osl-serial-reader", daemon=True)
        self._thread.start()

    def close(self) -> None:
        self._stop.set()
        connection, self.connection = self.connection, None
        if connection is not None:
            try:
                connection.close()
            except Exception:
                pass

    def write(self, raw: str) -> None:
        if not self.is_open:
            raise RuntimeError("porta serial desconectada")
        assert self.connection is not None
        self.connection.write(raw.encode("ascii"))
        self.connection.flush()

    def _read_loop(self) -> None:
        connection = self.connection
        while not self._stop.is_set() and connection is not None and connection.is_open:
            try:
                data = connection.read(connection.in_waiting or 1)
            except Exception as exc:
                if not self._stop.is_set():
                    self.on_disconnect(f"Falha na leitura serial: {exc}")
                return
            if data:
                self.on_data(data)
