package com.deskwatch.app.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * Circular countdown ring: a full track with the remaining share of the timer drawn over it.
 * A ring reads "how much is left" from across the room far better than a thin progress bar,
 * and it redraws only when [setProgress] is called (once per second at most).
 */
class TimerRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var fraction: Float = 1f
    private var accentColor: Int = 0xFFD9943B.toInt()
    private var trackColor: Int = 0xFF26262C.toInt()

    private val bounds = RectF()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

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
        val size = min(width, height).toFloat()
        if (size <= 0f) return
        val strokeWidth = (size * 0.032f).coerceAtLeast(3f)
        val radius = (size - strokeWidth) / 2f
        val cx = width / 2f
        val cy = height / 2f
        bounds.set(cx - radius, cy - radius, cx + radius, cy + radius)

        trackPaint.color = trackColor
        trackPaint.strokeWidth = strokeWidth
        canvas.drawArc(bounds, 0f, 360f, false, trackPaint)

        progressPaint.color = accentColor
        progressPaint.strokeWidth = strokeWidth
        val sweep = 360f * fraction
        if (sweep > 0f) {
            canvas.drawArc(bounds, -90f, sweep, false, progressPaint)
        }
    }
}
