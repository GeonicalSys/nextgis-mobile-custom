package com.nextgis.mobile.location

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.PersistableBundle
import android.os.SystemClock
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.nextgis.maplib.util.LocationFixPolicy
import com.nextgis.mobile.R
import java.util.Locale

object CoordinateActions {
    fun show(host: Activity, current: () -> Location?, external: () -> Boolean): AlertDialog? {
        fun fresh(): Location? {
            val fix = current()
            if (fix != null && LocationFixPolicy.isFresh(fix.elapsedRealtimeNanos, SystemClock.elapsedRealtimeNanos())
                && LocationFixPolicy.validPosition(fix.latitude, fix.longitude, fix.accuracy)) return fix
            Toast.makeText(host, R.string.coordinates_unavailable, Toast.LENGTH_SHORT).show()
            return null
        }

        if (fresh() == null) return null
        val actions = arrayOf(host.getString(R.string.coordinates_copy), host.getString(R.string.coordinates_share))
        return AlertDialog.Builder(host).setItems(actions) { _, index ->
            // The menu can outlive a fix or a change of GNSS source.
            val fix = fresh() ?: return@setItems
            val lat = String.format(Locale.US, "%.6f", fix.latitude)
            val lon = String.format(Locale.US, "%.6f", fix.longitude)
            if (index == 0) {
                val clip = ClipData.newPlainText(actions[0], "$lat, $lon")
                if (Build.VERSION.SDK_INT >= 24) {
                    clip.description.extras = PersistableBundle().apply {
                        putBoolean("android.content.extra.IS_SENSITIVE", true)
                    }
                }
                val clipboard = host.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(clip)
                if (Build.VERSION.SDK_INT < 33) {
                    Toast.makeText(host, R.string.coordinates_copied, Toast.LENGTH_SHORT).show()
                }
            } else {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, message(host, fix, external(), lat, lon))
                try {
                    host.startActivity(Intent.createChooser(send, actions[1]))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(host, R.string.coordinates_no_handler, Toast.LENGTH_SHORT).show()
                }
            }
        }.show()
    }

    private fun message(context: Context, fix: Location, external: Boolean, lat: String, lon: String): String {
        val meters = LocationDisplayAccuracy.meters(fix, external)
        val accuracy = if (fix.hasAccuracy() && meters > 0f) {
            val value = if (meters < 0.01f) "<0.01" else
                String.format(Locale.US, "%.2f", meters).trimEnd('0').trimEnd('.')
            "\n" + context.getString(R.string.coordinates_accuracy, value)
        } else ""
        return context.getString(R.string.coordinates_message, lat, lon) + accuracy +
            "\n\nhttps://yandex.ru/maps/?pt=$lon,$lat&z=17&l=map"
    }
}
