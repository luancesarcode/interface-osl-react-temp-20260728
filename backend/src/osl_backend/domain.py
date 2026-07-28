from __future__ import annotations

from dataclasses import asdict, dataclass
from typing import Literal

ERASE_THRESHOLD_FACTOR = 1.2
DEFAULT_BASELINE_COUNTS = 2000

ReadingStatus = Literal["Ready to Use", "Need to Erase"]


def calculate_dose_msv(
    counts: int,
    baseline_counts: int,
    ecc: float,
    reader_rcf: float,
) -> float:
    """Fórmula confirmada pelo Java e pelo escopo do projeto."""
    if counts < 0 or baseline_counts < 0:
        raise ValueError("contagens não podem ser negativas")
    if ecc <= 0 or reader_rcf <= 0:
        raise ValueError("ECC e RCF devem ser positivos")
    return max(0.0, (counts - baseline_counts) * ecc * reader_rcf)


def determine_status(
    hp10_counts: int,
    hp007_counts: int,
    baseline_hp10_counts: int,
    baseline_hp007_counts: int,
) -> ReadingStatus:
    hp10_limit = baseline_hp10_counts * ERASE_THRESHOLD_FACTOR
    hp007_limit = baseline_hp007_counts * ERASE_THRESHOLD_FACTOR
    if hp10_counts > hp10_limit or hp007_counts > hp007_limit:
        return "Need to Erase"
    return "Ready to Use"


@dataclass(frozen=True)
class CalculationSnapshot:
    baseline_hp10_counts: int
    baseline_hp007_counts: int
    ecc_hp10: float
    ecc_hp007: float
    reader_rcf: float

    def to_dict(self) -> dict[str, int | float]:
        return asdict(self)


@dataclass(frozen=True)
class CalculatedReading:
    hp10_counts: int
    hp007_counts: int
    hp10_msv: float
    hp007_msv: float
    status: ReadingStatus
    snapshot: CalculationSnapshot

    def to_dict(self) -> dict[str, object]:
        return {
            "hp10_counts": self.hp10_counts,
            "hp007_counts": self.hp007_counts,
            "hp10_msv": self.hp10_msv,
            "hp007_msv": self.hp007_msv,
            "status": self.status,
            **self.snapshot.to_dict(),
        }


def calculate_reading(
    hp10_counts: int,
    hp007_counts: int,
    snapshot: CalculationSnapshot,
) -> CalculatedReading:
    return CalculatedReading(
        hp10_counts=hp10_counts,
        hp007_counts=hp007_counts,
        hp10_msv=calculate_dose_msv(
            hp10_counts,
            snapshot.baseline_hp10_counts,
            snapshot.ecc_hp10,
            snapshot.reader_rcf,
        ),
        hp007_msv=calculate_dose_msv(
            hp007_counts,
            snapshot.baseline_hp007_counts,
            snapshot.ecc_hp007,
            snapshot.reader_rcf,
        ),
        status=determine_status(
            hp10_counts,
            hp007_counts,
            snapshot.baseline_hp10_counts,
            snapshot.baseline_hp007_counts,
        ),
        snapshot=snapshot,
    )

