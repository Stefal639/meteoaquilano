package it.meteoaquilano.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.Fragment
import androidx.fragment.app.commitNow
import it.meteoaquilano.app.ads.AdsManager
import it.meteoaquilano.app.map.MapActivity
import it.meteoaquilano.app.databinding.ActivityMainBinding
import it.meteoaquilano.app.radar.RadarFragment
import it.meteoaquilano.app.stations.StationsFragment
import it.meteoaquilano.app.util.Insets
import it.meteoaquilano.app.util.Links
import it.meteoaquilano.app.web.WebTabFragment
import it.meteoaquilano.app.webcam.WebcamsFragment

class MainActivity : AppCompatActivity(), Navigator {

    private lateinit var binding: ActivityMainBinding
    private var current: MainTab = MainTab.HOME
    private var banner: AdsManager.Banner? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Insets.padTop(binding.toolbar)

        setupToolbar()
        binding.bottomNav.setOnItemSelectedListener { item ->
            MainTab.fromMenuId(item.itemId)?.let { show(it) }
            true
        }
        binding.bottomNav.setOnItemReselectedListener { item ->
            MainTab.fromMenuId(item.itemId)?.let { tab ->
                (supportFragmentManager.findFragmentByTag(tab.name) as? TabContent)?.onTabReselected()
            }
        }

        val restored = MainTab.fromName(savedInstanceState?.getString(STATE_TAB))
        if (restored != null) {
            current = restored
            show(restored, force = true)
        } else if (!handleIntent(intent)) {
            selectTab(MainTab.HOME)
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val content = supportFragmentManager.findFragmentByTag(current.name) as? TabContent
                when {
                    content?.onBackPressedInTab() == true -> Unit
                    current != MainTab.HOME -> selectTab(MainTab.HOME)
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })

        AdsManager.gatherConsent(this) { invalidatePrivacyMenu() }
        banner = AdsManager.attachBanner(this, binding.adContainer)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Gestisce i link al sito (App Links, widget) e la scelta di una scheda. */
    private fun handleIntent(intent: Intent?): Boolean {
        intent ?: return false
        MainTab.fromName(intent.getStringExtra(EXTRA_TAB))?.let {
            selectTab(it)
            return true
        }
        val data: Uri = intent.data ?: return false
        if (intent.action != Intent.ACTION_VIEW || !Site.isInternal(data)) return false
        when (val dest = Router.route(data)) {
            is Destination.Tab -> selectTab(dest.tab)
            is Destination.Page -> {
                if (supportFragmentManager.findFragmentByTag(current.name) == null) selectTab(MainTab.HOME)
                startActivity(it.meteoaquilano.app.web.WebPageActivity.intent(this, dest.url))
            }
        }
        return true
    }

    override fun selectTab(tab: MainTab) {
        if (binding.bottomNav.selectedItemId != tab.menuId) {
            binding.bottomNav.selectedItemId = tab.menuId // richiama show()
        } else {
            show(tab, force = true)
        }
    }

    private fun show(tab: MainTab, force: Boolean = false) {
        val fm = supportFragmentManager
        val existing = fm.findFragmentByTag(tab.name)
        if (!force && existing != null && existing.isVisible && current == tab) return
        fm.commitNow {
            setReorderingAllowed(true)
            fm.fragments.filter { it.tag in MainTab.entries.map(MainTab::name) && it.tag != tab.name }
                .forEach { hide(it) }
            if (existing == null) add(R.id.fragment_container, createFragment(tab), tab.name)
            else show(existing)
        }
        current = tab
        if (binding.bottomNav.selectedItemId != tab.menuId) {
            binding.bottomNav.menu.findItem(tab.menuId)?.isChecked = true
        }
        binding.toolbar.title = getString(tab.title)
        binding.toolbar.menu.findItem(R.id.action_map)?.isVisible =
            tab == MainTab.STATIONS || tab == MainTab.WEBCAMS
    }

    private fun createFragment(tab: MainTab): Fragment = when (tab) {
        MainTab.HOME -> WebTabFragment.newInstance(tab, Site.HOME)
        MainTab.FORECASTS -> WebTabFragment.newInstance(tab, Site.FORECASTS)
        MainTab.STATIONS -> StationsFragment()
        MainTab.RADAR -> RadarFragment()
        MainTab.WEBCAMS -> WebcamsFragment()
    }

    private fun setupToolbar() {
        binding.toolbar.inflateMenu(R.menu.main_overflow)
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_map -> startActivity(
                    MapActivity.intent(
                        this,
                        if (current == MainTab.WEBCAMS) MapActivity.LAYER_WEBCAMS else MapActivity.LAYER_STATIONS,
                    )
                )
                R.id.action_about -> Nav.openPage(this, Site.ABOUT, getString(R.string.menu_about))
                R.id.action_contact -> Links.email(this)
                R.id.action_facebook -> Links.openInBrowser(this, Site.FACEBOOK)
                R.id.action_instagram -> Links.openInBrowser(this, Site.INSTAGRAM)
                R.id.action_share -> Links.shareText(this, getString(R.string.share_app_text))
                R.id.action_rate -> Links.rateApp(this)
                R.id.action_privacy -> AdsManager.showPrivacyOptions(this)
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
    }

    private fun invalidatePrivacyMenu() {
        binding.toolbar.menu.findItem(R.id.action_privacy)?.isVisible = AdsManager.isPrivacyOptionsRequired
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_TAB, current.name)
    }

    override fun onResume() {
        super.onResume()
        banner?.resume()
    }

    override fun onPause() {
        banner?.pause()
        super.onPause()
    }

    override fun onDestroy() {
        banner?.destroy()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_TAB = "tab"
        private const val STATE_TAB = "current_tab"

        fun intentForTab(context: Context, tab: MainTab) =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_TAB, tab.name)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
