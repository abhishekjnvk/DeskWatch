package com.deskwatch.app.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * Radial face: two concentric progress arcs (minutes outside, seconds inside) ringing a large
 * digital time. The arcs read as motion from across a room while the digits stay instantly
 * legible, and each arc keeps a near-black ghost track so the face still looks like a dial.
 */
class RadialRingsClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var hour: String = "13"
    private var minute: String = "47"
    private var second: Int = 0
    private var showSeconds: Boolean = false
    private var minuteOfHour: Int = 47
    private var accentColor: Int = 0xFFD9943B.toInt()
    private var primaryColor: Int = 0xFFE8E8EC.toInt()
    private var trackColor: Int = 0xFF1C1C22.toInt()
    private var secondaryColor: Int = 0xFF8E8E96.toInt()

    private val thinTypeface: Typeface by lazy { Typeface.create("sans-serif-thin", Typeface.NORMAL) }

    private val arcBounds = RectF()
    private val minuteTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val secondTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = thinTypeface
    }
    private val secondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    fun setTime(
        hourStr: String,
        minuteStr: String,
        second: Int,
        showSeconds: Boolean,
        minuteOfHour: Int
    ) {
        this.hour = hourStr
        this.minute = minuteStr
        this.second = second
        this.showSeconds = showSeconds
        this.minuteOfHour = minuteOfHour
        invalidate()
    }

    fun setColors(accent: Int, primary: Int, secondary: Int, track: Int) {
        this.accentColor = accent
        this.primaryColor = primary
        this.secondaryColor = secondary
        this.trackColor = track
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val size = min(w, h)
        val stroke = (size * 0.035f).coerceAtLeast(2f)

        // Seconds arc sits outside the minutes arc; both are centred on the face.
        drawArc(canvas, size, stroke * 2.1f, second / 60f, secondTrackPaint, accentColor, stroke * 0.55f)
        drawArc(canvas, size, stroke, minuteOfHour / 60f, minuteTrackPaint, accentColor, stroke)

        // Digital time in the middle
        timePaint.color = primaryColor
        timePaint.textSize = size * 0.20f
        val text = "$hour:$minute"
        val textY = h / 2f + (timePaint.textSize * 0.36f)
        canvas.drawText(text, w / 2f, textY, timePaint)

        if (showSeconds) {
            secondPaint.color = secondaryColor
            secondPaint.textSize = size * 0.075f
            secondPaint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            secondPaint.letterSpacing = 0.12f
            canvas.drawText(
                second.toString().padStart(2, '0'),
                w / 2f,
                textY + size * 0.13f,
                secondPaint
            )
        }
    }

    private fun drawArc(
        canvas: Canvas,
        size: Float,
        inset: Float,
        fraction: Float,
        paint: Paint,
        color: Int,
        strokeWidth: Float
    ) {
        val radius = size / 2f - inset - strokeWidth / 2f
        if (radius <= 0f) return
        arcBounds.set(
            width / 2f - radius,
            height / 2f - radius,
            width / 2f + radius,
            height / 2f + radius
        )

        // Ghost track so the ring always reads as a clock, even at 0%.
        paint.color = trackColor
        paint.strokeWidth = strokeWidth
        canvas.drawArc(arcBounds, -90f, 360f, false, paint)

        paint.color = color
        val sweep = 360f * fraction.coerceIn(0f, 1f)
        if (sweep > 0.5f) {
            canvas.drawArc(arcBounds, -90f, sweep, false, paint)
        }
    }
}
