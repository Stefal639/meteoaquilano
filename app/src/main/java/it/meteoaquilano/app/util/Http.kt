package it.meteoaquilano.app.util

import android.content.Context
import it.meteoaquilano.app.Site
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** Client HTTP condiviso (dati stazioni, webcam, immagini radar). */
object Http {
    @Volatile private var instance: OkHttpClient? = null

    fun client(context: Context): OkHttpClient =
        instance ?: synchronized(this) {
            instance ?: OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .cache(Cache(File(context.applicationContext.cacheDir, "http"), 50L * 1024 * 1024))
                .addInterceptor { chain ->
                    val req = chain.request().newBuilder()
                        .header("User-Agent", "Mozilla/5.0 (Linux; Android)" + Site.userAgentSuffix)
                        .build()
                    chain.proceed(req)
                }
                .build()
                .also { instance = it }
        }
}
