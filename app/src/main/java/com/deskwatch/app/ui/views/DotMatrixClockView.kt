package com.deskwatch.app.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * Dotted 5x7 LED matrix clock. Unlit dots stay visible but near-black, which keeps the face
 * legible on OLED without lighting a single unnecessary pixel.
 */
class DotMatrixClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var hour: String = "09"
    private var minute: String = "41"
    private var showColon: Boolean = true
    private var litColor: Int = 0xFFD9943B.toInt()
    private var ghostColor: Int = 0xFF0B0B0D.toInt()

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    fun setTime(hourStr: String, minuteStr: String, showColon: Boolean = true) {
        this.hour = hourStr.padStart(2, ' ')
        this.minute = minuteStr.padStart(2, '0')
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

        // Slot layout: 4 glyphs of 5 dot columns + 4 gaps + a colon column = 25 slots.
        val pitch = min(w / TOTAL_SLOTS, h / GLYPH_ROWS)
        if (pitch <= 0f) return
        val radius = pitch * 0.34f
        val leftEdge = (w - TOTAL_SLOTS * pitch) / 2f
        val topEdge = (h - GLYPH_ROWS * pitch) / 2f
        fun slotX(slot: Int) = leftEdge + slot * pitch + pitch / 2f
        fun rowY(row: Int) = topEdge + row * pitch + pitch / 2f

        val digits = hour + minute
        digits.forEachIndexed { index, char ->
            drawGlyph(canvas, char, slotX(DIGIT_START_SLOTS[index]), rowY(0), pitch, radius)
        }
        if (showColon) {
            drawDot(canvas, slotX(COLON_SLOT), rowY(2), radius, lit = true)
            drawDot(canvas, slotX(COLON_SLOT), rowY(4), radius, lit = true)
        }
    }

    private fun drawGlyph(
        canvas: Canvas,
        char: Char,
        startX: Float,
        startY: Float,
        pitch: Float,
        radius: Float
    ) {
        val glyph = GLYPHS[char.digitToIntOrNull() ?: -1] ?: return
        for (row in 0 until GLYPH_ROWS) {
            for (col in 0 until GLYPH_COLS) {
                val lit = glyph[row][col] == '1'
                drawDot(canvas, startX + col * pitch, startY + row * pitch, radius, lit)
            }
        }
    }

    private fun drawDot(canvas: Canvas, cx: Float, cy: Float, radius: Float, lit: Boolean) {
        dotPaint.color = if (lit) litColor else ghostColor
        canvas.drawCircle(cx, cy, radius, dotPaint)
    }

    companion object {
        private const val GLYPH_COLS = 5
        private const val GLYPH_ROWS = 7
        private const val TOTAL_SLOTS = 25f
        private const val COLON_SLOT = 12
        private val DIGIT_START_SLOTS = intArrayOf(0, 6, 14, 20)

        private val GLYPHS: Map<Int, Array<String>> = mapOf(
            0 to arrayOf("11111", "10001", "10001", "10001", "10001", "10001", "11111"),
            1 to arrayOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
            2 to arrayOf("11111", "00001", "00001", "11111", "10000", "10000", "11111"),
            3 to arrayOf("11111", "00001", "00001", "01111", "00001", "00001", "11111"),
            4 to arrayOf("10001", "10001", "10001", "11111", "00001", "00001", "00001"),
            5 to arrayOf("11111", "10000", "10000", "11111", "00001", "00001", "11111"),
            6 to arrayOf("11111", "10000", "10000", "11111", "10001", "10001", "11111"),
            7 to arrayOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
            8 to arrayOf("11111", "10001", "10001", "11111", "10001", "10001", "11111"),
            9 to arrayOf("11111", "10001", "10001", "11111", "00001", "00001", "11111")
        )
    }
}
