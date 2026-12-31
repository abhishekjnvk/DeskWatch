package com.deskwatch.app.core

import android.view.View
import com.deskwatch.app.data.Prefs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Zero-polling OLED burn-in & LCD image-retention pixel shifting engine.
 * Driven strictly once per minute by ACTION_TIME_TICK (zero animation timers).
 *
 * Supports 3 deterministic patterns and viewport-safe clamping so wide clock
 * faces never clip off-screen even at the widest shift range.
 */
object BurnInShifter {

    data class Offset(val xDp: Float, val yDp: Float)

    enum class Pattern {
        ORBIT,
        GRID,
        QUADRANTS;

        companion object {
            fun fromIndex(index: Int): Pattern = when (index) {
                1 -> GRID
                2 -> QUADRANTS
                else -> ORBIT
            }
        }
    }

    enum class Range(val maxXDp: Float, val maxYDp: Float) {
        SUBTLE(12f, 10f),
        STANDARD(24f, 20f),
        WIDE(40f, 30f);

        companion object {
            fun fromIndex(index: Int): Range = when (index) {
                0 -> SUBTLE
                2 -> WIDE
                else -> STANDARD
            }
        }
    }

    // Coprime-step 5x5 walk visits all 25 cells evenly without adjacent jumping
    private val GRID_ORDER = intArrayOf(
        12, 0, 18, 6, 24,
        14, 2, 20, 8, 21,
        11, 4, 17, 5, 23,
        10, 3, 19, 9, 22,
        13, 1, 16, 7, 15
    )

    // 9 distinct anchors: center + 4 corners + 4 edge midpoints (normalized -1..1)
    private val QUADRANT_ANCHORS = arrayOf(
        0f to 0f,
        -1f to -1f,
        1f to 1f,
        -1f to 1f,
        1f to -1f,
        0f to -1f,
        0f to 1f,
        -1f to 0f,
        1f to 0f
    )

    fun computeOffset(
        minuteIndex: Long,
        maxXDp: Float = Range.STANDARD.maxXDp,
        maxYDp: Float = Range.STANDARD.maxYDp,
        pattern: Pattern = Pattern.ORBIT
    ): Offset {
        return when (pattern) {
            Pattern.ORBIT -> {
                val t = (minuteIndex % 10080L).toDouble() // 1-week cycle before exact repeat
                val microX = sin(t * (2.0 * PI / 37.0)) * 0.65
                val macroX = sin(t * (2.0 * PI / 1440.0)) * 0.35
                val microY = cos(t * (2.0 * PI / 23.0)) * 0.65
                val macroY = cos(t * (2.0 * PI / 960.0)) * 0.35
                Offset(
                    ((microX + macroX) * maxXDp).toFloat(),
                    ((microY + macroY) * maxYDp).toFloat()
                )
            }
            Pattern.GRID -> {
                val cell = GRID_ORDER[((minuteIndex % GRID_ORDER.size) + GRID_ORDER.size).toInt() % GRID_ORDER.size]
                val col = cell % 5 // 0..4
                val row = cell / 5 // 0..4
                val nx = (col - 2) / 2f // -1, -0.5, 0, 0.5, 1
                val ny = (row - 2) / 2f
                Offset(nx * maxXDp, ny * maxYDp)
            }
            Pattern.QUADRANTS -> {
                val idx = ((minuteIndex % QUADRANT_ANCHORS.size) + QUADRANT_ANCHORS.size).toInt() % QUADRANT_ANCHORS.size
                val (nx, ny) = QUADRANT_ANCHORS[idx]
                Offset(nx * maxXDp, ny * maxYDp)
            }
        }
    }

    /**
     * Clamps a pixel-shift translation in px so the shifted container stays safely inside
     * its parent bounds with [marginPx] breathing room on every edge.
     */
    fun clampPx(rawPx: Float, parentSizePx: Int, childSizePx: Int, marginPx: Float): Float {
        if (parentSizePx <= 0 || childSizePx <= 0) return rawPx
        val availableHalf = ((parentSizePx - childSizePx) / 2f - marginPx).coerceAtLeast(0f)
        return rawPx.coerceIn(-availableHalf, availableHalf)
    }

    /**
     * Gentle per-hour opacity breathing between 0.80f and 0.96f to reduce cumulative
     * peak OLED luminance and extend panel life on 24/7 desk watches.
     */
    fun computeSafeAlpha(minuteIndex: Long, isNightActive: Boolean): Float {
        if (isNightActive) return 0.72f
        val phase = (minuteIndex % 120L).toDouble() * (2.0 * PI / 120.0)
        return (0.88 + 0.08 * sin(phase)).toFloat()
    }

    /**
     * Applies configured pixel shifting, viewport clamping, and optional safe-alpha breathing
     * to [container] inside [parent].
     */
    fun apply(
        container: View,
        parent: View,
        minuteIndex: Long,
        prefs: Prefs,
        isNightActive: Boolean
    ): Offset {
        if (!prefs.burnInProtection) {
            container.translationX = 0f
            container.translationY = 0f
            container.alpha = 1f
            return Offset(0f, 0f)
        }

        val effectiveIndex = minuteIndex + prefs.pixelShiftStepOffset
        val range = Range.fromIndex(prefs.pixelShiftRange)
        val pattern = Pattern.fromIndex(prefs.pixelShiftPattern)
        val rawDp = computeOffset(effectiveIndex, range.maxXDp, range.maxYDp, pattern)

        val d = container.resources.displayMetrics.density
        val marginPx = 8f * d
        val tx = clampPx(rawDp.xDp * d, parent.width, container.width, marginPx)
        val ty = clampPx(rawDp.yDp * d, parent.height, container.height, marginPx)

        container.translationX = tx
        container.translationY = ty
        container.alpha = if (prefs.pixelShiftAlphaBreathing) {
            computeSafeAlpha(effectiveIndex, isNightActive)
        } else {
            1f
        }
        return Offset(tx / d, ty / d)
    }
}
