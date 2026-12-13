package com.nextgis.mobile.diagnostics;

import java.nio.charset.StandardCharsets;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class FieldDeliveryTest {
    @Test public void onlyApprovedMetadataIsSentAndIdIsStable() throws Exception {
        JSONObject start=new JSONObject().put("event_id","0123456789abcdef0123456789abcdef")
                .put("start",100000L).put("version","3.4").put("build",27).put("revision","test")
                .put("flavor","ЛИСА").put("password","MUST_NOT_APPEAR");
        JSONObject end=new JSONObject().put("reason","timeout").put("comment","MUST_NOT_APPEAR");
        byte[] first=FieldDelivery.envelope(start,end,"https://example.invalid/events/test","checksum");
        assertArrayEquals(first,FieldDelivery.envelope(start,end,"https://example.invalid/events/test","checksum"));
        String raw=new String(first,StandardCharsets.UTF_8);
        assertFalse(raw.contains("MUST_NOT_APPEAR"));
        String[] lines=raw.split("\n");
        assertEquals(3,lines.length);
        assertEquals(lines[2].getBytes(StandardCharsets.UTF_8).length,new JSONObject(lines[1]).getInt("length"));
        JSONObject event=new JSONObject(lines[2]);
        assertEquals(new JSONObject(lines[0]).getString("event_id"),event.getString("event_id"));
        assertEquals("timeout",event.getJSONObject("tags").getString("stop"));
        assertEquals("checksum",event.getJSONObject("extra").getString("archive_sha256"));
        String id=start.getString("event_id");
        assertTrue(FieldDelivery.matchesEnvelope(first,id,"checksum"));
        assertFalse(FieldDelivery.matchesEnvelope(first,id,"wrong"));
        assertFalse(FieldDelivery.matchesEnvelope(first,"other","checksum"));
    }
    @Test public void successNeedsAnUnambiguousEventIdentity() {
        String id="0123456789abcdef0123456789abcdef";
        assertTrue(FieldDelivery.eventAccepted("{\"id\":\""+id+"\"}",id));
        assertTrue(FieldDelivery.eventAccepted("{\"event_id\":\""+id+"\"}",id));
        assertFalse(FieldDelivery.eventAccepted("{}",id));
        assertFalse(FieldDelivery.eventAccepted("plain error",id));
        assertFalse(FieldDelivery.eventAccepted("{\"id\":\"other\",\"event_id\":\""+id+"\"}",id));
        assertFalse(FieldDelivery.eventAccepted("{\"id\":\"other\"}",id));
    }
}
