package com.deskwatch.app.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class FormattedClock(
    val hour: String,
    val minute: String,
    val second: String,
    val amPm: String,
    val dateLine: String
)

object TimeFormatters {

    private var cachedLocale: Locale? = null
    private var cachedDateFormat: SimpleDateFormat? = null

    @Synchronized
    private fun dateFormatFor(locale: Locale): SimpleDateFormat {
        val current = cachedDateFormat
        if (current != null && cachedLocale == locale) {
            return current
        }
        return SimpleDateFormat("EEE, d MMM", locale).also {
            cachedLocale = locale
            cachedDateFormat = it
        }
    }

    fun formatClock(calendar: Calendar, use24Hour: Boolean, locale: Locale = Locale.getDefault()): FormattedClock {
        val rawHour = calendar.get(Calendar.HOUR_OF_DAY)
        val displayHour = if (use24Hour) {
            rawHour
        } else {
            val h = rawHour % 12
            if (h == 0) 12 else h
        }

        val hourStr = if (use24Hour) {
            String.format(Locale.US, "%02d", displayHour)
        } else {
            displayHour.toString()
        }
        val minStr = String.format(Locale.US, "%02d", calendar.get(Calendar.MINUTE))
        val secStr = String.format(Locale.US, "%02d", calendar.get(Calendar.SECOND))
        val amPm = if (use24Hour) "" else if (rawHour < 12) "AM" else "PM"

        val dateLine = dateFormatFor(locale).format(calendar.time).uppercase(locale)

        return FormattedClock(hourStr, minStr, secStr, amPm, dateLine)
    }

    fun formatTimeShort(hour24: Int, minute: Int, use24Hour: Boolean): String {
        return if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", hour24, minute)
        } else {
            val h = (hour24 % 12).let { if (it == 0) 12 else it }
            val amPm = if (hour24 < 12) "AM" else "PM"
            String.format(Locale.US, "%d:%02d %s", h, minute, amPm)
        }
    }

    fun formatTimeShort(wallClockMillis: Long, use24Hour: Boolean): String {
        val cal = Calendar.getInstance().apply { timeInMillis = wallClockMillis }
        return formatTimeShort(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), use24Hour)
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = ((durationMs + 999L) / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    /** Share of the day already spent, for the day-progress face: 0.0 at 00:00, ~1.0 at 23:59. */
    fun dayProgressFraction(hourOfDay: Int, minute: Int): Float {
        val minutes = (hourOfDay.coerceIn(0, 23) * 60 + minute.coerceIn(0, 59))
        return minutes / 1440f
    }

    /**
     * Minute-precision countdown for the battery-saving AOD path, e.g. `23 min`, `1 h 05`.
     * Rounding up means a running timer never reads `0 min` before it is actually done.
     */
    fun formatDurationCoarse(durationMs: Long): String {
        val totalMinutes = ((durationMs.coerceAtLeast(0L) + 59_999L) / 60_000L)
        if (totalMinutes <= 0L) return "0 min"
        if (totalMinutes < 60L) return "$totalMinutes min"
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return if (minutes == 0L) "$hours h" else String.format(Locale.US, "%d h %02d", hours, minutes)
    }

    fun formatPresetLabel(durationMs: Long): String {        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return buildString {
            if (hours > 0) append("${hours}h")
            if (minutes > 0) {
                if (isNotEmpty()) append(" ")
                append("${minutes}m")
            }
            if (seconds > 0 || isEmpty()) {
                if (isNotEmpty()) append(" ")
                append("${seconds}s")
            }
        }
    }

    private val durationLabelPattern = Regex(
        """^(\d+)\s*(s|sec|secs|second|seconds|m|min|mins|minute|minutes|h|hr|hrs|hour|hours)$""",
        RegexOption.IGNORE_CASE
    )

    /**
     * True when a preset name is nothing but the duration spelled out, e.g. `3 min` for 180000ms.
     * The grid shows the duration on its own already, so those names would only repeat it.
     */
    fun isDurationOnlyLabel(label: String, durationMs: Long): Boolean {
        val match = durationLabelPattern.matchEntire(label.trim()) ?: return false
        val amount = match.groupValues[1].toLongOrNull() ?: return false
        val unitMs = when (match.groupValues[2].lowercase().first()) {
            's' -> 1_000L
            'm' -> 60_000L
            else -> 3_600_000L
        }
        return amount * unitMs == durationMs
    }

    fun formatTimeUntil(targetMillis: Long, nowMillis: Long): String {
        val diffMin = ((targetMillis - nowMillis) / 60_000L).coerceAtLeast(0L)
        if (diffMin < 1L) return "< 1m"
        val days = diffMin / (60L * 24L)
        val hours = (diffMin % (60L * 24L)) / 60L
        val mins = diffMin % 60L
        return buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0) append("${hours}h ")
            if (mins > 0 || isEmpty()) append("${mins}m")
        }.trim()
    }

    fun isWithinNightWindow(hourOfDay: Int, startHour: Int, endHour: Int): Boolean {
        val h = ((hourOfDay % 24) + 24) % 24
        val start = ((startHour % 24) + 24) % 24
        val end = ((endHour % 24) + 24) % 24
        if (start == end) return false
        return if (start < end) {
            h in start until end
        } else {
            h >= start || h < end
        }
    }

    fun formatDateStamp(millis: Long, locale: Locale = Locale.getDefault()): String {
        return dateFormatFor(locale).format(Date(millis))
    }
}
