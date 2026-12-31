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

    fun formatPresetLabel(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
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
