package com.cepm.balance;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

public class BalanceWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_REFRESH = "com.cepm.balance.ACTION_REFRESH";
    private static final String EXTRA_WIDGET_ID = "com.cepm.balance.EXTRA_WIDGET_ID";

    private enum Variant {
        MINI,               // 1x1
        HORIZONTAL_COMPACT, // 1x2
        HORIZONTAL,         // 1x3+ (o 2 filas en horizontal)
        STANDARD,           // 2x2 Barra
        RADIAL,             // 2x2 Anillo
        EXPANDED            // 4x2+ Dashboard
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) {
            renderWidget(context, manager, id);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(
            Context context,
            AppWidgetManager manager,
            int appWidgetId,
            Bundle newOptions) {
        renderWidget(context, manager, appWidgetId);
    }

    @Override
    public void onDeleted(Context context, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            WidgetPrefs.delete(context, id);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (!ACTION_REFRESH.equals(action)
                && !AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(action)) {
            return;
        }
        final int targetId = intent.getIntExtra(
                EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        final PendingResult pending = goAsync();
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                if (targetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    refreshSingle(app, targetId);
                } else {
                    refreshAll(app);
                }
            } finally {
                pending.finish();
            }
        }, "cepm-balance-refresh").start();
    }

    static void refreshSingleAsync(Context context, int widgetId) {
        final Context app = context.getApplicationContext();
        new Thread(() -> refreshSingle(app, widgetId), "cepm-balance-init").start();
    }

    private static void refreshAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(
                new ComponentName(context, BalanceWidgetProvider.class));
        for (int id : ids) {
            refreshSingle(context, id);
        }
    }

    private static void refreshSingle(Context context, int widgetId) {
        String meterId = WidgetPrefs.getMeterId(context, widgetId);
        if (meterId.isEmpty()) {
            renderWidget(context, AppWidgetManager.getInstance(context), widgetId);
            return;
        }

        try {
            CepmFetcher.FetchResult result = CepmFetcher.fetch(meterId);
            WidgetPrefs.saveResult(context, widgetId, result, CepmFetcher.formatNowEs());
        } catch (Exception e) {
            String msg = e.getMessage();
            if (msg != null && msg.contains("No se encontró el balance")) {
                WidgetPrefs.saveError(context, widgetId, "No se encontró el balance.");
            } else {
                WidgetPrefs.saveError(context, widgetId, "Sin conexión · último dato");
            }
        }

        renderWidget(context, AppWidgetManager.getInstance(context), widgetId);
    }

    static void renderWidget(Context context, AppWidgetManager manager, int widgetId) {
        WidgetState state = WidgetPrefs.load(context, widgetId);
        Bundle options = manager.getAppWidgetOptions(widgetId);
        int widthDp = resolveWidthDp(context, options);
        int heightDp = resolveHeightDp(context, options);
        Variant variant = pickVariantForSize(widthDp, heightDp, state.style2x2);
        RemoteViews views = new RemoteViews(context.getPackageName(), layoutFor(variant));

        float density = Math.max(2f, context.getResources().getDisplayMetrics().density);

        boolean alert = state.hasAlert();
        views.setInt(R.id.root, "setBackgroundResource",
                alert ? R.drawable.widget_bg_alert : R.drawable.widget_bg);

        // Hero principal: días restantes (con glow amarillo cuando supera 10 días)
        boolean surplus = state.hasSurplus();
        String heroNum = state.daysHeroNumber();
        String heroUnit = state.daysHeroUnit();
        views.setTextViewText(R.id.tv_hero_value, heroNum);
        views.setTextViewText(R.id.tv_hero_unit, heroUnit);
        views.setTextViewText(R.id.tv_hero_value_glow, heroNum);
        views.setTextViewText(R.id.tv_hero_unit_glow, heroUnit);
        views.setViewVisibility(R.id.hero_normal, surplus ? View.GONE : View.VISIBLE);
        views.setViewVisibility(R.id.hero_glow, surplus ? View.VISIBLE : View.GONE);

        // Medidor (oculto en Mini 1x1)
        if (variant != Variant.MINI) {
            String meterText = state.meterId.isEmpty()
                    ? "Toca para configurar"
                    : "Med. " + state.meterId;
            views.setTextViewText(R.id.tv_meter, meterText);
        }

        // Badge kWh y datos secundarios
        switch (variant) {
            case MINI:
                // 1x1: solo días promedio y botón de actualizar.
                break;

            case HORIZONTAL_COMPACT:
                // 1x2: CEPM · Balance, medidor, recargar, días aproximados y badge kWh.
                views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel());
                views.setInt(R.id.badge_container, "setBackgroundResource",
                        alert ? R.drawable.badge_warn_bg : R.drawable.badge_ok_bg);
                views.setTextColor(R.id.tv_kwh_badge, context.getColor(
                        alert ? R.color.widget_badge_warn_text : R.color.widget_badge_ok_text));
                views.setViewVisibility(R.id.ll_corte_row, View.GONE);
                views.setViewVisibility(R.id.tv_status, View.GONE);
                break;

            case HORIZONTAL:
                // 1x3+: incluye fecha de corte en formato corto (ej. 5/01/27).
                views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel());
                views.setInt(R.id.badge_container, "setBackgroundResource",
                        alert ? R.drawable.badge_warn_bg : R.drawable.badge_ok_bg);
                views.setTextColor(R.id.tv_kwh_badge, context.getColor(
                        alert ? R.color.widget_badge_warn_text : R.color.widget_badge_ok_text));
                views.setViewVisibility(R.id.ll_corte_row, View.VISIBLE);
                views.setTextViewText(R.id.tv_corte, formatCorteNumeric(state));
                views.setViewVisibility(R.id.tv_status, View.VISIBLE);
                views.setTextViewText(R.id.tv_status, formatStatus(state, false));
                views.setTextColor(R.id.tv_status, context.getColor(
                        alert ? R.color.cepm_amber_glow : R.color.widget_muted));
                break;

            case STANDARD: {
                int barTargetW = Math.round((widthDp - 28f) * density);
                views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel());
                views.setImageViewBitmap(R.id.iv_bar,
                        WidgetDrawables.renderSegmentedBar(
                                state.progress(), surplus, alert, barTargetW));
                views.setTextViewText(R.id.tv_corte, formatCorteFull(state));
                views.setTextViewText(R.id.tv_lectura, formatLectura(state));
                views.setTextViewText(R.id.tv_status, formatStatus(state, true));
                views.setTextColor(R.id.tv_status, context.getColor(
                        alert ? R.color.cepm_amber_glow : R.color.widget_muted));
                break;
            }

            case RADIAL:
                views.setImageViewBitmap(R.id.iv_ring,
                        WidgetDrawables.renderRadialRing(state.progress(), surplus, alert));
                views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel());
                views.setTextViewText(R.id.tv_corte, formatCorteFull(state));
                views.setTextViewText(R.id.tv_status, formatStatus(state, true));
                views.setTextColor(R.id.tv_status, context.getColor(
                        alert ? R.color.cepm_amber_glow : R.color.widget_muted));
                break;

            case EXPANDED: {
                float usableW = Math.max(180f, widthDp - 44f);
                int barTargetW = Math.round(usableW * (1.05f / 2.05f) * density);
                float chartAreaW = usableW * (1f / 2.05f);
                float chartAreaH = Math.max(84f, heightDp - 102f);
                float chartAspect = chartAreaH / chartAreaW;
                int chartTargetW = Math.max(560, Math.min(1080, Math.round(chartAreaW * density)));
                int chartTargetH = Math.max(240, Math.min(680, Math.round(chartTargetW * chartAspect)));

                views.setTextViewText(R.id.tv_kwh_badge, state.kwhBadgeLabel());
                views.setImageViewBitmap(R.id.iv_bar,
                        WidgetDrawables.renderSegmentedBar(
                                state.progress(), surplus, alert, barTargetW));
                views.setTextViewText(R.id.tv_corte, formatCorteFull(state));
                views.setTextViewText(R.id.tv_status, formatStatus(state, false));
                views.setTextColor(R.id.tv_status, context.getColor(
                        alert ? R.color.cepm_amber_glow : R.color.widget_muted));
                views.setImageViewBitmap(R.id.iv_chart,
                        WidgetDrawables.renderTenDayChart(
                                state.parseBalanceValue(),
                                CepmFetcher.formatTodayShortEs(),
                                state.corteShort,
                                state.daysRemaining(),
                                chartTargetW,
                                chartTargetH));
                views.setTextViewText(R.id.tv_lectura, formatLectura(state));
                views.setTextViewText(R.id.tv_dato, formatDato(state));
                views.setTextColor(R.id.tv_dato, context.getColor(
                        state.stale ? R.color.cepm_amber_glow : R.color.widget_muted));
                break;
            }
        }

        // Botón refresh ↻
        Intent refresh = new Intent(context, BalanceWidgetProvider.class)
                .setAction(ACTION_REFRESH)
                .putExtra(EXTRA_WIDGET_ID, widgetId);
        PendingIntent refreshPi = PendingIntent.getBroadcast(
                context, widgetId * 10 + 1, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.btn_refresh, refreshPi);

        // Tocar el cuerpo: si no hay medidor abre configuración; si hay, abre la página CEPM.
        PendingIntent bodyPi;
        if (state.meterId.isEmpty()) {
            Intent config = new Intent(context, MainActivity.class)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            bodyPi = PendingIntent.getActivity(
                    context, widgetId * 10 + 2, config,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            Intent open = new Intent(Intent.ACTION_VIEW,
                    Uri.parse(CepmFetcher.buildPageUrl(state.meterId)));
            bodyPi = PendingIntent.getActivity(
                    context, widgetId * 10 + 2, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        views.setOnClickPendingIntent(R.id.root, bodyPi);

        manager.updateAppWidget(widgetId, views);
    }

    private static int resolveWidthDp(Context context, Bundle options) {
        if (options == null) {
            return 250;
        }
        boolean landscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        int width = options.getInt(landscape
                ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH
                : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
        if (width <= 0) {
            width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250);
        }
        return width;
    }

    private static int resolveHeightDp(Context context, Bundle options) {
        if (options == null) {
            return 180;
        }
        boolean landscape = context.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        int height = options.getInt(landscape
                ? AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
                : AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120);
        if (height <= 0) {
            height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120);
        }
        return height;
    }

    private static Variant pickVariantForSize(int width, int height, String style2x2) {
        if (width < 120) {
            return Variant.MINI;
        }
        if (height < 130) {
            // 1 fila (o 2 filas en horizontal).
            if (width < 220) {
                return Variant.HORIZONTAL_COMPACT;
            }
            return Variant.HORIZONTAL;
        }
        if (width >= 250 && height >= 175) {
            return Variant.EXPANDED;
        }
        return WidgetState.STYLE_RADIAL.equals(style2x2)
                ? Variant.RADIAL
                : Variant.STANDARD;
    }

    private static int layoutFor(Variant variant) {
        switch (variant) {
            case MINI:
                return R.layout.widget_mini;
            case HORIZONTAL_COMPACT:
            case HORIZONTAL:
                return R.layout.widget_horizontal;
            case STANDARD:
                return R.layout.widget_standard;
            case RADIAL:
                return R.layout.widget_radial;
            case EXPANDED:
            default:
                return R.layout.widget_expanded;
        }
    }

    private static String formatCorteNumeric(WidgetState state) {
        if (state.meterId.isEmpty()) {
            return "Sin configurar";
        }
        String numeric = state.corteShortNumeric();
        return numeric.isEmpty() ? "--" : numeric;
    }

    private static String formatCorteFull(WidgetState state) {
        if (state.meterId.isEmpty()) {
            return "Toca para configurar medidor";
        }
        if (state.corteFull.isEmpty()) {
            return "Corte aprox. --";
        }
        return "Corte aprox. " + state.corteFull;
    }

    private static String formatLectura(WidgetState state) {
        if (state.lectura.isEmpty()) {
            return "Lectura: --";
        }
        return "Lectura: " + state.lectura + " kWh";
    }

    private static String formatDato(WidgetState state) {
        if (state.datoShort.isEmpty()) {
            return "Dato: --";
        }
        if (state.stale) {
            return "⚠ Dato sin cambios: " + state.datoShort;
        }
        return "Dato: " + state.datoShort;
    }

    private static String formatStatus(WidgetState state, boolean includeDatoShort) {
        if (!state.error.isEmpty()) {
            return "⚠ " + state.error;
        }
        if (state.meterId.isEmpty()) {
            return "Configura tu medidor";
        }
        String base = state.actualizadoShort.isEmpty()
                ? "Toca ↻ para consultar"
                : "Actualizado " + state.actualizadoShort;
        if (includeDatoShort && !state.datoShort.isEmpty()) {
            base += " · Dato " + state.datoShort;
        }
        if (state.stale) {
            return "⚠ " + base;
        }
        return base;
    }
}
