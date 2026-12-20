package dev.claudecontrol.companion.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Estrella de Claude dibujada con Canvas. */
class SparkView(context: Context, private val sparkColor: Int = Palette.Coral) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = sparkColor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = resolveSize(context.dpi(24), widthMeasureSpec)
        setMeasuredDimension(size, size)
    }

    override fun onDraw(canvas: Canvas) {
        val centerX = width / 2f
        val centerY = height / 2f
        val radius = minOf(width, height) / 2f
        paint.strokeWidth = radius * 0.16f
        val angles = floatArrayOf(-92f, -56f, -22f, 14f, 50f, 88f, 130f, 162f)
        val lengths = floatArrayOf(1f, 0.72f, 0.92f, 0.78f, 1f, 0.74f, 0.9f, 0.68f)
        for (index in angles.indices) {
            val angle = angles[index] * PI / 180.0
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            canvas.drawLine(
                centerX + dx * radius * 0.06f,
                centerY + dy * radius * 0.06f,
                centerX + dx * radius * lengths[index],
                centerY + dy * radius * lengths[index],
                paint,
            )
        }
    }
}
