package com.deskwatch.app.core

/**
 * The editable duration behind the custom-timer builder.
 *
 * Hours wrap at 24, minutes and seconds at 60, so holding a stepper never gets stuck and the
 * user can always reach any duration by tapping. Kept pure so the wrapping rules can be tested
 * without a device.
 */
data class DurationDraft(
    val hours: Int = 0,
    val minutes: Int = 5,
    val seconds: Int = 0
) {

    val totalMs: Long
        get() = (hours * 3_600L + minutes * 60L + seconds) * 1_000L

    val isEmpty: Boolean get() = totalMs <= 0L

    fun adjustHours(delta: Int): DurationDraft = copy(hours = step(hours, MAX_HOURS, delta))

    fun adjustMinutes(delta: Int): DurationDraft = copy(minutes = step(minutes, MAX_MINUTES, delta))

    fun adjustSeconds(delta: Int): DurationDraft = copy(seconds = step(seconds, MAX_MINUTES, delta))

    companion object {
        const val MAX_HOURS = 23
        const val MAX_MINUTES = 59

        /** Wraps inside `0..max`, so `-1` from zero lands on `max` and `max + 1` lands on zero. */
        fun step(value: Int, max: Int, delta: Int): Int {
            if (max <= 0) return 0
            val span = max + 1
            return ((value % span) + (delta % span) + span) % span
        }
    }
}
