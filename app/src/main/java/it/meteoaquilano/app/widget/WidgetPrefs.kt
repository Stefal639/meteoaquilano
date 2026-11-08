package it.meteoaquilano.app.widget

import android.content.Context
import androidx.core.content.edit

/** Associa ogni widget (appWidgetId) alla stazione scelta. */
object WidgetPrefs {
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun stationFor(c: Context, widgetId: Int): String? = prefs(c).getString("w_$widgetId", null)

    fun setStation(c: Context, widgetId: Int, stationId: String) =
        prefs(c).edit { putString("w_$widgetId", stationId) }

    fun remove(c: Context, widgetId: Int) = prefs(c).edit { remove("w_$widgetId") }
}
