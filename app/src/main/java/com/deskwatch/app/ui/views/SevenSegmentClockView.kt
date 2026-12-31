package com.deskwatch.app.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

/**
 * Classic retro 7-segment LED desk clock rendered using pure geometric Canvas paths.
 * Zero fonts or bitmaps needed; ultra-dim ghost segments stay nearly black for OLED safety.
 */
class SevenSegmentClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var timeDigits: String = "0941"
    private var litColor: Int = 0xFFD9943B.toInt()
    private var ghostColor: Int = 0xFF101012.toInt()
    private var showColon: Boolean = true

    private val segPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val segPath = Path()

    fun setTime(hourStr: String, minuteStr: String, showColon: Boolean = true) {
        val h = hourStr.padStart(2, ' ')
        val m = minuteStr.padStart(2, '0')
        this.timeDigits = "$h$m"
        this.showColon = showColon
        invalidate()
    }

    fun setColors(lit: Int, ghost: Int) {
        this.litColor = lit
        this.ghostColor = ghost
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        // Layout: 4 digits + colon slot = 4.65 digit units + small gaps
        val gapRatio = 0.22f
        val colonRatio = 0.42f
        val totalUnits = 4f + colonRatio + 3f * gapRatio
        val digitW = (w / totalUnits).coerceAtMost(h * 0.56f)
        val digitH = digitW * 1.78f
        val gap = digitW * gapRatio
        val colonW = digitW * colonRatio
        val segT = (digitW * 0.17f).coerceAtLeast(3f)

        val contentW = 4f * digitW + colonW + 3f * gap
        var curX = (w - contentW) / 2f
        val topY = (h - digitH) / 2f

        for (idx in 0 until 4) {
            val ch = timeDigits.getOrElse(idx) { ' ' }
            drawDigit(canvas, curX, topY, digitW, digitH, segT, ch)
            curX += digitW
            if (idx == 1) {
                curX += gap * 0.5f
                drawColon(canvas, curX + colonW * 0.5f, topY, digitH, segT)
                curX += colonW + gap * 0.5f
            } else if (idx < 3) {
                curX += gap
            }
        }
    }

    private fun drawColon(canvas: Canvas, cx: Float, topY: Float, digitH: Float, segT: Float) {
        val r = segT * 0.58f
        segPaint.color = if (showColon) litColor else ghostColor
        canvas.drawCircle(cx, topY + digitH * 0.31f, r, segPaint)
        canvas.drawCircle(cx, topY + digitH * 0.69f, r, segPaint)
    }

    private fun drawDigit(
        canvas: Canvas,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        t: Float,
        ch: Char
    ) {
        val mask = SEGMENT_MASKS[ch] ?: 0
        val pad = t * 0.18f
        val halfH = h / 2f

        // Segments: A(top), B(top-right), C(bot-right), D(bot), E(bot-left), F(top-left), G(mid)
        val rects = arrayOf(
            // Horizontal: (x0, y0, x1, y1, isHorizontal)
            floatArrayOf(x + t * 0.5f + pad, y + t * 0.5f, x + w - t * 0.5f - pad, y + t * 0.5f, 1f),
            floatArrayOf(x + w - t * 0.5f, y + t * 0.5f + pad, x + w - t * 0.5f, y + halfH - pad, 0f),
            floatArrayOf(x + w - t * 0.5f, y + halfH + pad, x + w - t * 0.5f, y + h - t * 0.5f - pad, 0f),
            floatArrayOf(x + t * 0.5f + pad, y + h - t * 0.5f, x + w - t * 0.5f - pad, y + h - t * 0.5f, 1f),
            floatArrayOf(x + t * 0.5f, y + halfH + pad, x + t * 0.5f, y + h - t * 0.5f - pad, 0f),
            floatArrayOf(x + t * 0.5f, y + t * 0.5f + pad, x + t * 0.5f, y + halfH - pad, 0f),
            floatArrayOf(x + t * 0.5f + pad, y + halfH, x + w - t * 0.5f - pad, y + halfH, 1f)
        )

        for (seg in 0 until 7) {
            val isOn = (mask and (1 shl seg)) != 0
            segPaint.color = if (isOn) litColor else ghostColor
            val r = rects[seg]
            drawBevelSegment(canvas, r[0], r[1], r[2], r[3], t * 0.5f, r[4] == 1f)
        }
    }

    private fun drawBevelSegment(
        canvas: Canvas,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        halfT: Float,
        horizontal: Boolean
    ) {
        segPath.reset()
        if (horizontal) {
            segPath.moveTo(x0, y0)
            segPath.lineTo(x0 + halfT, y0 - halfT)
            segPath.lineTo(x1 - halfT, y0 - halfT)
            segPath.lineTo(x1, y0)
            segPath.lineTo(x1 - halfT, y0 + halfT)
            segPath.lineTo(x0 + halfT, y0 + halfT)
        } else {
            segPath.moveTo(x0, y0)
            segPath.lineTo(x0 + halfT, y0 + halfT)
            segPath.lineTo(x0 + halfT, y1 - halfT)
            segPath.lineTo(x0, y1)
            segPath.lineTo(x0 - halfT, y1 - halfT)
            segPath.lineTo(x0 - halfT, y0 + halfT)
        }
        segPath.close()
        canvas.drawPath(segPath, segPaint)
    }

    companion object {
        // Bit 0=A, 1=B, 2=C, 3=D, 4=E, 5=F, 6=G
        private val SEGMENT_MASKS = mapOf(
            '0' to 0b0111111,
            '1' to 0b0000110,
            '2' to 0b1011011,
            '3' to 0b1001111,
            '4' to 0b1100110,
            '5' to 0b1101101,
            '6' to 0b1111101,
            '7' to 0b0000111,
            '8' to 0b1111111,
            '9' to 0b1101111,
            ' ' to 0
        )
    }
}
