package dev.claudecontrol.claude_usage

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.Instant
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Dibuja el Tile con la misma estética que la app (anillo con degradado y
 * resplandor, serif, paleta cálida) y lo devuelve como PNG de [SIZE]×[SIZE].
 */
object TileArt {
    const val SIZE = 432

    private const val U = SIZE / 203.2f
    private fun px(value: Float): Float = value * U

    private const val STALE_AFTER_MS = 45 * 60_000L

    private const val COLOR_BG = 0xFF050505.toInt()
    private const val COLOR_CREAM = 0xFFF4EFE6.toInt()
    private const val COLOR_CREAM_SOFT = 0xE0F4EFE6.toInt()
    private const val COLOR_SECONDARY = 0xFFA49C90.toInt()
    private const val COLOR_MUTED = 0xFF6E675E.toInt()
    private const val COLOR_TRACK = 0xFF25211D.toInt()
    private const val COLOR_CORAL = 0xFFD97757.toInt()
    private const val COLOR_CORAL_LIGHT = 0xFFF2B08C.toInt()
    private const val COLOR_AMBER = 0xFFE7A14A.toInt()
    private const val COLOR_AMBER_LIGHT = 0xFFF6C97E.toInt()
    private const val COLOR_RED = 0xFFE35D52.toInt()
    private const val COLOR_RED_LIGHT = 0xFFF38E80.toInt()

    private val serif: Typeface = Typeface.create("serif", Typeface.NORMAL)
    private val serifBold: Typeface = Typeface.create("serif", Typeface.BOLD)
    private val sans: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    private val sansMedium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val sansBold: Typeface = Typeface.create("sans-serif", Typeface.BOLD)

    private fun withAlpha(color: Int, alpha: Float): Int =
        (color and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255f).toInt() shl 24)

    private fun paint(
        typeface: Typeface,
        sizePx: Float,
        color: Int,
        letterSpacingEm: Float = 0f,
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = sizePx
        this.color = color
        if (letterSpacingEm != 0f) letterSpacing = letterSpacingEm
    }

    private fun drawCentered(canvas: Canvas, text: String, cx: Float, centerY: Float, p: Paint) {
        p.textAlign = Paint.Align.CENTER
        val metrics = p.fontMetrics
        canvas.drawText(text, cx, centerY - (metrics.ascent + metrics.descent) / 2f, p)
    }

    private fun drawSpark(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = radius * 0.16f
        }
        val angles = floatArrayOf(-92f, -56f, -22f, 14f, 50f, 88f, 130f, 162f)
        val lengths = floatArrayOf(1f, 0.72f, 0.92f, 0.78f, 1f, 0.74f, 0.9f, 0.68f)
        for (index in angles.indices) {
            val angle = Math.toRadians(angles[index].toDouble())
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            canvas.drawLine(
                cx + dx * radius * 0.06f,
                cy + dy * radius * 0.06f,
                cx + dx * radius * lengths[index],
                cy + dy * radius * lengths[index],
                p,
            )
        }
    }

    private fun drawPhoneIcon(canvas: Canvas, cx: Float, cy: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = px(2.4f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val width = px(17f)
        val height = px(30f)
        val rect = RectF(cx - width / 2f, cy - height / 2f, cx + width / 2f, cy + height / 2f)
        canvas.drawRoundRect(rect, px(5f), px(5f), p)
        canvas.drawLine(
            cx - px(2.4f),
            cy + height / 2f - px(4.8f),
            cx + px(2.4f),
            cy + height / 2f - px(4.8f),
            p,
        )
    }

    private fun drawRing(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        percent: Int,
        warningAt: Int,
        criticalAt: Int,
    ) {
        val radius = px(59.25f)
        val stroke = px(10.5f)
        canvas.drawCircle(
            cx,
            cy,
            radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                color = COLOR_TRACK
            },
        )
        val (light, base) = when {
            percent >= criticalAt -> COLOR_RED_LIGHT to COLOR_RED
            percent >= warningAt -> COLOR_AMBER_LIGHT to COLOR_AMBER
            else -> COLOR_CORAL_LIGHT to COLOR_CORAL
        }
        val progress = percent.coerceIn(0, 100) / 100f
        if (progress <= 0.0008f) {
            val dotY = cy - radius
            canvas.drawCircle(
                cx,
                dotY,
                stroke * 0.62f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(base, 0.35f)
                    maskFilter = BlurMaskFilter(px(3.5f), BlurMaskFilter.Blur.NORMAL)
                },
            )
            canvas.drawCircle(cx, dotY, stroke / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = base })
            return
        }

        val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val sweep = 360f * progress
        canvas.drawArc(
            rect,
            -90f,
            sweep,
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                color = withAlpha(base, 0.38f)
                maskFilter = BlurMaskFilter(px(5.0f), BlurMaskFilter.Blur.NORMAL)
            },
        )

        val shader = if (progress >= 0.995f) {
            SweepGradient(cx, cy, intArrayOf(light, base), floatArrayOf(0f, 1f))
        } else {
            SweepGradient(
                cx,
                cy,
                intArrayOf(light, base, base),
                floatArrayOf(0f, max(progress, 0.06f), 1f),
            )
        }
        Matrix().apply {
            setRotate(-90f, cx, cy)
            shader.setLocalMatrix(this)
        }
        canvas.drawArc(
            rect,
            -90f,
            sweep,
            false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                this.shader = shader
            },
        )
    }

    private fun drawHeader(canvas: Canvas, cx: Float, cy: Float, plan: String, stale: Boolean) {
        val sparkRadius = px(11.5f) / 2f
        val gap = px(5.5f)
        val claudePaint = paint(serifBold, px(10.6f), COLOR_CREAM, letterSpacingEm = 1.9f / 10.6f)
        val planText = if (plan.isEmpty()) "" else "· ${plan.uppercase()}"
        val planPaint = paint(
            sansBold,
            px(8.6f),
            if (stale) COLOR_AMBER else COLOR_CORAL_LIGHT,
            letterSpacingEm = 1.1f / 8.6f,
        )
        val claudeWidth = claudePaint.measureText("CLAUDE")
        val planGap = px(5f)
        val planWidth = if (planText.isEmpty()) 0f else planGap + planPaint.measureText(planText)
        val totalWidth = sparkRadius * 2f + gap + claudeWidth + planWidth
        var x = cx - totalWidth / 2f
        drawSpark(canvas, x + sparkRadius, cy, sparkRadius, COLOR_CORAL)
        x += sparkRadius * 2f + gap
        val claudeMetrics = claudePaint.fontMetrics
        canvas.drawText("CLAUDE", x, cy - (claudeMetrics.ascent + claudeMetrics.descent) / 2f, claudePaint)
        x += claudeWidth
        if (planText.isNotEmpty()) {
            x += planGap
            val planMetrics = planPaint.fontMetrics
            canvas.drawText(planText, x, cy - (planMetrics.ascent + planMetrics.descent) / 2f, planPaint)
        }
    }

    private fun planLabel(type: String): String = when (type.trim().lowercase()) {
        "pro" -> "Pro"
        "max" -> "Max"
        "team" -> "Team"
        "enterprise" -> "Enterprise"
        "free" -> "Free"
        "" -> ""
        else -> type.replaceFirstChar { it.uppercase() }
    }

    private fun formatCountdown(resetMs: Long?, nowMs: Long): String {
        if (resetMs == null) return ""
        val diff = resetMs - nowMs
        if (diff <= 0) return "un momento"
        val totalMinutes = (diff + 59_999L) / 60_000L
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val minutes = totalMinutes % 60
        return when {
            days > 0 -> if (hours > 0) "$days d $hours h" else "$days d"
            hours > 0 -> if (hours >= 12 || minutes == 0L) "$hours h" else "$hours h $minutes min"
            else -> "$minutes min"
        }
    }

    private fun formatAgo(updatedAtMs: Long, nowMs: Long): String {
        val diff = nowMs - updatedAtMs
        return when {
            diff < 60_000L -> "ahora"
            diff < 3_600_000L -> "hace ${diff / 60_000} min"
            diff < 86_400_000L -> "hace ${diff / 3_600_000} h"
            else -> "hace ${diff / 86_400_000} d"
        }
    }

    private fun parseIsoMillis(iso: String?): Long? {
        if (iso.isNullOrEmpty()) return null
        return runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull()
    }

    private fun parse(payload: String?): JSONObject? {
        if (payload.isNullOrEmpty()) return null
        return runCatching { JSONObject(payload) }.getOrNull()
    }

    /** Descripción accesible del Tile. */
    fun descriptionFor(payload: String?): String {
        val json = parse(payload)
        if (json == null || !json.optBoolean("ok", false)) return "Uso Claude. Abre la app en tu teléfono."
        val weekly = json.optJSONObject("weekly") ?: JSONObject()
        val session = json.optJSONObject("session") ?: JSONObject()
        val weeklyPercent = Math.round(weekly.optDouble("percent", 0.0)).toInt()
        val sessionPercent = Math.round(session.optDouble("percent", 0.0)).toInt()
        return "Uso Claude: semanal $weeklyPercent%, sesión $sessionPercent%. Toca para abrir."
    }

    fun render(payload: String?, nowMs: Long): ByteArray {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(COLOR_BG)

        val cx = SIZE / 2f
        val ringCy = px(94.5f)
        canvas.drawRect(
            0f,
            0f,
            SIZE.toFloat(),
            SIZE.toFloat(),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx,
                    ringCy,
                    px(74f),
                    intArrayOf(0x26D97757, 0x0DD97757, 0x00D97757),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            },
        )

        val json = parse(payload)
        if (json == null || !json.optBoolean("ok", false)) {
            drawEmptyTile(canvas, cx, ringCy, json)
        } else {
            drawUsageTile(canvas, cx, ringCy, json, nowMs)
        }

        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        bitmap.recycle()
        return output.toByteArray()
    }

    private fun drawEmptyTile(canvas: Canvas, cx: Float, ringCy: Float, json: JSONObject?) {
        val code = json?.optString("code")
        val needsLogin = code == "no_session" || code == "reauth_required"
        val reauth = code == "reauth_required"
        drawHeader(canvas, cx, px(20.5f), "", false)

        canvas.drawCircle(
            cx,
            ringCy,
            px(59.25f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = px(10.5f)
                color = COLOR_TRACK
            },
        )
        drawPhoneIcon(canvas, cx, ringCy, COLOR_CORAL_LIGHT)

        drawCentered(
            canvas,
            if (reauth) "Sesión caducada" else "Conecta tu teléfono",
            cx,
            px(170f),
            paint(sansMedium, px(11.3f), COLOR_CREAM),
        )
        val subtitle = when {
            reauth -> "Inicia sesión de nuevo"
            needsLogin -> "Inicia sesión en tu teléfono"
            else -> "Abre la app en tu teléfono"
        }
        drawCentered(canvas, subtitle, cx, px(186f), paint(sans, px(8.4f), COLOR_SECONDARY))
    }

    private fun drawUsageTile(canvas: Canvas, cx: Float, ringCy: Float, json: JSONObject, nowMs: Long) {
        val weekly = json.optJSONObject("weekly") ?: JSONObject()
        val session = json.optJSONObject("session") ?: JSONObject()
        val thresholds = json.optJSONObject("thresholds") ?: JSONObject()
        val warningAt = thresholds.optInt("warning", 75)
        val criticalAt = thresholds.optInt("critical", 90)
        val weeklyPercent = Math.round(weekly.optDouble("percent", 0.0)).toInt()
        val sessionPercent = Math.round(session.optDouble("percent", 0.0)).toInt()
        val sessionActive = session.optBoolean("active", false)
        val plan = planLabel(json.optString("subscriptionType"))
        val updatedAtMs = json.optLong("updatedAtMs", 0L).takeIf { it > 0L }
            ?: parseIsoMillis(json.optString("updatedAt")) ?: nowMs
        val stale = nowMs - updatedAtMs >= STALE_AFTER_MS

        drawHeader(canvas, cx, px(20.5f), plan, stale)
        drawRing(canvas, cx, ringCy, weeklyPercent, warningAt, criticalAt)

        drawCentered(
            canvas,
            "SEMANAL",
            cx,
            ringCy - px(26.5f),
            paint(sansBold, px(9.5f), COLOR_SECONDARY, letterSpacingEm = 1.45f / 9.5f),
        )
        val (bigColor, bigBase) = when {
            weeklyPercent >= criticalAt -> COLOR_RED_LIGHT to COLOR_RED
            weeklyPercent >= warningAt -> COLOR_AMBER_LIGHT to COLOR_AMBER
            else -> COLOR_CREAM to COLOR_CORAL
        }
        val bigPaint = paint(serif, px(45f), bigColor)
        val bigText = "$weeklyPercent%"
        val maxWidth = px(90f)
        val measured = bigPaint.measureText(bigText)
        if (measured > maxWidth) bigPaint.textSize *= maxWidth / measured
        drawCentered(canvas, bigText, cx, ringCy + px(4.5f), bigPaint)

        val sublabel = when {
            weeklyPercent >= 100 -> "límite alcanzado"
            weeklyPercent <= 0 -> "sin uso"
            else -> "usado"
        }
        drawCentered(
            canvas,
            sublabel,
            cx,
            ringCy + px(35.5f),
            paint(sansMedium, px(9.9f), if (weeklyPercent >= 100) bigBase else COLOR_SECONDARY),
        )

        val resetMs = parseIsoMillis(if (weekly.isNull("resetsAt")) null else weekly.optString("resetsAt"))
        val footer = when {
            resetMs != null -> {
                val countdown = formatCountdown(resetMs, nowMs)
                if (countdown == "un momento") "Reiniciando…" else "Reinicia en $countdown"
            }
            weeklyPercent <= 0 -> "Sin consumo esta semana"
            else -> "Sin fecha de reinicio"
        }
        drawCentered(canvas, footer, cx, px(170f), paint(sansMedium, px(11.3f), COLOR_CREAM_SOFT))

        if (stale) {
            drawCentered(
                canvas,
                "Sin conexión · ${formatAgo(updatedAtMs, nowMs)}",
                cx,
                px(186f),
                paint(sansMedium, px(8.5f), COLOR_AMBER),
            )
        } else {
            val sessionPaint = paint(
                sansMedium,
                px(8.5f),
                if (sessionActive && sessionPercent > 0) COLOR_CORAL_LIGHT else COLOR_SECONDARY,
            )
            val agePaint = paint(sans, px(8.5f), COLOR_MUTED)
            val sessionText = "Sesión $sessionPercent%"
            val ageText = "  ·  ${formatAgo(updatedAtMs, nowMs)}"
            val sessionWidth = sessionPaint.measureText(sessionText)
            val ageWidth = agePaint.measureText(ageText)
            val startX = cx - (sessionWidth + ageWidth) / 2f
            val metrics = sessionPaint.fontMetrics
            val baseline = px(186f) - (metrics.ascent + metrics.descent) / 2f
            canvas.drawText(sessionText, startX, baseline, sessionPaint)
            canvas.drawText(ageText, startX + sessionWidth, baseline, agePaint)
        }
    }
}
