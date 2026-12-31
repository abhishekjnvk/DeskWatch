package com.deskwatch.app.data

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import androidx.core.content.ContextCompat
import com.deskwatch.app.R
import com.deskwatch.app.core.StorageHelper

class Prefs(context: Context) {

    private val sp: SharedPreferences = StorageHelper.getDevicePrefs(context, PREFS_NAME)

    var clockStyle: Int
        get() = sp.getInt(KEY_CLOCK_STYLE, STYLE_HORIZONTAL)
        set(value) = sp.edit().putInt(KEY_CLOCK_STYLE, value).apply()

    var accentColorIndex: Int
        get() = sp.getInt(KEY_ACCENT_INDEX, ACCENT_AMBER)
        set(value) = sp.edit().putInt(KEY_ACCENT_INDEX, value).apply()

    var use24Hour: Boolean
        get() = sp.getBoolean(KEY_USE_24H, true)
        set(value) = sp.edit().putBoolean(KEY_USE_24H, value).apply()

    var showSeconds: Boolean
        get() = sp.getBoolean(KEY_SHOW_SECONDS, false)
        set(value) = sp.edit().putBoolean(KEY_SHOW_SECONDS, value).apply()

    var showDate: Boolean
        get() = sp.getBoolean(KEY_SHOW_DATE, true)
        set(value) = sp.edit().putBoolean(KEY_SHOW_DATE, value).apply()

    var showBattery: Boolean
        get() = sp.getBoolean(KEY_SHOW_BATTERY, true)
        set(value) = sp.edit().putBoolean(KEY_SHOW_BATTERY, value).apply()

    var showNextAlarm: Boolean
        get() = sp.getBoolean(KEY_SHOW_NEXT_ALARM, true)
        set(value) = sp.edit().putBoolean(KEY_SHOW_NEXT_ALARM, value).apply()

    var aodBrightness: Int
        get() = sp.getInt(KEY_AOD_BRIGHTNESS, 18)
        set(value) = sp.edit().putInt(KEY_AOD_BRIGHTNESS, value.coerceIn(1, 100)).apply()

    var burnInProtection: Boolean
        get() = sp.getBoolean(KEY_BURN_IN, true)
        set(value) = sp.edit().putBoolean(KEY_BURN_IN, value).apply()

    var nightDimEnabled: Boolean
        get() = sp.getBoolean(KEY_NIGHT_DIM_ENABLED, true)
        set(value) = sp.edit().putBoolean(KEY_NIGHT_DIM_ENABLED, value).apply()

    var nightStartHour: Int
        get() = sp.getInt(KEY_NIGHT_START_HOUR, 22)
        set(value) = sp.edit().putInt(KEY_NIGHT_START_HOUR, value.coerceIn(0, 23)).apply()

    var nightEndHour: Int
        get() = sp.getInt(KEY_NIGHT_END_HOUR, 7)
        set(value) = sp.edit().putInt(KEY_NIGHT_END_HOUR, value.coerceIn(0, 23)).apply()

    var nightBrightness: Int
        get() = sp.getInt(KEY_NIGHT_BRIGHTNESS, 5)
        set(value) = sp.edit().putInt(KEY_NIGHT_BRIGHTNESS, value.coerceIn(1, 100)).apply()

    var nightAmberShift: Boolean
        get() = sp.getBoolean(KEY_NIGHT_AMBER_SHIFT, true)
        set(value) = sp.edit().putBoolean(KEY_NIGHT_AMBER_SHIFT, value).apply()

    var keepOnChargingOnly: Boolean
        get() = sp.getBoolean(KEY_KEEP_ON_CHARGING_ONLY, false)
        set(value) = sp.edit().putBoolean(KEY_KEEP_ON_CHARGING_ONLY, value).apply()

    var lowBatteryAutoSleep: Boolean
        get() = sp.getBoolean(KEY_LOW_BATT_SLEEP, true)
        set(value) = sp.edit().putBoolean(KEY_LOW_BATT_SLEEP, value).apply()

    /** Keep the AOD timer pill ticking every second instead of showing whole minutes. */
    var timerShowSecondsAod: Boolean
        get() = sp.getBoolean(KEY_TIMER_SAVER_AOD, true)
        set(value) = sp.edit().putBoolean(KEY_TIMER_SAVER_AOD, value).apply()

    // New settings
    var lightSensorAutoDim: Boolean
        get() = sp.getBoolean(KEY_LIGHT_SENSOR_AUTO_DIM, false)
        set(value) = sp.edit().putBoolean(KEY_LIGHT_SENSOR_AUTO_DIM, value).apply()

    var tempWarningEnabled: Boolean
        get() = sp.getBoolean(KEY_TEMP_WARNING_ENABLED, true)
        set(value) = sp.edit().putBoolean(KEY_TEMP_WARNING_ENABLED, value).apply()

    var chargeReminder80: Boolean
        get() = sp.getBoolean(KEY_CHARGE_REMINDER_80, false)
        set(value) = sp.edit().putBoolean(KEY_CHARGE_REMINDER_80, value).apply()

    /** Index into LCD timeout options: 0=Off, 1=15s, 2=30s, 3=60s, 4=2m */
    var lcdPeekTimeoutIndex: Int
        get() = sp.getInt(KEY_LCD_PEEK_TIMEOUT, 0)
        set(value) = sp.edit().putInt(KEY_LCD_PEEK_TIMEOUT, value.coerceIn(0, 4)).apply()

    /** 0=Auto, 1=Landscape, 2=Reverse Landscape, 3=Sensor Landscape, 4=Portrait */
    var orientationLock: Int
        get() = sp.getInt(KEY_ORIENTATION_LOCK, ORIENT_AUTO)
        set(value) = sp.edit().putInt(KEY_ORIENTATION_LOCK, value.coerceIn(0, 4)).apply()

    /** 0=Snooze, 1=Dismiss, 2=Nothing */
    var volumeButtonAction: Int
        get() = sp.getInt(KEY_VOLUME_BTN_ACTION, VOL_SNOOZE)
        set(value) = sp.edit().putInt(KEY_VOLUME_BTN_ACTION, value.coerceIn(0, 2)).apply()

    /** 0=Off, 1=1m, 2=5m, 3=15m, 4=25m (Pomodoro) */
    var doubleTapQuickTimerIndex: Int
        get() = sp.getInt(KEY_DOUBLE_TAP_TIMER, 4)
        set(value) = sp.edit().putInt(KEY_DOUBLE_TAP_TIMER, value.coerceIn(0, 4)).apply()

    /** Break length chained after a Pomodoro run. 0 = no break prompt. */
    var pomodoroBreakMinutes: Int
        get() {
            if (sp.contains(KEY_POMODORO_BREAK_MINUTES)) {
                return sp.getInt(KEY_POMODORO_BREAK_MINUTES, POMODORO_BREAK_DEFAULT)
            }
            // Migrate the old on/off switch (was "5m break: on/off")
            val legacyEnabled = sp.getBoolean(KEY_POMODORO_AUTO_BREAK, true)
            val migrated = if (legacyEnabled) POMODORO_BREAK_DEFAULT else 0
            sp.edit().putInt(KEY_POMODORO_BREAK_MINUTES, migrated).apply()
            return migrated
        }
        set(value) = sp.edit().putInt(KEY_POMODORO_BREAK_MINUTES, value.coerceIn(0, 60)).apply()

    fun pomodoroBreakMs(): Long = pomodoroBreakMinutes * 60_000L

    /** 0=Lissajous Orbit, 1=5x5 Grid Walk, 2=Quadrant Sweep */
    var pixelShiftPattern: Int
        get() = sp.getInt(KEY_PIXEL_SHIFT_PATTERN, 0)
        set(value) = sp.edit().putInt(KEY_PIXEL_SHIFT_PATTERN, value.coerceIn(0, 2)).apply()

    /** 0=Subtle (±12dp), 1=Standard (±24dp), 2=Wide (±40dp) */
    var pixelShiftRange: Int
        get() = sp.getInt(KEY_PIXEL_SHIFT_RANGE, 1)
        set(value) = sp.edit().putInt(KEY_PIXEL_SHIFT_RANGE, value.coerceIn(0, 2)).apply()

    var pixelShiftAlphaBreathing: Boolean
        get() = sp.getBoolean(KEY_PIXEL_SHIFT_ALPHA, true)
        set(value) = sp.edit().putBoolean(KEY_PIXEL_SHIFT_ALPHA, value).apply()

    var pixelShiftStepOffset: Long
        get() = sp.getLong(KEY_PIXEL_SHIFT_STEP, 0L)
        set(value) = sp.edit().putLong(KEY_PIXEL_SHIFT_STEP, value).apply()

    fun lcdPeekTimeoutMs(): Long = when (lcdPeekTimeoutIndex) {
        1 -> 15_000L
        2 -> 30_000L
        3 -> 60_000L
        4 -> 120_000L
        else -> 0L
    }

    fun resolvedOrientation(): Int = when (orientationLock) {
        ORIENT_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        ORIENT_REVERSE_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        ORIENT_SENSOR_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        ORIENT_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // Fallback until OrientationSensor makes its first decision
        else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
    }

    /**
     * Last rotation decided by [com.deskwatch.app.core.OrientationSensor], as a `Surface`
     * rotation, or -1 when nothing has been decided yet. Persisting it keeps the layout steady
     * across the activity recreation that a rotation itself triggers.
     */
    var lastSensorRotation: Int
        get() = sp.getInt(KEY_LAST_SENSOR_ROTATION, -1)
        set(value) = sp.edit().putInt(KEY_LAST_SENSOR_ROTATION, value).apply()

    /**
     * True when the screen must follow the physical device orientation. DeskWatch reads this
     * from the accelerometer itself, so rotation works even with the system rotation lock on.
     */
    fun usesSensorOrientation(): Boolean =
        orientationLock == ORIENT_AUTO || orientationLock == ORIENT_SENSOR_LANDSCAPE

    fun quickTimerSpec(): Pair<Long, String>? = when (doubleTapQuickTimerIndex) {
        1 -> 60_000L to "1 min"
        2 -> 300_000L to "5 min"
        3 -> 900_000L to "15 min"
        4 -> 1_500_000L to "Pomodoro"
        else -> null
    }

    fun resolveAccentColor(context: Context, isNightActive: Boolean): Int {
        if (isNightActive && nightAmberShift) {
            return ContextCompat.getColor(context, R.color.accent_red)
        }
        val colorRes = when (accentColorIndex) {
            ACCENT_AMBER -> R.color.accent_amber
            ACCENT_WHITE -> R.color.accent_white
            ACCENT_RED -> R.color.accent_red
            ACCENT_CYAN -> R.color.accent_cyan
            ACCENT_MINT -> R.color.accent_mint
            else -> R.color.accent_amber
        }
        return ContextCompat.getColor(context, colorRes)
    }

    companion object {
        private const val PREFS_NAME = "deskwatch_prefs"

        // 7 Watch Faces
        const val STYLE_HORIZONTAL = 0
        const val STYLE_STACKED = 1
        const val STYLE_BOLD_STAND = 2
        const val STYLE_OUTLINE = 3
        const val STYLE_ANALOG = 4
        const val STYLE_RETRO_LED = 5
        const val STYLE_WORD_CLOCK = 6
        const val STYLE_DOT_MATRIX = 7
        const val STYLE_BINARY = 8
        const val STYLE_RADIAL = 9
        const val STYLE_FLIP = 10
        const val STYLE_SERIF = 11
        const val STYLE_SPLIT = 12
        const val STYLE_DAY_PROGRESS = 13
        const val STYLE_COUNT = 14

        const val ACCENT_AMBER = 0
        const val ACCENT_WHITE = 1
        const val ACCENT_RED = 2
        const val ACCENT_CYAN = 3
        const val ACCENT_MINT = 4

        const val ORIENT_AUTO = 0
        const val ORIENT_LANDSCAPE = 1
        const val ORIENT_REVERSE_LANDSCAPE = 2
        const val ORIENT_SENSOR_LANDSCAPE = 3
        const val ORIENT_PORTRAIT = 4

        const val VOL_SNOOZE = 0
        const val VOL_DISMISS = 1
        const val VOL_NONE = 2

        private const val KEY_CLOCK_STYLE = "clock_style"
        private const val KEY_ACCENT_INDEX = "accent_index"
        private const val KEY_USE_24H = "use_24h"
        private const val KEY_SHOW_SECONDS = "show_seconds"
        private const val KEY_SHOW_DATE = "show_date"
        private const val KEY_SHOW_BATTERY = "show_battery"
        private const val KEY_SHOW_NEXT_ALARM = "show_next_alarm"
        private const val KEY_AOD_BRIGHTNESS = "aod_brightness"
        private const val KEY_BURN_IN = "burn_in_protection"
        private const val KEY_NIGHT_DIM_ENABLED = "night_dim_enabled"
        private const val KEY_NIGHT_START_HOUR = "night_start_hour"
        private const val KEY_NIGHT_END_HOUR = "night_end_hour"
        private const val KEY_NIGHT_BRIGHTNESS = "night_brightness"
        private const val KEY_NIGHT_AMBER_SHIFT = "night_amber_shift"
        private const val KEY_KEEP_ON_CHARGING_ONLY = "keep_on_charging_only"
        private const val KEY_LOW_BATT_SLEEP = "low_battery_auto_sleep"
        private const val KEY_TIMER_SAVER_AOD = "timer_ultra_saver_aod"
        private const val KEY_LIGHT_SENSOR_AUTO_DIM = "light_sensor_auto_dim"
        private const val KEY_TEMP_WARNING_ENABLED = "temp_warning_enabled"
        private const val KEY_CHARGE_REMINDER_80 = "charge_reminder_80"
        private const val KEY_LCD_PEEK_TIMEOUT = "lcd_peek_timeout"
        private const val KEY_ORIENTATION_LOCK = "orientation_lock"
        private const val KEY_VOLUME_BTN_ACTION = "volume_btn_action"
        private const val KEY_DOUBLE_TAP_TIMER = "double_tap_timer"
        private const val KEY_POMODORO_AUTO_BREAK = "pomodoro_auto_break"
        private const val KEY_POMODORO_BREAK_MINUTES = "pomodoro_break_minutes"
        private const val KEY_LAST_SENSOR_ROTATION = "last_sensor_rotation"

        /** Default Pomodoro break in minutes (0 = disabled). */
        const val POMODORO_BREAK_DEFAULT = 5
        private const val KEY_PIXEL_SHIFT_PATTERN = "pixel_shift_pattern"
        private const val KEY_PIXEL_SHIFT_RANGE = "pixel_shift_range"
        private const val KEY_PIXEL_SHIFT_ALPHA = "pixel_shift_alpha"
        private const val KEY_PIXEL_SHIFT_STEP = "pixel_shift_step"
    }
}
