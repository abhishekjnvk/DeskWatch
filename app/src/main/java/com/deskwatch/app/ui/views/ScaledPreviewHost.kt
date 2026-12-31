package com.deskwatch.app.ui.views

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout

/**
 * Draws its single child — normally a complete, fully functional watch-face layout — as a
 * miniature, by measuring the child at its natural size and then uniformly scaling it down
 * to fit this host.
 *
 * Because the real layout and [com.deskwatch.app.ui.ClockFaceRenderer] are reused, previews
 * stay pixel-faithful to the AOD screen: no duplicated typography, colors or draw code that
 * could drift away from what is actually shown on the clock.
 */
class ScaledPreviewHost @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availableWidth = (MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight)
            .coerceAtLeast(0)
        val content = getChildAt(0)
        if (content != null && availableWidth > 0) {
            val unconstrained = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            content.measure(unconstrained, unconstrained)
            if (content.measuredWidth == 0) {
                // Faces that stretch to the screen width (e.g. the 7-segment face) collapse when
                // measured unconstrained, so give them the host width instead.
                content.measure(
                    MeasureSpec.makeMeasureSpec(availableWidth, MeasureSpec.AT_MOST),
                    unconstrained
                )
            }
        }

        val desiredWidth = (content?.measuredWidth ?: 0) + paddingLeft + paddingRight
        val desiredHeight = (content?.measuredHeight ?: 0) + paddingTop + paddingBottom
        setMeasuredDimension(
            resolveSize(desiredWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec)
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val content = getChildAt(0) ?: return
        val contentWidth = content.measuredWidth
        val contentHeight = content.measuredHeight
        if (contentWidth <= 0 || contentHeight <= 0) {
            content.layout(0, 0, 0, 0)
            return
        }

        content.layout(0, 0, contentWidth, contentHeight)
        val hostWidth = (right - left - paddingLeft - paddingRight).coerceAtLeast(1)
        val hostHeight = (bottom - top - paddingTop - paddingBottom).coerceAtLeast(1)
        val scale = fitScale(contentWidth, contentHeight, hostWidth, hostHeight)

        // Scale around the content center, then translate that center to the host center.
        content.pivotX = contentWidth / 2f
        content.pivotY = contentHeight / 2f
        content.scaleX = scale
        content.scaleY = scale
        content.translationX = paddingLeft + (hostWidth - contentWidth) / 2f
        content.translationY = paddingTop + (hostHeight - contentHeight) / 2f
    }

    companion object {
        /** Uniform scale in `(0, 1]` that fits the content inside the host without upscaling. */
        fun fitScale(contentWidth: Int, contentHeight: Int, hostWidth: Int, hostHeight: Int): Float {
            if (contentWidth <= 0 || contentHeight <= 0 || hostWidth <= 0 || hostHeight <= 0) {
                return 1f
            }
            val widthRatio = hostWidth.toFloat() / contentWidth
            val heightRatio = hostHeight.toFloat() / contentHeight
            return minOf(1f, widthRatio, heightRatio)
        }
    }
}
