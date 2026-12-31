package com.deskwatch.app

import com.deskwatch.app.alarm.AlarmTimeCalculator
import com.deskwatch.app.core.BurnInShifter
import com.deskwatch.app.core.RotationFollower
import com.deskwatch.app.core.DurationDraft
import com.deskwatch.app.core.OrientationSensor
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.core.WordClockFormatter
import com.deskwatch.app.data.AlarmItem
import com.deskwatch.app.data.TimerPreset
import com.deskwatch.app.data.TimerStore
import com.deskwatch.app.ui.views.ScaledPreviewHost
import android.content.pm.ActivityInfo
import android.view.Surface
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


    @Test
    fun physicalRotationMapsToScreenOrientation() {
        val g = 9.81f
        // Portrait upright, then rotated a quarter turn to each landscape side
        assertEquals(Surface.ROTATION_0, OrientationSensor.rotationFor(0f, g, 0f))
        assertEquals(Surface.ROTATION_90, OrientationSensor.rotationFor(g, 0f, 0f))
        assertEquals(Surface.ROTATION_270, OrientationSensor.rotationFor(-g, 0f, 0f))
        assertEquals(Surface.ROTATION_180, OrientationSensor.rotationFor(0f, -g, 0f))

        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            OrientationSensor.screenOrientationFor(Surface.ROTATION_90)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT,
            OrientationSensor.screenOrientationFor(Surface.ROTATION_180)
        )
        // Lying flat on a desk must never flip the screen
        assertEquals(OrientationSensor.ROTATION_UNKNOWN, OrientationSensor.rotationFor(0f, 0f, g))
        assertTrue(OrientationSensor.isLandscape(Surface.ROTATION_270))
        assertFalse(OrientationSensor.isLandscape(Surface.ROTATION_0))
    }

    @Test
    fun rotationHysteresisPreventsFlipFlop() {
        val g = 9.81f
        fun tilt(degrees: Double): Pair<Float, Float> {
            val radians = Math.toRadians(degrees)
            return (g * kotlin.math.sin(radians)).toFloat() to
                (g * kotlin.math.cos(radians)).toFloat()
        }

        // Parked near the diagonal: portrait stays portrait, landscape stays landscape
        val (x50, y50) = tilt(50.0)
        assertEquals(
            Surface.ROTATION_0,
            OrientationSensor.rotationFor(x50, y50, 0f, Surface.ROTATION_0)
        )
        assertEquals(
            Surface.ROTATION_90,
            OrientationSensor.rotationFor(x50, y50, 0f, Surface.ROTATION_90)
        )

        // A decisive tilt still rotates, in both directions
        val (x70, y70) = tilt(70.0)
        assertEquals(
            Surface.ROTATION_90,
            OrientationSensor.rotationFor(x70, y70, 0f, Surface.ROTATION_0)
        )
        val (x20, y20) = tilt(20.0)
        assertEquals(
            Surface.ROTATION_0,
            OrientationSensor.rotationFor(x20, y20, 0f, Surface.ROTATION_90)
        )

        // Mirroring the landscape side needs a firm tilt, otherwise the edge keeps its side
        val (xNeg50, yNeg50) = (-x50) to y50
        assertEquals(
            Surface.ROTATION_90,
            OrientationSensor.rotationFor(xNeg50, yNeg50, 0f, Surface.ROTATION_90)
        )
        assertEquals(
            Surface.ROTATION_270,
            OrientationSensor.rotationFor(-x70, y70, 0f, Surface.ROTATION_90)
        )
    }

    @Test
    fun timerShowsMinutesAndSecondsPlusHoursWhenLong() {
        // Under an hour: minutes:seconds
        assertEquals("00:05", TimeFormatters.formatDuration(5_000L))
        assertEquals("01:05", TimeFormatters.formatDuration(65_000L))
        assertEquals("59:59", TimeFormatters.formatDuration(59 * 60_000L + 59_000L))
        // An hour or more: hours:minutes:seconds
        assertEquals("1:00:00", TimeFormatters.formatDuration(60 * 60_000L))
        assertEquals("1:05:09", TimeFormatters.formatDuration(65 * 60_000L + 9_000L))
        assertEquals("10:00:00", TimeFormatters.formatDuration(600 * 60_000L))
    }

    @Test
    fun dayProgressTracksTheFractionOfDay() {
        assertEquals(0f, TimeFormatters.dayProgressFraction(0, 0), 0.0001f)
        assertEquals(0.5f, TimeFormatters.dayProgressFraction(12, 0), 0.0001f)
        assertEquals(0.75f, TimeFormatters.dayProgressFraction(18, 0), 0.0001f)
        assertTrue(TimeFormatters.dayProgressFraction(23, 59) < 1f)
    }

    @Test
    fun coarseCountdownRoundsUpToTheMinute() {
        assertEquals("0 min", TimeFormatters.formatDurationCoarse(0L))
        assertEquals("1 min", TimeFormatters.formatDurationCoarse(1L))
        assertEquals("1 min", TimeFormatters.formatDurationCoarse(60_000L))
        assertEquals("2 min", TimeFormatters.formatDurationCoarse(61_000L))
        assertEquals("59 min", TimeFormatters.formatDurationCoarse(59 * 60_000L))
        assertEquals("1 h", TimeFormatters.formatDurationCoarse(60 * 60_000L))
        assertEquals("1 h 05", TimeFormatters.formatDurationCoarse(65 * 60_000L))
        assertEquals("2 h 30", TimeFormatters.formatDurationCoarse(150 * 60_000L))
    }

    @Test
    fun watchFacePreviewScaleFitsWithoutUpscaling() {
        // Small face inside a large host stays at 100% (never blurry or oversized)
        assertEquals(1f, ScaledPreviewHost.fitScale(280, 120, 300, 188), 0.001f)
        // Tall face (stacked large) is limited by the host height
        assertEquals(0.45f, ScaledPreviewHost.fitScale(300, 400, 300, 180), 0.001f)
        // Wide face (landscape) is limited by the host width
        assertEquals(0.75f, ScaledPreviewHost.fitScale(400, 100, 300, 188), 0.001f)
        // Degenerate measurements never divide by zero
        assertEquals(1f, ScaledPreviewHost.fitScale(0, 400, 300, 180), 0.001f)
        assertEquals(1f, ScaledPreviewHost.fitScale(300, 400, 0, 180), 0.001f)
    }

    @Test
    fun deletingPresetsKeepsOrderAndLeavesTheRest() {
        val builtIns = TimerStore.BUILT_IN_PRESETS
        val custom = listOf(TimerPreset("custom_1", "Tea", 210_000L))
        val removedId = builtIns[1].id

        val visible = TimerStore.visiblePresets(builtIns, setOf(removedId), custom)

        assertEquals(builtIns.size + custom.size - 1, visible.size)
        assertTrue(visible.none { it.id == removedId })
        assertEquals(custom.single(), visible.last())
        // Undoing the delete puts it back in its original slot
        val restored = TimerStore.visiblePresets(builtIns, emptySet(), custom)
        assertEquals(builtIns[1], restored[1])
    }

    @Test
    fun secondaryScreensStartInTheClocksOrientation() {
        val fullSensor = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR

        // Clock rotated to landscape by the accelerometer: the child opens landscape, not portrait.
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            RotationFollower.initialRequestedOrientation(
                sensorMode = true,
                platformOrientation = fullSensor,
                hasAccelerometer = true,
                lastSensorRotation = Surface.ROTATION_90,
                landscapeOnly = false,
                displayRotation = Surface.ROTATION_0
            )
        )

        // A fixed orientation in settings always wins.
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            RotationFollower.initialRequestedOrientation(
                sensorMode = false,
                platformOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                hasAccelerometer = true,
                lastSensorRotation = Surface.ROTATION_90,
                landscapeOnly = false,
                displayRotation = Surface.ROTATION_90
            )
        )

        // No sensor decision yet: match whatever the clock is showing right now.
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
            RotationFollower.initialRequestedOrientation(
                sensorMode = true,
                platformOrientation = fullSensor,
                hasAccelerometer = true,
                lastSensorRotation = -1,
                landscapeOnly = false,
                displayRotation = Surface.ROTATION_270
            )
        )

        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            RotationFollower.initialRequestedOrientation(
                sensorMode = true,
                platformOrientation = fullSensor,
                hasAccelerometer = true,
                lastSensorRotation = -1,
                landscapeOnly = false,
                displayRotation = Surface.ROTATION_0
            )
        )

        // Landscape-only mode never opens a child screen in portrait.
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            RotationFollower.initialRequestedOrientation(
                sensorMode = true,
                platformOrientation = fullSensor,
                hasAccelerometer = true,
                lastSensorRotation = -1,
                landscapeOnly = true,
                displayRotation = Surface.ROTATION_0
            )
        )
    }

    @Test
    fun presetNamesThatOnlySpellOutTheDurationAreTreatedAsDuplicates() {
        assertTrue(TimeFormatters.isDurationOnlyLabel("3 min", 180_000L))
        assertTrue(TimeFormatters.isDurationOnlyLabel("1 hour", 3_600_000L))
        assertTrue(TimeFormatters.isDurationOnlyLabel("25m", 1_500_000L))
        assertTrue(TimeFormatters.isDurationOnlyLabel("45", 0L).not())
        assertTrue(TimeFormatters.isDurationOnlyLabel("3 min", 60_000L).not())
        assertTrue(TimeFormatters.isDurationOnlyLabel("Pomodoro", 1_500_000L).not())
        assertTrue(TimeFormatters.isDurationOnlyLabel("Tea", 210_000L).not())
    }

    @Test
    fun timerSteppersWrapInsideTheirRange() {
        // Hours roll 23 -> 00 and 00 -> 23
        assertEquals(0, DurationDraft(23, 0, 0).adjustHours(1).hours)
        assertEquals(23, DurationDraft(0, 0, 0).adjustHours(-1).hours)
        // Minutes and seconds roll at 60
        assertEquals(0, DurationDraft(0, 59, 0).adjustMinutes(1).minutes)
        assertEquals(59, DurationDraft(0, 0, 0).adjustSeconds(-1).seconds)
        assertEquals(58, DurationDraft(0, 0, 59).adjustSeconds(-1).seconds)
        assertEquals(1, DurationDraft(0, 0, 0).adjustSeconds(1).seconds)
        assertEquals(0, DurationDraft.step(0, 59, 0))
    }

    @Test
    fun timerDraftTotalsAndEmptiness() {
        assertEquals(300_000L, DurationDraft().totalMs)
        assertEquals(3_930_000L, DurationDraft(1, 5, 30).totalMs)
        assertTrue(DurationDraft(0, 0, 0).isEmpty)
        assertFalse(DurationDraft(0, 0, 1).isEmpty)
    }
}
