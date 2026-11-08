package it.meteoaquilano.app.stations

import android.content.Context
import androidx.core.content.edit

/** Stazioni preferite, nell'ordine in cui sono state aggiunte. */
class FavoritesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("favorites", Context.MODE_PRIVATE)

    fun ids(): List<String> =
        prefs.getString(KEY, "").orEmpty().split(',').filter { it.isNotBlank() }

    fun isFavorite(id: String) = id in ids()

    fun toggle(id: String): Boolean {
        val current = ids().toMutableList()
        val nowFavorite = if (current.remove(id)) false else { current.add(id); true }
        prefs.edit { putString(KEY, current.joinToString(",")) }
        return nowFavorite
    }

    private companion object {
        const val KEY = "ids"
    }
}
