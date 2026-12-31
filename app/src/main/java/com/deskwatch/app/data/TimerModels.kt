package com.deskwatch.app.data

data class TimerPreset(
    val id: String,
    val label: String,
    val durationMs: Long,
    val isBuiltIn: Boolean = false
)

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED
}

data class TimerState(
    val status: TimerStatus = TimerStatus.IDLE,
    val totalDurationMs: Long = 0L,
    val remainingMsWhenPaused: Long = 0L,
    val endElapsedRealtimeMs: Long = 0L,
    val endWallClockMs: Long = 0L,
    val label: String = "",
    /** When > 0, indicates a chained Pomodoro break duration offered/started upon completion. */
    val autoBreakMs: Long = 0L
) {
    fun currentRemainingMs(nowElapsedMs: Long): Long {
        return when (status) {
            TimerStatus.IDLE -> 0L
            TimerStatus.PAUSED -> remainingMsWhenPaused.coerceAtLeast(0L)
            TimerStatus.RUNNING -> (endElapsedRealtimeMs - nowElapsedMs).coerceAtLeast(0L)
        }
    }
}
