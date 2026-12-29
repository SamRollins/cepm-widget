package com.cepm.balance

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

object WidgetPrefs {
    private const val PREFS = "cepm_widget_v2"
    private const val KEY_INCLUDE_BETA = "include_beta"
    private const val STALE_AFTER_MS = 24L * 60L * 60L * 1000L
    private const val MAX_HISTORY = 10

    private fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    private fun k(widgetId: Int, suffix: String): String = "w_${widgetId}_$suffix"

    fun isIncludeBeta(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_INCLUDE_BETA, false)
    }

    fun setIncludeBeta(context: Context, include: Boolean) {
        prefs(context).edit().putBoolean(KEY_INCLUDE_BETA, include).apply()
    }

    fun saveConfig(context: Context, widgetId: Int, meterId: String?, style2x2: String?) {
        val cleanMeter = meterId?.trim()?.uppercase() ?: ""
        val existingMeter = prefs(context).getString(k(widgetId, "meter"), "") ?: ""
        val editor = prefs(context).edit()
            .putString(k(widgetId, "meter"), cleanMeter)
            .putString(
                k(widgetId, "style"),
                if (WidgetState.STYLE_RADIAL == style2x2) WidgetState.STYLE_RADIAL
                else WidgetState.STYLE_BAR
            )
        if (!cleanMeter.equals(existingMeter, ignoreCase = true)) {
            editor.remove(k(widgetId, "balance"))
                .remove(k(widgetId, "lectura"))
                .remove(k(widgetId, "corte_full"))
                .remove(k(widgetId, "corte_short"))
                .remove(k(widgetId, "corte_epoch"))
                .remove(k(widgetId, "dato_short"))
                .remove(k(widgetId, "act_short"))
                .remove(k(widgetId, "error"))
                .remove(k(widgetId, "last_changed_ms"))
                .remove(k(widgetId, "last_signature"))
                .remove(k(widgetId, "history"))
        }
        editor.apply()
    }

    fun getMeterId(context: Context, widgetId: Int): String {
        return prefs(context).getString(k(widgetId, "meter"), "") ?: ""
    }

    fun getStyle2x2(context: Context, widgetId: Int): String {
        return prefs(context).getString(k(widgetId, "style"), WidgetState.STYLE_BAR) ?: WidgetState.STYLE_BAR
    }

    fun saveResult(
        context: Context,
        widgetId: Int,
        result: CepmFetcher.FetchResult,
        nowShort: String
    ) {
        val p = prefs(context)
        val nowMs = System.currentTimeMillis()
        val signature = result.balance + "|" + result.lectura + "|" + result.datoShort
        val prevSignature = p.getString(k(widgetId, "last_signature"), "") ?: ""
        var lastChangedMs = p.getLong(k(widgetId, "last_changed_ms"), 0L)
        if (signature != prevSignature || lastChangedMs == 0L) {
            lastChangedMs = nowMs
        }

        val history = loadHistory(p, widgetId)
        val parsedBalance = parseNumber(result.balance)
        if (parsedBalance != null && (history.isEmpty() || signature != prevSignature)) {
            history.add(parsedBalance)
            while (history.size > MAX_HISTORY) {
                history.removeAt(0)
            }
        }

        p.edit()
            .putString(k(widgetId, "balance"), result.balance)
            .putString(k(widgetId, "lectura"), result.lectura)
            .putString(k(widgetId, "corte_full"), result.corteFull)
            .putString(k(widgetId, "corte_short"), result.corteShort)
            .putLong(k(widgetId, "corte_epoch"), result.corteEpochMs)
            .putString(k(widgetId, "dato_short"), result.datoShort)
            .putString(k(widgetId, "act_short"), nowShort)
            .putString(k(widgetId, "error"), "")
            .putString(k(widgetId, "last_signature"), signature)
            .putLong(k(widgetId, "last_changed_ms"), lastChangedMs)
            .putString(k(widgetId, "history"), encodeHistory(history))
            .apply()
    }

    fun saveError(context: Context, widgetId: Int, error: String?) {
        prefs(context).edit()
            .putString(k(widgetId, "error"), error ?: "Error de lectura")
            .apply()
    }

    fun load(context: Context, widgetId: Int): WidgetState {
        val p = prefs(context)
        val lastChangedMs = p.getLong(k(widgetId, "last_changed_ms"), 0L)
        val hasData = !(p.getString(k(widgetId, "balance"), "") ?: "").isEmpty()
        val stale = hasData && lastChangedMs > 0L &&
            (System.currentTimeMillis() - lastChangedMs) > STALE_AFTER_MS

        return WidgetState(
            p.getString(k(widgetId, "meter"), ""),
            p.getString(k(widgetId, "style"), WidgetState.STYLE_BAR),
            p.getString(k(widgetId, "balance"), ""),
            p.getString(k(widgetId, "lectura"), ""),
            p.getString(k(widgetId, "corte_full"), ""),
            p.getString(k(widgetId, "corte_short"), ""),
            p.getLong(k(widgetId, "corte_epoch"), 0L),
            p.getString(k(widgetId, "dato_short"), ""),
            p.getString(k(widgetId, "act_short"), ""),
            p.getString(k(widgetId, "error"), ""),
            stale,
            loadHistory(p, widgetId)
        )
    }

    fun delete(context: Context, widgetId: Int) {
        val editor = prefs(context).edit()
        val prefix = "w_${widgetId}_"
        for (key in prefs(context).all.keys) {
            if (key.startsWith(prefix)) {
                editor.remove(key)
            }
        }
        editor.apply()
    }

    private fun loadHistory(p: SharedPreferences, widgetId: Int): MutableList<Float> {
        val list = ArrayList<Float>()
        val raw = p.getString(k(widgetId, "history"), "")
        if (raw == null || raw.isEmpty()) {
            return list
        }
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                list.add(array.getDouble(i).toFloat())
            }
        } catch (ignored: Exception) {
            // Ignora historial corrupto.
        }
        return list
    }

    private fun encodeHistory(history: List<Float>): String {
        val array = JSONArray()
        for (value in history) {
            try {
                array.put(value.toDouble())
            } catch (ignored: Exception) {
                // Ignora NaN/Infinity.
            }
        }
        return array.toString()
    }

    private fun parseNumber(raw: String?): Float? {
        if (raw == null) return null
        val normalized = raw.replace(",", "").replace(Regex("[^0-9.-]"), "").trim()
        if (normalized.isEmpty()) return null
        return try {
            normalized.toFloat()
        } catch (e: NumberFormatException) {
            null
        }
    }
}
