package it.meteoaquilano.app.stations

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.edit
import it.meteoaquilano.app.R
import java.text.Collator
import java.util.Locale

/**
 * Ordinamenti disponibili nell'elenco stazioni.
 * Le stazioni senza il dato richiesto (es. offline) finiscono sempre in fondo,
 * in ordine alfabetico.
 */
enum class StationSort(
    @StringRes val label: Int,
    @StringRes val chipLabel: Int,
    private val value: ((Station) -> Double?)?,
    private val descending: Boolean,
) {
    NAME(R.string.sort_name, R.string.sort_chip_name, null, false),
    TEMP_ASC(R.string.sort_temp_asc, R.string.sort_chip_temp_asc, Station::temp, false),
    TEMP_DESC(R.string.sort_temp_desc, R.string.sort_chip_temp_desc, Station::temp, true),
    MIN_ASC(R.string.sort_min_asc, R.string.sort_chip_min_asc, Station::tempMin, false),
    MIN_DESC(R.string.sort_min_desc, R.string.sort_chip_min_desc, Station::tempMin, true),
    MAX_ASC(R.string.sort_max_asc, R.string.sort_chip_max_asc, Station::tempMax, false),
    MAX_DESC(R.string.sort_max_desc, R.string.sort_chip_max_desc, Station::tempMax, true);

    fun sort(stations: List<Station>): List<Station> {
        val byName = Comparator<Station> { a, b -> collator.compare(a.name, b.name) }
        val pick = value ?: return stations.sortedWith(byName)
        val (withValue, without) = stations.partition { pick(it) != null }
        val byValue = compareBy<Station> { pick(it)!! }.let { if (descending) it.reversed() else it }
        return withValue.sortedWith(byValue.then(byName)) + without.sortedWith(byName)
    }

    companion object {
        private val collator: Collator = Collator.getInstance(Locale.ITALIAN).apply {
            strength = Collator.PRIMARY // ignora maiuscole e accenti
        }

        private const val PREFS = "stations_ui"
        private const val KEY = "sort"

        fun load(context: Context): StationSort =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
                ?.let { name -> entries.firstOrNull { it.name == name } } ?: NAME

        fun save(context: Context, sort: StationSort) =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY, sort.name) }
    }
}
