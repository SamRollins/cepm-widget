package com.cepm.balance

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import java.util.Calendar
import java.util.TimeZone

object WidgetDrawables {
    private val SKY_LIGHT = Color.parseColor("#A8E8F9")
    private val ROLLINS_BLUE = Color.parseColor("#00537A")
    private val ENERGY_ORANGE = Color.parseColor("#F5A201")
    private val AMBER_GLOW = Color.parseColor("#FFBA42")
    private val SUN_YELLOW = Color.parseColor("#FFD35B")

    private const val SEGMENTS = 10

    // Domingo=1 .. Sábado=7 (Calendar.DAY_OF_WEEK). Miércoles = X.
    private val DAY_INITIALS = arrayOf("", "D", "L", "M", "X", "J", "V", "S")

    fun renderSegmentedBar(progress: Float, surplus: Boolean, alert: Boolean): Bitmap {
        return renderSegmentedBar(progress, surplus, alert, 840)
    }

    fun renderSegmentedBar(
        progress: Float,
        surplus: Boolean,
        alert: Boolean,
        targetWidth: Int
    ): Bitmap {
        val width = Math.max(560, Math.min(1120, targetWidth))
        val s = width / 560f
        val height = Math.round(64f * s)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val padX = 10f * s
        val padY = 12f * s
        val innerW = width - padX * 2f
        val radius = 14f * s

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        if (surplus || alert) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 8f * s
            paint.color = if (alert) Color.argb(65, 245, 162, 1) else Color.argb(55, 255, 211, 91)
            canvas.drawRoundRect(
                RectF(padX, padY, width - padX, height - padY),
                radius, radius, paint
            )
        }

        paint.style = Paint.Style.FILL
        paint.color = Color.argb(180, 6, 42, 61)
        canvas.drawRoundRect(
            RectF(padX, padY, width - padX, height - padY),
            radius, radius, paint
        )

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * s
        paint.color = if (alert) ENERGY_ORANGE else Color.argb(140, 168, 232, 249)
        canvas.drawRoundRect(
            RectF(padX, padY, width - padX, height - padY),
            radius, radius, paint
        )

        val gap = 5f * s
        val innerPad = 6f * s
        val usableW = innerW - innerPad * 2f - gap * (SEGMENTS - 1)
        val segW = usableW / SEGMENTS
        val segTop = padY + innerPad
        val segBottom = height - padY - innerPad

        var filledCount = Math.round(progress * SEGMENTS)
        if (progress > 0f && filledCount == 0) {
            filledCount = 1
        }
        if (surplus) {
            filledCount = SEGMENTS
        }

        paint.style = Paint.Style.FILL
        for (i in 0 until SEGMENTS) {
            val left = padX + innerPad + i * (segW + gap)
            val rect = RectF(left, segTop, left + segW, segBottom)
            if (i < filledCount) {
                val t = i / (SEGMENTS - 1).toFloat()
                paint.color = gradientColor(t)
            } else {
                paint.color = Color.argb(65, 168, 232, 249)
            }
            canvas.drawRoundRect(rect, 5f * s, 5f * s, paint)
        }

        return bitmap
    }

    fun renderRadialRing(progress: Float, surplus: Boolean, alert: Boolean): Bitmap {
        val size = 440
        val s = size / 320f
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val stroke = 28f * s
        val pad = 28f * s
        val oval = RectF(pad, pad, size - pad, size - pad)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.BUTT

        if (surplus || alert) {
            paint.strokeWidth = stroke + 14f * s
            paint.color = if (alert) Color.argb(55, 245, 162, 1) else Color.argb(45, 255, 211, 91)
            canvas.drawArc(oval, 0f, 360f, false, paint)
        }

        val gapDeg = 5.5f
        val sweepDeg = (360f / SEGMENTS) - gapDeg
        val startBase = -90f + (gapDeg / 2f)

        var filledCount = Math.round(progress * SEGMENTS)
        if (progress > 0f && filledCount == 0) {
            filledCount = 1
        }
        if (surplus) {
            filledCount = SEGMENTS
        }

        paint.strokeWidth = stroke
        for (i in 0 until SEGMENTS) {
            val startAngle = startBase + i * (360f / SEGMENTS)
            if (i < filledCount) {
                val t = i / (SEGMENTS - 1).toFloat()
                paint.color = radialGradientColor(t)
            } else {
                paint.color = Color.argb(55, 168, 232, 249)
            }
            canvas.drawArc(oval, startAngle, sweepDeg, false, paint)
        }

        return bitmap
    }

    fun renderTenDayChart(
        balanceKwh: Double,
        todayLabel: String,
        corteShort: String?,
        daysRemaining: Double,
        targetW: Int,
        targetH: Int
    ): Bitmap {
        val width = Math.max(560, Math.min(1080, targetW))
        val height = Math.max(240, Math.min(680, targetH))
        val sx = width / 560f
        val sy = height / 216f
        val s = Math.min(sx, sy)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val left = 14f * s
        val right = width - 14f * s
        val top = 40f * s
        val bottom = height - 34f * s
        val chartW = right - left
        val chartH = bottom - top

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        gridPaint.color = Color.argb(44, 168, 232, 249)
        gridPaint.strokeWidth = Math.max(1.5f, 1.5f * s)
        for (i in 0..3) {
            val y = top + (chartH * i / 3f)
            canvas.drawLine(left, y, right, y, gridPaint)
        }

        // Eje horizontal base.
        gridPaint.color = Color.argb(120, 168, 232, 249)
        canvas.drawLine(left, bottom, right, bottom, gridPaint)

        // Geometría: 10 barras descendentes + separador vertical + barra amarilla final (corte).
        val gap = 10f * s
        val sepGap = 22f * s
        val totalCols = SEGMENTS + 1
        val colW = (chartW - gap * (SEGMENTS - 1) - sepGap) / totalCols

        // Cálculo de consumo diario promedio según fecha final (corte) y balance actual.
        val effectiveBalance = if (balanceKwh > 0.0) balanceKwh else 10.0
        val effectiveDays = if (daysRemaining > 0.25) daysRemaining else 10.0
        val dailyRate = effectiveBalance / effectiveDays

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val labelPaint = Paint(
            Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG
        )
        labelPaint.textSize = 14f * s
        labelPaint.textAlign = Paint.Align.CENTER

        val cal = Calendar.getInstance(TimeZone.getDefault())

        var firstCenterX = left + colW / 2f
        var firstBarTop = top

        for (i in 0 until SEGMENTS) {
            val remaining = Math.max(0.0, effectiveBalance - dailyRate * i)
            val ratio = (remaining / effectiveBalance).toFloat()
            // Altura mínima sutil si aún queda energía; 0 si ya pasó la fecha de corte.
            val barH = if (remaining > 0.0) Math.max(chartH * 0.08f, chartH * 0.94f * ratio)
            else chartH * 0.04f
            val barLeft = left + i * (colW + gap)
            val barTop = bottom - barH
            if (i == 0) {
                firstCenterX = barLeft + colW / 2f
                firstBarTop = barTop
            }

            val rect = RectF(barLeft, barTop, barLeft + colW, bottom)
            // Gradiente: comienza en amarillo/ámbar (izquierda, Hoy) y termina en azul (derecha).
            val t = i / (SEGMENTS - 1).toFloat()
            barPaint.color = chartDescendingColor(t)
            canvas.drawRoundRect(rect, 5f * s, 5f * s, barPaint)

            val dayLabel = if (i == 0) "Hoy"
            else DAY_INITIALS[cal.get(Calendar.DAY_OF_WEEK)] + cal.get(Calendar.DAY_OF_MONTH)
            labelPaint.color = if (i == 0) Color.parseColor("#FFFFFF") else Color.parseColor("#93C2D6")
            canvas.drawText(dayLabel, barLeft + colW / 2f, height - 10f * s, labelPaint)

            cal.add(Calendar.DAY_OF_MONTH, 1)
        }

        // Separador vertical entre las 10 barras diarias y la barra amarilla final de corte.
        val sepX = left + SEGMENTS * colW + (SEGMENTS - 1) * gap + (sepGap / 2f)
        val sepPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        sepPaint.color = Color.argb(145, 255, 186, 66)
        sepPaint.strokeWidth = Math.max(2f, 2f * s)
        sepPaint.pathEffect = DashPathEffect(floatArrayOf(5f * s, 4f * s), 0f)
        canvas.drawLine(sepX, top + 2f * s, sepX, bottom, sepPaint)

        // Barra amarilla final: representa cuándo se termina (lo más bajo posible).
        val estLeft = sepX + (sepGap / 2f)
        val estCenterX = estLeft + colW / 2f
        val estH = chartH * 0.09f
        val estTop = bottom - estH
        val estRect = RectF(estLeft, estTop, estLeft + colW, bottom)

        barPaint.color = SUN_YELLOW
        canvas.drawRoundRect(estRect, 4f * s, 4f * s, barPaint)
        val estBorder = Paint(Paint.ANTI_ALIAS_FLAG)
        estBorder.style = Paint.Style.STROKE
        estBorder.strokeWidth = Math.max(2f, 2f * s)
        estBorder.color = ENERGY_ORANGE
        canvas.drawRoundRect(estRect, 4f * s, 4f * s, estBorder)

        labelPaint.color = SUN_YELLOW
        labelPaint.textSize = 13f * s
        canvas.drawText("Fin", estCenterX, height - 10f * s, labelPaint)

        // Línea vertical directa desde la barra "Hoy" hacia la etiqueta de fecha arriba.
        val stemPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        stemPaint.color = Color.argb(210, 208, 238, 247)
        stemPaint.strokeWidth = Math.max(2f, 2f * s)
        canvas.drawLine(firstCenterX, 27f * s, firstCenterX, firstBarTop, stemPaint)

        val textPaint = Paint(
            Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG
        )
        textPaint.color = Color.parseColor("#FFFFFF")
        textPaint.textSize = 18f * s
        textPaint.isFakeBoldText = true
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("Hoy ($todayLabel)", left, 20f * s, textPaint)

        // Línea vertical directa desde la barra amarilla final hacia la fecha estimada arriba.
        stemPaint.color = SUN_YELLOW
        canvas.drawLine(estCenterX, 27f * s, estCenterX, estTop, stemPaint)

        val estLabel = if (corteShort == null || corteShort.isEmpty()) "Est. --" else "Est. $corteShort"
        textPaint.color = SUN_YELLOW
        textPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(estLabel, right, 20f * s, textPaint)

        return bitmap
    }

    private fun gradientColor(t: Float): Int {
        return if (t < 0.45f) {
            lerpColor(SKY_LIGHT, Color.parseColor("#6AC7E3"), t / 0.45f)
        } else if (t < 0.78f) {
            lerpColor(Color.parseColor("#6AC7E3"), SUN_YELLOW, (t - 0.45f) / 0.33f)
        } else {
            lerpColor(SUN_YELLOW, ENERGY_ORANGE, (t - 0.78f) / 0.22f)
        }
    }

    private fun chartDescendingColor(t: Float): Int {
        // Variante 5: comienza en amarillo/ámbar y termina en azul.
        return if (t < 0.35f) {
            lerpColor(SUN_YELLOW, AMBER_GLOW, t / 0.35f)
        } else if (t < 0.70f) {
            lerpColor(AMBER_GLOW, SKY_LIGHT, (t - 0.35f) / 0.35f)
        } else {
            lerpColor(SKY_LIGHT, ROLLINS_BLUE, (t - 0.70f) / 0.30f)
        }
    }

    private fun radialGradientColor(t: Float): Int {
        return if (t < 0.35f) {
            lerpColor(ROLLINS_BLUE, SKY_LIGHT, t / 0.35f)
        } else if (t < 0.72f) {
            lerpColor(SKY_LIGHT, SUN_YELLOW, (t - 0.35f) / 0.37f)
        } else {
            lerpColor(SUN_YELLOW, ENERGY_ORANGE, (t - 0.72f) / 0.28f)
        }
    }

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        val clamped = Math.max(0f, Math.min(1f, t))
        val alpha = (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * clamped).toInt()
        val red = (Color.red(a) + (Color.red(b) - Color.red(a)) * clamped).toInt()
        val green = (Color.green(a) + (Color.green(b) - Color.green(a)) * clamped).toInt()
        val blue = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * clamped).toInt()
        return Color.argb(alpha, red, green, blue)
    }
}
