package dev.claudecontrol.companion.data

import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

class ClaudeException(val code: String, message: String) : Exception(message)

/** Cliente HTTP de la API OAuth y de consumo de Claude. */
class ClaudeApi {

    fun authorizeUrl(redirectUri: String, codeChallenge: String, state: String): Uri =
        Uri.parse(AUTHORIZE_URL).buildUpon()
            .appendQueryParameter("code", "true")
            .appendQueryParameter("client_id", CLIENT_ID)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("code_challenge", codeChallenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("state", state)
            .build()

    /** Canjea el código de autorización por tokens y consulta el plan de la cuenta. */
    fun exchangeAuthorizationCode(
        code: String,
        redirectUri: String,
        codeVerifier: String,
        state: String,
    ): AuthSession {
        val body = JSONObject().apply {
            put("grant_type", "authorization_code")
            put("code", code)
            put("redirect_uri", redirectUri)
            put("client_id", CLIENT_ID)
            put("code_verifier", codeVerifier)
            put("state", state)
        }
        val (status, text) = postJson(TOKEN_URL, body)
        if (status != 200) {
            throw ClaudeException(
                "exchange_failed",
                "Claude rechazó la autorización (HTTP $status). Inténtalo de nuevo.",
            )
        }
        val json = runCatching { JSONObject(text) }.getOrNull()
            ?: throw ClaudeException("bad_response", "Respuesta inesperada de Claude.")
        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        if (access.isEmpty() || refresh.isEmpty()) {
            throw ClaudeException("bad_response", "Claude no devolvió una sesión válida.")
        }
        val now = System.currentTimeMillis()
        val expiresIn = json.optLong("expires_in", DEFAULT_ACCESS_TTL_SECONDS)
        val refreshExpiresIn = json.optLong("refresh_token_expires_in", 0L)
        val (plan, tier) = runCatching { fetchPlan(access) }.getOrDefault("" to "")

        return AuthSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAt = now + expiresIn * 1000L,
            refreshTokenExpiresAt = if (refreshExpiresIn > 0) now + refreshExpiresIn * 1000L else 0L,
            subscriptionType = plan,
            rateLimitTier = tier,
        )
    }

    /** Renueva el token de acceso. Anthropic rota el refresh token en cada renovación. */
    fun refreshToken(session: AuthSession): AuthSession {
        if (session.refreshToken.isEmpty() || session.refreshTokenExpired()) {
            throw ClaudeException("reauth_required", "La sesión caducó. Inicia sesión de nuevo.")
        }
        val body = JSONObject().apply {
            put("grant_type", "refresh_token")
            put("refresh_token", session.refreshToken)
            put("client_id", CLIENT_ID)
        }
        val (status, text) = postJson(TOKEN_URL, body)
        if (status == 200) {
            val json = runCatching { JSONObject(text) }.getOrNull()
                ?: throw ClaudeException("bad_response", "La renovación devolvió una respuesta inválida.")
            val access = json.optString("access_token")
            if (access.isEmpty()) {
                throw ClaudeException("bad_response", "La renovación no devolvió token.")
            }
            val now = System.currentTimeMillis()
            val expiresIn = json.optLong("expires_in", DEFAULT_ACCESS_TTL_SECONDS)
            val rotatedRefresh = json.optString("refresh_token").ifEmpty { session.refreshToken }
            val refreshExpiresIn = json.optLong("refresh_token_expires_in", 0L)
            return session.copy(
                accessToken = access,
                refreshToken = rotatedRefresh,
                expiresAt = now + expiresIn * 1000L,
                refreshTokenExpiresAt = if (refreshExpiresIn > 0) {
                    now + refreshExpiresIn * 1000L
                } else {
                    session.refreshTokenExpiresAt
                },
            )
        }
        if (status == 429) {
            throw ClaudeException("rate_limited", "Claude limitó la renovación. Prueba en unos minutos.")
        }
        if (status == 400 || status == 401 || status == 403) {
            throw ClaudeException("reauth_required", "La sesión ya no es válida. Inicia sesión de nuevo.")
        }
        throw ClaudeException("refresh_failed", "No se pudo renovar la sesión (HTTP $status).")
    }

    /** Devuelve el JSON crudo de consumo. Lanza `unauthorized` si el token fue rechazado. */
    fun fetchUsage(accessToken: String): JSONObject {
        val (status, text) = http(
            method = "GET",
            url = USAGE_URL,
            headers = mapOf(
                "Authorization" to "Bearer $accessToken",
                "anthropic-beta" to "oauth-2025-04-20",
            ),
        )
        return when (status) {
            200 -> runCatching { JSONObject(text) }.getOrNull()
                ?: throw ClaudeException("bad_response", "Respuesta inesperada de Claude.")
            401 -> throw ClaudeException("unauthorized", "Token de acceso rechazado.")
            403 -> throw ClaudeException("reauth_required", "La sesión no tiene permisos suficientes.")
            429 -> throw ClaudeException("rate_limited", "Claude limitó temporalmente las consultas.")
            else -> throw ClaudeException("upstream_error", "Claude respondió HTTP $status.")
        }
    }

    private fun fetchPlan(accessToken: String): Pair<String, String> {
        val (status, text) = http(
            method = "GET",
            url = PROFILE_URL,
            headers = mapOf(
                "Authorization" to "Bearer $accessToken",
                "anthropic-beta" to "oauth-2025-04-20",
            ),
        )
        if (status != 200) return "" to ""
        val profile = JSONObject(text)
        val account = profile.optJSONObject("account") ?: JSONObject()
        val organization = profile.optJSONObject("organization") ?: JSONObject()
        val tier = organization.optString("rate_limit_tier")
        val organizationType = organization.optString("organization_type").lowercase()
        val plan = when {
            account.optBoolean("has_claude_max", false) -> "max"
            account.optBoolean("has_claude_pro", false) -> "pro"
            account.optBoolean("has_claude_team", false) -> "team"
            account.optBoolean("has_claude_enterprise", false) -> "enterprise"
            organizationType.contains("enterprise") -> "enterprise"
            organizationType.contains("team") -> "team"
            organizationType.contains("max") -> "max"
            organizationType.contains("pro") -> "pro"
            organizationType.contains("free") -> "free"
            else -> ""
        }
        return plan to tier
    }

    private fun postJson(url: String, body: JSONObject): Pair<Int, String> = http(
        method = "POST",
        url = url,
        body = body.toString().toByteArray(Charsets.UTF_8),
        contentType = "application/json",
    )

    private fun http(
        method: String,
        url: String,
        headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null,
        contentType: String? = null,
    ): Pair<Int, String> {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", USER_AGENT)
                headers.forEach { (name, value) -> setRequestProperty(name, value) }
                if (contentType != null) setRequestProperty("Content-Type", contentType)
            }
            if (body != null) {
                connection.doOutput = true
                connection.setFixedLengthStreamingMode(body.size)
                connection.outputStream.use { it.write(body) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return status to text
        } catch (e: SocketTimeoutException) {
            throw ClaudeException("timeout", "Claude tardó demasiado en responder.")
        } catch (e: IOException) {
            throw ClaudeException("network", "Sin conexión a internet en el teléfono.")
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        const val CLIENT_ID = "9d1c250a-e61b-44d9-88ed-5944d1962f5e"
        private const val SCOPES =
            "user:profile user:inference user:sessions:claude_code user:mcp_servers " +
                "user:file_upload user:plugins user:privacy_consents:write"
        private const val AUTHORIZE_URL = "https://claude.ai/oauth/authorize"
        private const val TOKEN_URL = "https://platform.claude.com/v1/oauth/token"
        private const val PROFILE_URL = "https://api.anthropic.com/api/oauth/profile"
        private const val USAGE_URL = "https://api.anthropic.com/api/oauth/usage"
        private const val DEFAULT_ACCESS_TTL_SECONDS = 28_800L
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val USER_AGENT = "claude-control-companion/1.0"

        fun randomToken(byteCount: Int): String {
            val data = ByteArray(byteCount)
            SecureRandom().nextBytes(data)
            return Base64.encodeToString(data, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        }

        fun pkceChallenge(codeVerifier: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
            return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        }
    }
}
