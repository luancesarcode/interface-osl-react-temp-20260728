from __future__ import annotations

import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import time
import unittest

ROOT = Path(__file__).resolve().parents[2]
BACKEND_SRC = ROOT / "backend" / "src"
if str(BACKEND_SRC) not in sys.path:
    sys.path.insert(0, str(BACKEND_SRC))

from osl_backend.database import Database
from osl_backend.domain import (
    CalculationSnapshot,
    calculate_dose_msv,
    calculate_reading,
    determine_status,
)
from osl_backend.protocol import IncrementalFrameParser, ProtocolError, parse_frame
from osl_backend.reporting import write_pdf, write_xlsx
from osl_backend.service import BackendService
from osl_backend.simulator import SCENARIOS, SimulatorEngine


class DomainTests(unittest.TestCase):
    def test_dose_and_status_match_project_formula(self) -> None:
        self.assertAlmostEqual(calculate_dose_msv(12000, 2000, 1.1, 0.0000168), 0.1848)
        self.assertEqual(determine_status(2200, 2300, 2000, 2000), "Ready to Use")
        self.assertEqual(determine_status(2401, 2300, 2000, 2000), "Need to Erase")

    def test_snapshot_is_part_of_calculated_result(self) -> None:
        snapshot = CalculationSnapshot(2000, 2100, 1.02, 0.98, 0.0000168)
        reading = calculate_reading(12000, 13000, snapshot).to_dict()
        self.assertEqual(reading["baseline_hp007_counts"], 2100)
        self.assertEqual(reading["hp10_counts"], 12000)
        self.assertGreater(reading["hp10_msv"], 0)


class ProtocolTests(unittest.TestCase):
    def test_fragmented_and_concatenated_frames(self) -> None:
        parser = IncrementalFrameParser()
        self.assertEqual(parser.feed(b"noise#L1%A000"), [])
        self.assertEqual(
            parser.feed(b"012845&#L1%B000013910&"),
            ["#L1%A000012845&", "#L1%B000013910&"],
        )
        self.assertGreater(parser.discarded_bytes, 0)

    def test_parser_recovers_after_corruption(self) -> None:
        parser = IncrementalFrameParser(max_frame_size=32)
        frames = parser.feed("garbage#bad&#L1%I0000000&")
        self.assertEqual(frames, ["#L1%I0000000&"])

    def test_parse_rejects_invalid_frame(self) -> None:
        with self.assertRaises(ProtocolError):
            parse_frame("#L1%A123")


class SimulatorTests(unittest.TestCase):
    def test_all_required_scenarios_are_registered(self) -> None:
        required = {
            "normal",
            "normal_rapido",
            "precisa_zerar",
            "somente_zeramento",
            "barcode_desconhecido",
            "autoteste_alerta",
            "autoteste_falha",
            "falha_mecanica",
            "timeout_hp10",
            "timeout_hp007",
            "desconexao_durante_ciclo",
            "frames_fragmentados",
            "frames_concatenados",
            "frame_corrompido",
            "saturacao",
        }
        self.assertTrue(required.issubset(SCENARIOS))

    def test_kivy_technical_read_emits_sample_columns(self) -> None:
        blocks: list[bytes] = []
        engine = SimulatorEngine(blocks.append, scenario="normal_rapido", seed=42)
        engine.connect()
        time.sleep(0.05)
        engine.handle_command("#S1%M1G4L00500P4Z00500Q4&")
        engine.handle_command("#S1%SC1001&")
        time.sleep(0.25)
        engine.close()
        parser = IncrementalFrameParser()
        frames: list[str] = []
        for block in blocks:
            frames.extend(parser.feed(block))
        kinds = {parse_frame(frame).kind for frame in frames}
        self.assertTrue({"A", "B", "D", "E", "T"}.issubset(kinds))


class DatabaseTests(unittest.TestCase):
    def test_crud_backup_and_separate_demo_database(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            database = Database(Path(tmp) / "osl_demo.sqlite3", demo=True)
            self.assertTrue(database.authenticate("admin", "demo3001")["authenticated"])
            self.assertFalse(database.authenticate("admin", "1")["authenticated"])
            stored_hash = database.connection.execute(
                "SELECT password_hash FROM users WHERE username = 'admin'"
            ).fetchone()[0]
            self.assertNotIn("demo3001", stored_hash)
            created = database.create_record(
                "dosimeters",
                {
                    "id": "1234567890",
                    "ecc_hp10": 1.1,
                    "ecc_hp007": 0.9,
                    "active": True,
                    "begin_date": "2026-01-01",
                    "end_date": "2030-01-01",
                },
            )
            self.assertEqual(created["id"], "1234567890")
            updated = database.update_record(
                "dosimeters",
                "1234567890",
                {"ecc_hp10": 1.2},
            )
            self.assertEqual(updated["ecc_hp10"], 1.2)
            backup = database.backup(Path(tmp) / "backups")
            self.assertTrue(backup.exists())
            database.delete_record("dosimeters", "1234567890")
            database.close()

    def test_xlsx_and_pdf_exports_have_valid_signatures(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            rows = [{"id": "r-1", "hp10_counts": 12345, "status": "Need to Erase"}]
            xlsx = write_xlsx(rows, "readings", Path(tmp))
            pdf = write_pdf(rows, "readings", Path(tmp))
            self.assertEqual(xlsx.read_bytes()[:2], b"PK")
            self.assertEqual(pdf.read_bytes()[:5], b"%PDF-")


class ServiceIntegrationTests(unittest.TestCase):
    def wait_for(self, events: list[tuple[str, dict]], name: str, timeout: float = 4) -> dict:
        deadline = time.time() + timeout
        while time.time() < deadline:
            for event_name, data in events:
                if event_name == name:
                    return data
            time.sleep(0.02)
        self.fail(f"evento {name} não recebido; últimos eventos: {events[-8:]}")

    def test_complete_demo_cycle_persists_record(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            events: list[tuple[str, dict]] = []
            service = BackendService(Path(tmp), lambda name, data: events.append((name, data)))
            service.connect({})
            service.start_cycle({"barcode": "0080019824", "mode": "automatic"})
            completed = self.wait_for(events, "cycle.completed")
            self.assertEqual(completed["record"]["dosimeter_id"], "0080019824")
            self.assertEqual(service.db.query("readings")["total"], 1)
            self.assertTrue(completed["record"]["simulated"])
            service.close()

    def test_need_erase_uses_reread_and_completes(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            events: list[tuple[str, dict]] = []
            service = BackendService(Path(tmp), lambda name, data: events.append((name, data)))
            service.set_scenario({"scenario": "precisa_zerar"})
            service.connect({})
            service.start_cycle({"barcode": "0080019824", "mode": "automatic"})
            completed = self.wait_for(events, "cycle.completed")
            self.assertEqual(completed["record"]["status"], "Need to Erase")
            self.assertIsNotNone(completed["record"]["reread_hp10_counts"])
            service.close()

    def test_timeout_and_autotest_events(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            events: list[tuple[str, dict]] = []
            service = BackendService(Path(tmp), lambda name, data: events.append((name, data)))
            try:
                service.set_scenario({"scenario": "timeout_hp10"})
                service.connect({})
                service.start_cycle({"barcode": "0080019824", "mode": "automatic"})
                fault = self.wait_for(events, "fault.raised")
                self.assertEqual(fault["code"], "COMMUNICATION_TIMEOUT")
                service.stop_cycle()
                time.sleep(0.1)
                service.disconnect()

                events.clear()
                service.set_scenario({"scenario": "autoteste_alerta"})
                service.connect({})
                service.start_autotest()
                completed = None
                deadline = time.time() + 4
                while time.time() < deadline and completed is None:
                    completed = next(
                        (
                            data
                            for name, data in events
                            if name == "autotest.updated" and data.get("status") == "completed"
                        ),
                        None,
                    )
                    time.sleep(0.02)
                self.assertIsNotNone(completed)
                assert completed is not None
                self.assertEqual(completed["outcome"], "warning")
            finally:
                service.close()


class JsonRpcProcessTests(unittest.TestCase):
    def test_process_handshake_and_status(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            env = os.environ.copy()
            env["PYTHONPATH"] = str(BACKEND_SRC)
            process = subprocess.Popen(
                [
                    sys.executable,
                    "-u",
                    "-m",
                    "osl_backend",
                    "--data-dir",
                    tmp,
                    "--mode",
                    "demo",
                ],
                stdin=subprocess.PIPE,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                text=True,
                encoding="utf-8",
                env=env,
            )
            assert process.stdout and process.stdin
            ready = json.loads(process.stdout.readline())
            self.assertEqual(ready["params"]["name"], "backend.ready")
            process.stdin.write(
                json.dumps(
                    {
                        "jsonrpc": "2.0",
                        "id": 7,
                        "method": "system.get_status",
                        "params": {},
                    }
                )
                + "\n"
            )
            process.stdin.flush()
            response = json.loads(process.stdout.readline())
            self.assertEqual(response["id"], 7)
            self.assertEqual(response["result"]["mode"], "demo")
            process.stdin.close()
            process.wait(timeout=5)
            process.stdout.close()
            if process.stderr:
                process.stderr.close()
            self.assertEqual(process.returncode, 0)


if __name__ == "__main__":
    unittest.main()
