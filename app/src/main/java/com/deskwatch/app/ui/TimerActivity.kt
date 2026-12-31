package com.deskwatch.app.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.deskwatch.app.R
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.data.TimerPreset
import com.deskwatch.app.data.TimerState
import com.deskwatch.app.data.TimerStatus
import com.deskwatch.app.data.TimerStore
import com.deskwatch.app.databinding.ActivityTimerBinding
import com.deskwatch.app.timer.TimerScheduler
import java.util.Locale

class TimerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTimerBinding
    private lateinit var timerStore: TimerStore
    private lateinit var prefs: Prefs
    private lateinit var adapter: TimerPresetAdapter

    private val handler = Handler(Looper.getMainLooper())
    private var ticking = false

    private val uiTicker = object : Runnable {
        override fun run() {
            if (!ticking) return
            val state = timerStore.loadState()
            if (state.status == TimerStatus.RUNNING) {
                val remaining = state.currentRemainingMs(SystemClock.elapsedRealtime())
                if (remaining <= 0L) {
                    stopUiTicker()
                    renderState(TimerState())
                    return
                }
                renderCountdown(state, remaining)
                handler.postDelayed(this, 1000L)
            } else {
                stopUiTicker()
                renderState(state)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTimerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        timerStore = TimerStore(this)
        prefs = Prefs(this)

        binding.btnBack.setOnClickListener { finish() }
        setupPickers()
        setupPresetGrid()
        setupButtons()
    }

    override fun onResume() {
        super.onResume()
        adapter.update(timerStore.loadPresets())
        val state = timerStore.loadState()
        renderState(state)
        if (state.status == TimerStatus.RUNNING) {
            startUiTicker()
        }
    }

    override fun onPause() {
        super.onPause()
        // Zero CPU ticks when user leaves timer screen — AlarmManager handles exact wakeup
        stopUiTicker()
    }

    private fun setupPickers() {
        binding.pickerHours.apply {
            minValue = 0
            maxValue = 23
            value = 0
            setFormatter { String.format(Locale.US, "%02d", it) }
        }
        binding.pickerMinutes.apply {
            minValue = 0
            maxValue = 59
            value = 5
            setFormatter { String.format(Locale.US, "%02d", it) }
        }
        binding.pickerSeconds.apply {
            minValue = 0
            maxValue = 59
            value = 0
            setFormatter { String.format(Locale.US, "%02d", it) }
        }
    }

    private fun setupPresetGrid() {
        val spanCount = if (resources.configuration.screenWidthDp >= 560) 4 else 3
        adapter = TimerPresetAdapter(
            items = timerStore.loadPresets(),
            onClick = { preset -> startPreset(preset) },
            onLongClick = { preset -> confirmDeletePreset(preset) }
        )
        binding.rvPresets.layoutManager = GridLayoutManager(this, spanCount)
        binding.rvPresets.adapter = adapter
    }

    private fun setupButtons() {
        binding.btnStartCustom.setOnClickListener {
            val duration = readCustomDurationMs()
            if (duration <= 0L) {
                Toast.makeText(this, R.string.timer_invalid, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val label = binding.etTimerLabel.text.toString().trim()
            val state = TimerScheduler.start(this, duration, label)
            renderState(state)
            startUiTicker()
        }

        binding.btnSavePreset.setOnClickListener {
            val duration = readCustomDurationMs()
            if (duration <= 0L) {
                Toast.makeText(this, R.string.timer_invalid, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val label = binding.etTimerLabel.text.toString().trim()
            timerStore.addCustomPreset(duration, label)
            adapter.update(timerStore.loadPresets())
            Toast.makeText(this, R.string.timer_preset_saved, Toast.LENGTH_SHORT).show()
        }

        binding.btnPauseResume.setOnClickListener {
            val current = timerStore.loadState()
            if (current.status == TimerStatus.RUNNING) {
                stopUiTicker()
                renderState(TimerScheduler.pause(this))
            } else if (current.status == TimerStatus.PAUSED) {
                val resumed = TimerScheduler.resume(this)
                renderState(resumed)
                startUiTicker()
            }
        }

        binding.btnCancelTimer.setOnClickListener {
            stopUiTicker()
            TimerScheduler.cancel(this)
            renderState(TimerState())
        }

        binding.btnAdd1m.setOnClickListener {
            renderState(TimerScheduler.addTime(this, 60_000L))
        }

        binding.btnAdd5m.setOnClickListener {
            renderState(TimerScheduler.addTime(this, 5 * 60_000L))
        }
    }

    private fun startPreset(preset: TimerPreset) {
        val autoBreak = if (prefs.pomodoroAutoBreak && preset.durationMs == 1_500_000L) {
            5 * 60_000L
        } else {
            0L
        }
        val state = TimerScheduler.start(this, preset.durationMs, preset.label, autoBreak)
        renderState(state)
        startUiTicker()
    }

    private fun confirmDeletePreset(preset: TimerPreset) {
        AlertDialog.Builder(this)
            .setTitle(R.string.alarm_delete)
            .setMessage("Remove preset \"${preset.label}\" (${TimeFormatters.formatPresetLabel(preset.durationMs)})?")
            .setPositiveButton(R.string.alarm_delete) { _, _ ->
                timerStore.deleteCustomPreset(preset.id)
                adapter.update(timerStore.loadPresets())
                Toast.makeText(this, R.string.timer_preset_deleted, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.alarm_cancel, null)
            .show()
    }

    private fun readCustomDurationMs(): Long {
        val h = binding.pickerHours.value
        val m = binding.pickerMinutes.value
        val s = binding.pickerSeconds.value
        return (h * 3600L + m * 60L + s) * 1000L
    }

    private fun renderState(state: TimerState) {
        when (state.status) {
            TimerStatus.IDLE -> {
                binding.cardActiveTimer.visibility = View.GONE
                binding.sectionSetup.visibility = View.VISIBLE
            }
            TimerStatus.PAUSED -> {
                binding.cardActiveTimer.visibility = View.VISIBLE
                binding.sectionSetup.visibility = View.GONE
                binding.tvActiveBadge.setText(R.string.timer_paused_badge)
                binding.btnPauseResume.setText(R.string.timer_resume)
                binding.tvEndsAt.visibility = View.GONE
                renderCountdown(state, state.remainingMsWhenPaused)
            }
            TimerStatus.RUNNING -> {
                binding.cardActiveTimer.visibility = View.VISIBLE
                binding.sectionSetup.visibility = View.GONE
                binding.tvActiveBadge.setText(R.string.timer_running_badge)
                binding.btnPauseResume.setText(R.string.timer_pause)
                binding.tvEndsAt.visibility = View.VISIBLE
                binding.tvEndsAt.text = getString(
                    R.string.timer_ends_at,
                    TimeFormatters.formatTimeShort(state.endWallClockMs, prefs.use24Hour)
                )
                renderCountdown(state, state.currentRemainingMs(SystemClock.elapsedRealtime()))
            }
        }
    }

    private fun renderCountdown(state: TimerState, remainingMs: Long) {
        binding.tvRemaining.text = TimeFormatters.formatDuration(remainingMs)
        if (state.label.isNotBlank()) {
            binding.tvActiveLabel.text = state.label
            binding.tvActiveLabel.visibility = View.VISIBLE
        } else {
            binding.tvActiveLabel.visibility = View.GONE
        }
        val total = state.totalDurationMs.coerceAtLeast(1L)
        binding.progressTimer.progress = ((remainingMs.toDouble() / total.toDouble()) * 1000.0)
            .toInt()
            .coerceIn(0, 1000)
    }

    private fun startUiTicker() {
        if (ticking) return
        ticking = true
        handler.post(uiTicker)
    }

    private fun stopUiTicker() {
        ticking = false
        handler.removeCallbacks(uiTicker)
    }
}
