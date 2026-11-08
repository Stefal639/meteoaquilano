package it.meteoaquilano.app

import android.content.Context
import android.net.Uri
import it.meteoaquilano.app.ads.AdsManager
import it.meteoaquilano.app.web.WebPageActivity

/** Implementato da MainActivity: permette alle schede di cambiare sezione. */
interface Navigator {
    fun selectTab(tab: MainTab)
}

/** Schede che gestiscono il tasto Indietro e la seconda pressione sull'icona. */
interface TabContent {
    fun onBackPressedInTab(): Boolean = false
    fun onTabReselected() {}
}

object Nav {
    /** Apre un link interno al sito nel posto giusto (scheda nativa o pagina web). */
    fun openInternal(context: Context, uri: Uri, title: String? = null) {
        when (val dest = Router.route(uri)) {
            is Destination.Tab -> (context as? Navigator)?.selectTab(dest.tab)
                ?: context.startActivity(MainActivity.intentForTab(context, dest.tab))
            is Destination.Page -> openPage(context, dest.url, title)
        }
    }

    fun openPage(context: Context, url: String, title: String? = null) {
        val intent = WebPageActivity.intent(context, url, title)
        val activity = context as? android.app.Activity
        if (activity != null) AdsManager.runAfterBreak(activity) { activity.startActivity(intent) }
        else context.startActivity(intent)
    }
}
