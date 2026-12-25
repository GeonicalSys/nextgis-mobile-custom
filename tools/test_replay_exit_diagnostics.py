import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from replay_exit_diagnostics import cases, evaluate, key


def event(code, **contexts):
    tags = {"user.id": "synthetic", "release": "app@3.1+230", "brand": "test",
            "source_revision": "test-revision"}
    return dict(event_id=code, tags=[dict(key=k, value=v) for k, v in tags.items()],
                contexts=contexts)


class ExitReplayTest(unittest.TestCase):
    def test_duplicate_delivery_and_ambiguous_attempts(self):
        with TemporaryDirectory() as folder:
            root = Path(folder)
            sync = dict(interruption="process_ended_without_result", end_time_known=True,
                        ended_ms=10, exit_reason=13, exit_status=0)
            sample = dict(operation="SYNC", phase="START", checkpoint="SYNC_DONE")
            observed = dict(timestamp_ms=10, reason=13, status=0, importance=400, last_sample=sample)
            item = event("a", process_exit=observed)
            (root / "128-events.json").write_text(json.dumps([item, item]), encoding="utf8", newline='\n')
            attempt = event("b", sync_attempt=sync)
            path = root / "290-events.json"
            path.write_text(json.dumps([attempt,attempt]), encoding="utf8", newline='\n')
            counts = evaluate([root], [128])[128]
            self.assertEqual((counts["events"], counts["SYNC_REPORT"]), (1,1))
            path.write_text(json.dumps([attempt,event("c",sync_attempt=sync)]), encoding="utf8", newline='\n')
            self.assertEqual(list(cases([root],[128]))[0][1][4], 0)

    def test_correlation_requires_complete_same_identity_and_timestamp(self):
        base = key(event("a"), 10, 13, 0)
        self.assertIsNotNone(base)
        for index in range(4):
            other = event("b")
            other["tags"][index]["value"] = "another"
            self.assertNotEqual(base, key(other,10,13,0))
            other["tags"][index]["value"] = "unknown"
            self.assertIsNone(key(other,10,13,0))
        self.assertNotEqual(base, key(event("a"),11,13,0))
        self.assertNotEqual(base, key(event("a"),10,3,0))
        self.assertNotEqual(base, key(event("a"),10,13,9))
        self.assertIsNone(key(event("a"),None,13,0))

    def test_empty_selection_is_not_success(self):
        with TemporaryDirectory() as folder:
            with self.assertRaises(ValueError):
                evaluate([Path(folder)], [116])
