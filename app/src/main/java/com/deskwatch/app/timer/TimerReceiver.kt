package com.deskwatch.app.timer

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
import com.deskwatch.app.data.TimerStore
import com.deskwatch.app.ui.AlarmAlertActivity

class TimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TimerScheduler.ACTION_TIMER_DONE) return

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "DeskWatch:TimerReceiverLock"
        )
        wakeLock.acquire(15_000L)

        try {
            val label = intent.getStringExtra(TimerScheduler.EXTRA_LABEL) ?: ""
            val totalMs = intent.getLongExtra(TimerScheduler.EXTRA_TOTAL_MS, 0L)
            val autoBreakMs = intent.getLongExtra(TimerScheduler.EXTRA_AUTO_BREAK_MS, 0L)
            TimerStore(context).clearState()

            val displayLabel = label.ifBlank { context.getString(R.string.timer_done_title) }

            val alertIntent = Intent(context, AlarmAlertActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(AlarmAlertActivity.EXTRA_MODE, AlarmAlertActivity.MODE_TIMER)
                putExtra(AlarmAlertActivity.EXTRA_LABEL, displayLabel)
                putExtra(AlarmAlertActivity.EXTRA_TIMER_TOTAL_MS, totalMs)
                putExtra(AlarmAlertActivity.EXTRA_TIMER_AUTO_BREAK_MS, autoBreakMs)
                putExtra(AlarmAlertActivity.EXTRA_VIBRATE, true)
                putExtra(AlarmAlertActivity.EXTRA_GENTLE_WAKE, false)
            }

            val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val fullScreenPi = PendingIntent.getActivity(context, NOTIFICATION_ID_TIMER, alertIntent, piFlags)

            val notification = NotificationCompat.Builder(context, DeskWatchApp.CHANNEL_TIMERS)
                .setSmallIcon(R.drawable.ic_timer)
                .setContentTitle(displayLabel)
                .setContentText(context.getString(R.string.timer_done_title))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(true)
                .setFullScreenIntent(fullScreenPi, true)
                .setContentIntent(fullScreenPi)
                .build()

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID_TIMER, notification)

            runCatching { context.startActivity(alertIntent) }
        } finally {
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        }
    }

    companion object {
        const val NOTIFICATION_ID_TIMER = 4002
    }
}
