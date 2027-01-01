package com.deskwatch.app.ui

import android.content.Context
import android.graphics.Typeface
import android.view.View
import androidx.core.content.ContextCompat
import com.deskwatch.app.R
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.core.WordClockFormatter
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.databinding.ActivityMainBinding
import java.util.Calendar

/**
 * Shared watch-face renderer used by both [MainActivity] and [com.deskwatch.app.dream.DeskWatchDreamService]
 * so all watch faces render identically everywhere with zero per-tick allocations.
 */
object ClockFaceRenderer {

    private val thinTypeface: Typeface by lazy { Typeface.create("sans-serif-thin", Typeface.NORMAL) }
    private val mediumTypeface: Typeface by lazy { Typeface.create("sans-serif-medium", Typeface.NORMAL) }

    fun render(
        context: Context,
        binding: ActivityMainBinding,
        prefs: Prefs,
        cal: Calendar,
        isNightActive: Boolean,
        forceHideSeconds: Boolean = false,
        styleOverride: Int? = null,
        activeTimerRemainingMs: Long? = null
    ) {
        val showSeconds = prefs.showSeconds && !forceHideSeconds
        val formatted = TimeFormatters.formatClock(cal, prefs.use24Hour)
        val accent = prefs.resolveAccentColor(context, isNightActive)
        val primaryDim = if (isNightActive && prefs.nightAmberShift) {
            accent
        } else {
            ContextCompat.getColor(context, R.color.text_primary)
        }
        val secondaryDim = if (isNightActive && prefs.nightAmberShift) {
            ContextCompat.getColor(context, R.color.accent_red)
        } else {
            ContextCompat.getColor(context, R.color.text_secondary)
        }

        val isTimerActive = activeTimerRemainingMs != null && activeTimerRemainingMs > 0L
        val countdownStr = if (activeTimerRemainingMs != null && activeTimerRemainingMs > 0L) TimeFormatters.formatDuration(activeTimerRemainingMs) else ""

        // If timer is running: Large countdown on main digits, small clock time in top date line!
        if (isTimerActive) {
            val clockSmall = "${formatted.hour}:${formatted.minute} ${formatted.amPm}".trim()
            binding.tvDate.text = "$clockSmall  ·  ${formatted.dateLine}"
            binding.tvDate.visibility = View.VISIBLE
        } else {
            binding.tvDate.text = formatted.dateLine
            binding.tvDate.visibility = if (prefs.showDate) View.VISIBLE else View.GONE
        }
        binding.tvDate.setTextColor(secondaryDim)
        binding.tvNightBadge.visibility = if (isNightActive) View.VISIBLE else View.GONE

        // Split time / countdown digits
        val displayMainText = if (isTimerActive) countdownStr else "${formatted.hour}:${formatted.minute}"
        val parts = displayMainText.split(":")
        val displayHour = if (parts.size >= 2) parts[0] else formatted.hour
        val displayMinute = if (parts.size >= 2) parts[1] else formatted.minute

        // Hide all face containers first
        binding.clockHorizontal.visibility = View.GONE
        binding.clockStacked.visibility = View.GONE
        binding.clockOutline.visibility = View.GONE
        binding.clockAnalog.visibility = View.GONE
        binding.clockRetroLed.visibility = View.GONE
        binding.clockWord.visibility = View.GONE
        binding.clockDotMatrix.visibility = View.GONE
        binding.clockBinary.visibility = View.GONE
        binding.clockRadial.visibility = View.GONE
        binding.clockFlip.visibility = View.GONE
        binding.clockSerif.visibility = View.GONE
        binding.clockSplit.visibility = View.GONE
        binding.clockDay.visibility = View.GONE

        when (styleOverride ?: prefs.clockStyle) {
            Prefs.STYLE_STACKED -> {
                binding.clockStacked.visibility = View.VISIBLE
                binding.tvStackHour.text = displayHour
                binding.tvStackMinute.text = displayMinute
                binding.tvStackHour.setTextColor(accent)
                binding.tvStackMinute.setTextColor(primaryDim)
                val metaParts = buildList {
                    if (!isTimerActive && showSeconds) add(":${formatted.second}")
                    if (!isTimerActive && formatted.amPm.isNotEmpty()) add(formatted.amPm)
                }
                binding.tvStackMeta.text = metaParts.joinToString("  ")
                binding.tvStackMeta.setTextColor(secondaryDim)
                binding.tvStackMeta.visibility = if (metaParts.isNotEmpty()) View.VISIBLE else View.GONE
            }

            Prefs.STYLE_OUTLINE -> {
                binding.clockOutline.visibility = View.VISIBLE
                binding.tvOutlineMain.text = displayMainText
                binding.tvOutlineMain.setTextColor(accent)
                binding.tvOutlineMeta.text = buildList {
                    if (!isTimerActive && showSeconds) add(":${formatted.second}")
                    if (!isTimerActive && formatted.amPm.isNotEmpty()) add(formatted.amPm)
                }.joinToString("  ")
                binding.tvOutlineMeta.setTextColor(secondaryDim)
                binding.tvOutlineMeta.visibility = if (binding.tvOutlineMeta.text.isNotEmpty()) View.VISIBLE else View.GONE
            }

            Prefs.STYLE_ANALOG -> {
                binding.clockAnalog.visibility = View.VISIBLE
                binding.analogClockView.setColors(
                    accent = accent,
                    primary = primaryDim,
                    dimTick = ContextCompat.getColor(context, R.color.divider_subtle)
                )
                binding.analogClockView.setTime(
                    hour24 = cal.get(Calendar.HOUR_OF_DAY),
                    minute = cal.get(Calendar.MINUTE),
                    second = cal.get(Calendar.SECOND),
                    showSeconds = showSeconds
                )
            }

            Prefs.STYLE_RETRO_LED -> {
                binding.clockRetroLed.visibility = View.VISIBLE
                binding.sevenSegmentView.setColors(
                    lit = accent,
                    ghost = ghostPixelColor(prefs, isNightActive)
                )
                binding.sevenSegmentView.setTime(displayHour, displayMinute, showColon = true)
            }

            Prefs.STYLE_WORD_CLOCK -> {
                binding.clockWord.visibility = View.VISIBLE
                val words = WordClockFormatter.format(
                    cal.get(Calendar.HOUR_OF_DAY),
                    cal.get(Calendar.MINUTE)
                )
                binding.tvWordLine1.text = words.line1
                binding.tvWordLine1.setTextColor(accent)
                binding.tvWordLine2.text = words.line2
                binding.tvWordLine2.setTextColor(primaryDim)
                binding.tvWordLine3.text = words.line3
                binding.tvWordLine3.setTextColor(secondaryDim)
                binding.tvWordLine3.visibility = if (words.line3.isNotEmpty()) View.VISIBLE else View.GONE
            }

            Prefs.STYLE_DOT_MATRIX -> {
                binding.clockDotMatrix.visibility = View.VISIBLE
                binding.dotMatrixView.setColors(lit = accent, ghost = ghostPixelColor(prefs, isNightActive))
                binding.dotMatrixView.setTime(displayHour, displayMinute)
            }

            Prefs.STYLE_BINARY -> {
                binding.clockBinary.visibility = View.VISIBLE
                binding.binaryClockView.setColors(lit = accent, ghost = ghostPixelColor(prefs, isNightActive))
                binding.binaryClockView.setTime(
                    hour24 = cal.get(Calendar.HOUR_OF_DAY),
                    minute = cal.get(Calendar.MINUTE)
                )
            }

            Prefs.STYLE_RADIAL -> {
                binding.clockRadial.visibility = View.VISIBLE
                binding.radialRingsView.setColors(
                    accent = accent,
                    primary = primaryDim,
                    secondary = secondaryDim,
                    track = ContextCompat.getColor(context, R.color.divider_subtle)
                )
                binding.radialRingsView.setTime(
                    hourStr = formatted.hour,
                    minuteStr = formatted.minute,
                    second = cal.get(Calendar.SECOND),
                    showSeconds = showSeconds,
                    minuteOfHour = cal.get(Calendar.MINUTE)
                )
            }

            Prefs.STYLE_FLIP -> {
                binding.clockFlip.visibility = View.VISIBLE
                val card = if (isNightActive || prefs.burnInProtection) 0xFF060608.toInt() else 0xFF111114.toInt()
                binding.flipClockView.setColors(
                    accent = accent,
                    primary = primaryDim,
                    card = card,
                    seam = ContextCompat.getColor(context, R.color.divider_subtle)
                )
                binding.flipClockView.setTime(displayHour, displayMinute)
            }

            Prefs.STYLE_SERIF -> {
                binding.clockSerif.visibility = View.VISIBLE
                binding.tvSerifMain.text = displayMainText
                binding.tvSerifMain.setTextColor(accent)
                val meta = if (!isTimerActive) metaText(showSeconds, formatted.second, formatted.amPm) else ""
                binding.tvSerifMeta.text = meta
                binding.tvSerifMeta.setTextColor(secondaryDim)
                binding.tvSerifMeta.visibility = if (meta.isEmpty()) View.GONE else View.VISIBLE
            }

            Prefs.STYLE_SPLIT -> {
                binding.clockSplit.visibility = View.VISIBLE
                binding.tvSplitHour.text = displayHour
                binding.tvSplitHour.setTextColor(accent)
                binding.tvSplitMinute.text = displayMinute
                binding.tvSplitMinute.setTextColor(primaryDim)
                val meta = if (!isTimerActive) metaText(showSeconds, formatted.second, formatted.amPm) else ""
                binding.tvSplitMeta.text = meta
                binding.tvSplitMeta.setTextColor(secondaryDim)
                binding.tvSplitMeta.visibility = if (meta.isEmpty()) View.GONE else View.VISIBLE
            }

            Prefs.STYLE_DAY_PROGRESS -> {
                binding.clockDay.visibility = View.VISIBLE
                binding.tvDayTime.text = displayMainText
                binding.tvDayTime.setTextColor(accent)
                val fraction = TimeFormatters.dayProgressFraction(
                    hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
                    minute = cal.get(Calendar.MINUTE)
                )
                binding.dayProgressView.setColors(
                    accent = accent,
                    track = ContextCompat.getColor(context, R.color.divider_subtle)
                )
                binding.dayProgressView.setProgress(fraction)
                binding.tvDayCaption.text = context.getString(
                    R.string.face_day_progress,
                    (fraction * 100).toInt().coerceIn(0, 100)
                )
                binding.tvDayCaption.setTextColor(secondaryDim)
            }

            Prefs.STYLE_BOLD_STAND -> {
                binding.clockHorizontal.visibility = View.VISIBLE
                if (binding.tvTimeMain.typeface !== mediumTypeface) {
                    binding.tvTimeMain.typeface = mediumTypeface
                }
                binding.tvTimeMain.text = displayMainText
                binding.tvTimeMain.setTextColor(accent)
                renderHorizontalMeta(binding, if (isTimerActive) false else showSeconds, formatted.second, if (isTimerActive) "" else formatted.amPm, secondaryDim)
            }

            else -> {
                binding.clockHorizontal.visibility = View.VISIBLE
                if (binding.tvTimeMain.typeface !== thinTypeface) {
                    binding.tvTimeMain.typeface = thinTypeface
                }
                binding.tvTimeMain.text = displayMainText
                binding.tvTimeMain.setTextColor(accent)
                renderHorizontalMeta(binding, if (isTimerActive) false else showSeconds, formatted.second, if (isTimerActive) "" else formatted.amPm, secondaryDim)
            }
        }
    }

    private fun ghostPixelColor(prefs: Prefs, isNightActive: Boolean): Int =
        if (isNightActive || prefs.burnInProtection) 0xFF000000.toInt() else 0xFF09090C.toInt()

    private fun metaText(showSeconds: Boolean, second: String, amPm: String): String =
        buildList {
            if (showSeconds) add(":$second")
            if (amPm.isNotEmpty()) add(amPm)
        }.joinToString("  ")

    private fun renderHorizontalMeta(
        binding: ActivityMainBinding,
        showSeconds: Boolean,
        second: String,
        amPm: String,
        color: Int
    ) {
        if (showSeconds) {
            binding.tvSeconds.text = second
            binding.tvSeconds.setTextColor(color)
            binding.tvSeconds.visibility = View.VISIBLE
        } else {
            binding.tvSeconds.visibility = View.GONE
        }
        if (amPm.isNotEmpty()) {
            binding.tvAmPm.text = amPm
            binding.tvAmPm.setTextColor(color)
            binding.tvAmPm.visibility = View.VISIBLE
        } else {
            binding.tvAmPm.visibility = View.GONE
        }
    }
}
