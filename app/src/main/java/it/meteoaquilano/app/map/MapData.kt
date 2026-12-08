package it.meteoaquilano.app.map

import org.json.JSONArray
import org.json.JSONObject

/** Stato di una stazione sulla mappa (come sul sito). */
enum class MapStatus { ONLINE, DISCONNECTED, OFFLINE }

data class MapStation(
    val id: String,
    val name: String,
    val altitude: Int?,
    val lat: Double,
    val lon: Double,
    val status: MapStatus,
    val lastUpdate: String?,
    val temp: Double?,
    val tempMin: Double?,
    val tempMax: Double?,
    val windKmh: Double?,
    val gustKmh: Double?,
)

data class MapWebcam(
    val id: String,
    val name: String,
    val altitude: Int?,
    val lat: Double,
    val lon: Double,
    val imageUrl: String,
)

data class MapData(val stations: List<MapStation>, val webcams: List<MapWebcam>) {

    /** JSON passato alla pagina della mappa (assets/map/map.js). */
    fun toJson(): String = JSONObject()
        .put("stations", JSONArray().apply {
            stations.forEach { s ->
                put(JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .putOpt("alt", s.altitude)
                    .put("lat", s.lat)
                    .put("lon", s.lon)
                    .put("status", s.status.name.lowercase())
                    .putOpt("updated", s.lastUpdate)
                    .putOpt("temp", s.temp)
                    .putOpt("min", s.tempMin)
                    .putOpt("max", s.tempMax)
                    .putOpt("wind", s.windKmh)
                    .putOpt("gust", s.gustKmh))
            }
        })
        .put("webcams", JSONArray().apply {
            webcams.forEach { w ->
                put(JSONObject()
                    .put("id", w.id)
                    .put("name", w.name)
                    .putOpt("alt", w.altitude)
                    .put("lat", w.lat)
                    .put("lon", w.lon)
                    .put("url", w.imageUrl))
            }
        })
        .toString()

    companion object {
        val EMPTY = MapData(emptyList(), emptyList())
    }
}

/**
 * La pagina /stations del sito contiene, per la sua mappa Leaflet, due array JSON:
 * `window.stations = [...]` e `window.webcams = [...]`, con coordinate e dati.
 * Li leggiamo da lì: se mancano, la mappa resta vuota ma il resto dell'app funziona.
 */
object MapDataParser {

    private fun arrayFor(html: String, name: String): JSONArray? {
        val re = Regex("""window\.$name\s*=\s*(\[.*?\])\s*;?\s*$""", RegexOption.MULTILINE)
        val raw = re.find(html)?.groupValues?.get(1) ?: return null
        return try { JSONArray(raw) } catch (_: Exception) { null }
    }

    fun parse(html: String): MapData {
        val stations = arrayFor(html, "stations")?.objects()?.mapNotNull(::station).orEmpty()
        val webcams = arrayFor(html, "webcams")?.objects()?.mapNotNull(::webcam).orEmpty()
        return MapData(stations, webcams)
    }

    private fun station(o: JSONObject): MapStation? {
        val lat = o.num("Latitude") ?: return null
        val lon = o.num("Longitude") ?: return null
        if (lat == 0.0 || lon == 0.0) return null
        val online = o.optBoolean("Online", false)
        val disconnected = o.optBoolean("Disconnected", false)
        return MapStation(
            id = o.opt("ID")?.toString() ?: return null,
            name = o.optString("Name").trim().ifEmpty { return null },
            altitude = o.num("Altitude")?.toInt(),
            lat = lat,
            lon = lon,
            // Come sul sito: "Online" ha la precedenza, "Disconnected" = dati non aggiornati.
            status = when {
                !online -> MapStatus.OFFLINE
                disconnected -> MapStatus.DISCONNECTED
                else -> MapStatus.ONLINE
            },
            lastUpdate = o.str("LastUpdate"),
            temp = o.num("TempCurrent"),
            tempMin = o.num("TempMin"),
            tempMax = o.num("TempMax"),
            windKmh = o.num("WindSpeed"),
            gustKmh = o.num("WindGust"),
        )
    }

    private fun webcam(o: JSONObject): MapWebcam? {
        val lat = o.num("Latitude") ?: return null
        val lon = o.num("Longitude") ?: return null
        val url = o.str("Url")?.takeIf { it.startsWith("http") } ?: return null
        if (lat == 0.0 || lon == 0.0) return null
        return MapWebcam(
            id = o.opt("Id")?.toString() ?: url,
            name = o.optString("Name").trim().removePrefix("Webcam ").trim().ifEmpty { return null },
            altitude = o.num("Altitude")?.toInt(),
            lat = lat,
            lon = lon,
            imageUrl = url,
        )
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

    private fun JSONObject.num(key: String): Double? =
        if (isNull(key)) null else (opt(key) as? Number)?.toDouble()

    private fun JSONObject.str(key: String): String? =
        if (isNull(key)) null else optString(key).trim().ifEmpty { null }
}
