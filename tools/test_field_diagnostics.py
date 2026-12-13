import json
import tempfile
import unittest
import zipfile
from pathlib import Path
from field_diagnostics import inspect_report, compare, PointTrace, coordinates


class FieldReportTest(unittest.TestCase):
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
