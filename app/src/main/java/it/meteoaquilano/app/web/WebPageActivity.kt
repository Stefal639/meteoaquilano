package it.meteoaquilano.app.web

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import it.meteoaquilano.app.Destination
import it.meteoaquilano.app.MainActivity
import it.meteoaquilano.app.R
import it.meteoaquilano.app.Router
import it.meteoaquilano.app.ads.AdsManager
import it.meteoaquilano.app.databinding.ActivityWebPageBinding
import it.meteoaquilano.app.util.Insets
import it.meteoaquilano.app.util.Links

/** Pagina del sito a schermo intero: dettaglio stazione, mappa, chi siamo, area riservata... */
class WebPageActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWebPageBinding
    private lateinit var web: WebContainer
    private var banner: AdsManager.Banner? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityWebPageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Insets.padTop(binding.toolbar)
        Insets.padBottom(binding.adContainer)

        binding.toolbar.title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.loading)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.toolbar.inflateMenu(R.menu.web_page)
        binding.toolbar.setOnMenuItemClickListener { item ->
            val url = web.webView.url ?: intent.getStringExtra(EXTRA_URL).orEmpty()
            when (item.itemId) {
                R.id.action_refresh -> web.reload()
                R.id.action_share_page -> Links.shareText(this, "${binding.toolbar.title}\n$url")
                R.id.action_open_browser -> Links.openInBrowser(this, url)
            }
            true
        }

        web = WebContainer(
            binding.web,
            onInternalLink = ::handleInternalLink,
            onTitle = { title ->
                if (intent.getStringExtra(EXTRA_TITLE) == null) binding.toolbar.title = cleanTitle(title)
            },
        )
        web.setup()

        val restored = savedInstanceState?.getBundle(STATE_WEB)?.let { web.webView.restoreState(it) } != null
        if (!restored) web.load(intent.getStringExtra(EXTRA_URL) ?: return finish())

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else finish()
            }
        })

        banner = AdsManager.attachBanner(this, binding.adContainer)
    }

    private fun handleInternalLink(uri: Uri): Boolean =
        when (val dest = Router.route(uri)) {
            is Destination.Tab -> {
                startActivity(MainActivity.intentForTab(this, dest.tab))
                finish()
                true
            }
            is Destination.Page -> false // resta in questa schermata, con cronologia
        }

    private fun cleanTitle(t: String) = t.trim().ifEmpty { getString(R.string.app_name) }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBundle(STATE_WEB, Bundle().also { web.webView.saveState(it) })
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        banner?.resume()
    }

    override fun onPause() {
        banner?.pause()
        web.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        banner?.destroy()
        web.destroy()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_TITLE = "title"
        private const val STATE_WEB = "web_state"

        fun intent(context: Context, url: String, title: String? = null) =
            Intent(context, WebPageActivity::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_TITLE, title)
    }
}
