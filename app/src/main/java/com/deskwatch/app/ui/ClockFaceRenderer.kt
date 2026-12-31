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
 * so all 7 OLED-efficient watch faces render identically everywhere with zero per-tick allocations.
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
        forceHideSeconds: Boolean = false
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

        binding.tvDate.text = formatted.dateLine
        binding.tvDate.visibility = if (prefs.showDate) View.VISIBLE else View.GONE
        binding.tvDate.setTextColor(secondaryDim)
        binding.tvNightBadge.visibility = if (isNightActive) View.VISIBLE else View.GONE

        // Hide all face containers first
        binding.clockHorizontal.visibility = View.GONE
        binding.clockStacked.visibility = View.GONE
        binding.clockOutline.visibility = View.GONE
        binding.clockAnalog.visibility = View.GONE
        binding.clockRetroLed.visibility = View.GONE
        binding.clockWord.visibility = View.GONE

        when (prefs.clockStyle) {
            Prefs.STYLE_STACKED -> {
                binding.clockStacked.visibility = View.VISIBLE
                binding.tvStackHour.text = formatted.hour
                binding.tvStackMinute.text = formatted.minute
                binding.tvStackHour.setTextColor(accent)
                binding.tvStackMinute.setTextColor(primaryDim)
                val metaParts = buildList {
                    if (showSeconds) add(":${formatted.second}")
                    if (formatted.amPm.isNotEmpty()) add(formatted.amPm)
                }
                binding.tvStackMeta.text = metaParts.joinToString("  ")
                binding.tvStackMeta.setTextColor(secondaryDim)
                binding.tvStackMeta.visibility = if (metaParts.isNotEmpty()) View.VISIBLE else View.GONE
            }

            Prefs.STYLE_OUTLINE -> {
                binding.clockOutline.visibility = View.VISIBLE
                binding.tvOutlineMain.text = "${formatted.hour}:${formatted.minute}"
                binding.tvOutlineMain.setTextColor(accent)
                binding.tvOutlineMeta.text = buildList {
                    if (showSeconds) add(":${formatted.second}")
                    if (formatted.amPm.isNotEmpty()) add(formatted.amPm)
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
                // Keep unlit ghost segments pure black at night or with burn-in guard for zero OLED wear
                val ghost = if (isNightActive || prefs.burnInProtection) {
                    0xFF000000.toInt()
                } else {
                    0xFF09090C.toInt()
                }
                binding.sevenSegmentView.setColors(lit = accent, ghost = ghost)
                binding.sevenSegmentView.setTime(formatted.hour, formatted.minute, showColon = true)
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

            Prefs.STYLE_BOLD_STAND -> {
                binding.clockHorizontal.visibility = View.VISIBLE
                if (binding.tvTimeMain.typeface !== mediumTypeface) {
                    binding.tvTimeMain.typeface = mediumTypeface
                }
                binding.tvTimeMain.text = "${formatted.hour}:${formatted.minute}"
                binding.tvTimeMain.setTextColor(accent)
                renderHorizontalMeta(binding, showSeconds, formatted.second, formatted.amPm, secondaryDim)
            }

            else -> {
                binding.clockHorizontal.visibility = View.VISIBLE
                if (binding.tvTimeMain.typeface !== thinTypeface) {
                    binding.tvTimeMain.typeface = thinTypeface
                }
                binding.tvTimeMain.text = "${formatted.hour}:${formatted.minute}"
                binding.tvTimeMain.setTextColor(accent)
                renderHorizontalMeta(binding, showSeconds, formatted.second, formatted.amPm, secondaryDim)
            }
        }
    }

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
