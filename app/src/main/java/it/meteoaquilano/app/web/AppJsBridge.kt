package it.meteoaquilano.app.web

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface

/**
 * Interfaccia esposta al JavaScript delle pagine come `window.MAApp`.
 * Viene registrata solo per le pagine di www.meteoaquilano.it.
 */
class AppJsBridge(private val onRefreshEnabled: (Boolean) -> Unit) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun setRefreshEnabled(enabled: Boolean) {
        main.post { onRefreshEnabled(enabled) }
    }

    companion object {
        const val NAME = "MAApp"
    }
}
