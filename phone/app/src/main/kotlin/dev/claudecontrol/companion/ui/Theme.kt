package dev.claudecontrol.companion.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

object Palette {
    val Background = 0xFF050505.toInt()
    val Surface = 0xFF161311.toInt()
    val SurfaceAlt = 0xFF211D19.toInt()
    val SurfaceBorder = 0xFF2C2622.toInt()
    val Track = 0xFF25211D.toInt()
    val Cream = 0xFFF4EFE6.toInt()
    val TextSecondary = 0xFFA49C90.toInt()
    val TextMuted = 0xFF6E675E.toInt()
    val Coral = 0xFFD97757.toInt()
    val CoralLight = 0xFFF2B08C.toInt()
    val Amber = 0xFFE7A14A.toInt()
    val AmberLight = 0xFFF6C97E.toInt()
    val Red = 0xFFE35D52.toInt()
    val RedLight = 0xFFF38E80.toInt()
    val Mint = 0xFF93D2A9.toInt()
    val OnCoral = 0xFF1B0E09.toInt()
}

fun withAlpha(color: Int, alpha: Float): Int =
    (color and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255f).toInt() shl 24)

fun Context.dp(value: Float): Float = value * resources.displayMetrics.density

fun Context.dpi(value: Int): Int = (value * dp(1f)).toInt()

fun roundedDrawable(
    color: Int,
    radiusPx: Float,
    strokeColor: Int? = null,
    strokePx: Float = 0f,
): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = radiusPx
    setColor(color)
    if (strokeColor != null && strokePx > 0f) setStroke(strokePx.toInt().coerceAtLeast(1), strokeColor)
}

fun Context.textLabel(
    text: String,
    sizeSp: Float,
    color: Int,
    serif: Boolean = false,
    bold: Boolean = false,
    letterSpacingEm: Float = 0f,
    gravity: Int = Gravity.START,
): TextView = TextView(this).apply {
    this.text = text
    textSize = sizeSp
    setTextColor(color)
    typeface = if (serif) {
        Typeface.create("serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
    } else {
        Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
    }
    letterSpacing = letterSpacingEm
    this.gravity = gravity
    includeFontPadding = false
    setLineSpacing(0f, 1.22f)
}

fun spacer(context: Context, heightDp: Int): View = View(context).apply {
    layoutParams = LinearLayout.LayoutParams(1, context.dpi(heightDp))
}

fun hSpacer(context: Context, widthDp: Int): View = View(context).apply {
    layoutParams = LinearLayout.LayoutParams(context.dpi(widthDp), 1)
}
