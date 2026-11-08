package it.meteoaquilano.app.stations

import org.jsoup.Jsoup
import org.jsoup.nodes.Element

/**
 * Estrae stazioni e webcam dalla pagina /stations del sito.
 *
 * Il sito non espone (ancora) un'API JSON, quindi leggiamo l'HTML usando le
 * classi semantiche presenti nella tabella (name, temp-current, rain, ...).
 * Se in futuro il sito offrirà un endpoint JSON basterà sostituire questa classe.
 */
object StationParser {

    private val NUMBER = Regex("""-?\d+(?:[.,]\d+)?""")
    private val LOAD_IMAGE = Regex("""loadImage\(\s*["'](.*?)["']\s*\)""")
    private val STATION_HREF = Regex("""/stations/(\d+)""")

    fun parse(html: String, baseUrl: String): Pair<List<Station>, List<Webcam>> {
        val doc = Jsoup.parse(html, baseUrl)
        val stations = doc.select("table#stazioni tr[data-status]").mapNotNull(::parseStation)
        val webcams = doc.select("table#webcams tr[data-status]").mapNotNull(::parseWebcam)
        return stations to webcams
    }

    private fun parseStation(row: Element): Station? {
        val name = row.selectFirst(".name")?.text()?.trim().orEmpty()
        val href = row.select("a[href]").map { it.attr("href") }
            .firstNotNullOfOrNull { STATION_HREF.find(it)?.groupValues?.get(1) }
        if (name.isEmpty() || href == null) return null

        val trendIcon = row.selectFirst(".temp-current")?.parent()
            ?.select(".material-symbols-outlined")?.text().orEmpty()
        val trend = when {
            "trending_up" in trendIcon -> Trend.UP
            "trending_down" in trendIcon -> Trend.DOWN
            "trending_flat" in trendIcon -> Trend.FLAT
            else -> Trend.NONE
        }

        return Station(
            id = href,
            name = name,
            online = row.attr("data-status").equals("online", ignoreCase = true),
            altitude = row.selectFirst(".altitude")?.text()?.trim()?.ifEmpty { null },
            lastUpdate = row.selectFirst(".last-update")?.text()?.trim()?.ifEmpty { null },
            temp = number(row, ".temp-current"),
            trend = trend,
            tempMin = number(row, ".temp-min"),
            tempMax = number(row, ".temp-max"),
            rainMm = number(row, ".rain"),
            windKmh = number(row, ".wind-speed"),
            gustKmh = number(row, ".wind-gust"),
            webcamUrl = imageUrl(row),
        )
    }

    private fun parseWebcam(row: Element): Webcam? {
        val name = row.selectFirst(".name")?.text()?.trim().orEmpty()
        val url = imageUrl(row) ?: return null
        if (name.isEmpty()) return null
        return Webcam(
            name = name,
            altitude = row.selectFirst(".altitude")?.text()?.trim()?.ifEmpty { null },
            online = row.attr("data-status").equals("online", ignoreCase = true),
            imageUrl = url,
        )
    }

    private fun number(row: Element, selector: String): Double? {
        val text = row.selectFirst(selector)?.text() ?: return null
        return NUMBER.find(text)?.value?.replace(',', '.')?.toDoubleOrNull()
    }

    private fun imageUrl(row: Element): String? {
        val onclick = row.selectFirst("[onclick*=loadImage]")?.attr("onclick") ?: return null
        val url = LOAD_IMAGE.find(onclick)?.groupValues?.get(1)?.trim().orEmpty()
        return url.takeIf { it.startsWith("http") }
    }
}
