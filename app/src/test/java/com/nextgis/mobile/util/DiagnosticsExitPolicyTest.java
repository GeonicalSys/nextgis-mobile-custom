package com.nextgis.mobile.util;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.nextgis.mobile.util.DiagnosticsExitPolicy.*;
import static com.nextgis.mobile.util.DiagnosticsExitPolicy.Route.*;

public class DiagnosticsExitPolicyTest {
    @Test public void aggregateOnlyCachedQuietEvidenceOrLegacyWithoutWitness() {
        for (int reason : new int[]{3, 13}) {
            assertEquals(COUNT, route(reason,0,400,230,false,false,false,"STARTUP","START","READY",0));
            assertEquals(COUNT, route(reason,0,400,229,false,false,false,"","","",-1));
            assertEquals(COUNT, route(reason,0,400,231,false,false,false,"SYNC","FINISHED","SYNC_DONE",0));
            assertEquals(UNCERTAIN, route(reason,0,400,231,false,false,false,"","","",-1));
            assertEquals(UNCERTAIN, route(reason,0,400,-1,false,false,false,"","","",-1));
            assertEquals(ACTIVE, route(reason,9,400,229,false,false,false,"","","",-1));
            assertEquals(ACTIVE, route(reason,0,400,231,false,false,false,"STARTUP","START","READY",1));
            for (int priority : new int[]{-1, 100, 125, 230, 300})
                assertEquals(ACTIVE, route(reason,0,priority,230,false,false,false,"STARTUP","START","READY",0));
        }
    }

    @Test public void keepSyncUnlessItsOwnDurableReportAlreadyCarriesTheExit() {
        for (int reason : new int[]{3, 13}) for (int importance : new int[]{125, 400}) {
            assertEquals(SYNC, route(reason,0,importance,230,false,false,false,"SYNC","START","SYNC_DONE",0));
            assertEquals(SYNC_REPORT, route(reason,0,importance,230,true,false,false,"SYNC","START","SYNC_DONE",0));
            assertEquals(SYNC, route(reason,0,importance,230,false,false,false,"SYNC","FAILED","READY",0));
            assertEquals(SYNC, route(reason,0,importance,230,false,false,false,"STARTUP","START","SYNC_READY",0));
        }
    }

    @Test public void simultaneousWorkIsNotHiddenByASyncLink() {
        for (boolean linked : new boolean[]{false, true}) {
            assertEquals(TRACK, route(13,0,400,230,linked,true,false,"STARTUP","START","READY",0));
            assertEquals(IMPORT, route(3,0,400,230,linked,false,true,"SYNC","START","SYNC_DONE",0));
            assertEquals(IMPORT, route(3,0,400,230,linked,false,false,"STARTUP","START","LAYER_CREATE",0));
            assertEquals(SAVE, route(13,0,400,230,linked,false,false,"ATTRIBUTE_FORM","SAVE","READY",0));
        }
        assertEquals(STARTUP, route(3,0,400,230,false,false,false,"STARTUP","START","INIT",0));
    }

    @Test public void crashesAnrsSignalsAndUnknownReasonsAlwaysBypassFiltering() {
        for (int reason : new int[]{0, 1, 2, 4, 5, 6, 7, 9, 12, 14, 99})
            assertEquals(ORIGINAL, route(reason,0,400,230,true,true,true,"TRACK","SAVE","READY",0));
    }

    @Test public void neverReturnSystemText() {
        assertEquals("cached", category("cached #32 map/private"));
        assertEquals("memory", category("LMKD test synthetic"));
        assertEquals("other", category("email@example.invalid"));
        assertEquals("unavailable", category(null));
    }
}
