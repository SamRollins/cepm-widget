package com.cepm.balance;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

final class WidgetPrefs {
    private static final String PREFS = "cepm_widget_v2";
    private static final String KEY_INCLUDE_BETA = "include_beta";
    private static final long STALE_AFTER_MS = 24L * 60L * 60L * 1000L;
    private static final int MAX_HISTORY = 10;

    private WidgetPrefs() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String k(int widgetId, String suffix) {
        return "w_" + widgetId + "_" + suffix;
    }

    static boolean isIncludeBeta(Context context) {
        return prefs(context).getBoolean(KEY_INCLUDE_BETA, false);
    }

    static void setIncludeBeta(Context context, boolean include) {
        prefs(context).edit().putBoolean(KEY_INCLUDE_BETA, include).apply();
    }

    static void saveConfig(Context context, int widgetId, String meterId, String style2x2) {
        String cleanMeter = meterId == null ? "" : meterId.trim().toUpperCase();
        String existingMeter = prefs(context).getString(k(widgetId, "meter"), "");
        SharedPreferences.Editor editor = prefs(context).edit()
                .putString(k(widgetId, "meter"), cleanMeter)
                .putString(k(widgetId, "style"), WidgetState.STYLE_RADIAL.equals(style2x2)
                        ? WidgetState.STYLE_RADIAL : WidgetState.STYLE_BAR);
        if (!cleanMeter.equalsIgnoreCase(existingMeter)) {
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
                    .remove(k(widgetId, "history"));
        }
        editor.apply();
    }

    static String getMeterId(Context context, int widgetId) {
        return prefs(context).getString(k(widgetId, "meter"), "");
    }

    static String getStyle2x2(Context context, int widgetId) {
        return prefs(context).getString(k(widgetId, "style"), WidgetState.STYLE_BAR);
    }

    static void saveResult(
            Context context,
            int widgetId,
            CepmFetcher.FetchResult result,
            String nowShort) {
        SharedPreferences p = prefs(context);
        long nowMs = System.currentTimeMillis();
        String signature = result.balance + "|" + result.lectura + "|" + result.datoShort;
        String prevSignature = p.getString(k(widgetId, "last_signature"), "");
        long lastChangedMs = p.getLong(k(widgetId, "last_changed_ms"), 0L);
        if (!signature.equals(prevSignature) || lastChangedMs == 0L) {
            lastChangedMs = nowMs;
        }

        List<Float> history = loadHistory(p, widgetId);
        Float parsedBalance = parseNumber(result.balance);
        if (parsedBalance != null && (history.isEmpty() || !signature.equals(prevSignature))) {
            history.add(parsedBalance);
            while (history.size() > MAX_HISTORY) {
                history.remove(0);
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
                .apply();
    }

    static void saveError(Context context, int widgetId, String error) {
        prefs(context).edit()
                .putString(k(widgetId, "error"), error == null ? "Error de lectura" : error)
                .apply();
    }

    static WidgetState load(Context context, int widgetId) {
        SharedPreferences p = prefs(context);
        long lastChangedMs = p.getLong(k(widgetId, "last_changed_ms"), 0L);
        boolean hasData = !p.getString(k(widgetId, "balance"), "").isEmpty();
        boolean stale = hasData && lastChangedMs > 0L
                && (System.currentTimeMillis() - lastChangedMs) > STALE_AFTER_MS;

        return new WidgetState(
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
                loadHistory(p, widgetId));
    }

    static void delete(Context context, int widgetId) {
        SharedPreferences.Editor editor = prefs(context).edit();
        String prefix = "w_" + widgetId + "_";
        for (String key : prefs(context).getAll().keySet()) {
            if (key.startsWith(prefix)) {
                editor.remove(key);
            }
        }
        editor.apply();
    }

    private static List<Float> loadHistory(SharedPreferences p, int widgetId) {
        List<Float> list = new ArrayList<>();
        String raw = p.getString(k(widgetId, "history"), "");
        if (raw == null || raw.isEmpty()) {
            return list;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                list.add((float) array.getDouble(i));
            }
        } catch (Exception ignored) {
            // Ignora historial corrupto.
        }
        return list;
    }

    private static String encodeHistory(List<Float> history) {
        JSONArray array = new JSONArray();
        for (Float value : history) {
            try {
                array.put(value.doubleValue());
            } catch (Exception ignored) {
                // Ignora NaN/Infinity.
            }
        }
        return array.toString();
    }

    private static Float parseNumber(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.replace(",", "").replaceAll("[^0-9.-]", "").trim();
        if (normalized.isEmpty()) {
            return null;
        }
        try {
            return Float.parseFloat(normalized);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
