#!/usr/bin/env python3
"""Insere registros em um servidor MySQL e mede tamanho e consumo."""

from __future__ import annotations

import argparse
import getpass
import os
import time
from datetime import datetime, timezone


def mb(value: int | float) -> float:
    return value / (1024 * 1024)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=3306)
    parser.add_argument("--user", default="root")
    parser.add_argument("--database", default="benchmark_teste")
    parser.add_argument("--rows", type=int, default=100_000)
    parser.add_argument("--batch-size", type=int, default=5_000)
    args = parser.parse_args()

    try:
        import mysql.connector
    except ImportError:
        raise SystemExit("Instale o conector: python -m pip install mysql-connector-python")

    password = os.getenv("MYSQL_PASSWORD") or getpass.getpass("Senha do MySQL: ")
    connection = mysql.connector.connect(
        host=args.host, port=args.port, user=args.user, password=password,
    )
    cursor = connection.cursor()
    cursor.execute(f"CREATE DATABASE IF NOT EXISTS `{args.database}`")
    cursor.execute(f"USE `{args.database}`")
    cursor.execute("DROP TABLE IF EXISTS registros")
    cursor.execute("""
        CREATE TABLE registros (
            id BIGINT PRIMARY KEY,
            criado_em DATETIME NOT NULL,
            nome VARCHAR(80) NOT NULL,
            categoria VARCHAR(30) NOT NULL,
            valor DECIMAL(12, 2) NOT NULL,
            descricao TEXT NOT NULL,
            INDEX idx_categoria (categoria)
        ) ENGINE=InnoDB
    """)
    connection.commit()

    sql = "INSERT INTO registros VALUES (%s, %s, %s, %s, %s, %s)"
    start = time.perf_counter()
    inserted = 0
    while inserted < args.rows:
        amount = min(args.batch_size, args.rows - inserted)
        now = datetime.now(timezone.utc).replace(tzinfo=None)
        rows = [
            (inserted + i + 1, now, f"Cliente {inserted + i + 1:010d}",
             f"categoria_{(inserted + i) % 20:02d}", ((inserted + i) * 17.31) % 100000,
             "Registro de teste " + ("dados_" * 20))
            for i in range(amount)
        ]
        cursor.executemany(sql, rows)
        connection.commit()
        inserted += amount
        print(f"{inserted:,}/{args.rows:,} registros inseridos")

    cursor.execute("""
        SELECT COALESCE(SUM(data_length + index_length), 0)
        FROM information_schema.tables
        WHERE table_schema = %s AND table_name = 'registros'
    """, (args.database,))
    size = cursor.fetchone()[0]
    elapsed = time.perf_counter() - start
    print("\nTeste MySQL concluído")
    print(f"Servidor:    {args.host}:{args.port}")
    print(f"Banco/tabela: {args.database}.registros")
    print(f"Tamanho:     {mb(size):.2f} MB")
    print(f"Registros:   {args.rows:,}")
    print(f"Tempo:       {elapsed:.2f} s")
    print(f"Velocidade:  {args.rows / elapsed:,.0f} registros/s")
    cursor.close()
    connection.close()


if __name__ == "__main__":
    main()
