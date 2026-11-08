package it.meteoaquilano.app.stations

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica il parsing su un estratto reale della pagina /stations del sito. */
class StationParserTest {

    private val html = javaClass.classLoader!!.getResource("stations_sample.html")!!.readText()
    private val parsed = StationParser.parse(html, "https://www.meteoaquilano.it")

    @Test
    fun parsesStations() {
        val stations = parsed.first
        assertEquals(3, stations.size)

        val cascina = stations.first { it.name == "Altopiano di Cascina" }
        assertEquals("40", cascina.id)
        assertTrue(cascina.online)
        assertEquals("1015 m", cascina.altitude)
        assertEquals(0.6, cascina.temp!!, 0.001)
        assertEquals(Trend.DOWN, cascina.trend)
        assertEquals(11.2, cascina.tempMax!!, 0.001)
        assertEquals(0.0, cascina.rainMm!!, 0.001)
        assertEquals(24.0, cascina.gustKmh!!, 0.001)
        assertNull(cascina.webcamUrl)
    }

    @Test
    fun offlineStationHasMissingValues() {
        val castel = parsed.first.first { it.name.startsWith("Castel del Monte") }
        assertFalse(castel.online)
        assertNull(castel.temp)
        assertNull(castel.rainMm)
        assertEquals(Trend.NONE, castel.trend)
    }

    @Test
    fun parsesTrendUp() {
        assertTrue(parsed.first.any { it.trend == Trend.UP })
    }

    @Test
    fun parsesWebcams() {
        val webcams = parsed.second
        assertEquals(2, webcams.size)
        webcams.forEach {
            assertTrue(it.name.isNotBlank())
            assertTrue(it.imageUrl.startsWith("http"))
            assertNotNull(it.altitude)
        }
    }
}
