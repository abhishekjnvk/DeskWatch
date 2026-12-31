package com.deskwatch.app.alarm

import com.deskwatch.app.data.AlarmItem
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

/**
 * Pure JVM helper that calculates the exact next trigger wall-clock timestamp for an alarm.
 */
object AlarmTimeCalculator {

    /**
     * Computes the next raw occurrence ignoring [AlarmItem.skipNextTriggerMillis].
     */
    fun computeRawNextTriggerMillis(
        alarm: AlarmItem,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val candidate = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (!alarm.isRepeating) {
            if (candidate.timeInMillis <= nowMillis) {
                candidate.add(Calendar.DAY_OF_YEAR, 1)
            }
            return candidate.timeInMillis
        }

        for (dayOffset in 0..7) {
            val check = (candidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            if (check.timeInMillis <= nowMillis) continue
            val dayOfWeek = check.get(Calendar.DAY_OF_WEEK)
            if (alarm.isDayEnabled(dayOfWeek)) {
                return check.timeInMillis
            }
        }

        candidate.add(Calendar.DAY_OF_YEAR, 1)
        return candidate.timeInMillis
    }

    /**
     * Computes the next trigger timestamp, advancing past a skipped repeating occurrence when active.
     */
    fun computeNextTriggerMillis(
        alarm: AlarmItem,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val rawNext = computeRawNextTriggerMillis(alarm, nowMillis, timeZone)
        if (alarm.isRepeating && alarm.skipNextTriggerMillis > 0L && abs(rawNext - alarm.skipNextTriggerMillis) <= 60_000L) {
            return computeRawNextTriggerMillis(alarm, rawNext + 60_000L, timeZone)
        }
        return rawNext
    }

    fun findNextUpcoming(
        alarms: List<AlarmItem>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<AlarmItem, Long>? {
        return alarms
            .filter { it.enabled }
            .map { it to computeNextTriggerMillis(it, nowMillis, timeZone) }
            .minByOrNull { it.second }
    }
}
