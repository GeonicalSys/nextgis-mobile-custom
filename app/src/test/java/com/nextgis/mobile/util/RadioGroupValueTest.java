package com.nextgis.mobile.util;

import android.app.Application;
import android.content.Context;
import android.database.MatrixCursor;
import android.os.Bundle;
import android.view.View;
import com.nextgis.maplib.datasource.Field;
import com.nextgis.maplib.util.GeoConstants;
import com.nextgis.maplibui.formcontrol.RadioGroup;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.util.Collections;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 28)
public class RadioGroupValueTest {
    private RadioGroup create(Bundle state, boolean existing, String stored, boolean preset) throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        context.setTheme(com.nextgis.mobile.R.style.AppTheme);
        RadioGroup group = new RadioGroup(context);
        JSONArray values = new JSONArray()
                .put(new JSONObject().put("name", "A").put("alias", "Same").put("default", preset))
                .put(new JSONObject().put("name", "B").put("alias", "Same"));
        JSONObject attrs = new JSONObject().put("field", "kind").put("values", values).put("last", true);
        try (MatrixCursor cursor = new MatrixCursor(new String[]{"kind"})) {
            cursor.addRow(new Object[]{stored});
            cursor.moveToFirst();
            group.init(new JSONObject().put("attributes", attrs),
                    Collections.singletonList(new Field(GeoConstants.FTString, "kind", "Kind")),
                    state, existing ? cursor : null, context.getSharedPreferences("radio", 0), null, null);
        }
        return group;
    }

    @Test public void emptyIsSafeAcrossRecreationAndExistingNullDoesNotTakeDefault() throws Exception {
        RadioGroup empty = create(null, false, null, false);
        assertNull(empty.getValue());
        Bundle state = new Bundle();
        empty.saveState(state);
        assertNull(create(state, false, null, true).getValue());
        assertNull(create(null, true, null, true).getValue());
        assertEquals("A", create(null, false, null, true).getValue());
    }

    @Test public void unknownValueSurvivesUntilUserChangesItEvenWithIdenticalCaptions() throws Exception {
        RadioGroup old = create(null, true, "retired", true);
        assertEquals(View.NO_ID, old.getCheckedRadioButtonId());
        assertEquals("retired", old.getValue());
        Bundle state = new Bundle();
        old.saveState(state);
        RadioGroup restored = create(state, true, "B", true);
        assertEquals("retired", restored.getValue());
        restored.getChildAt(0).performClick();
        assertEquals("A", restored.getValue());
        restored.getChildAt(1).performClick();
        assertEquals("B", restored.getValue());
        restored.clearCheck();
        assertNull(restored.getValue());
    }

    @Test public void expiredPreferenceCannotBecomeANewFieldValue() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        context.getSharedPreferences("radio", 0).edit().putString("kind", "expired").commit();
        assertNull(create(null, false, null, false).getValue());
        assertEquals("A", create(null, false, null, true).getValue());
    }
}
