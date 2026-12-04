// The app's colours, in light and dark, and small helpers for building views in code.
package io.github.enclaveml.privatechat

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.TextView

class Palette(context: Context) {
    private val night = context.resources.configuration.uiMode and
        Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    private fun pick(light: Int, dark: Int) = if (night) dark else light

    val background = pick(Color.rgb(247, 248, 250), Color.rgb(17, 19, 23))
    val surface = pick(Color.WHITE, Color.rgb(30, 33, 39))
    val track = pick(Color.rgb(233, 236, 241), Color.rgb(40, 44, 52))
    val text = pick(Color.rgb(24, 27, 33), Color.rgb(232, 234, 238))
    val muted = pick(Color.rgb(104, 112, 125), Color.rgb(150, 157, 168))
    val accent = pick(Color.rgb(37, 99, 235), Color.rgb(96, 145, 255))
    val onAccent = Color.WHITE
    val assistant = pick(Color.WHITE, Color.rgb(36, 40, 47))
    val border = pick(Color.rgb(226, 229, 235), Color.rgb(52, 57, 66))
    val green = pick(Color.rgb(22, 140, 80), Color.rgb(74, 200, 130))
    val amber = pick(Color.rgb(196, 125, 10), Color.rgb(240, 180, 70))
    val red = pick(Color.rgb(200, 40, 40), Color.rgb(255, 110, 110))
}

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

/** A rounded rectangle, optionally with a 1 dp border. */
fun Context.rounded(color: Int, radiusDp: Int, border: Int? = null) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radiusDp).toFloat()
    border?.let { setStroke(dp(1), it) }
}

fun Context.label(text: String, sizeSp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
    this.text = text
    textSize = sizeSp
    setTextColor(color)
    if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
}

/** A flat, rounded button drawn in [background], with [color] text. */
fun Context.pillButton(text: String, background: Int, color: Int, onClick: () -> Unit) = TextView(this).apply {
    this.text = text
    textSize = 15f
    setTextColor(color)
    setTypeface(typeface, android.graphics.Typeface.BOLD)
    gravity = Gravity.CENTER
    setPadding(dp(20), dp(12), dp(20), dp(12))
    this.background = rounded(background, 24)
    isClickable = true
    setOnClickListener { onClick() }
}

fun Context.column(vararg views: View) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    views.forEach { addView(it) }
}

fun View.margins(left: Int = 0, top: Int = 0, right: Int = 0, bottom: Int = 0, width: Int? = null): View {
    val params = (layoutParams as? LinearLayout.LayoutParams)
        ?: LinearLayout.LayoutParams(width ?: LinearLayout.LayoutParams.MATCH_PARENT, WRAP_CONTENT)
    params.setMargins(context.dp(left), context.dp(top), context.dp(right), context.dp(bottom))
    layoutParams = params
    return this
}

/** A filled circle, for dots and round buttons. */
fun circle(color: Int) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(color)
}
