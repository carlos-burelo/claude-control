package dev.claudecontrol.companion.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import dev.claudecontrol.companion.data.AuthSession
import dev.claudecontrol.companion.data.SyncOutcome
import dev.claudecontrol.companion.data.UsageSnapshot
import dev.claudecontrol.companion.data.UsageWindow
import dev.claudecontrol.companion.data.planLabel

data class HomeUiState(
    val session: AuthSession?,
    val snapshot: UsageSnapshot?,
    val loginWaiting: Boolean,
    val loginError: String?,
    val syncing: Boolean,
    val lastOutcome: SyncOutcome?,
    val lastPushAt: Long,
)

interface HomeActions {
    fun onLoginClick()
    fun onCancelLoginClick()
    fun onRefreshClick()
    fun onLogoutClick()
}

/** Construye la interfaz de la pantalla principal del teléfono a partir de [HomeUiState]. */
class HomeScreen(context: Context, private val actions: HomeActions) {
    private val ctx = context

    fun build(state: HomeUiState): View {
        val column = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(SparkView(ctx), LinearLayout.LayoutParams(ctx.dpi(20), ctx.dpi(20)))
        header.addView(
            ctx.textLabel("USO CLAUDE", 11f, Palette.TextSecondary, bold = true, letterSpacingEm = 0.18f)
                .apply { setPadding(ctx.dpi(8), 0, 0, 0) },
        )
        column.addView(header)
        column.addView(spacer(ctx, 12))
        column.addView(ctx.textLabel("Tu consumo de Claude", 30f, Palette.Cream, serif = true))
        column.addView(spacer(ctx, 6))
        column.addView(
            ctx.textLabel(
                if (state.session == null) {
                    "Conecta tu cuenta para verla también en tu Galaxy Watch"
                } else {
                    "Se sincroniza con tu Galaxy Watch"
                },
                14f,
                Palette.TextSecondary,
            ),
        )
        column.addView(spacer(ctx, 20))

        if (state.session == null) {
            column.addView(buildLoginCard(state))
        } else {
            column.addView(buildDashboard(state, state.session))
        }

        column.addView(spacer(ctx, 20))
        column.addView(
            ctx.textLabel(
                "El reloj solo recibe porcentajes; tus tokens se quedan cifrados en este teléfono.",
                11.5f,
                Palette.TextMuted,
                gravity = Gravity.CENTER,
            ).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                )
            },
        )
        return column
    }

    private fun buildLoginCard(state: HomeUiState): View {
        val card = card()
        card.addView(SparkView(ctx), LinearLayout.LayoutParams(ctx.dpi(28), ctx.dpi(28)))
        card.addView(spacer(ctx, 14))
        card.addView(ctx.textLabel("Conecta tu cuenta", 23f, Palette.Cream, serif = true))
        card.addView(spacer(ctx, 8))
        card.addView(
            ctx.textLabel(
                "Inicia sesión con Claude en el navegador. El teléfono guarda la sesión y envía el consumo a tu reloj; el reloj nunca guarda tokens.",
                14f,
                Palette.TextSecondary,
            ).apply { setLineSpacing(0f, 1.28f) },
        )
        card.addView(spacer(ctx, 18))
        card.addView(
            pillButton(
                if (state.loginWaiting) "Esperando autorización…" else "Iniciar sesión con Claude",
                primary = true,
                enabled = !state.loginWaiting,
            ) { actions.onLoginClick() },
        )
        if (state.loginWaiting) {
            card.addView(spacer(ctx, 10))
            card.addView(
                ctx.textLabel(
                    "Completa el inicio de sesión en la pestaña del navegador y pulsa Autorizar. Esta pantalla se actualizará sola.",
                    13f,
                    Palette.TextSecondary,
                ).apply { setLineSpacing(0f, 1.28f) },
            )
            card.addView(spacer(ctx, 12))
            card.addView(pillButton("Cancelar", primary = false) { actions.onCancelLoginClick() })
        }
        state.loginError?.takeIf { it.isNotEmpty() }?.let { error ->
            card.addView(spacer(ctx, 12))
            card.addView(ctx.textLabel(error, 13.5f, Palette.Amber).apply { setLineSpacing(0f, 1.28f) })
        }
        card.addView(spacer(ctx, 12))
        card.addView(ctx.textLabel("Se abre una pestaña segura del navegador (Custom Tabs).", 12f, Palette.TextMuted))
        return card
    }

    private fun buildDashboard(state: HomeUiState, session: AuthSession): View {
        val column = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val failed = state.lastOutcome?.ok == false

        val pills = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        pills.addView(chip("Plan ${planLabel(session.subscriptionType)}", Palette.CoralLight))
        pills.addView(hSpacer(ctx, 8))
        val statusText = when {
            failed -> "Sin sincronizar"
            state.syncing -> "Sincronizando…"
            state.lastPushAt > 0L -> "Reloj actualizado ${formatAgo(state.lastPushAt)}"
            else -> "Sincronizado"
        }
        pills.addView(chip(statusText, if (failed) Palette.Amber else Palette.Mint))
        column.addView(pills)
        column.addView(spacer(ctx, 16))

        val snapshot = state.snapshot
        if (snapshot == null) {
            val empty = card()
            empty.addView(
                ctx.textLabel(
                    if (state.syncing) "Consultando tu consumo…" else "Aún no hay datos",
                    20f,
                    Palette.Cream,
                    serif = true,
                ),
            )
            empty.addView(spacer(ctx, 8))
            empty.addView(
                ctx.textLabel(
                    state.lastOutcome?.message ?: "Toca «Actualizar ahora» para consultar tu cuenta de Claude.",
                    14f,
                    Palette.TextSecondary,
                ),
            )
            column.addView(empty)
        } else {
            column.addView(
                usageCard(
                    title = "SESIÓN · 5 H",
                    window = snapshot.session,
                    warningAt = snapshot.warningAt,
                    criticalAt = snapshot.criticalAt,
                    footer = sessionFooter(snapshot.session),
                ),
            )
            column.addView(spacer(ctx, 12))
            column.addView(
                usageCard(
                    title = "SEMANAL",
                    window = snapshot.weekly,
                    warningAt = snapshot.warningAt,
                    criticalAt = snapshot.criticalAt,
                    footer = weeklyFooter(snapshot.weekly),
                ),
            )
            column.addView(spacer(ctx, 12))
            column.addView(breakdownCard(snapshot))
            if (failed) {
                state.lastOutcome?.message?.takeIf { it.isNotEmpty() }?.let { message ->
                    column.addView(spacer(ctx, 10))
                    column.addView(ctx.textLabel("No se pudo actualizar: $message", 13f, Palette.Amber))
                }
            }
            column.addView(spacer(ctx, 10))
            column.addView(ctx.textLabel("Actualizado ${formatAgo(snapshot.updatedAtMs)}", 12.5f, Palette.TextSecondary))
            if (snapshot.renewableUntil > 0L) {
                column.addView(spacer(ctx, 3))
                column.addView(
                    ctx.textLabel(
                        "Sesión renovable hasta el ${formatShortDate(snapshot.renewableUntil)}",
                        12f,
                        Palette.TextMuted,
                    ),
                )
            }
        }

        column.addView(spacer(ctx, 16))
        column.addView(
            pillButton(
                if (state.syncing) "Actualizando…" else "Actualizar ahora",
                primary = true,
                enabled = !state.syncing,
            ) { actions.onRefreshClick() },
        )
        column.addView(spacer(ctx, 10))
        column.addView(pillButton("Cerrar sesión", primary = false, enabled = !state.syncing) { actions.onLogoutClick() })
        return column
    }

    private fun usageCard(
        title: String,
        window: UsageWindow,
        warningAt: Int,
        criticalAt: Int,
        footer: String,
    ): View {
        val card = card()
        card.addView(ctx.textLabel(title, 12f, Palette.TextSecondary, bold = true, letterSpacingEm = 0.14f))
        card.addView(spacer(ctx, 10))
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
        }
        val percentColor = when {
            window.percent >= criticalAt -> Palette.RedLight
            window.percent >= warningAt -> Palette.Amber
            else -> Palette.Cream
        }
        row.addView(ctx.textLabel("${window.percent}%", 46f, percentColor, serif = true))
        row.addView(hSpacer(ctx, 10))
        val sublabel = usageSubLabel(window)
        row.addView(
            ctx.textLabel(
                sublabel,
                14f,
                if (sublabel == "límite alcanzado") Palette.RedLight else Palette.TextSecondary,
            ).apply { setPadding(0, 0, 0, ctx.dpi(9)) },
        )
        card.addView(row)
        card.addView(spacer(ctx, 12))
        card.addView(
            UsageBarView(ctx, window.percent, warningAt, criticalAt),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ctx.dpi(9)),
        )
        card.addView(spacer(ctx, 11))
        card.addView(ctx.textLabel(footer, 13.5f, Palette.Cream))
        return card
    }

    private fun breakdownCard(snapshot: UsageSnapshot): View {
        val card = card()
        card.addView(ctx.textLabel("DESGLOSE SEMANAL", 12f, Palette.TextSecondary, bold = true, letterSpacingEm = 0.14f))
        card.addView(spacer(ctx, 12))
        if (snapshot.breakdown.isEmpty()) {
            card.addView(ctx.textLabel("Sin desglose disponible", 14f, Palette.TextMuted))
            return card
        }
        snapshot.breakdown.take(4).forEachIndexed { index, row ->
            if (index > 0) card.addView(spacer(ctx, 14))
            val active = row.percent > 0
            val line = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            line.addView(
                ctx.textLabel(row.label, 14.5f, if (active) Palette.Cream else Palette.TextMuted, bold = active),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
            )
            line.addView(
                ctx.textLabel("${row.percent}%", 14.5f, if (active) Palette.Cream else Palette.TextMuted, bold = true),
            )
            card.addView(line)
            card.addView(spacer(ctx, 6))
            card.addView(
                UsageBarView(ctx, row.percent, snapshot.warningAt, snapshot.criticalAt),
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ctx.dpi(8)),
            )
        }
        return card
    }

    private fun card(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = roundedDrawable(Palette.Surface, ctx.dp(22f), Palette.SurfaceBorder, ctx.dp(1f))
        setPadding(ctx.dpi(18), ctx.dpi(18), ctx.dpi(18), ctx.dpi(18))
    }

    private fun pillButton(
        text: String,
        primary: Boolean,
        enabled: Boolean = true,
        onClick: () -> Unit,
    ): TextView {
        val view = ctx.textLabel(
            text,
            15f,
            if (primary) Palette.OnCoral else Palette.Cream,
            bold = true,
            gravity = Gravity.CENTER,
        )
        view.background = if (primary) {
            roundedDrawable(if (enabled) Palette.Coral else Palette.Track, ctx.dp(24f))
        } else {
            roundedDrawable(Palette.SurfaceAlt, ctx.dp(24f), Palette.SurfaceBorder, ctx.dp(1f))
        }
        if (!enabled) view.setTextColor(Palette.TextMuted)
        view.setPadding(ctx.dpi(18), ctx.dpi(13), ctx.dpi(18), ctx.dpi(13))
        view.isEnabled = enabled
        if (enabled) {
            view.isClickable = true
            view.setOnClickListener { onClick() }
        }
        view.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        return view
    }

    private fun chip(text: String, color: Int): TextView = ctx.textLabel("●  $text", 12.5f, color, bold = true).apply {
        background = roundedDrawable(
            withAlpha(color, 0.10f),
            ctx.dp(20f),
            withAlpha(color, 0.32f),
            ctx.dp(1f),
        )
        setPadding(ctx.dpi(11), ctx.dpi(6), ctx.dpi(11), ctx.dpi(6))
    }
}
