package dev.claudecontrol.companion.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View

/** Barra de progreso redondeada con el color del nivel de consumo. */
class UsageBarView(
    context: Context,
    private val percent: Int,
    private val warningAt: Int = 75,
    private val criticalAt: Int = 90,
) : View(context) {
    private val density = resources.displayMetrics.density
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.Track }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = (9 * density).toInt()
        setMeasuredDimension(
            resolveSize((260 * density).toInt(), widthMeasureSpec),
            resolveSize(height, heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        val height = height.toFloat()
        val radius = height / 2f
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height, radius, radius, trackPaint)
        val fraction = percent.coerceIn(0, 100) / 100f
        if (fraction <= 0.005f) return

        val filledWidth = (width * fraction).coerceAtLeast(height)
        val (light, base) = when {
            percent >= criticalAt -> Palette.RedLight to Palette.Red
            percent >= warningAt -> Palette.AmberLight to Palette.Amber
            else -> Palette.CoralLight to Palette.Coral
        }
        fillPaint.shader = LinearGradient(0f, 0f, filledWidth, 0f, light, base, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(0f, 0f, filledWidth, height, radius, radius, fillPaint)
    }
}
