package it.meteoaquilano.app.stations

enum class Trend { UP, DOWN, FLAT, NONE }

data class Station(
    val id: String,
    val name: String,
    val online: Boolean,
    val altitude: String?,
    val lastUpdate: String?,
    val temp: Double?,
    val trend: Trend,
    val tempMin: Double?,
    val tempMax: Double?,
    val rainMm: Double?,
    val windKmh: Double?,
    val gustKmh: Double?,
    val webcamUrl: String?,
)

data class Webcam(
    val name: String,
    val altitude: String?,
    val online: Boolean,
    val imageUrl: String,
)

data class NetworkData(
    val stations: List<Station>,
    val webcams: List<Webcam>,
    /** Coordinate e dati per la mappa (JSON incorporato nella pagina). */
    val map: it.meteoaquilano.app.map.MapData,
    /** Momento del download (epoch ms). */
    val fetchedAt: Long,
    /** True se i dati vengono dalla copia salvata perché la rete non è disponibile. */
    val fromCache: Boolean,
)

object Format {
    fun temp(v: Double?): String = v?.let { String.format(java.util.Locale.ITALY, "%.1f°", it) } ?: "—"
    fun rain(v: Double?): String = v?.let { String.format(java.util.Locale.ITALY, "%.1f mm", it) } ?: "—"
    fun wind(v: Double?): String = v?.let { "${it.toInt()} km/h" } ?: "—"
}
