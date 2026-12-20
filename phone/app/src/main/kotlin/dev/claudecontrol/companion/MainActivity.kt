package dev.claudecontrol.companion

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import dev.claudecontrol.companion.data.ClaudeException
import dev.claudecontrol.companion.data.LoginSession
import dev.claudecontrol.companion.data.SyncOutcome
import dev.claudecontrol.companion.data.UsageRepository
import dev.claudecontrol.companion.ui.HomeActions
import dev.claudecontrol.companion.ui.HomeScreen
import dev.claudecontrol.companion.ui.HomeUiState
import dev.claudecontrol.companion.ui.Palette
import dev.claudecontrol.companion.ui.dpi
import dev.claudecontrol.companion.wear.schedulePeriodicSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * App compañera del teléfono: inicia sesión con Claude, mantiene la sesión
 * cifrada y sincroniza el consumo con el reloj mediante Wear Data Layer.
 */
class MainActivity : Activity(), HomeActions {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var repository: UsageRepository
    private lateinit var homeScreen: HomeScreen
    private lateinit var scrollView: ScrollView
    private lateinit var content: LinearLayout

    private var loginSession: LoginSession? = null
    private var loginWaiting = false
    private var loginError: String? = null
    private var syncing = false
    private var lastOutcome: SyncOutcome? = null

    private val autoRefresh = object : Runnable {
        override fun run() {
            if (isFinishing || isDestroyed) return
            if (repository.hasSession() && !syncing && loginSession == null) {
                scope.launch {
                    applyOutcome(repository.sync(force = false))
                    render()
                }
            }
            handler.postDelayed(this, AUTO_REFRESH_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = UsageRepository.get(applicationContext)
        homeScreen = HomeScreen(this, this)
        schedulePeriodicSync(applicationContext)
        configureWindow()

        scrollView = ScrollView(this).apply {
            setBackgroundColor(Palette.Background)
            isFillViewport = true
            clipToPadding = true
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpi(20), dpi(18), dpi(20), dpi(28))
        }
        scrollView.addView(
            content,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        ViewCompat.setOnApplyWindowInsetsListener(scrollView) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        setContentView(scrollView)
        render()
    }

    override fun onResume() {
        super.onResume()
        render()
        if (repository.hasSession() && !syncing) {
            scope.launch {
                applyOutcome(repository.sync(force = false))
                render()
            }
        }
        handler.removeCallbacks(autoRefresh)
        handler.postDelayed(autoRefresh, AUTO_REFRESH_MS)
    }

    override fun onPause() {
        handler.removeCallbacks(autoRefresh)
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoRefresh)
        loginSession?.cancel()
        loginSession = null
        scope.cancel()
        super.onDestroy()
    }

    // -------------------------------------------------------------------------
    // HomeActions
    // -------------------------------------------------------------------------

    override fun onLoginClick() = startLogin()

    override fun onCancelLoginClick() {
        loginSession?.cancel()
        loginSession = null
        loginWaiting = false
        loginError = null
        render()
    }

    override fun onRefreshClick() {
        if (syncing) return
        syncing = true
        render()
        scope.launch {
            applyOutcome(repository.sync(force = true))
            syncing = false
            render()
        }
    }

    override fun onLogoutClick() {
        AlertDialog.Builder(this)
            .setTitle("Cerrar sesión")
            .setMessage("El reloj dejará de recibir tu consumo hasta que vuelvas a iniciar sesión en el teléfono.")
            .setPositiveButton("Cerrar sesión") { _, _ ->
                scope.launch {
                    repository.logout()
                    lastOutcome = null
                    loginError = null
                    render()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // -------------------------------------------------------------------------
    // Inicio de sesión
    // -------------------------------------------------------------------------

    private fun startLogin() {
        if (loginWaiting) return
        loginWaiting = true
        loginError = null
        render()
        scope.launch {
            var session: LoginSession? = null
            try {
                session = repository.startLogin()
                loginSession = session
                render()
                openBrowser(session.authorizeUrl)
                val authSession = session.awaitSession()
                repository.completeLogin(authSession)
                loginSession = null
                loginWaiting = false
                applyOutcome(repository.sync(force = true))
                schedulePeriodicSync(applicationContext)
                render()
            } catch (e: ClaudeException) {
                session?.cancel()
                loginSession = null
                loginWaiting = false
                if (e.code != "cancelled") loginError = e.message
                render()
            } catch (e: Exception) {
                session?.cancel()
                loginSession = null
                loginWaiting = false
                loginError = e.message ?: "No se pudo iniciar sesión. Inténtalo de nuevo."
                render()
            }
        }
    }

    private fun openBrowser(uri: Uri) {
        try {
            val customTab = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setUrlBarHidingEnabled(true)
                .build()
            customTab.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            customTab.launchUrl(this, uri)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                loginError = "No hay navegador instalado en el teléfono."
                loginSession?.cancel()
                loginSession = null
                loginWaiting = false
                render()
            }
        }
    }

    // -------------------------------------------------------------------------
    // Render
    // -------------------------------------------------------------------------

    private fun applyOutcome(outcome: SyncOutcome) {
        lastOutcome = outcome
        if (!outcome.ok && outcome.code == "reauth_required") {
            loginError = outcome.message ?: "Tu sesión caducó. Inicia sesión de nuevo."
        }
        if (outcome.ok) loginError = null
    }

    private fun render() {
        if (!::content.isInitialized) return
        val scrollY = scrollView.scrollY
        content.removeAllViews()
        val state = HomeUiState(
            session = repository.currentSession(),
            snapshot = repository.cachedSnapshot(),
            loginWaiting = loginWaiting || loginSession != null,
            loginError = loginError,
            syncing = syncing,
            lastOutcome = lastOutcome,
            lastPushAt = repository.lastPushAt(),
        )
        content.addView(homeScreen.build(state))
        scrollView.post { scrollView.scrollTo(0, scrollY) }
    }

    private fun configureWindow() {
        window.statusBarColor = Palette.Background
        window.navigationBarColor = Palette.Background
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }

    companion object {
        private const val AUTO_REFRESH_MS = 30_000L
    }
}
