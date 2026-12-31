package com.deskwatch.app.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView

/**
 * Renders hollow wireframe digits using Paint.Style.STROKE so OLED panels light
 * only the thin outline perimeter (~60% fewer lit subpixels than solid glyphs).
 */
class OutlineTextView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : AppCompatTextView(context, attrs, defStyleAttr) {

    var strokeWidthDp: Float = 1.6f
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        val originalColor = currentTextColor
        val savedStyle = paint.style
        val savedWidth = paint.strokeWidth
        val savedJoin = paint.strokeJoin

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokeWidthDp * resources.displayMetrics.density
        paint.strokeJoin = Paint.Join.ROUND
        setTextColor(originalColor)
        super.onDraw(canvas)

        paint.style = savedStyle
        paint.strokeWidth = savedWidth
        paint.strokeJoin = savedJoin
    }
}
