package it.meteoaquilano.app.stations

import android.content.Context
import it.meteoaquilano.app.Site
import it.meteoaquilano.app.map.MapDataParser
import it.meteoaquilano.app.util.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * Scarica la pagina /stations, ne estrae i dati e la salva su disco
 * per l'uso offline e per il widget.
 */
class StationRepository private constructor(private val context: Context) {

    private val mutex = Mutex()
    private val cacheFile = File(context.filesDir, "stations.html")
    @Volatile private var memory: NetworkData? = null

    suspend fun load(forceRefresh: Boolean = false): NetworkData = mutex.withLock {
        val cached = memory
        if (!forceRefresh && cached != null && !cached.fromCache &&
            System.currentTimeMillis() - cached.fetchedAt < MEMORY_TTL_MS
        ) return cached

        withContext(Dispatchers.IO) {
            try {
                val html = download()
                cacheFile.writeText(html)
                parse(html, System.currentTimeMillis(), fromCache = false)
            } catch (e: IOException) {
                if (!cacheFile.exists()) throw e
                parse(cacheFile.readText(), cacheFile.lastModified(), fromCache = true)
            }
        }.also { memory = it }
    }

    private fun download(): String {
        val request = Request.Builder()
            .url(Site.STATIONS)
            .cacheControl(CacheControl.FORCE_NETWORK)
            .build()
        Http.client(context).newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return resp.body?.string() ?: throw IOException("Risposta vuota")
        }
    }

    private fun parse(html: String, at: Long, fromCache: Boolean): NetworkData {
        val (stations, webcams) = StationParser.parse(html, Site.BASE)
        if (stations.isEmpty() && !fromCache) throw IOException("Formato pagina non riconosciuto")
        return NetworkData(stations, webcams, MapDataParser.parse(html), at, fromCache)
    }

    companion object {
        private const val MEMORY_TTL_MS = 60_000L

        @Volatile private var instance: StationRepository? = null

        fun get(context: Context): StationRepository =
            instance ?: synchronized(this) {
                instance ?: StationRepository(context.applicationContext).also { instance = it }
            }
    }
}
