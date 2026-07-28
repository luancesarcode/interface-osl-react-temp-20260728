from __future__ import annotations

from dataclasses import dataclass
import re

MAX_FRAME_SIZE = 512
FRAME_RE = re.compile(r"^#(?P<source>[SL])1%(?P<body>[ -~]*)&$")

INFO_CODES: dict[str, str] = {
    "0000000": "Inicialização / pronto",
    "0000001": "Motores na origem",
    "0000010": "Removendo dosímetro do cartucho",
    "0000011": "Lendo código de barras",
    "0000100": "Confirmando código de barras",
    "0000101": "Leitura concluída",
    "0000110": "Apagando dosímetro",
    "0000111": "Relendo dosímetro",
    "0001000": "Releitura concluída",
    "0001001": "Ejetando dosímetro",
    "0001010": "Dosímetro ejetado",
    "0001011": "Aguardando novo cartucho",
    "0001100": "Falha mecânica",
    "0001101": "Processo interrompido",
    "0001110": "Comando start recebido",
    "0001111": "Comando stop recebido",
    "0010000": "Hp(10) concluído",
    "0010001": "Hp(0,07) concluído",
    "0010010": "Timeout de comunicação",
}

COMMAND_MEANINGS: dict[str, str] = {
    "C0001": "Iniciar processo automático",
    "C0010": "Parar processo",
    "C0011": "Iniciar autoteste",
    "C0100": "Ejetar dosímetro aprovado",
    "C0101": "Rejeitar código de barras",
    "C0110": "Confirmar código de barras",
    "C1000": "Iniciar zeramento",
    "C1001": "Handshake / habilitar início",
    "C1010": "Desabilitar início",
    "SC1001": "Leitura técnica direta (Kivy)",
    "SC1010": "Parar operação técnica (Kivy)",
    "SC1011": "Zeramento técnico direto (Kivy)",
    "SC1100": "Ligar LED técnico (Kivy)",
}

DATA_MEANINGS: dict[str, str] = {
    "R": "Número de série da leitora",
    "I": "Estado da máquina",
    "A": "Contagem Hp(10) / contador técnico",
    "B": "Contagem Hp(0,07)",
    "D": "Luz integrada / fim da amostra técnica",
    "E": "Corrente do LED de leitura",
    "F": "Corrente do LED de zeramento",
    "V": "Tensão de referência do PMT",
    "M": "Estado dos motores",
    "T": "Telemetria auxiliar",
    "L": "Integral da luz de referência",
}


@dataclass(frozen=True)
class Frame:
    raw: str
    source: str
    body: str
    kind: str
    value: str


class ProtocolError(ValueError):
    pass


def build_reader_frame(kind: str, value: str) -> str:
    if len(kind) != 1 or not kind.isascii():
        raise ValueError("tipo de frame inválido")
    return f"#L1%{kind}{value}&"


def build_command(body: str) -> str:
    if not body or "&" in body:
        raise ValueError("corpo de comando inválido")
    return f"#S1%{body}&"


def parse_frame(raw: str) -> Frame:
    match = FRAME_RE.fullmatch(raw)
    if not match:
        raise ProtocolError(f"frame inválido: {raw!r}")
    body = match.group("body")
    if not body:
        raise ProtocolError("frame sem conteúdo")
    return Frame(
        raw=raw,
        source=match.group("source"),
        body=body,
        kind=body[0],
        value=body[1:],
    )


def explain_frame(raw: str) -> str:
    try:
        parsed = parse_frame(raw)
    except ProtocolError:
        return "Frame inválido ou ruído"
    if parsed.source == "S":
        if parsed.body.startswith("M"):
            return "Configurar parâmetros de leitura"
        return COMMAND_MEANINGS.get(parsed.body, "Comando não documentado")
    if parsed.kind == "I":
        return INFO_CODES.get(parsed.value, f"Estado desconhecido {parsed.value}")
    return DATA_MEANINGS.get(parsed.kind, "Resposta não documentada")


class IncrementalFrameParser:
    """Parser ASCII tolerante a ruído, fragmentação e frames concatenados."""

    def __init__(self, max_frame_size: int = MAX_FRAME_SIZE):
        self.max_frame_size = max_frame_size
        self.buffer = ""
        self.discarded_bytes = 0

    def reset(self) -> None:
        self.buffer = ""
        self.discarded_bytes = 0

    def feed(self, data: bytes | str) -> list[str]:
        text = data.decode("ascii", errors="ignore") if isinstance(data, bytes) else data
        self.buffer += text
        frames: list[str] = []

        while True:
            start = self.buffer.find("#")
            if start < 0:
                self.discarded_bytes += len(self.buffer)
                self.buffer = ""
                break
            if start:
                self.discarded_bytes += start
                self.buffer = self.buffer[start:]

            end = self.buffer.find("&", 1)
            if end < 0:
                if len(self.buffer) > self.max_frame_size:
                    self.discarded_bytes += 1
                    self.buffer = self.buffer[1:]
                    continue
                break

            candidate = self.buffer[: end + 1]
            self.buffer = self.buffer[end + 1 :]
            if len(candidate) > self.max_frame_size:
                self.discarded_bytes += len(candidate)
                continue
            try:
                parse_frame(candidate)
            except ProtocolError:
                self.discarded_bytes += len(candidate)
                continue
            frames.append(candidate)

        return frames

