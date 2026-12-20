"""Offline DIAG-01 inspection. Never extract or execute report contents."""
import argparse
import collections
import hashlib
import json
import math
from pathlib import Path
import zipfile
from itertools import zip_longest


def coordinates(item):
    """Return longitude/latitude only when the producer declared the projection."""
    if "lon" in item and "lat" in item:
        lon, lat = item["lon"], item["lat"]
    elif item.get("crs") in (4326, 3857) and "x" in item and "y" in item:
        lon, lat = item["x"], item["y"]
        if item["crs"] == 3857:
            if abs(lat) > 20037509 or abs(lon) > 20037509:
                return None
            lon = math.degrees(lon / 6378137)
            lat = math.degrees(math.atan(math.sinh(lat / 6378137)))
    else:
        return None
    if -180 <= lon <= 180 and -90 <= lat <= 90:
        return lon, lat
    return None


def distance(a, b):
    if a is None or b is None:
        return None
    x1, y1, x2, y2 = map(math.radians, (*a, *b))
    h = math.sin((y2-y1)/2)**2 + math.cos(y1)*math.cos(y2)*math.sin((x2-x1)/2)**2
    return round(12742000 * math.asin(math.sqrt(min(h, 1))), 3)


class PointTrace:
    """Report observed transitions only. No inference about user intent or fault."""
    def __init__(self):
        self.points = []
        self.open = None
        self.pending = {}
        self.operations = {}
        self.completed = {}

    def observe(self, item):
        name = item["event"]
        op = item.get("op") or None
        if name in ("map.tap_wgs84", "map.selected_wgs84", "map.camera", "map.marker_wgs84"):
            if name == "map.tap_wgs84":
                self.pending[op] = {}
            self.pending.setdefault(op, {})[name] = coordinates(item)
            if len(self.pending) > 128:
                self.pending.pop(next(iter(self.pending)))
            if name != "map.selected_wgs84" or self.open is None:
                return
            if op is not None and self.open["op"] != op:
                return
        if name == "geometry.create":
            before = self.pending.pop(op, {})
            self.open = dict(source=item.get("source"), stages=[], op=op, device=None,
                             choice=None, row=None, camera=before.get("map.camera"))
            if item.get("source") == "manual_tap":
                for label in ("map.tap_wgs84", "map.selected_wgs84"):
                    if label in before:
                        self.open["stages"].append((label, before[label]))
            if op is not None:
                self.operations[op] = self.open
                if len(self.operations) > 128:
                    self.operations.pop(next(iter(self.operations)))
        if name == "map.published" and op in self.completed:
            result = self.completed[op]
            result["saved_to_display_m"] = distance(result["sqlite_wgs84"], coordinates(item))
            return
        p = self.operations.get(op) if op is not None else self.open
        if p is None and name in ("form.open","form.launch") and self.open and self.open["op"] is None:
            p=self.open
        if p is None:
            return
        if name in ("form.launch", "form.open"):
            if p["op"] is not None and op != p["op"]:
                return
            p["op"] = op
            if op is not None:
                self.operations[op] = p
        if name in ("form.complete", "warning.readback_missing", "warning.readback_failed"):
            self.operations.pop(op, None)
            if self.open is p:
                self.open = None
            return
        if name in ("form.device","geometry.device"):
            p["device"] = coordinates(item)
        if name == "form.geometry_choice":
            p["choice"] = item.get("branch")
        if name == "form.committed":
            p["row"] = item.get("row")
        if name not in ("map.selected_wgs84", "geometry.overlay_applied",
                        "geometry.valid", "form.outgoing", "form.incoming",
                        "form.draft", "form.to_database", "form.readback"):
            return
        point = coordinates(item)
        p["stages"].append((name, point))
        if name != "form.readback":
            return
        selected = next((value for label,value in reversed(p["stages"]) if label == "map.selected_wgs84"), None)
        differences = []
        for (left, a), (right, b) in zip(p["stages"], p["stages"][1:]):
            delta = distance(a, b)
            if delta is not None and delta > 0.1:
                differences.append([left, right, delta])
        self.points.append(dict(ms=item["ms"], source=p["source"], op=p["op"],
                                branch=p["choice"], row=p["row"], sqlite_wgs84=point,
                                saved_to_camera_m=distance(point,p["camera"]),
                                saved_to_selection_m=distance(point, selected),
                                saved_to_device_m=distance(point, p["device"]),
                                selection_to_device_m=distance(selected, p["device"]),
                                first_observed_shift_m=next(iter(differences), None),
                                unprojected=[k for k,v in p["stages"] if v is None]))
        if op is not None:
            self.completed[op]=self.points[-1]
            self.operations.pop(op,None)
        if self.open is p:
            self.open=None


def inspect_report(path, expected=None):
    if path.stat().st_size > 16 * 1024**2:
        raise ValueError("ZIP too large")
    with path.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if expected and digest != expected.lower():
        raise ValueError("Unexpected archive SHA-256")
    with zipfile.ZipFile(path) as archive:
        names = archive.namelist()
        if len(names) > 32 or len(set(names)) != len(names) or sum(i.file_size for i in archive.infolist()) > 40 * 1024**2:
            raise ValueError("Invalid archive size or duplicate files")
        def metadata(name):
            if archive.getinfo(name).file_size > 256 * 1024:
                raise ValueError("Metadata too large")
            return json.loads(archive.read(name))
        info = metadata("manifest.json")
        if info["schema"] != 2 or info["kind"] not in ("mobile-field-session", "mobile-legacy-projection"):
            raise ValueError("Expected a DIAG-01 report")
        state = metadata("final-state.json")
        device = metadata("device.json") if "device.json" in names else {}
        signals, actions, active, network = [], [], {}, {}
        counts = collections.Counter()
        points = PointTrace()
        recent = collections.deque(maxlen=12)
        bookmarks = []
        peak = {}
        slow = []
        gaps, previous, last = 0, 0, 0
        stream_starts = unidentified_http = legacy_durations = 0
        with archive.open("events.jsonl") as events:
            while line := events.readline(65537):
                if len(line) > 65536:
                    raise ValueError("Oversized event")
                item = json.loads(line)
                if "session" in item and item["session"] != info["event_id"]:
                    raise ValueError("Mixed recording sessions")
                name, seq, at = item["event"], item["seq"], item["ms"]
                if not isinstance(name,str) or len(name)>100 or seq <= previous:
                    raise ValueError("Invalid event or sequence")
                counts[name] += 1
                points.observe(item)
                if name == "sample.resources":
                    for key in ("heap", "native", "slowFrames", "thermal"):
                        if key in item:
                            peak[key] = max(peak.get(key, item[key]), item[key])
                duration = item.get("duration", 0)
                # 230 writers of stage (not phase) replaced session time with elapsed I/O.
                # Never make up a time from nearby events on other threads.
                if name == "sync.stage" and "stage" in item and "duration" not in item:
                    legacy_durations += 1
                    duration, at = at, None
                if duration >= 500:
                    slow.append((duration, at, name))
                if not name.startswith(("sample.", "ui.")):
                    for marker in bookmarks[-12:]:
                        if len(marker["after"]) < 12:
                            marker["after"].append([at, name])
                    if name == "user.bookmark" and len(bookmarks) < 100:
                        bookmarks.append(dict(ms=at, before=list(recent), after=[]))
                    recent.append([at, name])
                gaps += seq-previous-1
                previous = seq
                if at is not None:
                    last = max(last, at)
                if name.startswith(("warning.", "error.", "form.rejected", "user.bookmark")):
                    signals.append((at, name, item.get("gate"), item.get("op")))
                if name == "db.begin":
                    active[item["op"]] = at
                elif name in ("db.commit", "db.rollback"):
                    active.pop(item["op"], None)
                if name in ("http.start", "http.response"):
                    request = item.get("request")
                    if request is None:
                        if name == "http.start" and item.get("stream") is True:
                            stream_starts += 1
                        else:
                            unidentified_http += 1
                    if name == "http.start" and request is not None:
                        network[request] = at
                    elif name == "http.response":
                        start = network.pop(request, None)
                        elapsed = at-start if start is not None else None
                        if (elapsed is not None and elapsed >= 5000) or item.get("status", 0) >= 400:
                            signals.append((at, name, item.get("status"), elapsed))
                if not name.startswith(("sample.", "ui.", "user.", "legacy.")):
                    actions.append([name]+[item.get(k) for k in ("screen","source","phase","result","gate","changed","status")])
        return dict(id=info["event_id"], sha256=digest,
                    build=[info.get(k) for k in ("flavor","version","build","revision")],
                    device=device, stop=state["reason"], duration=state.get("duration",last),
                    loss=[state.get("lost","unknown"),state.get("samplesLost","unknown"),gaps],
                    counts=dict(counts), highlights=signals[:250], bookmarks=bookmarks,
                    resource_peaks=peak, slowest=sorted(slow, key=lambda row: row[0], reverse=True)[:20],
                    stream_starts_without_request_id=stream_starts,
                    http_events_without_request_id=unidentified_http,
                    legacy_stage_durations=legacy_durations,
                    point_readbacks=points.points[:100],
                    transactions_without_end=len(active), requests_without_observed_response=len(network),
                    actions=actions)


def compare(a,b):
    changes = [key for key in sorted(set(a["device"])|set(b["device"]))
               if a["device"].get(key)!=b["device"].get(key)]
    first = next(((n,left,right) for n,(left,right) in enumerate(zip_longest(a["actions"],b["actions"]),1)
                  if left!=right),None)
    return {"changed_device_fields":changes, "same_build":a["build"]==b["build"],
            "first_observed_difference":first}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive",type=Path)
    parser.add_argument("--sha256")
    parser.add_argument("--compare",type=Path)
    args = parser.parse_args()
    result = inspect_report(args.archive,args.sha256)
    if args.compare:
        result["comparison"] = compare(result,inspect_report(args.compare))
    del result["actions"]
    print(json.dumps(result,ensure_ascii=False,indent=2))
