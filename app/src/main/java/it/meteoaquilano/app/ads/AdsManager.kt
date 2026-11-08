package it.meteoaquilano.app.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import it.meteoaquilano.app.BuildConfig
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pubblicità AdMob:
 *  - consenso GDPR/UE tramite Google UMP (obbligatorio per mostrare annunci in Italia);
 *  - banner adattivo ancorato in basso su ogni schermata;
 *  - interstitial con limite di frequenza, mostrato solo nei "punti di pausa"
 *    naturali (apertura di una pagina di dettaglio), mai all'avvio.
 */
object AdsManager {
    private const val TAG = "AdsManager"

    /** Ogni quante aperture di pagina si può mostrare un interstitial. */
    private const val INTERSTITIAL_EVERY = 4
    /** Intervallo minimo tra due interstitial. */
    private const val INTERSTITIAL_MIN_INTERVAL_MS = 3 * 60_000L
    /** Nessun interstitial nei primi minuti di utilizzo. */
    private const val INTERSTITIAL_GRACE_MS = 2 * 60_000L

    private val sdkStarted = AtomicBoolean(false)
    @Volatile private var sdkReady = false
    private val readyListeners = mutableListOf<() -> Unit>()

    private var consent: ConsentInformation? = null
    private var interstitial: InterstitialAd? = null
    private var interstitialLoading = false
    private var breaks = 0
    private var lastInterstitialAt = 0L
    private val processStart = SystemClock.elapsedRealtime()

    private val bannerId get() = BuildConfig.ADMOB_BANNER_ID
    private val interstitialId get() = BuildConfig.ADMOB_INTERSTITIAL_ID

    val isPrivacyOptionsRequired: Boolean
        get() = consent?.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    private fun canRequestAds(context: Context): Boolean =
        UserMessagingPlatform.getConsentInformation(context).canRequestAds()

    /**
     * Da chiamare all'avvio dell'activity principale: aggiorna lo stato del
     * consenso, mostra il modulo se necessario e poi avvia l'SDK.
     */
    fun gatherConsent(activity: Activity, onConsentUpdated: () -> Unit) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        consent = info
        val params = ConsentRequestParameters.Builder().build()
        info.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    error?.let { Log.w(TAG, "Consent form: ${it.message}") }
                    if (info.canRequestAds()) startSdk(activity)
                    onConsentUpdated()
                }
            },
            { error ->
                Log.w(TAG, "Consent update failed: ${error.message}")
                if (info.canRequestAds()) startSdk(activity)
                onConsentUpdated()
            },
        )
        // Consenso già raccolto in una sessione precedente: partiamo subito.
        if (info.canRequestAds()) startSdk(activity)
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            error?.let { Log.w(TAG, "Privacy options: ${it.message}") }
        }
    }

    private fun startSdk(context: Context) {
        if (!sdkStarted.compareAndSet(false, true)) return
        val app = context.applicationContext
        Thread {
            MobileAds.initialize(app) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    sdkReady = true
                    val pending = readyListeners.toList()
                    readyListeners.clear()
                    pending.forEach { it() }
                    preloadInterstitial(app)
                }
            }
        }.start()
    }

    private fun whenReady(block: () -> Unit) {
        if (sdkReady) block() else readyListeners += block
    }

    // ---------------------------------------------------------------- Banner

    /** Banner adattivo ancorato. Il ciclo di vita va inoltrato dall'activity. */
    class Banner internal constructor(private val container: FrameLayout) {
        private var adView: AdView? = null

        internal fun load(activity: Activity) {
            if (adView != null || activity.isFinishing || activity.isDestroyed) return
            if (bannerId.isBlank() || !canRequestAds(activity)) return
            val view = AdView(activity).apply {
                adUnitId = bannerId
                setAdSize(adaptiveSize(activity))
                adListener = object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        Log.d(TAG, "Banner not loaded: ${error.message}")
                    }
                }
            }
            container.removeAllViews()
            container.addView(
                view,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
            )
            view.loadAd(AdRequest.Builder().build())
            adView = view
        }

        fun resume() = adView?.resume()
        fun pause() = adView?.pause()
        fun destroy() {
            adView?.destroy()
            adView = null
            container.removeAllViews()
        }

        private fun adaptiveSize(activity: Activity): AdSize {
            val metrics = activity.resources.displayMetrics
            val widthPx = container.width.takeIf { it > 0 } ?: metrics.widthPixels
            val widthDp = (widthPx / metrics.density).toInt()
            return AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp)
        }
    }

    /** Crea il banner e lo carica appena SDK e consenso sono pronti. */
    fun attachBanner(activity: Activity, container: FrameLayout): Banner {
        val banner = Banner(container)
        whenReady { banner.load(activity) }
        return banner
    }

    // ---------------------------------------------------------- Interstitial

    private fun preloadInterstitial(context: Context) {
        if (interstitial != null || interstitialLoading || interstitialId.isBlank()) return
        if (!canRequestAds(context)) return
        interstitialLoading = true
        InterstitialAd.load(
            context,
            interstitialId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    interstitialLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                    interstitialLoading = false
                    Log.d(TAG, "Interstitial not loaded: ${error.message}")
                }
            },
        )
    }

    /**
     * Segnala un "punto di pausa" (es. apertura del dettaglio di una stazione)
     * ed esegue [then]. Se i limiti di frequenza lo consentono mostra prima un
     * interstitial ed esegue [then] alla sua chiusura.
     */
    fun runAfterBreak(activity: Activity, then: () -> Unit) {
        if (!sdkReady) return then()
        breaks++
        val now = SystemClock.elapsedRealtime()
        val ad = interstitial
        val allowed = breaks >= INTERSTITIAL_EVERY &&
            now - processStart >= INTERSTITIAL_GRACE_MS &&
            now - lastInterstitialAt >= INTERSTITIAL_MIN_INTERVAL_MS
        if (!allowed || ad == null) {
            if (ad == null) preloadInterstitial(activity.applicationContext)
            return then()
        }
        val app = activity.applicationContext
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitial = null
                preloadInterstitial(app)
                then()
            }

            override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                interstitial = null
                preloadInterstitial(app)
                then()
            }
        }
        breaks = 0
        lastInterstitialAt = now
        interstitial = null
        ad.show(activity)
    }
}
