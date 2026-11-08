package it.meteoaquilano.app

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import it.meteoaquilano.app.util.Http

class MeteoApp : Application(), ImageLoaderFactory {

    /** Coil con supporto alle GIF animate (radar e satellite). */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient { Http.client(this) }
            .components {
                if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory())
                else add(GifDecoder.Factory())
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
}
