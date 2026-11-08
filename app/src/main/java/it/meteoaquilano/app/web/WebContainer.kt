package it.meteoaquilano.app.web

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.isVisible
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import it.meteoaquilano.app.Site
import it.meteoaquilano.app.databinding.ViewWebContentBinding
import it.meteoaquilano.app.util.Links

/**
 * Logica comune a tutte le WebView dell'app (schede e pagine di dettaglio):
 * iniezione di CSS/JS, tira-per-aggiornare, barra di caricamento,
 * gestione offline e smistamento dei link.
 *
 * @param onInternalLink chiamato per i link a www.meteoaquilano.it.
 *   Restituisce true se il link è stato gestito altrove (es. cambio scheda),
 *   false per caricarlo in questa WebView.
 */
class WebContainer(
    private val binding: ViewWebContentBinding,
    private val onInternalLink: (Uri) -> Boolean,
    private val onTitle: (String) -> Unit = {},
) {
    val webView: WebView get() = binding.webview
    private val context: Context get() = binding.root.context

    private var documentStartInjection = false
    private var jsRefreshEnabled = true
    private var mainFrameError = false

    @SuppressLint("SetJavaScriptEnabled")
    fun setup() {
        val wv = binding.webview
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = userAgentString + Site.userAgentSuffix
            setSupportMultipleWindows(false)
        }
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            // Il sito è progettato solo in tema chiaro.
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(wv.settings, false)
        }

        val bridge = AppJsBridge { enabled ->
            jsRefreshEnabled = enabled
            updateRefreshEnabled()
        }
        // Il bridge espone solo setRefreshEnabled(); la WebView carica unicamente
        // pagine del sito (i link esterni si aprono nelle Custom Tabs).
        wv.addJavascriptInterface(bridge, AppJsBridge.NAME)
        val origins = setOf("https://www.meteoaquilano.it", "https://meteoaquilano.it")

        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(wv, WebInjection.script(context), origins)
            documentStartInjection = true
        }

        wv.webViewClient = Client()
        wv.webChromeClient = Chrome()

        binding.swipe.setColorSchemeResources(it.meteoaquilano.app.R.color.ma_primary)
        binding.swipe.setOnRefreshListener { reload() }
        binding.swipe.setOnChildScrollUpCallback { _, _ -> wv.scrollY > 0 }
        binding.retry.setOnClickListener { reload() }
    }

    fun load(url: String) {
        applyCacheMode()
        binding.webview.loadUrl(url)
    }

    fun reload() {
        applyCacheMode()
        hideError()
        if (binding.webview.url == null) binding.swipe.isRefreshing = false
        binding.webview.reload()
    }

    fun canGoBack() = binding.webview.canGoBack()
    fun goBack() = binding.webview.goBack()

    /** Seconda pressione sulla scheda attiva: torna in cima o ricarica. */
    fun scrollTopOrReload() {
        val wv = binding.webview
        if (wv.scrollY > 0) wv.scrollTo(0, 0) else {
            binding.swipe.isRefreshing = true
            reload()
        }
    }

    fun onResume() = binding.webview.onResume()
    fun onPause() = binding.webview.onPause()

    fun destroy() {
        binding.webview.apply {
            stopLoading()
            (parent as? android.view.ViewGroup)?.removeView(this)
            destroy()
        }
    }

    private fun updateRefreshEnabled() {
        binding.swipe.isEnabled = jsRefreshEnabled
    }

    private fun applyCacheMode() {
        binding.webview.settings.cacheMode =
            if (isOnline()) WebSettings.LOAD_DEFAULT else WebSettings.LOAD_CACHE_ELSE_NETWORK
    }

    private fun isOnline(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun showError() {
        binding.errorView.isVisible = true
        binding.swipe.isRefreshing = false
        binding.progress.isVisible = false
    }

    private fun hideError() {
        mainFrameError = false
        binding.errorView.isVisible = false
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (!request.isForMainFrame) return false
            val uri = request.url
            return when {
                Site.isInternal(uri) -> onInternalLink(uri)
                uri.scheme == "about" || uri.scheme == "data" || uri.scheme == "blob" -> false
                else -> {
                    Links.open(view.context, uri)
                    true
                }
            }
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            mainFrameError = false
            jsRefreshEnabled = true
            updateRefreshEnabled()
            binding.progress.isVisible = true
        }

        override fun onPageCommitVisible(view: WebView, url: String?) {
            injectFallback(view, url)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            injectFallback(view, url)
            binding.swipe.isRefreshing = false
            binding.progress.isVisible = false
            if (!mainFrameError) binding.errorView.isVisible = false
            view.title?.takeIf { it.isNotBlank() && !it.startsWith("http") }?.let { onTitle(it.trim()) }
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame) {
                mainFrameError = true
                showError()
            }
        }

        private fun injectFallback(view: WebView, url: String?) {
            if (documentStartInjection || url == null || !Site.isInternal(Uri.parse(url))) return
            view.evaluateJavascript(WebInjection.script(view.context), null)
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            binding.progress.setProgressCompat(newProgress, true)
            binding.progress.isVisible = newProgress < 100
        }
    }

    init {
        binding.errorView.visibility = View.GONE
    }
}
