package com.deskwatch.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.deskwatch.app.data.AlarmItem
import com.deskwatch.app.data.AlarmStore
import com.deskwatch.app.ui.MainActivity

object AlarmScheduler {

    const val ACTION_ALARM_FIRE = "com.deskwatch.app.ACTION_ALARM_FIRE"
    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_LABEL = "extra_label"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_VIBRATE = "extra_vibrate"
    const val EXTRA_GENTLE_WAKE = "extra_gentle_wake"
    const val EXTRA_RINGTONE_URI = "extra_ringtone_uri"

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return am.canScheduleExactAlarms()
    }

    fun schedule(context: Context, alarm: AlarmItem, nowMillis: Long = System.currentTimeMillis()): Long? {
        if (!alarm.enabled) {
            cancel(context, alarm.id)
            return null
        }

        val triggerAt = AlarmTimeCalculator.computeNextTriggerMillis(alarm, nowMillis)
        val pendingIntent = buildAlarmPendingIntent(
            context = context,
            alarm = alarm,
            isSnooze = false,
            requestCode = requestCodeFor(alarm.id)
        )
        scheduleExactClock(context, triggerAt, pendingIntent)
        return triggerAt
    }

    fun scheduleSnooze(
        context: Context,
        alarmId: Int,
        label: String,
        snoozeMinutes: Int,
        vibrate: Boolean,
        gentleWake: Boolean,
        ringtoneUri: String
    ): Long {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes.coerceAtLeast(1) * 60_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_FIRE
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_IS_SNOOZE, true)
            putExtra(EXTRA_LABEL, label)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(EXTRA_VIBRATE, vibrate)
            putExtra(EXTRA_GENTLE_WAKE, gentleWake)
            putExtra(EXTRA_RINGTONE_URI, ringtoneUri)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            SNOOZE_REQUEST_CODE_BASE + alarmId,
            intent,
            pendingFlags()
        )
        scheduleExactClock(context, triggerAt, pi)
        return triggerAt
    }

    fun cancel(context: Context, alarmId: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AlarmReceiver::class.java).apply { action = ACTION_ALARM_FIRE }
        val pi = PendingIntent.getBroadcast(context, requestCodeFor(alarmId), intent, pendingFlags())
        am.cancel(pi)

        val snoozePi = PendingIntent.getBroadcast(
            context,
            SNOOZE_REQUEST_CODE_BASE + alarmId,
            intent,
            pendingFlags()
        )
        am.cancel(snoozePi)
    }

    fun rescheduleAll(context: Context) {
        val store = AlarmStore(context)
        val now = System.currentTimeMillis()
        for (alarm in store.loadAll()) {
            if (alarm.enabled) {
                schedule(context, alarm, now)
            }
        }
    }

    private fun scheduleExactClock(context: Context, triggerAtMillis: Long, operation: PendingIntent) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val showIntent = PendingIntent.getActivity(
            context,
            SHOW_INTENT_REQUEST_CODE,
            Intent(context, MainActivity::class.java),
            pendingFlags()
        )

        try {
            if (canScheduleExact(context)) {
                val clockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
                am.setAlarmClock(clockInfo, operation)
            } else {
                // Graceful fallback if user explicitly revoked exact alarm permission on Android 12+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
                }
            }
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        }
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        alarm: AlarmItem,
        isSnooze: Boolean,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM_FIRE
            putExtra(EXTRA_ALARM_ID, alarm.id)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
            putExtra(EXTRA_LABEL, alarm.label)
            putExtra(EXTRA_SNOOZE_MINUTES, alarm.snoozeMinutes)
            putExtra(EXTRA_VIBRATE, alarm.vibrate)
            putExtra(EXTRA_GENTLE_WAKE, alarm.gentleWake)
            putExtra(EXTRA_RINGTONE_URI, alarm.ringtoneUri)
        }
        return PendingIntent.getBroadcast(context, requestCode, intent, pendingFlags())
    }

    private fun requestCodeFor(alarmId: Int): Int = ALARM_REQUEST_CODE_BASE + alarmId

    private fun pendingFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
    }

    private const val SHOW_INTENT_REQUEST_CODE = 100
    private const val ALARM_REQUEST_CODE_BASE = 1000
    private const val SNOOZE_REQUEST_CODE_BASE = 5000
}
