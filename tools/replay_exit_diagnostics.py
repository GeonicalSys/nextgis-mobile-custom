"""Replay private GlitchTip exports through the Android routing policy. Prints counts only."""
import argparse
from collections import Counter
import json
from pathlib import Path
import subprocess
import tempfile

POLICY = Path(__file__).resolve().parents[1] / "app/src/main/java/com/nextgis/mobile/util/DiagnosticsExitPolicy.java"
RUNNER = r"""package com.nextgis.mobile.util;
import java.io.*;
class ExitReplay {
    public static void main(String[] args) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
        for (String row; (row = reader.readLine()) != null;) {
            String[] f = row.split("\\t", -1);
            System.out.println(DiagnosticsExitPolicy.route(Integer.parseInt(f[0]), Integer.parseInt(f[1]),
                Integer.parseInt(f[2]), Integer.parseInt(f[3]), "1".equals(f[4]),
                false, false, f[5], f[6], f[7], Integer.parseInt(f[8])));
        }
    }
}
"""


def group(roots, number):
    seen = set()
    for root in roots:
        path = root / f"{number}-events.json"
        if not path.is_file():
            continue
        for event in json.loads(path.read_bytes()):
            if event["event_id"] not in seen:
                seen.add(event["event_id"])
                yield event


def origin(event):
    tags = {tag["key"]: tag["value"] for tag in event["tags"]}
    release = tags.get("release", "")
    version = release.rpartition("+")[2]
    build = int(version) if version.isdigit() and int(version) > 0 else -1
    return tags.get("user.id"), build, tags.get("brand"), tags.get("source_revision")


def key(event, time, reason, status):
    identity = origin(event)
    if (not all(identity) or identity[1] <= 0 or "unknown" in identity
            or not isinstance(time, int) or time <= 0 or reason is None or status is None):
        return None
    return identity + (time, reason, status)


def attempts(roots):
    matches = Counter()
    for event in group(roots, 290):
        attempt = event["contexts"]["sync_attempt"]
        if attempt.get("end_time_known") is True and attempt.get("interruption") == "process_ended_without_result":
            k = key(event, attempt.get("ended_ms"), attempt.get("exit_reason"), attempt.get("exit_status"))
            if k:
                matches[k] += 1
    return matches


def cases(roots, numbers):
    matches = attempts(roots)
    for number in numbers:
        for event in group(roots, number):
            exit_info = event["contexts"]["process_exit"]
            reason, status = exit_info["reason"], exit_info.get("status", -1)
            sample = exit_info.get("last_sample") or {}
            k = key(event, exit_info.get("timestamp_ms"), reason, status)
            linked = matches[k] == 1
            fields = [reason, status, exit_info.get("importance", -1), origin(event)[1], int(linked)]
            fields.extend(sample.get(name, "") for name in ("operation", "phase", "checkpoint"))
            fields.append(sample.get("system_low", -1))
            yield number, fields


def classify(rows):
    # No event IDs or report contents are written to the compilation directory.
    with tempfile.TemporaryDirectory(prefix="exit-replay-") as tmp:
        source = Path(tmp) / "ExitReplay.java"
        source.write_text(RUNNER, encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(POLICY), str(source)], check=True)
        data = "".join("\t".join(map(str, fields)) + "\n" for _, fields in rows)
        reply = subprocess.run(["java", "-cp", tmp, "com.nextgis.mobile.util.ExitReplay"],
                               text=True, input=data, capture_output=True, check=True)
        return reply.stdout.splitlines()


def evaluate(roots, numbers):
    rows = list(cases(roots, numbers))
    results = {number: Counter() for number in numbers}
    for (number, fields), decision in zip(rows, classify(rows), strict=True):
        reason, status, importance, build, linked, operation, phase, checkpoint, low = fields
        if reason not in (3, 13) and decision != "ORIGINAL":
            raise ValueError("Unexpected filtering of an unrelated cause")
        if decision == "COUNT" and (linked or status or importance != 400 or low == 1
                                     or phase in ("SAVE", "RESTORE", "FAILED")
                                     or (operation == "SYNC" and phase == "START")
                                     or (build >= 230 and not checkpoint)):
            raise ValueError("Important evidence incorrectly aggregated")
        if decision == "SYNC_REPORT" and not linked:
            raise ValueError("Unmatched sync exit suppressed")
        results[number][decision] += 1
        if linked:
            results[number]["matched_attempts"] += 1
        results[number]["events"] += 1
    if not all(results[n]["events"] for n in numbers):
        raise ValueError("Requested group missing or empty")
    return results


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("roots", nargs="+", type=Path, help="private export followed by incremental snapshots")
    parser.add_argument("--groups", nargs="+", type=int, default=[116, 128, 115, 117, 178, 188, 202])
    args = parser.parse_args()
    print(json.dumps(evaluate(args.roots, args.groups), indent=2))
