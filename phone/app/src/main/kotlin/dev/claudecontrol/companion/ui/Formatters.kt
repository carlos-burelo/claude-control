package dev.claudecontrol.companion.ui

import dev.claudecontrol.companion.data.UsageWindow
import java.time.Instant
import java.time.ZoneId

fun formatCountdown(resetMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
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

fun formatAgo(timeMs: Long, nowMs: Long = System.currentTimeMillis()): String {
    val diff = nowMs - timeMs
    return when {
        diff < 10_000L -> "ahora"
        diff < 60_000L -> "hace ${diff / 1000} s"
        diff < 3_600_000L -> "hace ${diff / 60_000} min"
        diff < 86_400_000L -> "hace ${diff / 3_600_000} h"
        else -> "hace ${diff / 86_400_000} d"
    }
}

fun formatShortDate(ms: Long): String {
    val date = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    val months = arrayOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")
    return "${date.dayOfMonth} ${months[date.monthValue - 1]} ${date.year}"
}

fun usageSubLabel(window: UsageWindow): String = when {
    window.percent >= 100 -> "límite alcanzado"
    window.percent <= 0 -> "sin uso"
    else -> "usado"
}

fun sessionFooter(window: UsageWindow): String {
    val resetMs = window.resetsAtMs()
    if (resetMs != null) {
        val countdown = formatCountdown(resetMs)
        return if (countdown == "un momento") "Reiniciando…" else "Reinicia en $countdown"
    }
    return if (window.active || window.percent > 0) "Sin límite activo" else "Se activa al usar Claude"
}

fun weeklyFooter(window: UsageWindow): String {
    val resetMs = window.resetsAtMs()
    if (resetMs != null) {
        val countdown = formatCountdown(resetMs)
        return if (countdown == "un momento") "Reiniciando…" else "Reinicia en $countdown"
    }
    return if (window.percent <= 0) "Sin consumo esta semana" else "Sin fecha de reinicio"
}
