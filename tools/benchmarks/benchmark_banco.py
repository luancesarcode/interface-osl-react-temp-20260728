#!/usr/bin/env python3
"""Cria um banco SQLite grande e mede o consumo do processo e do servidor.

Exemplo:
    python tools/benchmarks/benchmark_banco.py --rows 1000000 --batch-size 5000

O arquivo do banco e o CSV de métricas são criados em tools/benchmarks/bench_output/.
Para monitoramento de CPU e RAM do sistema, instale opcionalmente:
    python -m pip install psutil
"""

from __future__ import annotations

import argparse
import csv
import os
import sqlite3
import sys
import time
from datetime import datetime, timezone
from pathlib import Path


ROOT = Path(__file__).resolve().parent
OUTPUT_DIR = ROOT / "bench_output"


def bytes_to_mb(value: int | float) -> float:
    return value / (1024 * 1024)


def file_size(path: Path) -> int:
    return path.stat().st_size if path.exists() else 0


def process_stats() -> tuple[float | None, float | None, float | None, float | None]:
    """Retorna CPU%, RAM do processo, RAM total e RAM usada do sistema.

    psutil é opcional. Sem ele, o benchmark continua medindo o tamanho do
    banco, tempo e espaço livre em disco.
    """
    try:
        import psutil  # type: ignore

        process = psutil.Process(os.getpid())
        memory_mb = bytes_to_mb(process.memory_info().rss)
        virtual = psutil.virtual_memory()
        return process.cpu_percent(None), memory_mb, bytes_to_mb(virtual.total), bytes_to_mb(virtual.used)
    except ImportError:
        return None, None, None, None


def disk_free_mb(path: Path) -> float:
    return bytes_to_mb(__import__("shutil").disk_usage(path).free)


def create_database(db_path: Path, total_rows: int, batch_size: int, metrics_path: Path) -> None:
    start = time.perf_counter()
    last_report = start
    inserted = 0

    db_path.parent.mkdir(parents=True, exist_ok=True)
    metrics_path.parent.mkdir(parents=True, exist_ok=True)

    with sqlite3.connect(db_path) as connection, metrics_path.open("w", newline="", encoding="utf-8") as metrics_file:
        connection.execute("PRAGMA journal_mode = WAL")
        connection.execute("PRAGMA synchronous = NORMAL")
        connection.execute(
            """
            CREATE TABLE IF NOT EXISTS registros (
                id INTEGER PRIMARY KEY,
                criado_em TEXT NOT NULL,
                nome TEXT NOT NULL,
                categoria TEXT NOT NULL,
                valor REAL NOT NULL,
                descricao TEXT NOT NULL
            )
            """
        )
        connection.execute("CREATE INDEX IF NOT EXISTS idx_registros_categoria ON registros(categoria)")

        writer = csv.writer(metrics_file)
        writer.writerow([
            "timestamp_utc", "registros", "banco_mb", "wal_mb", "cpu_processo_pct",
            "ram_processo_mb", "ram_total_mb", "ram_usada_mb", "disco_livre_mb", "decorridos_s",
        ])

        while inserted < total_rows:
            amount = min(batch_size, total_rows - inserted)
            now = datetime.now(timezone.utc).isoformat()
            rows = [
                (
                    inserted + offset + 1,
                    now,
                    f"Cliente {inserted + offset + 1:010d}",
                    f"categoria_{(inserted + offset) % 20:02d}",
                    ((inserted + offset) * 17.31) % 100000,
                    "Registro de teste " + ("dados_" * 20),
                )
                for offset in range(amount)
            ]
            connection.executemany(
                "INSERT OR REPLACE INTO registros VALUES (?, ?, ?, ?, ?, ?)", rows
            )
            connection.commit()
            inserted += amount

            current = time.perf_counter()
            if current - last_report >= 1 or inserted == total_rows:
                cpu, process_ram, total_ram, used_ram = process_stats()
                wal_path = Path(str(db_path) + "-wal")
                writer.writerow([
                    datetime.now(timezone.utc).isoformat(), inserted,
                    f"{bytes_to_mb(file_size(db_path)):.2f}",
                    f"{bytes_to_mb(file_size(wal_path)):.2f}",
                    "" if cpu is None else f"{cpu:.2f}",
                    "" if process_ram is None else f"{process_ram:.2f}",
                    "" if total_ram is None else f"{total_ram:.2f}",
                    "" if used_ram is None else f"{used_ram:.2f}",
                    f"{disk_free_mb(db_path):.2f}", f"{current - start:.2f}",
                ])
                metrics_file.flush()
                print(
                    f"{inserted:,}/{total_rows:,} registros | "
                    f"banco {bytes_to_mb(file_size(db_path)):.1f} MB | "
                    f"disco livre {disk_free_mb(db_path):.1f} MB"
                )
                last_report = current

        connection.execute("PRAGMA wal_checkpoint(TRUNCATE)")
        connection.execute("VACUUM")

    elapsed = time.perf_counter() - start
    print("\nTeste concluído")
    print(f"Banco:       {db_path}")
    print(f"Tamanho:     {bytes_to_mb(file_size(db_path)):.2f} MB")
    print(f"Registros:   {total_rows:,}")
    print(f"Tempo:       {elapsed:.2f} s")
    print(f"Velocidade:  {total_rows / elapsed:,.0f} registros/s")
    print(f"Métricas:    {metrics_path}")
    if "psutil" not in sys.modules:
        print("\nCPU/RAM detalhados: instale psutil com 'python -m pip install psutil'.")


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--rows", type=int, default=100_000, help="quantidade de registros (padrão: 100000)")
    parser.add_argument("--batch-size", type=int, default=5_000, help="registros por lote (padrão: 5000)")
    parser.add_argument("--output", type=Path, default=OUTPUT_DIR, help="pasta de saída")
    args = parser.parse_args()
    if args.rows < 1 or args.batch_size < 1:
        parser.error("--rows e --batch-size devem ser maiores que zero")
    return args


if __name__ == "__main__":
    arguments = parse_args()
    output = arguments.output.resolve()
    create_database(output / "banco_teste.sqlite", arguments.rows, arguments.batch_size, output / "metricas.csv")
