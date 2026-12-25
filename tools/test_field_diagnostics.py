import json
import tempfile
import unittest
import zipfile
from pathlib import Path
from field_diagnostics import inspect_report, compare, PointTrace, coordinates


class FieldReportTest(unittest.TestCase):
    def report(self, events):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "field.zip"
            with zipfile.ZipFile(path, "w") as z:
                z.writestr("manifest.json", json.dumps(dict(schema=2, kind="mobile-field-session", event_id="a"*32)))
                z.writestr("final-state.json", '{"reason":"user"}')
                z.writestr("events.jsonl", "\n".join(json.dumps(dict(event=name, seq=i, ms=at, **fields))
                          for i, (name, at, fields) in enumerate(events, 1)))
            return inspect_report(path)

    def test_stream_get_cannot_consume_an_ordinary_request(self):
        result = self.report([
            ("http.start", 10, {"request": 0}),
            ("http.start", 20, {"stream": True, "method": "GET"}),
            ("http.start", 30, {"stream": True, "method": "GET"}),
            ("http.response", 40, {"status": 503}),
            ("http.response", 55, {"request": 0, "status": 403}),
            ("http.start", 70, {"request": 5}),
            ("http.start", 80, {}),
        ])
        self.assertEqual(result["stream_starts_without_request_id"], 2)
        self.assertEqual(result["http_events_without_request_id"], 2)
        self.assertEqual(result["requests_without_observed_response"], 1)
        self.assertIn((55, "http.response", 403, 45), result["highlights"])
        self.assertIn((40, "http.response", 503, None), result["highlights"])

    def test_legacy_stage_duration_is_not_report_time(self):
        result = self.report([
            ("user.bookmark", 100, {}),
            ("sync.stage", 9000, {"stage": "config"}),
            ("sync.stage", 130, {"stage": "scan", "duration": 700}),
            ("sync.stage", 145, {"phase": "download"}),
        ])
        self.assertEqual(result["duration"], 145)
        self.assertEqual(result["legacy_stage_durations"], 1)
        self.assertEqual(result["slowest"], [(9000, None, "sync.stage"), (700, 130, "sync.stage")])
        self.assertEqual(result["bookmarks"][0]["after"][0], [None, "sync.stage"])

    def test_real_order_and_unrelated_device_seed(self):
        p=PointTrace()
        for name, data in [("map.tap_wgs84",dict(lon=1,lat=0)),("map.camera",dict(lon=2,lat=0)),
                           ("map.selected_wgs84",dict(crs=4326,x=1,y=0)),
                           ("geometry.create",dict(source="manual_tap")),
                           ("geometry.seed",dict(crs=4326,x=0,y=0)),
                           ("geometry.overlay_applied",dict(crs=4326,x=1,y=0)),
                           ("form.incoming",dict(crs=4326,x=1,y=0)),("form.device",dict(lon=0,lat=0)),
                           ("form.geometry_choice",dict(branch="gps_change_flag_reset")),
                           ("form.to_database",dict(crs=3857,x=0,y=0)),
                           ("form.committed",dict(row=12)),("form.readback",dict(crs=3857,x=0,y=0)),
                           ("map.published",dict(lon=0,lat=0))]:
            p.observe(dict(event=name,ms=40,op=16,**data))
        row=p.points[0]
        self.assertEqual(row["first_observed_shift_m"][:2],["form.incoming","form.to_database"])
        self.assertEqual((row["row"],row["branch"],row["saved_to_display_m"]),(12,"gps_change_flag_reset",0))
        self.assertAlmostEqual(row["saved_to_selection_m"],111195,delta=1)
        self.assertAlmostEqual(row["saved_to_camera_m"],222390,delta=1)

    def test_distances_and_missing_projections(self):
        p = PointTrace()
        for name, fields in [("geometry.create", dict(source="manual_tap")),
                             ("map.selected_wgs84", dict(crs=4326,x=1,y=0)),
                             ("form.incoming", dict(crs=3857,x=111319.49079,y=0)),
                             ("form.device", dict(lon=0,lat=0)),
                             ("form.to_database", dict(crs=3857,x=0,y=0)),
                             ("form.readback", dict(crs=3857,x=0,y=0))]:
            p.observe(dict(event=name, ms=40, **fields))
        self.assertEqual(p.points[0]["first_observed_shift_m"][:2], ["form.incoming", "form.to_database"])
        self.assertAlmostEqual(p.points[0]["saved_to_selection_m"], 111195, delta=1)
        self.assertEqual(p.points[0]["saved_to_device_m"], 0)
        self.assertIsNone(coordinates(dict(x=1, y=1, crs=0)))
        p.observe(dict(event="geometry.create",source="device"))
        p.observe(dict(event="form.readback",ms=50,crs=4326,x=0,y=0))
        self.assertIsNone(p.points[1]["saved_to_selection_m"])

    def test_trace(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "field.zip"
            with zipfile.ZipFile(path,"w") as z:
                z.writestr("manifest.json",json.dumps(dict(schema=2,kind="mobile-field-session",event_id="a"*32)))
                z.writestr("final-state.json",'{"reason":"timeout"}')
                z.writestr("events.jsonl","\n".join(json.dumps(dict(event=k,seq=i,ms=i*4,op=9))
                          for i,k in [(1,"db.begin"),(3,"warning.ui_stall"),(4,"user.bookmark")]))
            result=inspect_report(path)
            self.assertEqual(result["loss"][-1],1)
            self.assertEqual(result["bookmarks"][0]["before"][-1][1], "warning.ui_stall")
            self.assertEqual(len(result["highlights"]),2)
            self.assertEqual(result["transactions_without_end"],1)
            self.assertIsNone(compare(result,result)["first_observed_difference"])
            self.assertEqual(compare(result,dict(result,actions=[]))["first_observed_difference"][0],1)
            with self.assertRaises(ValueError):
                inspect_report(path,"0"*64)


if __name__=="__main__":
    unittest.main()
