package dev.claudecontrol.companion.data

import android.content.Context
import dev.claudecontrol.companion.wear.WearDataLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.Instant

data class SyncOutcome(
    val ok: Boolean,
    val code: String? = null,
    val message: String? = null,
    val pushed: Boolean = false,
)

/**
 * Fuente de verdad de la sesión y del consumo en el teléfono.
 * Mantiene la caché local, renueva tokens y publica el resumen en Wear Data Layer.
 */
class UsageRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val sessionStore = SecureSessionStore(appContext)
    private val prefs = appContext.getSharedPreferences(CACHE_PREFS, Context.MODE_PRIVATE)
    private val api = ClaudeApi()
    private val syncMutex = Mutex()

    @Volatile
    private var session: AuthSession? = sessionStore.load()

    @Volatile
    private var snapshot: UsageSnapshot? = loadSnapshot()

    fun hasSession(): Boolean = session != null

    fun currentSession(): AuthSession? = session

    fun cachedSnapshot(): UsageSnapshot? = snapshot

    fun lastPushAt(): Long = prefs.getLong(KEY_LAST_PUSH, 0L)

    suspend fun startLogin(): LoginSession = LoginSession.open(api)

    suspend fun completeLogin(newSession: AuthSession) {
        saveSession(newSession)
    }

    /**
     * Consulta el consumo y lo publica para el reloj. Si la última consulta fue
     * hace menos de [CACHE_TTL_MS] y no es forzada, reutiliza la caché.
     */
    suspend fun sync(force: Boolean = false): SyncOutcome = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            val active = session
                ?: return@withLock SyncOutcome(false, "no_session", "Inicia sesión en el teléfono.")
            val cached = snapshot
            if (!force && cached != null && System.currentTimeMillis() - lastFetchAt() < CACHE_TTL_MS) {
                return@withLock SyncOutcome(true, pushed = publish(cached.toJson()))
            }
            try {
                val fresh = fetchSnapshot(active)
                saveSnapshot(fresh)
                prefs.edit().remove(KEY_LAST_ERROR).apply()
                SyncOutcome(true, pushed = publish(fresh.toJson()))
            } catch (e: ClaudeException) {
                if (e.code == "reauth_required") {
                    val message = e.message ?: "Inicia sesión de nuevo en el teléfono."
                    clearLocalSession()
                    publish(errorPayload("reauth_required", message))
                    SyncOutcome(false, "reauth_required", message)
                } else {
                    prefs.edit().putString(KEY_LAST_ERROR, e.message ?: "").apply()
                    SyncOutcome(false, e.code, e.message)
                }
            } catch (e: Exception) {
                SyncOutcome(false, "unexpected", e.message ?: "Error inesperado")
            }
        }
    }

    /** Cierra la sesión en el teléfono y avisa al reloj para que deje de mostrar datos. */
    suspend fun logout() = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            clearLocalSession()
            prefs.edit().clear().apply()
            publish(errorPayload("no_session", "Inicia sesión en Uso Claude en tu teléfono."))
        }
    }

    private fun fetchSnapshot(active: AuthSession): UsageSnapshot {
        var current = active
        if (!current.accessTokenFresh()) {
            current = saveSession(api.refreshToken(current))
        }
        val raw = try {
            api.fetchUsage(current.accessToken)
        } catch (e: ClaudeException) {
            if (e.code != "unauthorized") throw e
            current = saveSession(api.refreshToken(current))
            api.fetchUsage(current.accessToken)
        }
        return UsageNormalizer.normalize(raw, current, System.currentTimeMillis())
    }

    private fun saveSession(newSession: AuthSession): AuthSession {
        session = newSession
        sessionStore.save(newSession)
        return newSession
    }

    private fun clearLocalSession() {
        session = null
        snapshot = null
        sessionStore.clear()
        prefs.edit().remove(KEY_SNAPSHOT).remove(KEY_LAST_FETCH).apply()
    }

    private fun saveSnapshot(newSnapshot: UsageSnapshot) {
        snapshot = newSnapshot
        prefs.edit()
            .putString(KEY_SNAPSHOT, newSnapshot.toJson().toString())
            .putLong(KEY_LAST_FETCH, System.currentTimeMillis())
            .apply()
    }

    private fun loadSnapshot(): UsageSnapshot? {
        val raw = prefs.getString(KEY_SNAPSHOT, null) ?: return null
        return runCatching { UsageSnapshot.fromJson(JSONObject(raw)) }.getOrNull()
    }

    private fun lastFetchAt(): Long = prefs.getLong(KEY_LAST_FETCH, 0L)

    private suspend fun publish(json: JSONObject): Boolean {
        val pushed = WearDataLayer.push(appContext, json.toString())
        if (pushed) prefs.edit().putLong(KEY_LAST_PUSH, System.currentTimeMillis()).apply()
        return pushed
    }

    private fun errorPayload(code: String, message: String): JSONObject = JSONObject().apply {
        put("ok", false)
        put("code", code)
        put("message", message)
        put("updatedAt", Instant.now().toString())
    }

    companion object {
        private const val CACHE_PREFS = "claude_cache"
        private const val KEY_SNAPSHOT = "snapshot"
        private const val KEY_LAST_FETCH = "last_fetch_ms"
        private const val KEY_LAST_PUSH = "last_push_ms"
        private const val KEY_LAST_ERROR = "last_error"
        private const val CACHE_TTL_MS = 20_000L

        @Volatile
        private var instance: UsageRepository? = null

        fun get(context: Context): UsageRepository =
            instance ?: synchronized(this) {
                instance ?: UsageRepository(context.applicationContext).also { instance = it }
            }
    }
}
