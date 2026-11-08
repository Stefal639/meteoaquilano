package it.meteoaquilano.app.radar

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import it.meteoaquilano.app.ads.AdsManager
import it.meteoaquilano.app.databinding.ActivityImageViewerBinding
import it.meteoaquilano.app.util.Insets

/** Visualizzatore a schermo intero con zoom (radar, satellite, webcam). */
class ImageViewerActivity : AppCompatActivity() {

    private lateinit var b: ActivityImageViewerBinding
    private lateinit var url: String

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        b = ActivityImageViewerBinding.inflate(layoutInflater)
        setContentView(b.root)
        Insets.padTop(b.topBar)

        url = intent.getStringExtra(EXTRA_URL) ?: return finish()
        b.title.text = intent.getStringExtra(EXTRA_TITLE)
        b.close.setOnClickListener { finish() }
        b.refresh.setOnClickListener { show(CacheBuster.apply(url, System.currentTimeMillis())) }

        b.webview.settings.apply {
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            javaScriptEnabled = false
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        show(url)
    }

    private fun show(imageUrl: String) {
        val safe = TextUtils.htmlEncode(imageUrl)
        val html = """
            <!doctype html><html><head>
            <meta name="viewport" content="width=device-width, initial-scale=1, minimum-scale=1, maximum-scale=8, user-scalable=yes">
            <style>html,body{margin:0;height:100%;background:#000}
            body{display:flex;align-items:center;justify-content:center}
            img{max-width:100%;max-height:100%;object-fit:contain}</style>
            </head><body><img src="$safe" alt=""></body></html>
        """.trimIndent()
        b.webview.loadDataWithBaseURL("https://www.meteoaquilano.it/", html, "text/html", "utf-8", null)
    }

    override fun onDestroy() {
        b.webview.destroy()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_TITLE = "title"

        fun start(activity: Activity, url: String, title: String?) {
            val intent = Intent(activity, ImageViewerActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_TITLE, title)
            AdsManager.runAfterBreak(activity) { activity.startActivity(intent) }
        }
    }
}
