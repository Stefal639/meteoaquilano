package it.meteoaquilano.app.util

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/** Edge-to-edge (obbligatorio da Android 15): applica gli inset di sistema come padding. */
object Insets {
    fun padTop(view: View) = apply(view, top = true, bottom = false)
    fun padBottom(view: View) = apply(view, top = false, bottom = true)

    private fun apply(view: View, top: Boolean, bottom: Boolean) {
        val start = view.paddingTop
        val end = view.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.updatePadding(
                top = if (top) start + bars.top else v.paddingTop,
                bottom = if (bottom) end + bars.bottom else v.paddingBottom,
                left = bars.left,
                right = bars.right,
            )
            insets
        }
    }
}
