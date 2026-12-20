package dev.claudecontrol.claude_usage

import android.content.Context

internal const val PATH_USAGE = "/claude_usage"
internal const val PATH_REQUEST = "/request_usage"

private const val PREFS_NAME = "claude_wear"
private const val KEY_LATEST_PAYLOAD = "latest_payload"

internal fun saveLatestPayload(context: Context, payload: String) {
    prefs(context).edit().putString(KEY_LATEST_PAYLOAD, payload).apply()
}

internal fun latestPayload(context: Context): String? =
    prefs(context).getString(KEY_LATEST_PAYLOAD, null)

private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
