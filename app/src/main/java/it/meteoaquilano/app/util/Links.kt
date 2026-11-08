package it.meteoaquilano.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.ContextCompat
import it.meteoaquilano.app.R
import it.meteoaquilano.app.Site

/** Apertura di link esterni al sito: Custom Tabs per il web, app di sistema per il resto. */
object Links {

    fun open(context: Context, uri: Uri) {
        when (uri.scheme?.lowercase()) {
            "http", "https" -> openCustomTab(context, uri)
            "intent" -> openIntentUri(context, uri)
            else -> startSafely(context, Intent(Intent.ACTION_VIEW, uri))
        }
    }

    fun open(context: Context, url: String) = open(context, Uri.parse(url))

    fun openInBrowser(context: Context, url: String) =
        startSafely(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    fun email(context: Context) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(Site.EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.contact_subject))
        }
        startSafely(context, intent)
    }

    fun shareText(context: Context, text: String, subject: String? = null) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        }
        startSafely(context, Intent.createChooser(send, null))
    }

    fun rateApp(context: Context) {
        val pkg = context.packageName.removeSuffix(".debug")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        } catch (_: ActivityNotFoundException) {
            openInBrowser(context, "https://play.google.com/store/apps/details?id=$pkg")
        }
    }

    private fun openCustomTab(context: Context, uri: Uri) {
        val colors = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(ContextCompat.getColor(context, R.color.ma_primary))
            .build()
        val tab = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colors)
            .setShowTitle(true)
            .build()
        try {
            tab.launchUrl(context, uri)
        } catch (_: ActivityNotFoundException) {
            startSafely(context, Intent(Intent.ACTION_VIEW, uri))
        }
    }

    private fun openIntentUri(context: Context, uri: Uri) {
        try {
            val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                component = null
                selector = null
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            val fallback = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                .getStringExtra("browser_fallback_url")
            if (fallback != null) open(context, fallback)
        }
    }

    private fun startSafely(context: Context, intent: Intent) {
        try {
            if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, uriLabel(intent), Toast.LENGTH_SHORT).show()
        }
    }

    private fun uriLabel(intent: Intent) = intent.dataString ?: ""
}
