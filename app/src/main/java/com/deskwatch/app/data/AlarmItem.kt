package com.deskwatch.app.data

data class AlarmItem(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val label: String = "",
    /** Bitmask where bit 0 = Sun, bit 1 = Mon, ..., bit 6 = Sat (matches Calendar.DAY_OF_WEEK - 1). 0 = once. */
    val repeatDaysMask: Int = 0,
    val snoozeMinutes: Int = 10,
    val vibrate: Boolean = true,
    val gentleWake: Boolean = true,
    val ringtoneUri: String = "",
    /** When > 0, the repeating occurrence matching this timestamp will be skipped once. */
    val skipNextTriggerMillis: Long = 0L
) {
    val isRepeating: Boolean get() = repeatDaysMask != 0

    fun isSkipActive(nowMillis: Long): Boolean = isRepeating && skipNextTriggerMillis > nowMillis

    fun isDayEnabled(calendarDayOfWeek: Int): Boolean {
        val bit = calendarDayOfWeek - 1 // Sun=0 .. Sat=6
        return (repeatDaysMask and (1 shl bit)) != 0
    }

    fun repeatSummary(): String {
        if (repeatDaysMask == 0) return "Once"
        if (repeatDaysMask == MASK_DAILY) return "Every day"
        if (repeatDaysMask == MASK_WEEKDAYS) return "Weekdays"
        if (repeatDaysMask == MASK_WEEKENDS) return "Weekends"

        val names = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val order = intArrayOf(1, 2, 3, 4, 5, 6, 0) // Mon..Sun display order
        return order.filter { (repeatDaysMask and (1 shl it)) != 0 }
            .joinToString(" ") { names[it] }
    }

    companion object {
        const val MASK_SUN = 1 shl 0
        const val MASK_MON = 1 shl 1
        const val MASK_TUE = 1 shl 2
        const val MASK_WED = 1 shl 3
        const val MASK_THU = 1 shl 4
        const val MASK_FRI = 1 shl 5
        const val MASK_SAT = 1 shl 6

        const val MASK_WEEKDAYS = MASK_MON or MASK_TUE or MASK_WED or MASK_THU or MASK_FRI
        const val MASK_WEEKENDS = MASK_SAT or MASK_SUN
        const val MASK_DAILY = MASK_WEEKDAYS or MASK_WEEKENDS
    }
}
