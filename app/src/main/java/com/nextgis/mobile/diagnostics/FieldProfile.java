package com.nextgis.mobile.diagnostics;

import android.app.Application;
import com.nextgis.maplib.api.ILayer;
import com.nextgis.maplib.map.*;
import com.nextgis.mobile.MainApplication;
import org.maplibre.android.maps.MapLibreMap;

/** Main thread only. Observe the existing map without initializing it or reading features. */
final class FieldProfile {
    private FieldProfile() {}
    static void inspect(Application app,FieldRecorder.Session session) {
        if (session!=FieldRecorder.current || !FieldRecorder.running() || !(app instanceof MainApplication)) return;
        try {
            MapBase map = ((MainApplication)app).loadedDiagnosticMap();
            if (map==null) { session.record("sample.no_map",new Object[]{}); return; }
            int count = map.getLayerCount();
            int size = Math.min(count,64);
            int key = System.identityHashCode(map);
            int hash = key*31+count;
            for (int i=0;i<size;i++) {
                ILayer layer = map.getLayer(i);
                if(layer!=null) hash = (hash*31+layer.getId())*31 + (layer instanceof Layer && ((Layer)layer).isVisible()?1:0);
            }
            if(hash!=session.lastProfile) {
                session.record("project.state",new Object[]{"project",key,"layers",count,"shown",size});
                for (int i=0;i<size;i++) {
                    ILayer layer=map.getLayer(i);
                    if(layer!=null) session.record("project.layer",new Object[]{"index",i,"layer",layer.getId(),"type",layer.getType(),
                            "visible",layer instanceof Layer && ((Layer)layer).isVisible(),
                            "geometryType",layer instanceof VectorLayer ? ((VectorLayer)layer).getGeometryType() : -1});
                }
                session.lastProfile=hash;
            }
            if(map instanceof MapDrawable) {
                MapLibreMap renderer=((MapDrawable)map).getMaplibreMap();
                if(renderer!=null) {
                    org.maplibre.android.camera.CameraPosition view=renderer.getCameraPosition();
                    if(view.target!=null) session.record("sample.camera",new Object[]{
                            "zoom",view.zoom,"bearing",view.bearing,"tilt",view.tilt});
                }
            }
        } catch(RuntimeException e) {session.record("warning.map_unavailable",new Object[]{});}
    }
}
