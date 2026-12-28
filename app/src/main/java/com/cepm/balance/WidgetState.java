package com.cepm.balance;

import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

final class WidgetState {
    static final String STYLE_BAR = "bar";
    static final String STYLE_RADIAL = "radial";
    static final float WINDOW_DAYS = 10f;

    final String meterId;
    final String style2x2;
    final String balance;
    final String lectura;
    final String corteFull;
    final String corteShort;
    final long corteEpochMs;
    final String datoShort;
    final String actualizadoShort;
    final String error;
    final boolean stale;
    final List<Float> history;

    WidgetState(
            String meterId,
            String style2x2,
            String balance,
            String lectura,
            String corteFull,
            String corteShort,
            long corteEpochMs,
            String datoShort,
            String actualizadoShort,
            String error,
            boolean stale,
            List<Float> history) {
        this.meterId = meterId == null ? "" : meterId.trim();
        this.style2x2 = STYLE_RADIAL.equals(style2x2) ? STYLE_RADIAL : STYLE_BAR;
        this.balance = balance == null ? "" : balance.trim();
        this.lectura = lectura == null ? "" : lectura.trim();
        this.corteFull = corteFull == null ? "" : corteFull.trim();
        this.corteShort = corteShort == null ? "" : corteShort.trim();
        this.corteEpochMs = corteEpochMs;
        this.datoShort = datoShort == null ? "" : datoShort.trim();
        this.actualizadoShort = actualizadoShort == null ? "" : actualizadoShort.trim();
        this.error = error == null ? "" : error.trim();
        this.stale = stale;
        this.history = history == null ? Collections.emptyList() : history;
    }

    boolean hasBalance() {
        return !balance.isEmpty();
    }

    boolean hasAlert() {
        return !error.isEmpty() || stale;
    }

    boolean hasCorteDate() {
        return corteEpochMs > 0L;
    }

    double daysRemaining() {
        if (corteEpochMs <= 0L) {
            return -1d;
        }
        long diffMs = corteEpochMs - System.currentTimeMillis();
        return diffMs / 86_400_000d;
    }

    float progress() {
        double days = daysRemaining();
        if (days < 0d) {
            return 0f;
        }
        return clamp((float) (days / WINDOW_DAYS), 0f, 1f);
    }

    boolean hasSurplus() {
        return daysRemaining() > WINDOW_DAYS;
    }

    double parseBalanceValue() {
        if (balance.isEmpty()) {
            return -1d;
        }
        String normalized = balance.replace(",", "").replaceAll("[^0-9.-]", "").trim();
        if (normalized.isEmpty()) {
            return -1d;
        }
        try {
            return Double.parseDouble(normalized);
        } catch (NumberFormatException e) {
            return -1d;
        }
    }

    String daysHeroNumber() {
        double days = daysRemaining();
        if (days < 0d) {
            return "--";
        }
        if (days < 1d) {
            long hours = Math.max(0L, Math.round(days * 24d));
            return "<" + Math.max(1L, hours);
        }
        return "~" + Math.round(days);
    }

    String daysHeroUnit() {
        double days = daysRemaining();
        if (days < 0d) {
            return "días";
        }
        if (days < 1d) {
            return "h";
        }
        return Math.round(days) == 1L ? "día" : "días";
    }

    String kwhBadgeLabel() {
        return hasBalance() ? balance + " kWh" : (meterId.isEmpty() ? "Configurar" : "-- kWh");
    }

    String corteShortNumeric() {
        if (corteEpochMs <= 0L) {
            return "";
        }
        Calendar cal = Calendar.getInstance(TimeZone.getDefault());
        cal.setTimeInMillis(corteEpochMs);
        int day = cal.get(Calendar.DAY_OF_MONTH);
        int month = cal.get(Calendar.MONTH) + 1;
        int year = cal.get(Calendar.YEAR) % 100;
        return String.format(Locale.ROOT, "%d/%02d/%02d", day, month, year);
    }

    String daysLabelLong() {
        double days = daysRemaining();
        if (days < 0d) {
            return hasBalance() ? "Sin estimación" : "Sin datos";
        }
        if (days > WINDOW_DAYS) {
            return "10+ días";
        }
        if (days < 1d) {
            long hours = Math.max(0L, Math.round(days * 24d));
            return hours + " h";
        }
        return String.format(Locale.ROOT, "~%d días", Math.round(days));
    }

    String daysLabelCompact() {
        double days = daysRemaining();
        if (days < 0d) {
            return "--";
        }
        if (days > WINDOW_DAYS) {
            return "10+ d";
        }
        if (days < 1d) {
            long hours = Math.max(0L, Math.round(days * 24d));
            return hours + " h";
        }
        return "~" + Math.round(days) + " d";
    }

    String miniPillLabel() {
        double days = daysRemaining();
        if (days < 0d) {
            return hasBalance() ? "Sin corte" : "Configurar";
        }
        if (days > WINDOW_DAYS) {
            return String.format(Locale.ROOT, "~%d días", Math.round(days));
        }
        if (days < 1d) {
            long hours = Math.max(0L, Math.round(days * 24d));
            return "< " + Math.max(1L, hours) + " h";
        }
        return String.format(Locale.ROOT, "~%d días", Math.round(days));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
