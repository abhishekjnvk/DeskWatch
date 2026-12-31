package com.deskwatch.app.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.deskwatch.app.DeskWatchApp
import com.deskwatch.app.R
import com.deskwatch.app.data.AlarmStore
import com.deskwatch.app.ui.AlarmAlertActivity

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_ALARM_FIRE) return

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "DeskWatch:AlarmReceiverLock"
        )
        wakeLock.acquire(15_000L)

        try {
            val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
            val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)
            val label = intent.getStringExtra(AlarmScheduler.EXTRA_LABEL) ?: ""
            val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10)
            val vibrate = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATE, true)
            val gentleWake = intent.getBooleanExtra(AlarmScheduler.EXTRA_GENTLE_WAKE, true)
            val ringtoneUri = intent.getStringExtra(AlarmScheduler.EXTRA_RINGTONE_URI) ?: ""

            // Update schedule state (repeating -> clear any spent skip & schedule next; one-time -> disable)
            if (!isSnooze && alarmId > 0) {
                val store = AlarmStore(context)
                val stored = store.getById(alarmId)
                if (stored != null) {
                    if (stored.isRepeating) {
                        val cleaned = stored.copy(skipNextTriggerMillis = 0L)
                        store.upsert(cleaned)
                        AlarmScheduler.schedule(context, cleaned, System.currentTimeMillis() + 60_000L)
                    } else {
                        store.upsert(stored.copy(enabled = false, skipNextTriggerMillis = 0L))
                    }
                }
            }

            val alertIntent = Intent(context, AlarmAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AlarmAlertActivity.EXTRA_MODE, AlarmAlertActivity.MODE_ALARM)
                putExtra(AlarmAlertActivity.EXTRA_ALARM_ID, alarmId)
                putExtra(AlarmAlertActivity.EXTRA_LABEL, label.ifBlank { context.getString(R.string.alarm_title) })
                putExtra(AlarmAlertActivity.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                putExtra(AlarmAlertActivity.EXTRA_VIBRATE, vibrate)
                putExtra(AlarmAlertActivity.EXTRA_GENTLE_WAKE, gentleWake)
                putExtra(AlarmAlertActivity.EXTRA_RINGTONE_URI, ringtoneUri)
            }

            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val fullScreenPi = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_ALARM + (alarmId.coerceAtLeast(0) % 100),
                alertIntent,
                piFlags
            )

            val notification = NotificationCompat.Builder(context, DeskWatchApp.CHANNEL_ALARMS)
                .setSmallIcon(R.drawable.ic_alarm)
                .setContentTitle(label.ifBlank { context.getString(R.string.alarm_title) })
                .setContentText(context.getString(R.string.app_name))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(true)
                .setFullScreenIntent(fullScreenPi, true)
                .setContentIntent(fullScreenPi)
                .build()

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID_ALARM, notification)

            runCatching { context.startActivity(alertIntent) }
        } finally {
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        }
    }

    companion object {
        const val NOTIFICATION_ID_ALARM = 4001
    }
}
