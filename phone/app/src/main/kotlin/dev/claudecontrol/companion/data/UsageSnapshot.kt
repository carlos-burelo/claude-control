package dev.claudecontrol.companion.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

data class UsageWindow(
    val percent: Int,
    val percentPrecise: Double,
    val resetsAt: String?,
    val active: Boolean,
    val severity: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("percent", percent)
        put("percentPrecise", percentPrecise)
        put("resetsAt", resetsAt ?: JSONObject.NULL)
        put("active", active)
        put("severity", severity)
    }

    fun resetsAtMs(): Long? = resetsAt?.let {
        runCatching { Instant.parse(it).toEpochMilli() }.getOrNull()
    }

    companion object {
        fun fromJson(json: JSONObject?): UsageWindow {
            if (json == null) return UsageWindow(0, 0.0, null, false, "normal")
            val resets = if (json.isNull("resetsAt")) {
                null
            } else {
                json.optString("resetsAt").takeIf { it.isNotEmpty() && it != "null" }
            }
            return UsageWindow(
                percent = json.optInt("percent", 0),
                percentPrecise = json.optDouble("percentPrecise", json.optDouble("percent", 0.0)),
                resetsAt = resets,
                active = json.optBoolean("active", false),
                severity = json.optString("severity", "normal"),
            )
        }
    }
}

data class BreakdownRow(
    val key: String,
    val name: String,
    val percent: Int,
    val share: Int,
) {
    val label: String
        get() = when (key) {
            "claude_code" -> "Claude Code"
            "chat", "chats" -> "Chats"
            "cowork" -> "Cowork"
            "other" -> "Otros"
            else -> name.ifEmpty { key }
        }

    fun toJson(): JSONObject = JSONObject().apply {
        put("key", key)
        put("name", name)
        put("percent", percent)
        put("share", share)
    }

    companion object {
        fun fromJson(json: JSONObject): BreakdownRow = BreakdownRow(
            key = json.optString("key"),
            name = json.optString("name"),
            percent = json.optInt("percent", 0),
            share = json.optInt("share", 0),
        )
    }
}

/**
 * Resumen de consumo que el teléfono envía al reloj por Wear Data Layer.
 * No contiene tokens ni datos de la cuenta.
 */
data class UsageSnapshot(
    val updatedAt: String,
    val updatedAtMs: Long,
    val subscriptionType: String,
    val renewableUntil: Long,
    val session: UsageWindow,
    val weekly: UsageWindow,
    val breakdown: List<BreakdownRow>,
    val warningAt: Int,
    val criticalAt: Int,
    val showFrom: Int,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("v", 1)
        put("ok", true)
        put("updatedAt", updatedAt)
        put("updatedAtMs", updatedAtMs)
        put("stale", false)
        put("subscriptionType", subscriptionType)
        put("renewableUntil", renewableUntil)
        put("session", session.toJson())
        put("weekly", weekly.toJson())
        put("breakdown", JSONArray().apply { breakdown.forEach { put(it.toJson()) } })
        put("thresholds", JSONObject().apply {
            put("showFrom", showFrom)
            put("warning", warningAt)
            put("critical", criticalAt)
        })
    }

    companion object {
        fun fromJson(json: JSONObject): UsageSnapshot? {
            if (!json.optBoolean("ok", false)) return null
            val rows = mutableListOf<BreakdownRow>()
            json.optJSONArray("breakdown")?.let { array ->
                for (index in 0 until array.length()) {
                    array.optJSONObject(index)?.let { rows.add(BreakdownRow.fromJson(it)) }
                }
            }
            val thresholds = json.optJSONObject("thresholds")
            return UsageSnapshot(
                updatedAt = json.optString("updatedAt", Instant.now().toString()),
                updatedAtMs = json.optLong("updatedAtMs", System.currentTimeMillis()),
                subscriptionType = json.optString("subscriptionType", ""),
                renewableUntil = json.optLong("renewableUntil", 0L),
                session = UsageWindow.fromJson(json.optJSONObject("session")),
                weekly = UsageWindow.fromJson(json.optJSONObject("weekly")),
                breakdown = rows,
                warningAt = thresholds?.optInt("warning", 75) ?: 75,
                criticalAt = thresholds?.optInt("critical", 90) ?: 90,
                showFrom = thresholds?.optInt("showFrom", 70) ?: 70,
            )
        }
    }
}

fun planLabel(type: String): String = when (type.trim().lowercase()) {
    "pro" -> "Pro"
    "max" -> "Max"
    "team" -> "Team"
    "enterprise" -> "Enterprise"
    "free" -> "Free"
    "" -> "Claude"
    else -> type.replaceFirstChar { it.uppercase() }
}
