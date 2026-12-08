package it.meteoaquilano.app.map

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.webkit.WebViewAssetLoader
import it.meteoaquilano.app.Nav
import it.meteoaquilano.app.R
import it.meteoaquilano.app.Site
import it.meteoaquilano.app.ads.AdsManager
import it.meteoaquilano.app.databinding.ActivityMapBinding
import it.meteoaquilano.app.radar.ImageViewerActivity
import it.meteoaquilano.app.stations.StationRepository
import it.meteoaquilano.app.util.Insets
import it.meteoaquilano.app.util.Links
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Mappa delle stazioni (palline colorate con la temperatura) e delle webcam.
 * La mappa è una pagina Leaflet negli asset dell'app; i dati sono gli stessi
 * della scheda Stazioni, letti dalla pagina /stations del sito.
 */
class MapActivity : AppCompatActivity() {

    private lateinit var b: ActivityMapBinding
    private var banner: AdsManager.Banner? = null
    private var pageReady = false
    private var pendingJson: String? = null
    private var hasData = false
    private var layer = LAYER_STATIONS

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        b = ActivityMapBinding.inflate(layoutInflater)
        setContentView(b.root)
        Insets.padTop(b.toolbar)
        Insets.padBottom(b.adContainer)

        layer = savedInstanceState?.getString(STATE_LAYER)
            ?: intent.getStringExtra(EXTRA_LAYER) ?: LAYER_STATIONS
        b.layerToggle.check(if (layer == LAYER_WEBCAMS) R.id.layer_webcams else R.id.layer_stations)
        b.layerToggle.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            layer = if (id == R.id.layer_webcams) LAYER_WEBCAMS else LAYER_STATIONS
            applyLayer()
        }

        b.toolbar.setNavigationOnClickListener { finish() }
        b.toolbar.inflateMenu(R.menu.map)
        b.toolbar.setOnMenuItemClickListener {
            load(force = true)
            true
        }
        b.state.stateRetry.setOnClickListener { load(force = true) }

        setupWebView()
        load(force = false)

        // Aggiornamento automatico ogni 5 minuti mentre la mappa è visibile
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(5 * 60_000L)
                    load(force = true)
                }
            }
        }

        banner = AdsManager.attachBanner(this, b.adContainer)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val assets = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()
        b.webview.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = userAgentString + Site.userAgentSuffix
        }
        b.webview.addJavascriptInterface(Bridge(), "MAMap")
        b.webview.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                assets.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                // Link nell'attribuzione della mappa: si aprono fuori dall'app
                Links.open(view.context, request.url)
                return true
            }
        }
        b.webview.loadUrl(MAP_URL)
    }

    private fun load(force: Boolean) {
        if (!hasData) showState(loading = true)
        lifecycleScope.launch {
            try {
                val data = StationRepository.get(this@MapActivity).load(force)
                hasData = true
                b.state.stateRoot.isVisible = false
                pushData(data.map.toJson())
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (!hasData) showState(loading = false)
            }
        }
    }

    private fun showState(loading: Boolean) {
        b.state.stateRoot.isVisible = true
        b.state.stateProgress.isVisible = loading
        b.state.stateIcon.isVisible = !loading
        b.state.stateRetry.isVisible = !loading
        b.state.stateText.text = getString(if (loading) R.string.loading else R.string.error_message)
    }

    private fun pushData(json: String) {
        if (!pageReady) {
            pendingJson = json
            return
        }
        b.webview.evaluateJavascript("window.maMap && maMap.setData($json);", null)
        applyLayer()
    }

    private fun applyLayer() {
        if (pageReady) b.webview.evaluateJavascript("window.maMap && maMap.setLayer('$layer');", null)
    }

    /** Chiamato dal JavaScript della mappa (thread secondario → main). */
    private inner class Bridge {
        private val main = Handler(Looper.getMainLooper())

        @JavascriptInterface
        fun onReady() {
            main.post {
                pageReady = true
                applyLayer()
                pendingJson?.let {
                    pendingJson = null
                    pushData(it)
                }
            }
        }

        @JavascriptInterface
        fun openStation(id: String, name: String) {
            if (id.isEmpty() || !id.all { it.isDigit() }) return
            main.post { Nav.openPage(this@MapActivity, Site.station(id), name) }
        }

        @JavascriptInterface
        fun openImage(url: String, name: String) {
            if (!url.startsWith("http")) return
            main.post { ImageViewerActivity.start(this@MapActivity, url, name) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_LAYER, layer)
    }

    override fun onResume() {
        super.onResume()
        b.webview.onResume()
        banner?.resume()
    }

    override fun onPause() {
        banner?.pause()
        b.webview.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        banner?.destroy()
        b.webview.destroy()
        super.onDestroy()
    }

    companion object {
        private const val MAP_URL = "https://appassets.androidplatform.net/assets/map/map.html"
        private const val EXTRA_LAYER = "layer"
        private const val STATE_LAYER = "layer"
        const val LAYER_STATIONS = "stations"
        const val LAYER_WEBCAMS = "webcams"

        fun intent(context: Context, layer: String = LAYER_STATIONS) =
            Intent(context, MapActivity::class.java).putExtra(EXTRA_LAYER, layer)
    }
}
