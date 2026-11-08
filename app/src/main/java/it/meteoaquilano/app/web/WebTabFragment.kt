package it.meteoaquilano.app.web

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import it.meteoaquilano.app.Destination
import it.meteoaquilano.app.MainTab
import it.meteoaquilano.app.Nav
import it.meteoaquilano.app.Router
import it.meteoaquilano.app.TabContent
import it.meteoaquilano.app.databinding.ViewWebContentBinding

/** Scheda principale basata sul sito (Home, Previsioni). */
class WebTabFragment : Fragment(), TabContent {

    private var binding: ViewWebContentBinding? = null
    private var container: WebContainer? = null

    private val tab: MainTab get() = MainTab.valueOf(requireArguments().getString(ARG_TAB)!!)
    private val startUrl: String get() = requireArguments().getString(ARG_URL)!!

    override fun onCreateView(inflater: LayoutInflater, parent: ViewGroup?, state: Bundle?): View {
        val b = ViewWebContentBinding.inflate(inflater, parent, false)
        binding = b
        container = WebContainer(b, onInternalLink = ::handleInternalLink).also { it.setup() }
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val restored = savedInstanceState?.getBundle(STATE_WEB)
            ?.let { container?.webView?.restoreState(it) } != null
        if (!restored) container?.load(startUrl)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        container?.webView?.let { wv ->
            outState.putBundle(STATE_WEB, Bundle().also { wv.saveState(it) })
        }
    }

    private fun handleInternalLink(uri: Uri): Boolean {
        return when (val dest = Router.route(uri)) {
            is Destination.Tab -> {
                if (dest.tab == tab) false
                else {
                    Nav.openInternal(requireActivity(), uri)
                    true
                }
            }
            is Destination.Page -> {
                // Le pagine "secondarie" (dettaglio stazione, chi siamo...) si aprono
                // in una schermata dedicata, così la scheda resta dov'era.
                Nav.openPage(requireActivity(), dest.url)
                true
            }
        }
    }

    override fun onBackPressedInTab(): Boolean {
        val c = container ?: return false
        if (c.canGoBack()) {
            c.goBack(); return true
        }
        return false
    }

    override fun onTabReselected() {
        container?.scrollTopOrReload()
    }

    override fun onResume() {
        super.onResume()
        container?.onResume()
    }

    override fun onPause() {
        container?.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        container?.destroy()
        container = null
        binding = null
        super.onDestroyView()
    }

    companion object {
        private const val ARG_TAB = "tab"
        private const val ARG_URL = "url"
        private const val STATE_WEB = "web_state"

        fun newInstance(tab: MainTab, url: String) = WebTabFragment().apply {
            arguments = bundleOf(ARG_TAB to tab.name, ARG_URL to url)
        }
    }
}
