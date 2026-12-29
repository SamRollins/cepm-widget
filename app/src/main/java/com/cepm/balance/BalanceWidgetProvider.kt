package com.cepm.balance

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews

class BalanceWidgetProvider : AppWidgetProvider() {

    private enum class Variant {
        MINI,               // 1x1
        HORIZONTAL_COMPACT, // 1x2
        HORIZONTAL,         // 1x3+ (o 2 filas en horizontal)
        STANDARD,           // 2x2 Barra
        RADIAL,             // 2x2 Anillo
        EXPANDED            // 4x2+ Dashboard
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            renderWidget(context, manager, id)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        renderWidget(context, manager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            WidgetPrefs.delete(context, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (ACTION_REFRESH != action && AppWidgetManager.ACTION_APPWIDGET_UPDATE != action) {
            return
        }
        val targetId = intent.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val pending = goAsync()
        val app = context.applicationContext
        Thread {
            try {
                if (targetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    refreshSingle(app, targetId)
                } else {
                    refreshAll(app)
                }
            } finally {
                pending.finish()
            }
        }.start()
    }

    companion object {
        private const val ACTION_REFRESH = "com.cepm.balance.ACTION_REFRESH"
        private const val EXTRA_WIDGET_ID = "com.cepm.balance.EXTRA_WIDGET_ID"

        fun refreshSingleAsync(context: Context, widgetId: Int) {
            val app = context.applicationContext
            Thread { refreshSingle(app, widgetId) }.start()
        }

        private fun refreshSingle(context: Context, widgetId: Int) {
            val meterId = WidgetPrefs.getMeterId(context, widgetId)
            if (meterId.isEmpty()) {
                renderWidget(context, AppWidgetManager.getInstance(context), widgetId)
                return
            }

            try {
                val result = CepmFetcher.fetch(meterId)
                WidgetPrefs.saveResult(context, widgetId, result, CepmFetcher.formatNowEs())
            } catch (e: Exception) {
                val msg = e.message
                if (msg != null && msg.contains("No se encontró el balance")) {
                    WidgetPrefs.saveError(context, widgetId, "No se encontró el balance.")
                } else {
                    WidgetPrefs.saveError(context, widgetId, "Sin conexión · último dato")
                }
            }

            renderWidget(context, AppWidgetManager.getInstance(context), widgetId)
        }

        private fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, BalanceWidgetProvider::class.java)
            )
            for (id in ids) {
                refreshSingle(context, id)
            }
        }

        fun renderWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val state = WidgetPrefs.load(context, widgetId)
            val options = manager.getAppWidgetOptions(widgetId)
            val widthDp = resolveWidthDp(context, options)
            val heightDp = resolveHeightDp(context, options)
            val variant = pickVariantForSize(widthDp, heightDp, state.style2x2)
            val views = RemoteViews(context.packageName, layoutFor(variant))

            val density = Math.max(2f, context.resources.displayMetrics.density)

            val alert = state.hasAlert()
            views.setInt(
                R.id.root, "setBackgroundResource",
                if (alert) R.drawable.widget_bg_alert else R.drawable.widget_bg
            )

            // Hero principal: días restantes (con glow amarillo cuando supera 10 días)
            val surplus = state.hasSurplus()
            val heroNum = state.daysHeroNumber()
            val heroUnit = state.daysHeroUnit()
            views.setTextViewText(R.id.tv_hero_value, heroNum)
            views.setTextViewText(R.id.tv_hero_unit, heroUnit)
            views.setTextViewText(R.id.tv_hero_value_glow, heroNum)
            views.setTextViewText(R.id.tv_hero_unit_glow, heroUnit)
            views.setViewVisibility(R.id.hero_normal, if (surplus) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.hero_glow, if (surplus) View.VISIBLE else View.GONE)

            // Medidor (oculto en Mini 1x1)
            if (variant != Variant.MINI) {
                val meterText = if (state.meterId.isEmpty()) "Toca para configurar"
                else "Med. " + state.meterId
                views.setTextViewText(R.id.tv_meter, meterText)
            }

            // Badge kWh y datos secundarios
            when (variant) {
                Variant.MINI -> {
                    // 1x1: solo días promedio y botón de actualizar.
                }

                Variant.HORIZONTAL_COMPACT -> {
                    // 1x2: CEPM · Balance, medidor, recargar, días aproximados y badge kWh.
                    views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel())
                    views.setInt(
                        R.id.badge_container, "setBackgroundResource",
                        if (alert) R.drawable.badge_warn_bg else R.drawable.badge_ok_bg
                    )
                    views.setTextColor(
                        R.id.tv_kwh_badge,
                        context.getColor(
                            if (alert) R.color.widget_badge_warn_text else R.color.widget_badge_ok_text
                        )
                    )
                    views.setViewVisibility(R.id.ll_corte_row, View.GONE)
                    views.setViewVisibility(R.id.tv_status, View.GONE)
                }

                Variant.HORIZONTAL -> {
                    // 1x3+: incluye fecha de corte en formato corto (ej. 5/01/27).
                    views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel())
                    views.setInt(
                        R.id.badge_container, "setBackgroundResource",
                        if (alert) R.drawable.badge_warn_bg else R.drawable.badge_ok_bg
                    )
                    views.setTextColor(
                        R.id.tv_kwh_badge,
                        context.getColor(
                            if (alert) R.color.widget_badge_warn_text else R.color.widget_badge_ok_text
                        )
                    )
                    views.setViewVisibility(R.id.ll_corte_row, View.VISIBLE)
                    views.setTextViewText(R.id.tv_corte, formatCorteNumeric(state))
                    views.setViewVisibility(R.id.tv_status, View.VISIBLE)
                    views.setTextViewText(R.id.tv_status, formatStatus(state, false))
                    views.setTextColor(
                        R.id.tv_status,
                        context.getColor(if (alert) R.color.cepm_amber_glow else R.color.widget_muted)
                    )
                }

                Variant.STANDARD -> {
                    val barTargetW = Math.round((widthDp - 28f) * density)
                    views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel())
                    views.setImageViewBitmap(
                        R.id.iv_bar,
                        WidgetDrawables.renderSegmentedBar(state.progress(), surplus, alert, barTargetW)
                    )
                    views.setTextViewText(R.id.tv_corte, formatCorteFull(state))
                    views.setTextViewText(R.id.tv_lectura, formatLectura(state))
                    views.setTextViewText(R.id.tv_status, formatStatus(state, true))
                    views.setTextColor(
                        R.id.tv_status,
                        context.getColor(if (alert) R.color.cepm_amber_glow else R.color.widget_muted)
                    )
                }

                Variant.RADIAL -> {
                    views.setImageViewBitmap(
                        R.id.iv_ring,
                        WidgetDrawables.renderRadialRing(state.progress(), surplus, alert)
                    )
                    views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel())
                    views.setTextViewText(R.id.tv_corte, formatCorteFull(state))
                    views.setTextViewText(R.id.tv_status, formatStatus(state, true))
                    views.setTextColor(
                        R.id.tv_status,
                        context.getColor(if (alert) R.color.cepm_amber_glow else R.color.widget_muted)
                    )
                }

                Variant.EXPANDED -> {
                    val usableW = Math.max(180f, widthDp - 44f)
                    val barTargetW = Math.round(usableW * (1.05f / 2.05f) * density)
                    val chartAreaW = usableW * (1f / 2.05f)
                    val chartAreaH = Math.max(84f, heightDp - 102f)
                    val chartAspect = chartAreaH / chartAreaW
                    val chartTargetW = Math.max(560, Math.min(1080, Math.round(chartAreaW * density)))
                    val chartTargetH = Math.max(
                        240, Math.min(680, Math.round(chartTargetW * chartAspect))
                    )

                    views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel())
                    views.setImageViewBitmap(
                        R.id.iv_bar,
                        WidgetDrawables.renderSegmentedBar(state.progress(), surplus, alert, barTargetW)
                    )
                    views.setTextViewText(R.id.tv_corte, formatCorteFull(state))
                    views.setTextViewText(R.id.tv_status, formatStatus(state, false))
                    views.setTextColor(
                        R.id.tv_status,
                        context.getColor(if (alert) R.color.cepm_amber_glow else R.color.widget_muted)
                    )
                    views.setImageViewBitmap(
                        R.id.iv_chart,
                        WidgetDrawables.renderTenDayChart(
                            state.parseBalanceValue(),
                            CepmFetcher.formatTodayShortEs(),
                            state.corteShort,
                            state.daysRemaining(),
                            chartTargetW,
                            chartTargetH
                        )
                    )
                    views.setTextViewText(R.id.tv_lectura, formatLectura(state))
                    views.setTextViewText(R.id.tv_dato, formatDato(state))
                    views.setTextColor(
                        R.id.tv_dato,
                        context.getColor(if (state.stale) R.color.cepm_amber_glow else R.color.widget_muted)
                    )
                }
            }

            // Botón refresh ↻
            val refresh = Intent(context, BalanceWidgetProvider::class.java)
                .setAction(ACTION_REFRESH)
                .putExtra(EXTRA_WIDGET_ID, widgetId)
            val refreshPi = PendingIntent.getBroadcast(
                context, widgetId * 10 + 1, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_refresh, refreshPi)

            // Tocar el cuerpo: si no hay medidor abre configuración; si hay, abre la página CEPM.
            val bodyPi: PendingIntent
            if (state.meterId.isEmpty()) {
                val config = Intent(context, MainActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                bodyPi = PendingIntent.getActivity(
                    context, widgetId * 10 + 2, config,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                val open = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(CepmFetcher.buildPageUrl(state.meterId))
                )
                bodyPi = PendingIntent.getActivity(
                    context, widgetId * 10 + 2, open,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            views.setOnClickPendingIntent(R.id.root, bodyPi)

            manager.updateAppWidget(widgetId, views)
        }

        private fun resolveWidthDp(context: Context, options: Bundle?): Int {
            if (options == null) return 250
            val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            var width = options.getInt(
                if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
                250
            )
            if (width <= 0) {
                width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            }
            return width
        }

        private fun resolveHeightDp(context: Context, options: Bundle?): Int {
            if (options == null) return 180
            val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            var height = options.getInt(
                if (landscape) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
                else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
                120
            )
            if (height <= 0) {
                height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
            }
            return height
        }

        private fun pickVariantForSize(width: Int, height: Int, style2x2: String): Variant {
            if (width < 120) return Variant.MINI
            if (height < 130) {
                return if (width < 220) Variant.HORIZONTAL_COMPACT else Variant.HORIZONTAL
            }
            if (width >= 250 && height >= 175) return Variant.EXPANDED
            return if (WidgetState.STYLE_RADIAL == style2x2) Variant.RADIAL else Variant.STANDARD
        }

        private fun layoutFor(variant: Variant): Int {
            return when (variant) {
                Variant.MINI -> R.layout.widget_mini
                Variant.HORIZONTAL_COMPACT, Variant.HORIZONTAL -> R.layout.widget_horizontal
                Variant.STANDARD -> R.layout.widget_standard
                Variant.RADIAL -> R.layout.widget_radial
                Variant.EXPANDED -> R.layout.widget_expanded
            }
        }

        private fun formatCorteNumeric(state: WidgetState): String {
            if (state.meterId.isEmpty()) return "Sin configurar"
            val numeric = state.corteShortNumeric()
            return if (numeric.isEmpty()) "--" else numeric
        }

        private fun formatCorteFull(state: WidgetState): String {
            if (state.meterId.isEmpty()) return "Toca para configurar medidor"
            if (state.corteFull.isEmpty()) return "Corte aprox. --"
            return "Corte aprox. " + state.corteFull
        }

        private fun formatLectura(state: WidgetState): String {
            if (state.lectura.isEmpty()) return "Lectura: --"
            return "Lectura: " + state.lectura + " kWh"
        }

        private fun formatDato(state: WidgetState): String {
            if (state.datoShort.isEmpty()) return "Dato: --"
            if (state.stale) return "⚠ Dato sin cambios: " + state.datoShort
            return "Dato: " + state.datoShort
        }

        private fun formatStatus(state: WidgetState, includeDatoShort: Boolean): String {
            if (state.error.isNotEmpty()) return "⚠ " + state.error
            if (state.meterId.isEmpty()) return "Configura tu medidor"
            var base = if (state.actualizadoShort.isEmpty()) "Toca ↻ para consultar"
            else "Actualizado " + state.actualizadoShort
            if (includeDatoShort && state.datoShort.isNotEmpty()) {
                base += " · Dato " + state.datoShort
            }
            return if (state.stale) "⚠ $base" else base
        }
    }
}
