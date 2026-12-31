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
 * Split-flap flip clock: an hour card and a minute card, each with the hairline seam a real
 * flip clock shows. Digits are the only bright pixels; the cards sit on a barely-lit surface so
 * the face still reads as "off" on OLED.
 */
class FlipClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var hour: String = "09"
    private var minute: String = "41"
    private var accentColor: Int = 0xFFD9943B.toInt()
    private var primaryColor: Int = 0xFFE8E8EC.toInt()
    private var cardColor: Int = 0xFF111114.toInt()
    private var seamColor: Int = 0xFF26262C.toInt()

    private val mediumTypeface: Typeface by lazy { Typeface.create("sans-serif-medium", Typeface.NORMAL) }

    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val seamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val digitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = mediumTypeface
    }
    private val bounds = RectF()

    fun setTime(hourStr: String, minuteStr: String) {
        hour = hourStr.padStart(2, ' ')
        minute = minuteStr.padStart(2, '0')
        invalidate()
    }

    fun setColors(accent: Int, primary: Int, card: Int, seam: Int) {
        accentColor = accent
        primaryColor = primary
        cardColor = card
        seamColor = seam
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val gap = w * 0.045f
        val cardWidth = (w - gap) / 2f
        val cardHeight = min(h, cardWidth * 1.25f)
        val top = (h - cardHeight) / 2f
        val radius = min(cardWidth, cardHeight) * 0.10f
        digitPaint.textSize = cardHeight * 0.52f

        drawCard(canvas, 0f, top, cardWidth, cardHeight, radius, hour, accentColor)
        drawCard(canvas, cardWidth + gap, top, cardWidth, cardHeight, radius, minute, primaryColor)
    }

    private fun drawCard(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        radius: Float,
        text: String,
        digitColor: Int
    ) {
        bounds.set(left, top, left + width, top + height)
        cardPaint.color = cardColor
        canvas.drawRoundRect(bounds, radius, radius, cardPaint)

        // Split-flap seam
        seamPaint.color = seamColor
        seamPaint.strokeWidth = (height * 0.012f).coerceAtLeast(1f)
        val seamY = top + height / 2f
        canvas.drawLine(left + radius * 0.4f, seamY, left + width - radius * 0.4f, seamY, seamPaint)

        digitPaint.color = digitColor
        val baseline = seamY + digitPaint.textSize * 0.36f
        canvas.drawText(text.trim(), left + width / 2f, baseline, digitPaint)
    }
}
