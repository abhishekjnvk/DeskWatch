package com.deskwatch.app.ui

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.deskwatch.app.R
import com.deskwatch.app.alarm.AlarmReceiver
import com.deskwatch.app.alarm.AlarmScheduler
import com.deskwatch.app.core.ImmersiveHelper
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.databinding.ActivityAlarmAlertBinding
import com.deskwatch.app.timer.TimerReceiver
import com.deskwatch.app.timer.TimerScheduler
import java.util.Calendar

/**
 * Full-screen wake-over-lockscreen alert activity shared by Alarms and Timers.
 * Features gentle fade-in, hardware volume-button snooze/dismiss, Pomodoro break chaining,
 * and automatic battery-safe silence timeout.
 */
class AlarmAlertActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlarmAlertBinding
    private lateinit var prefs: Prefs
    private val handler = Handler(Looper.getMainLooper())

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var mode: String = MODE_ALARM
    private var alarmId: Int = -1
    private var label: String = ""
    private var snoozeMinutes: Int = 10
    private var vibrateEnabled: Boolean = true
    private var gentleWake: Boolean = false
    private var ringtoneUri: String = ""
    private var timerTotalMs: Long = 0L
    private var timerAutoBreakMs: Long = 0L

    private var currentVolume = 1.0f
    private val fadeRunnable = object : Runnable {
        override fun run() {
            currentVolume = (currentVolume + 0.03f).coerceAtMost(1.0f)
            runCatching { mediaPlayer?.setVolume(currentVolume, currentVolume) }
            if (currentVolume < 1.0f) {
                handler.postDelayed(this, 1000L)
            }
        }
    }

    private val autoSilenceRunnable = Runnable { dismissAndFinish() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        turnScreenOnAndUnlock()

        prefs = Prefs(this)
        binding = ActivityAlarmAlertBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ImmersiveHelper.enterFullscreen(window)
        ImmersiveHelper.applyScreenBrightness(window, 65)

        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_ALARM
        alarmId = intent.getIntExtra(EXTRA_ALARM_ID, -1)
        label = intent.getStringExtra(EXTRA_LABEL) ?: ""
        snoozeMinutes = intent.getIntExtra(EXTRA_SNOOZE_MINUTES, 10)
        vibrateEnabled = intent.getBooleanExtra(EXTRA_VIBRATE, true)
        gentleWake = intent.getBooleanExtra(EXTRA_GENTLE_WAKE, false)
        ringtoneUri = intent.getStringExtra(EXTRA_RINGTONE_URI) ?: ""
        timerTotalMs = intent.getLongExtra(EXTRA_TIMER_TOTAL_MS, 0L)
        timerAutoBreakMs = intent.getLongExtra(EXTRA_TIMER_AUTO_BREAK_MS, 0L)

        bindUi()
        startAlertSound()
        if (vibrateEnabled) startVibration()

        handler.postDelayed(autoSilenceRunnable, AUTO_SILENCE_MS)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            when (prefs.volumeButtonAction) {
                Prefs.VOL_SNOOZE -> {
                    performSecondaryAction()
                    return true
                }
                Prefs.VOL_DISMISS -> {
                    dismissAndFinish()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun turnScreenOnAndUnlock() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    or WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                    or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                    or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }

    private fun bindUi() {
        val cal = Calendar.getInstance()
        binding.tvAlertTime.text = TimeFormatters.formatTimeShort(
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            prefs.use24Hour
        )
        binding.tvAlertLabel.text = label.ifBlank {
            getString(if (mode == MODE_TIMER) R.string.timer_done_title else R.string.alarm_title)
        }

        if (mode == MODE_TIMER) {
            binding.ivAlertIcon.setImageResource(R.drawable.ic_timer)
            if (timerAutoBreakMs > 0L) {
                binding.btnSecondaryAction.text = getString(
                    R.string.timer_start_break,
                    TimeFormatters.formatPresetLabel(timerAutoBreakMs)
                )
            } else {
                binding.btnSecondaryAction.setText(R.string.timer_add_1m)
            }
            binding.btnSecondaryAction.setOnClickListener { performSecondaryAction() }
            if (timerTotalMs > 0L) {
                binding.btnRestartTimer.visibility = View.VISIBLE
                binding.btnRestartTimer.setOnClickListener {
                    TimerScheduler.start(this, timerTotalMs, label, timerAutoBreakMs)
                    dismissAndFinish()
                }
            }
        } else {
            binding.ivAlertIcon.setImageResource(R.drawable.ic_alarm)
            binding.btnSecondaryAction.text = getString(R.string.alarm_snooze, snoozeMinutes)
            binding.btnSecondaryAction.setOnClickListener { performSecondaryAction() }
        }

        binding.btnPrimaryDismiss.setOnClickListener { dismissAndFinish() }
    }

    private fun performSecondaryAction() {
        if (mode == MODE_TIMER) {
            if (timerAutoBreakMs > 0L) {
                TimerScheduler.start(this, timerAutoBreakMs, getString(R.string.timer_break_label), 0L)
            } else {
                TimerScheduler.start(this, 60_000L, label, 0L)
            }
        } else {
            AlarmScheduler.scheduleSnooze(
                context = this,
                alarmId = alarmId,
                label = label,
                snoozeMinutes = snoozeMinutes,
                vibrate = vibrateEnabled,
                gentleWake = gentleWake,
                ringtoneUri = ringtoneUri
            )
        }
        dismissAndFinish()
    }

    private fun startAlertSound() {
        val uri = resolveAlarmUri()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmAlertActivity, uri)
                isLooping = true
                prepare()
            }
            if (gentleWake) {
                currentVolume = 0.08f
                mp.setVolume(currentVolume, currentVolume)
                handler.postDelayed(fadeRunnable, 1000L)
            } else {
                currentVolume = 1.0f
                mp.setVolume(1.0f, 1.0f)
            }
            mp.start()
            mediaPlayer = mp
        } catch (_: Exception) {
            runCatching {
                val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(this@AlarmAlertActivity, fallback)
                    isLooping = true
                    prepare()
                    start()
                }
            }
        }
    }

    private fun resolveAlarmUri(): Uri {
        if (ringtoneUri.isNotBlank()) return Uri.parse(ringtoneUri)
        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    private fun startVibration() {
        val pattern = longArrayOf(0L, 600L, 400L, 600L, 800L)
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }

    private fun stopAlerts() {
        handler.removeCallbacks(fadeRunnable)
        handler.removeCallbacks(autoSilenceRunnable)
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        runCatching { vibrator?.cancel() }
        vibrator = null

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(if (mode == MODE_TIMER) TimerReceiver.NOTIFICATION_ID_TIMER else AlarmReceiver.NOTIFICATION_ID_ALARM)
    }

    private fun dismissAndFinish() {
        stopAlerts()
        finish()
    }

    override fun onDestroy() {
        stopAlerts()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val MODE_ALARM = "mode_alarm"
        const val MODE_TIMER = "mode_timer"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_VIBRATE = "extra_vibrate"
        const val EXTRA_GENTLE_WAKE = "extra_gentle_wake"
        const val EXTRA_RINGTONE_URI = "extra_ringtone_uri"
        const val EXTRA_TIMER_TOTAL_MS = "extra_timer_total_ms"
        const val EXTRA_TIMER_AUTO_BREAK_MS = "extra_timer_auto_break_ms"

        private const val AUTO_SILENCE_MS = 10 * 60_000L
    }
}
