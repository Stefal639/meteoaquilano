package it.meteoaquilano.app

import android.net.Uri

/** Indirizzi e contatti del sito www.meteoaquilano.it. */
object Site {
    const val BASE = BuildConfig.SITE_URL
    const val HOME = "$BASE/"
    const val STATIONS = "$BASE/stations"
    const val STATIONS_MAP = "$BASE/stations#mappa"
    const val FORECASTS = "$BASE/forecasts"
    const val ABOUT = "$BASE/chisiamo"

    const val EMAIL = "meteoaquilano@meteoaquilano.it"
    const val FACEBOOK = "https://www.facebook.com/meteoaquilano/"
    const val INSTAGRAM = "https://www.instagram.com/meteoaquilano.it/"

    private val HOSTS = setOf("www.meteoaquilano.it", "meteoaquilano.it")

    fun station(id: String) = "$BASE/stations/$id"

    fun isInternal(uri: Uri): Boolean =
        (uri.scheme == "https" || uri.scheme == "http") && uri.host?.lowercase() in HOSTS

    /** User-Agent: quello della WebView + un suffisso per riconoscere l'app lato server. */
    val userAgentSuffix = " MeteoAquilanoApp/${BuildConfig.VERSION_NAME} (Android)"
}

/** Dove deve aprirsi un link interno al sito. */
sealed interface Destination {
    data class Tab(val tab: MainTab) : Destination
    data class Page(val url: String) : Destination
}

object Router {
    fun route(uri: Uri): Destination {
        val path = uri.path.orEmpty().trimEnd('/')
        val fragment = uri.fragment
        return when {
            path.isEmpty() && uri.query == null -> Destination.Tab(MainTab.HOME)
            path == "/stations" && fragment.isNullOrEmpty() && uri.query == null ->
                Destination.Tab(MainTab.STATIONS)
            path == "/stations" && fragment == "webcam" -> Destination.Tab(MainTab.WEBCAMS)
            path == "/forecasts" && uri.query == null -> Destination.Tab(MainTab.FORECASTS)
            else -> Destination.Page(normalize(uri))
        }
    }

    /** Forza https e l'host canonico con www. */
    private fun normalize(uri: Uri): String =
        uri.buildUpon().scheme("https").authority("www.meteoaquilano.it").build().toString()
}
