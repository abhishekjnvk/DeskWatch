package com.deskwatch.app.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

/**
 * Binary-coded decimal clock: four dot columns for hours-tens, hours-units, minutes-tens and
 * minutes-units, lit from the bottom. Reads at a glance once you know the columns, and draws
 * nothing but dots, so it sips power on OLED panels.
 */
class BinaryClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var hour: Int = 9
    private var minute: Int = 41
    private var litColor: Int = 0xFFD9943B.toInt()
    private var ghostColor: Int = 0xFF0B0B0D.toInt()

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    fun setTime(hour24: Int, minute: Int) {
        this.hour = hour24.coerceIn(0, 23)
        this.minute = minute.coerceIn(0, 59)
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

        // Bit depth per column: hours tens (0-2) = 2, hours units (0-9) = 4,
        // minutes tens (0-5) = 3, minutes units (0-9) = 4.
        val bits = intArrayOf(2, 4, 3, 4)
        val values = intArrayOf(hour / 10, hour % 10, minute / 10, minute % 10)

        val columnGap = 0.9f
        val totalUnitsWide = bits.sum().toFloat() + columnGap * (bits.size - 1) + bits.size
        val pitch = min(w / totalUnitsWide, h / 4f)
        if (pitch <= 0f) return
        val radius = pitch * 0.35f
        val blockWidth = totalUnitsWide * pitch
        var cursorX = (w - blockWidth) / 2f + pitch
        val bottomY = h / 2f + pitch * 2f

        bits.forEachIndexed { index, bitCount ->
            val value = values[index]
            val columnHeight = bitCount * pitch
            val topY = bottomY - columnHeight + pitch / 2f
            for (bit in 0 until bitCount) {
                val isLit = (value shr bit) and 1 == 1
                val cy = bottomY - bit * pitch - pitch / 2f
                dotPaint.color = if (isLit) litColor else ghostColor
                canvas.drawCircle(cursorX, cy, radius, dotPaint)
            }
            // Column groups: hours pair and minutes pair separated by a hairline.
            if (index == 1) {
                dividerPaint.color = ghostColor
                dividerPaint.strokeWidth = pitch * 0.06f
                canvas.drawLine(
                    cursorX + pitch * 0.9f,
                    topY - pitch * 0.2f,
                    cursorX + pitch * 0.9f,
                    bottomY + pitch * 0.2f,
                    dividerPaint
                )
            }
            cursorX += bitCount * pitch + columnGap * pitch + pitch
        }
    }
}
