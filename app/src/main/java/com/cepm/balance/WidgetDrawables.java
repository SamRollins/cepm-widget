package com.cepm.balance;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Calendar;
import java.util.TimeZone;

final class WidgetDrawables {
    private static final int SKY_LIGHT = Color.parseColor("#A8E8F9");
    private static final int ROLLINS_BLUE = Color.parseColor("#00537A");
    private static final int ENERGY_ORANGE = Color.parseColor("#F5A201");
    private static final int AMBER_GLOW = Color.parseColor("#FFBA42");
    private static final int SUN_YELLOW = Color.parseColor("#FFD35B");

    private static final int SEGMENTS = 10;

    // Domingo=1 .. Sábado=7 (Calendar.DAY_OF_WEEK). Miércoles = X.
    private static final String[] DAY_INITIALS = {
            "", "D", "L", "M", "X", "J", "V", "S"
    };

    private WidgetDrawables() {}

    static Bitmap renderSegmentedBar(float progress, boolean surplus, boolean alert) {
        return renderSegmentedBar(progress, surplus, alert, 840);
    }

    static Bitmap renderSegmentedBar(float progress, boolean surplus, boolean alert, int targetWidth) {
        int width = Math.max(560, Math.min(1120, targetWidth));
        float s = width / 560f;
        int height = Math.round(64f * s);
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        float padX = 10f * s;
        float padY = 12f * s;
        float innerW = width - padX * 2f;
        float radius = 14f * s;

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        if (surplus || alert) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(8f * s);
            paint.setColor(alert ? Color.argb(65, 245, 162, 1) : Color.argb(55, 255, 211, 91));
            canvas.drawRoundRect(new RectF(padX, padY, width - padX, height - padY),
                    radius, radius, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(180, 6, 42, 61));
        canvas.drawRoundRect(new RectF(padX, padY, width - padX, height - padY),
                radius, radius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f * s);
        paint.setColor(alert ? ENERGY_ORANGE : Color.argb(140, 168, 232, 249));
        canvas.drawRoundRect(new RectF(padX, padY, width - padX, height - padY),
                radius, radius, paint);

        float gap = 5f * s;
        float innerPad = 6f * s;
        float usableW = innerW - innerPad * 2f - gap * (SEGMENTS - 1);
        float segW = usableW / SEGMENTS;
        float segTop = padY + innerPad;
        float segBottom = height - padY - innerPad;

        int filledCount = Math.round(progress * SEGMENTS);
        if (progress > 0f && filledCount == 0) {
            filledCount = 1;
        }
        if (surplus) {
            filledCount = SEGMENTS;
        }

        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < SEGMENTS; i++) {
            float left = padX + innerPad + i * (segW + gap);
            RectF rect = new RectF(left, segTop, left + segW, segBottom);
            if (i < filledCount) {
                float t = i / (float) (SEGMENTS - 1);
                paint.setColor(gradientColor(t));
            } else {
                paint.setColor(Color.argb(65, 168, 232, 249));
            }
            canvas.drawRoundRect(rect, 5f * s, 5f * s, paint);
        }

        return bitmap;
    }

    static Bitmap renderRadialRing(float progress, boolean surplus, boolean alert) {
        int size = 440;
        float s = size / 320f;
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        float stroke = 28f * s;
        float pad = 28f * s;
        RectF oval = new RectF(pad, pad, size - pad, size - pad);

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.BUTT);

        if (surplus || alert) {
            paint.setStrokeWidth(stroke + 14f * s);
            paint.setColor(alert ? Color.argb(55, 245, 162, 1) : Color.argb(45, 255, 211, 91));
            canvas.drawArc(oval, 0f, 360f, false, paint);
        }

        float gapDeg = 5.5f;
        float sweepDeg = (360f / SEGMENTS) - gapDeg;
        float startBase = -90f + (gapDeg / 2f);

        int filledCount = Math.round(progress * SEGMENTS);
        if (progress > 0f && filledCount == 0) {
            filledCount = 1;
        }
        if (surplus) {
            filledCount = SEGMENTS;
        }

        paint.setStrokeWidth(stroke);
        for (int i = 0; i < SEGMENTS; i++) {
            float startAngle = startBase + i * (360f / SEGMENTS);
            if (i < filledCount) {
                float t = i / (float) (SEGMENTS - 1);
                paint.setColor(radialGradientColor(t));
            } else {
                paint.setColor(Color.argb(55, 168, 232, 249));
            }
            canvas.drawArc(oval, startAngle, sweepDeg, false, paint);
        }

        return bitmap;
    }

    static Bitmap renderTenDayChart(
            double balanceKwh,
            String todayLabel,
            String corteShort,
            double daysRemaining,
            int targetWidth,
            int targetHeight) {
        int width = Math.max(560, Math.min(1080, targetWidth));
        int height = Math.max(240, Math.min(680, targetHeight));
        float sx = width / 560f;
        float sy = height / 216f;
        float s = Math.min(sx, sy);

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        float left = 14f * s;
        float right = width - 14f * s;
        float top = 40f * s;
        float bottom = height - 34f * s;
        float chartW = right - left;
        float chartH = bottom - top;

        Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridPaint.setColor(Color.argb(44, 168, 232, 249));
        gridPaint.setStrokeWidth(Math.max(1.5f, 1.5f * s));
        for (int i = 0; i <= 3; i++) {
            float y = top + (chartH * i / 3f);
            canvas.drawLine(left, y, right, y, gridPaint);
        }

        // Eje horizontal base.
        gridPaint.setColor(Color.argb(120, 168, 232, 249));
        canvas.drawLine(left, bottom, right, bottom, gridPaint);

        // Geometría: 10 barras descendentes + separador vertical + barra amarilla final (corte).
        float gap = 10f * s;
        float sepGap = 22f * s;
        int totalCols = SEGMENTS + 1;
        float colW = (chartW - gap * (SEGMENTS - 1) - sepGap) / totalCols;

        // Cálculo de consumo diario promedio según fecha final (corte) y balance actual.
        double effectiveBalance = balanceKwh > 0d ? balanceKwh : 10d;
        double effectiveDays = daysRemaining > 0.25d ? daysRemaining : 10d;
        double dailyRate = effectiveBalance / effectiveDays;

        Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
        labelPaint.setTextSize(14f * s);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        Calendar cal = Calendar.getInstance(TimeZone.getDefault());

        float firstCenterX = left + colW / 2f;
        float firstBarTop = top;

        for (int i = 0; i < SEGMENTS; i++) {
            double remaining = Math.max(0d, effectiveBalance - dailyRate * i);
            float ratio = (float) (remaining / effectiveBalance);
            // Altura mínima sutil si aún queda energía; 0 si ya pasó la fecha de corte.
            float barH = remaining > 0d ? Math.max(chartH * 0.08f, chartH * 0.94f * ratio) : chartH * 0.04f;
            float barLeft = left + i * (colW + gap);
            float barTop = bottom - barH;
            if (i == 0) {
                firstCenterX = barLeft + colW / 2f;
                firstBarTop = barTop;
            }

            RectF rect = new RectF(barLeft, barTop, barLeft + colW, bottom);
            // Gradiente: comienza en amarillo/ámbar (izquierda, Hoy) y termina en azul (derecha).
            float t = i / (float) (SEGMENTS - 1);
            barPaint.setColor(chartDescendingColor(t));
            canvas.drawRoundRect(rect, 5f * s, 5f * s, barPaint);

            String dayLabel = (i == 0)
                    ? "Hoy"
                    : DAY_INITIALS[cal.get(Calendar.DAY_OF_WEEK)] + cal.get(Calendar.DAY_OF_MONTH);
            labelPaint.setColor(i == 0 ? Color.parseColor("#FFFFFF") : Color.parseColor("#93C2D6"));
            canvas.drawText(dayLabel, barLeft + colW / 2f, height - 10f * s, labelPaint);

            cal.add(Calendar.DAY_OF_MONTH, 1);
        }

        // Separador vertical entre las 10 barras diarias y la barra amarilla final de corte.
        float sepX = left + SEGMENTS * colW + (SEGMENTS - 1) * gap + (sepGap / 2f);
        Paint sepPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sepPaint.setColor(Color.argb(145, 255, 186, 66));
        sepPaint.setStrokeWidth(Math.max(2f, 2f * s));
        sepPaint.setPathEffect(new DashPathEffect(new float[]{5f * s, 4f * s}, 0f));
        canvas.drawLine(sepX, top + 2f * s, sepX, bottom, sepPaint);

        // Barra amarilla final: representa cuándo se termina (lo más bajo posible).
        float estLeft = sepX + (sepGap / 2f);
        float estCenterX = estLeft + colW / 2f;
        float estH = chartH * 0.09f;
        float estTop = bottom - estH;
        RectF estRect = new RectF(estLeft, estTop, estLeft + colW, bottom);

        barPaint.setColor(SUN_YELLOW);
        canvas.drawRoundRect(estRect, 4f * s, 4f * s, barPaint);
        Paint estBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        estBorder.setStyle(Paint.Style.STROKE);
        estBorder.setStrokeWidth(Math.max(2f, 2f * s));
        estBorder.setColor(ENERGY_ORANGE);
        canvas.drawRoundRect(estRect, 4f * s, 4f * s, estBorder);

        labelPaint.setColor(SUN_YELLOW);
        labelPaint.setTextSize(13f * s);
        canvas.drawText("Fin", estCenterX, height - 10f * s, labelPaint);

        // Línea vertical directa desde la barra "Hoy" hacia la etiqueta de fecha arriba.
        Paint stemPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        stemPaint.setColor(Color.argb(210, 208, 238, 247));
        stemPaint.setStrokeWidth(Math.max(2f, 2f * s));
        canvas.drawLine(firstCenterX, 27f * s, firstCenterX, firstBarTop, stemPaint);

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
        textPaint.setColor(Color.parseColor("#FFFFFF"));
        textPaint.setTextSize(18f * s);
        textPaint.setFakeBoldText(true);
        textPaint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("Hoy (" + todayLabel + ")", left, 20f * s, textPaint);

        // Línea vertical directa desde la barra amarilla final hacia la fecha estimada arriba.
        stemPaint.setColor(SUN_YELLOW);
        canvas.drawLine(estCenterX, 27f * s, estCenterX, estTop, stemPaint);

        String estLabel = (corteShort == null || corteShort.isEmpty())
                ? "Est. --"
                : "Est. " + corteShort;
        textPaint.setColor(SUN_YELLOW);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(estLabel, right, 20f * s, textPaint);

        return bitmap;
    }

    private static int gradientColor(float t) {
        if (t < 0.45f) {
            return lerpColor(SKY_LIGHT, Color.parseColor("#6AC7E3"), t / 0.45f);
        } else if (t < 0.78f) {
            return lerpColor(Color.parseColor("#6AC7E3"), SUN_YELLOW, (t - 0.45f) / 0.33f);
        } else {
            return lerpColor(SUN_YELLOW, ENERGY_ORANGE, (t - 0.78f) / 0.22f);
        }
    }

    private static int chartDescendingColor(float t) {
        // Variante 5: comienza en amarillo/ámbar y termina en azul.
        if (t < 0.35f) {
            return lerpColor(SUN_YELLOW, AMBER_GLOW, t / 0.35f);
        } else if (t < 0.70f) {
            return lerpColor(AMBER_GLOW, SKY_LIGHT, (t - 0.35f) / 0.35f);
        } else {
            return lerpColor(SKY_LIGHT, ROLLINS_BLUE, (t - 0.70f) / 0.30f);
        }
    }

    private static int radialGradientColor(float t) {
        if (t < 0.35f) {
            return lerpColor(ROLLINS_BLUE, SKY_LIGHT, t / 0.35f);
        } else if (t < 0.72f) {
            return lerpColor(SKY_LIGHT, SUN_YELLOW, (t - 0.35f) / 0.37f);
        } else {
            return lerpColor(SUN_YELLOW, ENERGY_ORANGE, (t - 0.72f) / 0.28f);
        }
    }

    private static int lerpColor(int a, int b, float t) {
        float clamped = Math.max(0f, Math.min(1f, t));
        int alpha = (int) (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * clamped);
        int red = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * clamped);
        int green = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * clamped);
        int blue = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * clamped);
        return Color.argb(alpha, red, green, blue);
    }
}
