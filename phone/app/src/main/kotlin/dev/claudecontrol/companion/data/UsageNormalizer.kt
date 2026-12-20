package dev.claudecontrol.companion.data

import org.json.JSONObject
import java.time.Instant

/** Convierte la respuesta cruda de `/api/oauth/usage` en un [UsageSnapshot] compacto. */
object UsageNormalizer {

    fun normalize(raw: JSONObject, session: AuthSession, nowMs: Long): UsageSnapshot {
        val limits = HashMap<String, JSONObject>()
        raw.optJSONArray("limits")?.let { array ->
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val kind = item.optString("kind")
                if (kind.isNotEmpty()) limits[kind] = item
            }
        }

        fun window(key: String, limitKind: String): UsageWindow {
            val source = raw.optJSONObject(key) ?: JSONObject()
            val limit = limits[limitKind] ?: JSONObject()
            val utilization = if (source.isNull("utilization")) 0.0 else source.optDouble("utilization", 0.0)
            val precise = if (!source.isNull("utilization_precise")) {
                source.optDouble("utilization_precise", utilization)
            } else {
                utilization
            }
            val percent = if (!limit.isNull("percent")) limit.optInt("percent", 0) else Math.round(utilization).toInt()
            val percentPrecise = if (!limit.isNull("percent_precise")) {
                limit.optDouble("percent_precise", precise)
            } else {
                precise
            }
            val resetsAt = when {
                !source.isNull("resets_at") && source.optString("resets_at").isNotEmpty() -> source.optString("resets_at")
                !limit.isNull("resets_at") && limit.optString("resets_at").isNotEmpty() -> limit.optString("resets_at")
                else -> null
            }
            val active = if (limit.length() > 0) {
                limit.optBoolean("is_active", false)
            } else {
                utilization > 0.0 || resetsAt != null
            }
            val severity = limit.optString("severity", "normal").ifEmpty { "normal" }
            return UsageWindow(percent, percentPrecise, resetsAt, active, severity)
        }

        val rows = mutableListOf<BreakdownRow>()
        raw.optJSONObject("seven_day_breakdown")?.optJSONArray("rows")?.let { array ->
            for (index in 0 until array.length()) {
                val row = array.optJSONObject(index) ?: continue
                rows.add(
                    BreakdownRow(
                        key = row.optString("key"),
                        name = row.optString("display_name").ifEmpty { row.optString("key") },
                        percent = if (!row.isNull("percent_of_limit")) {
                            row.optInt("percent_of_limit", 0)
                        } else {
                            row.optInt("percent", 0)
                        },
                        share = row.optInt("percent", 0),
                    ),
                )
            }
        }

        val meter = raw.optJSONObject("meter") ?: JSONObject()
        return UsageSnapshot(
            updatedAt = Instant.ofEpochMilli(nowMs).toString(),
            updatedAtMs = nowMs,
            subscriptionType = session.subscriptionType,
            renewableUntil = session.refreshTokenExpiresAt,
            session = window("five_hour", "session"),
            weekly = window("seven_day", "weekly_all"),
            breakdown = rows,
            warningAt = meter.optInt("warning", 75),
            criticalAt = meter.optInt("critical", 90),
            showFrom = meter.optInt("show_from", 70),
        )
    }
}
