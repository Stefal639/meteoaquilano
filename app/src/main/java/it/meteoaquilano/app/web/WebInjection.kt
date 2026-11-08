package it.meteoaquilano.app.web

import android.content.Context
import org.json.JSONObject

/**
 * Carica dagli asset lo script (app.js) e gli stili (app.css) da iniettare
 * nelle pagine del sito. Gli stessi file possono essere usati dall'app iOS.
 */
object WebInjection {
    @Volatile private var script: String? = null

    fun script(context: Context): String =
        script ?: synchronized(this) {
            script ?: build(context.applicationContext).also { script = it }
        }

    private fun build(context: Context): String {
        val assets = context.assets
        val css = assets.open("inject/app.css").bufferedReader().use { it.readText() }
        val js = assets.open("inject/app.js").bufferedReader().use { it.readText() }
        // JSONObject.quote produce una stringa JS valida e correttamente escapata.
        return js.replace("= __MA_CSS__;", "= " + JSONObject.quote(css) + ";")
    }
}
