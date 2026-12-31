package com.deskwatch.app

import com.deskwatch.app.alarm.AlarmTimeCalculator
import com.deskwatch.app.core.BurnInShifter
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.core.WordClockFormatter
import com.deskwatch.app.data.AlarmItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class DeskWatchLogicTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun calAt(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(utc).apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun oneTimeAlarmSchedulesTodayIfFuture() {
        val now = calAt(2026, Calendar.DECEMBER, 30, 6, 30)
        val alarm = AlarmItem(id = 1, hour = 7, minute = 0, repeatDaysMask = 0)
        val next = AlarmTimeCalculator.computeNextTriggerMillis(alarm, now, utc)
        assertEquals(calAt(2026, Calendar.DECEMBER, 30, 7, 0), next)
    }

    @Test
    fun oneTimeAlarmRollsToTomorrowIfPassed() {
        val now = calAt(2026, Calendar.DECEMBER, 30, 7, 15)
        val alarm = AlarmItem(id = 1, hour = 7, minute = 0, repeatDaysMask = 0)
        val next = AlarmTimeCalculator.computeNextTriggerMillis(alarm, now, utc)
        assertEquals(calAt(2026, Calendar.DECEMBER, 31, 7, 0), next)
    }

    @Test
    fun weekdayAlarmSkipsWeekend() {
        val saturday = calAt(2026, Calendar.DECEMBER, 26, 8, 0)
        val alarm = AlarmItem(id = 2, hour = 7, minute = 0, repeatDaysMask = AlarmItem.MASK_WEEKDAYS)
        val next = AlarmTimeCalculator.computeNextTriggerMillis(alarm, saturday, utc)
        assertEquals(calAt(2026, Calendar.DECEMBER, 28, 7, 0), next)
    }

    @Test
    fun skipNextAdvancesRepeatingAlarmByOneOccurrence() {
        // 2026-12-30 is Wednesday 06:00 UTC -> raw next is Wed 07:00, skipped -> Thu 2026-12-31 07:00
        val now = calAt(2026, Calendar.DECEMBER, 30, 6, 0)
        val wed0700 = calAt(2026, Calendar.DECEMBER, 30, 7, 0)
        val alarm = AlarmItem(
            id = 4,
            hour = 7,
            minute = 0,
            repeatDaysMask = AlarmItem.MASK_WEEKDAYS,
            skipNextTriggerMillis = wed0700
        )
        val next = AlarmTimeCalculator.computeNextTriggerMillis(alarm, now, utc)
        assertEquals(calAt(2026, Calendar.DECEMBER, 31, 7, 0), next)
    }

    @Test
    fun findNextUpcomingIgnoresDisabledAlarms() {
        val now = calAt(2026, Calendar.DECEMBER, 30, 6, 0)
        val alarms = listOf(
            AlarmItem(id = 1, hour = 6, minute = 15, enabled = false),
            AlarmItem(id = 2, hour = 8, minute = 0, enabled = true),
            AlarmItem(id = 3, hour = 7, minute = 30, enabled = true)
        )
        val next = AlarmTimeCalculator.findNextUpcoming(alarms, now, utc)
        assertNotNull(next)
        assertEquals(3, next!!.first.id)
    }

    @Test
    fun nightWindowHandlesOvernightRange() {
        assertTrue(TimeFormatters.isWithinNightWindow(22, 22, 7))
        assertTrue(TimeFormatters.isWithinNightWindow(0, 22, 7))
        assertTrue(TimeFormatters.isWithinNightWindow(6, 22, 7))
        assertFalse(TimeFormatters.isWithinNightWindow(7, 22, 7))
        assertFalse(TimeFormatters.isWithinNightWindow(14, 22, 7))
    }

    @Test
    fun clockFormattingRespects12hAnd24h() {
        val midnight = Calendar.getInstance(utc).apply {
            timeInMillis = calAt(2026, Calendar.DECEMBER, 30, 0, 5)
        }
        val f24 = TimeFormatters.formatClock(midnight, true, Locale.US)
        assertEquals("00", f24.hour)
        assertEquals("05", f24.minute)
        assertEquals("", f24.amPm)

        val f12 = TimeFormatters.formatClock(midnight, false, Locale.US)
        assertEquals("12", f12.hour)
        assertEquals("05", f12.minute)
        assertEquals("AM", f12.amPm)
    }

    @Test
    fun wordClockFormatsCleanly() {
        assertEquals(WordClockFormatter.WordTime("TEN", "THIRTY", "FIVE"), WordClockFormatter.format(10, 35))
        assertEquals(WordClockFormatter.WordTime("NINE", "O'CLOCK", ""), WordClockFormatter.format(9, 0))
        assertEquals(WordClockFormatter.WordTime("TWELVE", "OH", "FIVE"), WordClockFormatter.format(0, 5))
        assertEquals(WordClockFormatter.WordTime("TWO", "FIFTEEN", ""), WordClockFormatter.format(14, 15))
    }

    @Test
    fun durationAndPresetFormatting() {
        assertEquals("05:00", TimeFormatters.formatDuration(300_000L))
        assertEquals("1:02:03", TimeFormatters.formatDuration(3_723_000L))
        assertEquals("25m", TimeFormatters.formatPresetLabel(1_500_000L))
        assertEquals("1h 30m", TimeFormatters.formatPresetLabel(5_400_000L))
        assertEquals("45s", TimeFormatters.formatPresetLabel(45_000L))
    }

    @Test
    fun burnInShifterStaysWithinBoundsAndMoves() {
        val p0 = BurnInShifter.computeOffset(0L)
        val p1 = BurnInShifter.computeOffset(1L)
        val p2 = BurnInShifter.computeOffset(15L)
        val p3 = BurnInShifter.computeOffset(720L)
        assertTrue(kotlin.math.abs(p0.xDp) <= 24.01f && kotlin.math.abs(p0.yDp) <= 20.01f)
        assertTrue(kotlin.math.abs(p2.xDp) <= 24.01f && kotlin.math.abs(p2.yDp) <= 20.01f)
        assertTrue(kotlin.math.abs(p3.xDp) <= 24.01f && kotlin.math.abs(p3.yDp) <= 20.01f)
        assertTrue(p0.xDp != p1.xDp || p0.yDp != p1.yDp)

        val dayAlpha = BurnInShifter.computeSafeAlpha(30L, isNightActive = false)
        val nightAlpha = BurnInShifter.computeSafeAlpha(30L, isNightActive = true)
        assertTrue(dayAlpha in 0.79f..0.97f)
        assertEquals(0.72f, nightAlpha, 0.001f)
    }

    @Test
    fun pixelShiftPatternsAndClamping() {
        val gridPoints = (0L until 25L).map {
            BurnInShifter.computeOffset(it, 24f, 20f, BurnInShifter.Pattern.GRID)
        }.toSet()
        assertEquals(25, gridPoints.size)
        assertTrue(gridPoints.all { kotlin.math.abs(it.xDp) <= 24.01f && kotlin.math.abs(it.yDp) <= 20.01f })

        val quadPoints = (0L until 9L).map {
            BurnInShifter.computeOffset(it, 40f, 30f, BurnInShifter.Pattern.QUADRANTS)
        }.toSet()
        assertEquals(9, quadPoints.size)
        assertTrue(quadPoints.all { kotlin.math.abs(it.xDp) <= 40.01f && kotlin.math.abs(it.yDp) <= 30.01f })

        // Clamping: parent=400px, child=360px, margin=10px => availableHalf = (40/2 - 10) = 10px
        assertEquals(10f, BurnInShifter.clampPx(60f, 400, 360, 10f), 0.001f)
        assertEquals(-10f, BurnInShifter.clampPx(-60f, 400, 360, 10f), 0.001f)
        // Child wider than parent => clamp cleanly to 0
        assertEquals(0f, BurnInShifter.clampPx(25f, 300, 320, 8f), 0.001f)
    }
}
