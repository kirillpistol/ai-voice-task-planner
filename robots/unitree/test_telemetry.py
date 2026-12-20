from contextlib import redirect_stdout
from datetime import datetime
import importlib.util
import io
import json
from pathlib import Path
from types import SimpleNamespace
import unittest
from unittest.mock import Mock, patch


path = (
    Path(__file__).resolve().parents[2] / "composeApp" / "src" / "androidMain"
    / "assets" / "robot_programs" / "unitree_go2_telemetry.py"
)
spec = importlib.util.spec_from_file_location("unitree_go2_telemetry", path)
pilot = importlib.util.module_from_spec(spec)
spec.loader.exec_module(pilot)


class TelemetryTest(unittest.TestCase):
    def test_demo_outputs_json_without_calling_the_sdk(self):
        output = io.StringIO()
        with patch.object(pilot, "go2_status") as sdk, redirect_stdout(output):
            self.assertEqual(pilot.main(["--demo"]), 0)
        sdk.assert_not_called()
        payload = json.loads(output.getvalue())
        self.assertEqual(payload["schema_version"], 1)
        self.assertEqual(payload["source"], "demo")
        self.assertEqual(payload["profile"], "unitree-go2-edu")
        fixture = path.with_name("unitree_go2_demo.json")
        self.assertEqual(payload, json.loads(fixture.read_text(encoding="utf-8")))

    def test_subscriber_reads_once_and_closes(self):
        sub = Mock()
        sub.Read.return_value = SimpleNamespace(power_v=28, power_a=-0.1)
        snapshot = pilot.read_once(sub, 1)
        self.assertEqual(snapshot["power"], {"voltage_v": 28.0, "current_a": -0.1})
        self.assertIsNotNone(datetime.fromisoformat(snapshot["captured_at"]).tzinfo)
        sub.Init.assert_called_once_with()
        sub.Read.assert_called_once_with(1)
        sub.Close.assert_called_once_with()

    def test_timeout_and_bad_data_close_subscriber(self):
        for data, error in ((None, TimeoutError), (SimpleNamespace(power_v=float("nan"), power_a=0), ValueError)):
            with self.subTest(error=error):
                sub = Mock()
                sub.Read.return_value = data
                with self.assertRaises(error):
                    pilot.read_once(sub, 1)
                sub.Close.assert_called_once_with()
