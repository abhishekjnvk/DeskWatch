package com.deskwatch.app.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * Thin "how much of the day is left" bar for the day-progress face. A dot marks the current
 * position so the value is readable without labels, and it only repaints when the minute changes.
 */
class DayProgressBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var fraction: Float = 0f
    private var accentColor: Int = 0xFFD9943B.toInt()
    private var trackColor: Int = 0xFF26262C.toInt()

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val bounds = RectF()

    fun setProgress(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        if (clamped == fraction) return
        fraction = clamped
        invalidate()
    }

    fun setColors(accent: Int, track: Int) {
        accentColor = accent
        trackColor = track
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val barHeight = min(h * 0.35f, w * 0.02f).coerceAtLeast(2f)
        val centerY = h / 2f
        val radius = barHeight / 2f

        bounds.set(0f, centerY - radius, w, centerY + radius)
        trackPaint.color = trackColor
        canvas.drawRoundRect(bounds, radius, radius, trackPaint)

        val filled = (w * fraction).coerceAtLeast(barHeight)
        bounds.set(0f, centerY - radius, filled, centerY + radius)
        fillPaint.color = accentColor
        canvas.drawRoundRect(bounds, radius, radius, fillPaint)

        // Current-position dot, slightly larger than the bar for a precise read
        dotPaint.color = accentColor
        canvas.drawCircle(filled, centerY, barHeight * 0.85f, dotPaint)
    }
}
