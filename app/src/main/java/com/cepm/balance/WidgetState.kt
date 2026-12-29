package com.cepm.balance

import java.util.Calendar
import java.util.Collections
import java.util.Locale
import java.util.TimeZone

class WidgetState(
    meterId: String?,
    style2x2: String?,
    balance: String?,
    lectura: String?,
    corteFull: String?,
    corteShort: String?,
    val corteEpochMs: Long,
    datoShort: String?,
    actualizadoShort: String?,
    error: String?,
    val stale: Boolean,
    history: List<Float>?
) {
    val meterId: String = meterId?.trim() ?: ""
    val style2x2: String = if (STYLE_RADIAL == style2x2) STYLE_RADIAL else STYLE_BAR
    val balance: String = balance?.trim() ?: ""
    val lectura: String = lectura?.trim() ?: ""
    val corteFull: String = corteFull?.trim() ?: ""
    val corteShort: String = corteShort?.trim() ?: ""
    val datoShort: String = datoShort?.trim() ?: ""
    val actualizadoShort: String = actualizadoShort?.trim() ?: ""
    val error: String = error?.trim() ?: ""
    val history: List<Float> = history ?: Collections.emptyList()

    fun hasBalance(): Boolean = balance.isNotEmpty()

    fun hasAlert(): Boolean = error.isNotEmpty() || stale

    fun hasCorteDate(): Boolean = corteEpochMs > 0L

    fun daysRemaining(): Double {
        if (corteEpochMs <= 0L) return -1.0
        val diffMs = corteEpochMs - System.currentTimeMillis()
        return diffMs / 86_400_000.0
    }

    fun progress(): Float {
        val days = daysRemaining()
        if (days < 0.0) return 0f
        return clamp((days / WINDOW_DAYS).toFloat(), 0f, 1f)
    }

    fun hasSurplus(): Boolean = daysRemaining() > WINDOW_DAYS

    fun parseBalanceValue(): Double {
        if (balance.isEmpty()) return -1.0
        val normalized = balance.replace(",", "").replace(Regex("[^0-9.-]"), "").trim()
        if (normalized.isEmpty()) return -1.0
        return try {
            normalized.toDouble()
        } catch (e: NumberFormatException) {
            -1.0
        }
    }

    fun daysHeroNumber(): String {
        val days = daysRemaining()
        if (days < 0.0) return "--"
        if (days < 1.0) {
            val hours = Math.max(0L, Math.round(days * 24.0))
            return "<" + Math.max(1L, hours)
        }
        return "~" + Math.round(days)
    }

    fun daysHeroUnit(): String {
        val days = daysRemaining()
        if (days < 0.0) return "días"
        if (days < 1.0) return "h"
        return if (Math.round(days) == 1L) "día" else "días"
    }

    fun kwhBadgeLabel(): String {
        return if (hasBalance()) "$balance kWh" else if (meterId.isEmpty()) "Configurar" else "-- kWh"
    }

    fun corteShortNumeric(): String {
        if (corteEpochMs <= 0L) return ""
        val cal = Calendar.getInstance(TimeZone.getDefault())
        cal.timeInMillis = corteEpochMs
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH) + 1
        val year = cal.get(Calendar.YEAR) % 100
        return String.format(Locale.ROOT, "%d/%02d/%02d", day, month, year)
    }

    fun daysLabelLong(): String {
        val days = daysRemaining()
        if (days < 0.0) return if (hasBalance()) "Sin estimación" else "Sin datos"
        if (days > WINDOW_DAYS) return "10+ días"
        if (days < 1.0) {
            val hours = Math.max(0L, Math.round(days * 24.0))
            return "$hours h"
        }
        return String.format(Locale.ROOT, "~%d días", Math.round(days))
    }

    fun daysLabelCompact(): String {
        val days = daysRemaining()
        if (days < 0.0) return "--"
        if (days > WINDOW_DAYS) return "10+ d"
        if (days < 1.0) {
            val hours = Math.max(0L, Math.round(days * 24.0))
            return "$hours h"
        }
        return "~${Math.round(days)} d"
    }

    fun miniPillLabel(): String {
        val days = daysRemaining()
        if (days < 0.0) return if (hasBalance()) "Sin corte" else "Configurar"
        if (days > WINDOW_DAYS) {
            return String.format(Locale.ROOT, "~%d días", Math.round(days))
        }
        if (days < 1.0) {
            val hours = Math.max(0L, Math.round(days * 24.0))
            return "< ${Math.max(1L, hours)} h"
        }
        return String.format(Locale.ROOT, "~%d días", Math.round(days))
    }

    companion object {
        const val STYLE_BAR = "bar"
        const val STYLE_RADIAL = "radial"
        const val WINDOW_DAYS = 10f

        private fun clamp(value: Float, min: Float, max: Float): Float {
            return Math.max(min, Math.min(max, value))
        }
    }
}
