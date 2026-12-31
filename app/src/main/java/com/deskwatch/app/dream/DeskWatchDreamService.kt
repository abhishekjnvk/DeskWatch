package com.deskwatch.app.dream

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.service.dreams.DreamService
import android.view.LayoutInflater
import android.view.View
import androidx.core.content.ContextCompat
import com.deskwatch.app.R
import com.deskwatch.app.alarm.AlarmTimeCalculator
import com.deskwatch.app.core.BurnInShifter
import com.deskwatch.app.core.ImmersiveHelper
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.data.AlarmStore
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.data.TimerStatus
import com.deskwatch.app.data.TimerStore
import com.deskwatch.app.databinding.ActivityMainBinding
import com.deskwatch.app.ui.ClockFaceRenderer
import java.util.Calendar

/**
 * Native Android Screen Saver (Daydream) service hardened for 24/7 docked operation:
 * respects AOD/night brightness, caps brightness during thermal throttling, forces
 * minute-level updates (no stale frozen seconds), and applies macro+micro burn-in protection.
 */
class DeskWatchDreamService : DreamService() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Prefs
    private lateinit var alarmStore: AlarmStore
    private lateinit var timerStore: TimerStore
    private var minuteTick = 0L
    private val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            minuteTick++
            render()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false

        prefs = Prefs(this)
        alarmStore = AlarmStore(this)
        timerStore = TimerStore(this)
        minuteTick = System.currentTimeMillis() / 60_000L

        binding = ActivityMainBinding.inflate(LayoutInflater.from(this))
        binding.navOverlay.visibility = View.GONE
        binding.tvBrightnessToast.visibility = View.GONE
        binding.lcdBlackoutView.visibility = View.GONE
        setContentView(binding.root)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(timeReceiver, filter)
        }
        render()
    }

    override fun onDreamingStopped() {
        super.onDreamingStopped()
        runCatching { unregisterReceiver(timeReceiver) }
    }

    private fun render() {
        val cal = Calendar.getInstance()
        val nightActive = prefs.nightDimEnabled && TimeFormatters.isWithinNightWindow(
            cal.get(Calendar.HOUR_OF_DAY),
            prefs.nightStartHour,
            prefs.nightEndHour
        )

        ClockFaceRenderer.render(
            context = this,
            binding = binding,
            prefs = prefs,
            cal = cal,
            isNightActive = nightActive,
            forceHideSeconds = true
        )

        var tempC = 0f
        val battIntent = registerReceiver(null, batteryFilter)
        if (battIntent != null && prefs.showBattery) {
            val level = battIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = battIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val pct = if (level >= 0) ((level * 100f) / scale).toInt() else 100
            tempC = battIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
            val status = battIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL

            binding.tvBattery.visibility = View.VISIBLE
            binding.tvBattery.text = if (charging) {
                getString(R.string.battery_charging_format, pct)
            } else {
                getString(R.string.battery_format, pct)
            }

            if (prefs.tempWarningEnabled && tempC >= 40f) {
                binding.tvBatteryHealth.text = getString(R.string.battery_temp_warning, tempC.toInt())
                binding.tvBatteryHealth.setTextColor(ContextCompat.getColor(this, R.color.danger))
                binding.tvBatteryHealth.visibility = View.VISIBLE
            } else if (prefs.chargeReminder80 && charging && pct >= 80) {
                binding.tvBatteryHealth.text = getString(R.string.battery_unplug_hint)
                binding.tvBatteryHealth.setTextColor(ContextCompat.getColor(this, R.color.accent_amber))
                binding.tvBatteryHealth.visibility = View.VISIBLE
            } else {
                binding.tvBatteryHealth.visibility = View.GONE
            }
        } else {
            binding.tvBattery.visibility = View.GONE
            binding.tvBatteryHealth.visibility = View.GONE
        }

        // Apply configured AOD / Night brightness (capped to <=5% if battery runs hot)
        val baseBrightness = if (nightActive) prefs.nightBrightness else prefs.aodBrightness
        val targetBrightness = if (prefs.tempWarningEnabled && tempC >= 42f) {
            baseBrightness.coerceAtMost(5)
        } else {
            baseBrightness
        }
        window?.let { ImmersiveHelper.applyScreenBrightness(it, targetBrightness) }

        val next = AlarmTimeCalculator.findNextUpcoming(alarmStore.loadAll(), System.currentTimeMillis())
        if (next != null && prefs.showNextAlarm) {
            binding.pillAlarm.visibility = View.VISIBLE
            binding.tvNextAlarm.text = TimeFormatters.formatTimeShort(next.first.hour, next.first.minute, prefs.use24Hour)
        } else {
            binding.pillAlarm.visibility = View.GONE
        }

        val timerState = timerStore.loadState()
        when (timerState.status) {
            TimerStatus.IDLE -> binding.pillTimer.visibility = View.GONE
            TimerStatus.PAUSED -> {
                binding.pillTimer.visibility = View.VISIBLE
                binding.tvActiveTimer.text = TimeFormatters.formatDuration(timerState.remainingMsWhenPaused)
            }
            TimerStatus.RUNNING -> {
                val rem = timerState.currentRemainingMs(SystemClock.elapsedRealtime())
                if (rem > 0L) {
                    binding.pillTimer.visibility = View.VISIBLE
                    binding.tvActiveTimer.text = getString(
                        R.string.timer_ends_at,
                        TimeFormatters.formatTimeShort(timerState.endWallClockMs, prefs.use24Hour)
                    )
                } else {
                    binding.pillTimer.visibility = View.GONE
                }
            }
        }

        val container = binding.burnInContainer
        val parent = binding.rootContainer
        if (parent.width == 0 || container.width == 0) {
            container.post {
                BurnInShifter.apply(container, parent, minuteTick, prefs, nightActive)
            }
        } else {
            BurnInShifter.apply(container, parent, minuteTick, prefs, nightActive)
        }
    }
}
