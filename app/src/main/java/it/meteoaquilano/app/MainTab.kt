package it.meteoaquilano.app

import androidx.annotation.IdRes
import androidx.annotation.StringRes

/** Le sezioni principali dell'app (barra di navigazione in basso). */
enum class MainTab(@IdRes val menuId: Int, @StringRes val title: Int) {
    HOME(R.id.nav_home, R.string.app_name),
    STATIONS(R.id.nav_stations, R.string.tab_stations),
    FORECASTS(R.id.nav_forecasts, R.string.tab_forecasts),
    RADAR(R.id.nav_radar, R.string.tab_radar),
    WEBCAMS(R.id.nav_webcams, R.string.tab_webcams);

    companion object {
        fun fromMenuId(id: Int): MainTab? = entries.firstOrNull { it.menuId == id }
        fun fromName(name: String?): MainTab? = entries.firstOrNull { it.name == name }
    }
}
