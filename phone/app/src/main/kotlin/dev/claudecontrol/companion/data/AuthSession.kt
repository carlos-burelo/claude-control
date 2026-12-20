package dev.claudecontrol.companion.data

import org.json.JSONObject

/** Sesión OAuth de Claude. Vive solo en el teléfono, cifrada con una clave del Keystore. */
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAt: Long,
    val refreshTokenExpiresAt: Long,
    val subscriptionType: String,
    val rateLimitTier: String,
) {
    fun accessTokenFresh(
        now: Long = System.currentTimeMillis(),
        marginMs: Long = ACCESS_TOKEN_MARGIN_MS,
    ): Boolean = accessToken.isNotEmpty() && expiresAt - now > marginMs

    fun refreshTokenExpired(now: Long = System.currentTimeMillis()): Boolean =
        refreshTokenExpiresAt > 0 && refreshTokenExpiresAt <= now

    fun toJson(): JSONObject = JSONObject().apply {
        put("accessToken", accessToken)
        put("refreshToken", refreshToken)
        put("expiresAt", expiresAt)
        put("refreshTokenExpiresAt", refreshTokenExpiresAt)
        put("subscriptionType", subscriptionType)
        put("rateLimitTier", rateLimitTier)
    }

    companion object {
        private const val ACCESS_TOKEN_MARGIN_MS = 5 * 60_000L

        fun fromJson(json: JSONObject): AuthSession = AuthSession(
            accessToken = json.optString("accessToken"),
            refreshToken = json.optString("refreshToken"),
            expiresAt = json.optLong("expiresAt"),
            refreshTokenExpiresAt = json.optLong("refreshTokenExpiresAt"),
            subscriptionType = json.optString("subscriptionType"),
            rateLimitTier = json.optString("rateLimitTier"),
        )
    }
}
