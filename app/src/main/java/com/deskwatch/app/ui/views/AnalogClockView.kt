package com.deskwatch.app.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Minimalist ultra-low-power OLED analog clock dial.
 * Redraws only when setTime() is called (once per minute unless seconds are enabled).
 */
class AnalogClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var hour24: Int = 10
    private var minute: Int = 10
    private var second: Int = 0
    private var showSeconds: Boolean = false
    private var accentColor: Int = 0xFFD9943B.toInt()
    private var primaryColor: Int = 0xFFE8E8EC.toInt()
    private var dimTickColor: Int = 0xFF3E3E46.toInt()

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val minutePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val secondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun setTime(hour24: Int, minute: Int, second: Int, showSeconds: Boolean) {
        this.hour24 = hour24
        this.minute = minute
        this.second = second
        this.showSeconds = showSeconds
        invalidate()
    }

    fun setColors(accent: Int, primary: Int, dimTick: Int) {
        this.accentColor = accent
        this.primaryColor = primary
        this.dimTickColor = dimTick
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val radius = min(w, h) * 0.45f
        val d = resources.displayMetrics.density

        // Subtle outer dial ring
        ringPaint.color = dimTickColor
        ringPaint.strokeWidth = 1.2f * d
        canvas.drawCircle(cx, cy, radius, ringPaint)

        // 12 minimalist hour indices (cardinal ticks slightly brighter/longer)
        for (i in 0 until 12) {
            val angle = (i * 30.0 - 90.0) * PI / 180.0
            val isCardinal = i % 3 == 0
            val inner = radius * if (isCardinal) 0.84f else 0.90f
            val outer = radius * 0.96f
            tickPaint.color = if (isCardinal) accentColor else dimTickColor
            tickPaint.strokeWidth = (if (isCardinal) 2.2f else 1.2f) * d
            canvas.drawLine(
                cx + (cos(angle) * inner).toFloat(),
                cy + (sin(angle) * inner).toFloat(),
                cx + (cos(angle) * outer).toFloat(),
                cy + (sin(angle) * outer).toFloat(),
                tickPaint
            )
        }

        // Hour hand
        val hourAngle = (((hour24 % 12) + minute / 60.0) * 30.0 - 90.0) * PI / 180.0
        hourPaint.color = accentColor
        hourPaint.strokeWidth = 4.2f * d
        canvas.drawLine(
            cx,
            cy,
            cx + (cos(hourAngle) * radius * 0.50f).toFloat(),
            cy + (sin(hourAngle) * radius * 0.50f).toFloat(),
            hourPaint
        )

        // Minute hand
        val minAngle = ((minute + if (showSeconds) second / 60.0 else 0.0) * 6.0 - 90.0) * PI / 180.0
        minutePaint.color = primaryColor
        minutePaint.strokeWidth = 2.6f * d
        canvas.drawLine(
            cx,
            cy,
            cx + (cos(minAngle) * radius * 0.74f).toFloat(),
            cy + (sin(minAngle) * radius * 0.74f).toFloat(),
            minutePaint
        )

        // Optional seconds hand (only when showSeconds enabled)
        if (showSeconds) {
            val secAngle = (second * 6.0 - 90.0) * PI / 180.0
            secondPaint.color = accentColor
            secondPaint.strokeWidth = 1.2f * d
            canvas.drawLine(
                cx - (cos(secAngle) * radius * 0.14f).toFloat(),
                cy - (sin(secAngle) * radius * 0.14f).toFloat(),
                cx + (cos(secAngle) * radius * 0.80f).toFloat(),
                cy + (sin(secAngle) * radius * 0.80f).toFloat(),
                secondPaint
            )
        }

        centerPaint.color = accentColor
        canvas.drawCircle(cx, cy, 4.0f * d, centerPaint)
    }
}
