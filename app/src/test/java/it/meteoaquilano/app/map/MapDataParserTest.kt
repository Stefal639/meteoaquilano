package it.meteoaquilano.app.map

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica la lettura del JSON della mappa da un estratto reale della pagina /stations. */
class MapDataParserTest {

    private val html = javaClass.classLoader!!.getResource("map_sample.html")!!.readText()
    private val data = MapDataParser.parse(html)

    @Test
    fun parsesStationsWithCoordinatesAndStatus() {
        assertEquals(4, data.stations.size)
        val campoFelice = data.stations.first { it.id == "42" }
        assertEquals(MapStatus.ONLINE, campoFelice.status)
        assertEquals(42.22912, campoFelice.lat, 1e-6)
        assertTrue(campoFelice.temp != null)

        assertEquals(MapStatus.OFFLINE, data.stations.first { it.id == "43" }.status)
        assertEquals(MapStatus.DISCONNECTED, data.stations.first { it.id == "5" }.status)
        assertNull(data.stations.first { it.id == "52" }.temp)
    }

    @Test
    fun parsesWebcams() {
        assertEquals(2, data.webcams.size)
        data.webcams.forEach {
            assertTrue(it.imageUrl.startsWith("http"))
            assertTrue(!it.name.startsWith("Webcam "))
        }
    }

    @Test
    fun jsonForMapPage() {
        val json = JSONObject(data.toJson())
        assertEquals(4, json.getJSONArray("stations").length())
        assertEquals("disconnected", json.getJSONArray("stations")
            .let { arr -> (0 until arr.length()).map { arr.getJSONObject(it) }.first { it.getString("id") == "5" } }
            .getString("status"))
        assertEquals(2, json.getJSONArray("webcams").length())
    }

    @Test
    fun missingJsonGivesEmptyMap() {
        val empty = MapDataParser.parse("<html><body>niente</body></html>")
        assertTrue(empty.stations.isEmpty() && empty.webcams.isEmpty())
    }
}
