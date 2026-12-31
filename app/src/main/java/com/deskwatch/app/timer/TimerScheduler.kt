package com.deskwatch.app.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.deskwatch.app.data.TimerState
import com.deskwatch.app.data.TimerStatus
import com.deskwatch.app.data.TimerStore
import com.deskwatch.app.ui.MainActivity

/**
 * Battery-efficient timer engine.
 * Never keeps a running foreground service or CPU wake lock while counting down.
 * Persists target timestamps and delegates exact wakeup to AlarmManager.
 */
object TimerScheduler {

    const val ACTION_TIMER_DONE = "com.deskwatch.app.ACTION_TIMER_DONE"
    const val EXTRA_LABEL = "extra_timer_label"
    const val EXTRA_TOTAL_MS = "extra_timer_total_ms"
    const val EXTRA_AUTO_BREAK_MS = "extra_timer_auto_break_ms"

    fun start(
        context: Context,
        durationMs: Long,
        label: String,
        autoBreakMs: Long = 0L
    ): TimerState {
        val cleanDuration = durationMs.coerceAtLeast(1_000L)
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val state = TimerState(
            status = TimerStatus.RUNNING,
            totalDurationMs = cleanDuration,
            remainingMsWhenPaused = 0L,
            endElapsedRealtimeMs = nowElapsed + cleanDuration,
            endWallClockMs = nowWall + cleanDuration,
            label = label.trim(),
            autoBreakMs = autoBreakMs.coerceAtLeast(0L)
        )
        TimerStore(context).saveState(state)
        scheduleExact(context, state.endWallClockMs, state.label, state.totalDurationMs, state.autoBreakMs)
        return state
    }

    fun pause(context: Context): TimerState {
        val store = TimerStore(context)
        val current = store.loadState()
        if (current.status != TimerStatus.RUNNING) return current

        val remaining = current.currentRemainingMs(SystemClock.elapsedRealtime())
        if (remaining <= 0L) {
            cancel(context)
            return TimerState()
        }
        cancelAlarmOnly(context)
        val paused = current.copy(
            status = TimerStatus.PAUSED,
            remainingMsWhenPaused = remaining,
            endElapsedRealtimeMs = 0L,
            endWallClockMs = 0L
        )
        store.saveState(paused)
        return paused
    }

    fun resume(context: Context): TimerState {
        val store = TimerStore(context)
        val current = store.loadState()
        if (current.status != TimerStatus.PAUSED) return current

        val remaining = current.remainingMsWhenPaused.coerceAtLeast(1_000L)
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val running = current.copy(
            status = TimerStatus.RUNNING,
            remainingMsWhenPaused = 0L,
            endElapsedRealtimeMs = nowElapsed + remaining,
            endWallClockMs = nowWall + remaining
        )
        store.saveState(running)
        scheduleExact(context, running.endWallClockMs, running.label, running.totalDurationMs, running.autoBreakMs)
        return running
    }

    fun addTime(context: Context, extraMs: Long): TimerState {
        val store = TimerStore(context)
        val current = store.loadState()
        return when (current.status) {
            TimerStatus.RUNNING -> {
                val updated = current.copy(
                    totalDurationMs = current.totalDurationMs + extraMs,
                    endElapsedRealtimeMs = current.endElapsedRealtimeMs + extraMs,
                    endWallClockMs = current.endWallClockMs + extraMs
                )
                store.saveState(updated)
                scheduleExact(context, updated.endWallClockMs, updated.label, updated.totalDurationMs, updated.autoBreakMs)
                updated
            }
            TimerStatus.PAUSED -> {
                val updated = current.copy(
                    totalDurationMs = current.totalDurationMs + extraMs,
                    remainingMsWhenPaused = current.remainingMsWhenPaused + extraMs
                )
                store.saveState(updated)
                updated
            }
            TimerStatus.IDLE -> start(context, extraMs, "")
        }
    }

    fun cancel(context: Context) {
        cancelAlarmOnly(context)
        TimerStore(context).clearState()
    }

    fun rescheduleIfRunning(context: Context) {
        val store = TimerStore(context)
        val state = store.loadState()
        if (state.status != TimerStatus.RUNNING) return

        val remainingWall = state.endWallClockMs - System.currentTimeMillis()
        if (remainingWall <= 0L) {
            cancel(context)
            return
        }
        val fixed = state.copy(
            endElapsedRealtimeMs = SystemClock.elapsedRealtime() + remainingWall
        )
        store.saveState(fixed)
        scheduleExact(context, fixed.endWallClockMs, fixed.label, fixed.totalDurationMs, fixed.autoBreakMs)
    }

    private fun scheduleExact(
        context: Context,
        triggerAtWallMs: Long,
        label: String,
        totalMs: Long,
        autoBreakMs: Long
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, TimerReceiver::class.java).apply {
            action = ACTION_TIMER_DONE
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_TOTAL_MS, totalMs)
            putExtra(EXTRA_AUTO_BREAK_MS, autoBreakMs)
        }
        val pi = PendingIntent.getBroadcast(context, REQUEST_CODE_TIMER, intent, pendingFlags())
        val showPi = PendingIntent.getActivity(
            context,
            SHOW_REQUEST_CODE,
            Intent(context, MainActivity::class.java),
            pendingFlags()
        )

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (canExact) {
                am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtWallMs, showPi), pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
            }
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAtWallMs, pi)
            }
        }
    }

    private fun cancelAlarmOnly(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, TimerReceiver::class.java).apply { action = ACTION_TIMER_DONE }
        val pi = PendingIntent.getBroadcast(context, REQUEST_CODE_TIMER, intent, pendingFlags())
        am.cancel(pi)
    }

    private fun pendingFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
    }

    private const val REQUEST_CODE_TIMER = 7001
    private const val SHOW_REQUEST_CODE = 7002
}
