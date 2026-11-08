package it.meteoaquilano.app.stations

import org.junit.Assert.assertEquals
import org.junit.Test

class StationSortTest {

    private fun st(name: String, temp: Double?, min: Double? = temp, max: Double? = temp) = Station(
        id = name, name = name, online = temp != null, altitude = null, lastUpdate = null,
        temp = temp, trend = Trend.NONE, tempMin = min, tempMax = max,
        rainMm = null, windKmh = null, gustKmh = null, webcamUrl = null,
    )

    private val list = listOf(
        st("Pizzoli", 5.4, min = 5.3, max = 14.1),
        st("Campo Felice", -4.7, min = -5.0, max = 7.8),
        st("Barisciano", null),
        st("Àquila Centro", 3.0, min = 1.0, max = 16.3),
        st("capitignano", 4.1, min = 3.6, max = 14.9),
    )

    private fun names(s: StationSort) = s.sort(list).map { it.name }

    @Test
    fun alphabeticalIgnoresCaseAndAccents() {
        assertEquals(listOf("Àquila Centro", "Barisciano", "Campo Felice", "capitignano", "Pizzoli"), names(StationSort.NAME))
    }

    @Test
    fun temperatureAscendingAndDescendingWithMissingAtEnd() {
        assertEquals(listOf("Campo Felice", "Àquila Centro", "capitignano", "Pizzoli", "Barisciano"), names(StationSort.TEMP_ASC))
        assertEquals(listOf("Pizzoli", "capitignano", "Àquila Centro", "Campo Felice", "Barisciano"), names(StationSort.TEMP_DESC))
    }

    @Test
    fun dailyMinAndMax() {
        assertEquals("Campo Felice", names(StationSort.MIN_ASC).first())
        assertEquals("Pizzoli", names(StationSort.MIN_DESC).first())
        assertEquals("Campo Felice", names(StationSort.MAX_ASC).first())
        assertEquals("Àquila Centro", names(StationSort.MAX_DESC).first())
        assertEquals("Barisciano", names(StationSort.MAX_DESC).last())
    }
}
