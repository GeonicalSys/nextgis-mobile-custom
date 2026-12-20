package com.nextgis.mobile.location

import android.app.Activity
import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.SystemClock
import com.nextgis.mobile.R
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import java.time.Duration
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28], qualifiers = "ru")
class CoordinateActionsTest {
    private val controller = Robolectric.buildActivity(Activity::class.java)
    private val host = controller.get().apply { setTheme(R.style.AppTheme) }
    private val clipboard get() = host.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    init {
        controller.setup()
        ShadowSystemClock.advanceBy(Duration.ofSeconds(15))
    }

    @org.junit.After fun close() { controller.pause().stop().destroy() }

    private fun fix() = Location("gps").apply {
        latitude = 55.1234568
        longitude = -37.5
        accuracy = 0.25f
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
    }

    private fun choose(index: Int, current: () -> Location?, external: Boolean = false) {
        val dialog = CoordinateActions.show(host, current) { external }!!
        assertFalse(clipboard.hasPrimaryClip())
        assertNull(shadowOf(host).nextStartedActivity)
        dialog.listView.performItemClick(null, index, index.toLong())
    }

    @Test fun copyUsesLatestFixAndMarksClipboardSensitive() {
        var calls = 0
        choose(0, { fix().apply { if (calls++ == 0) latitude = 12.0 } })
        val clip = clipboard.primaryClip!!
        assertEquals("55.123457, -37.500000", clip.getItemAt(0).text.toString())
        assertTrue(clip.description.extras!!.getBoolean("android.content.extra.IS_SENSITIVE"))
        assertNull(shadowOf(host).nextStartedActivity)
    }

    @Test fun sharesOnlyExplicitTextWithReceiverAccuracyAndLongitudeFirstInLink() {
        choose(1, { fix() }, true)
        val chooser = shadowOf(host).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        assertEquals(setOf(Intent.EXTRA_TEXT), send.extras!!.keySet())
        assertEquals("Моё местоположение\nШирота 55.123457°\nДолгота -37.500000°\nТочность ± 0.25 м" +
            "\n\nhttps://yandex.ru/maps/?pt=-37.500000,55.123457&z=17&l=map", send.getStringExtra(Intent.EXTRA_TEXT))
        assertFalse(clipboard.hasPrimaryClip())
    }

    @Test fun noFixInvalidOrExpiredWhileChoosingDoesNotExposeCoordinates() {
        assertNull(CoordinateActions.show(host, { null }) { false })
        assertNull(CoordinateActions.show(host, { fix().apply { latitude = Double.NaN } }) { false })
        for (index in 0..1) {
            var calls = 0
            choose(index, { fix().apply { if (calls++ > 0) elapsedRealtimeNanos -= 9_000_000_000L } })
            assertEquals(host.getString(R.string.coordinates_unavailable), ShadowToast.getTextOfLatestToast())
            assertFalse(clipboard.hasPrimaryClip())
            assertNull(shadowOf(host).nextStartedActivity)
        }
    }
}
