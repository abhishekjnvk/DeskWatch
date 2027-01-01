package com.deskwatch.app.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import com.deskwatch.app.R
import com.deskwatch.app.core.DurationDraft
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

    /** What the custom-timer builder is currently set to. */
    private var draft = DurationDraft()

    private val handler = Handler(Looper.getMainLooper())
    private var ticking = false

    private val active get() = binding.incActive
    private val custom get() = binding.incCustom
    private val presets get() = binding.incPresets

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
        active.ringTimer.setColors(
            accent = ContextCompat.getColor(this, R.color.accent_amber),
            track = ContextCompat.getColor(this, R.color.divider_subtle)
        )
        setupSteppers()
        setupPresetGrid()
        setupButtons()
    }

    override fun onResume() {
        super.onResume()
        refreshPresets()
        val state = timerStore.loadState()
        renderState(state)
        if (state.status == TimerStatus.RUNNING) {
            startUiTicker()
        }
    }

    override fun onPause() {
        super.onPause()
        stopUiTicker()
    }

    private fun setupSteppers() {
        custom.btnHoursUp.setOnClickListener { changeDraft(draft.adjustHours(1)) }
        custom.btnHoursDown.setOnClickListener { changeDraft(draft.adjustHours(-1)) }
        custom.btnMinutesUp.setOnClickListener { changeDraft(draft.adjustMinutes(1)) }
        custom.btnMinutesDown.setOnClickListener { changeDraft(draft.adjustMinutes(-1)) }
        custom.btnSecondsUp.setOnClickListener { changeDraft(draft.adjustSeconds(1)) }
        custom.btnSecondsDown.setOnClickListener { changeDraft(draft.adjustSeconds(-1)) }

        custom.chipAdd1m.setOnClickListener { addMinutesToDraft(1) }
        custom.chipAdd5m.setOnClickListener { addMinutesToDraft(5) }
        custom.chipAdd10m.setOnClickListener { addMinutesToDraft(10) }
        custom.chipAdd15m.setOnClickListener { addMinutesToDraft(15) }
        custom.chipAdd30m.setOnClickListener { addMinutesToDraft(30) }
        custom.chipResetDraft.setOnClickListener { changeDraft(DurationDraft(0, 0, 0)) }

        renderDraft()
    }

    private fun addMinutesToDraft(minutesToAdd: Int) {
        val maxMs = (23 * 3600L + 59 * 60L + 59L) * 1000L
        val nextMs = (draft.totalMs + minutesToAdd * 60_000L).coerceAtMost(maxMs)
        val totalSec = nextMs / 1000L
        val h = (totalSec / 3600L).coerceIn(0L, 23L).toInt()
        val m = ((totalSec % 3600L) / 60L).toInt()
        val s = (totalSec % 60L).toInt()
        changeDraft(DurationDraft(h, m, s))
    }

    private fun changeDraft(next: DurationDraft) {
        draft = next
        renderDraft()
    }

    private fun renderDraft() {
        custom.tvHours.text = String.format(Locale.US, "%02d", draft.hours)
        custom.tvMinutes.text = String.format(Locale.US, "%02d", draft.minutes)
        custom.tvSeconds.text = String.format(Locale.US, "%02d", draft.seconds)
        custom.tvCustomTotal.text = TimeFormatters.formatDuration(draft.totalMs)
        custom.tvCustomTotal.setTextColor(
            ContextCompat.getColor(
                this,
                if (draft.isEmpty) R.color.text_tertiary else R.color.accent_amber
            )
        )
    }

    private fun setupPresetGrid() {
        adapter = TimerPresetAdapter(
            items = timerStore.loadRecentPresets(),
            onClick = { preset -> startPreset(preset) },
            onDelete = { }
        )
        presets.rvPresets.layoutManager = GridLayoutManager(this, 3)
        presets.rvPresets.adapter = adapter
    }

    private fun setupButtons() {
        custom.btnStartCustom.setOnClickListener {
            val duration = draft.totalMs
            if (duration <= 0L) {
                Toast.makeText(this, R.string.timer_invalid, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val label = custom.etTimerLabel.text.toString().trim()
            timerStore.recordRecentTimer(duration, label)
            TimerScheduler.start(this, duration, label)
            finish()
        }

        custom.btnSavePreset.setOnClickListener {
            val duration = draft.totalMs
            if (duration <= 0L) {
                Toast.makeText(this, R.string.timer_invalid, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val label = custom.etTimerLabel.text.toString().trim()
            timerStore.recordRecentTimer(duration, label)
            refreshPresets()
            Toast.makeText(this, R.string.timer_preset_saved, Toast.LENGTH_SHORT).show()
        }

        active.btnPauseResume.setOnClickListener {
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

        active.btnCancelTimer.setOnClickListener {
            stopUiTicker()
            TimerScheduler.cancel(this)
            renderState(TimerState())
        }

        active.btnAdd1m.setOnClickListener {
            renderState(TimerScheduler.addTime(this, 60_000L))
        }

        active.btnAdd5m.setOnClickListener {
            renderState(TimerScheduler.addTime(this, 5 * 60_000L))
        }
    }

    private fun startPreset(preset: TimerPreset) {
        val autoBreak = if (preset.durationMs == POMODORO_DURATION_MS) prefs.pomodoroBreakMs() else 0L
        timerStore.recordRecentTimer(preset.durationMs, preset.label)
        TimerScheduler.start(this, preset.durationMs, preset.label, autoBreak)
        finish()
    }

    private fun refreshPresets() {
        adapter.update(timerStore.loadRecentPresets())
    }

    private fun renderState(state: TimerState) {
        when (state.status) {
            TimerStatus.IDLE -> {
                active.root.visibility = View.GONE
                custom.root.visibility = View.VISIBLE
            }
            TimerStatus.PAUSED -> {
                active.root.visibility = View.VISIBLE
                custom.root.visibility = View.GONE
                active.tvActiveBadge.setText(R.string.timer_paused_badge)
                active.btnPauseResume.setText(R.string.timer_resume)
                active.tvEndsAt.visibility = View.GONE
                renderCountdown(state, state.remainingMsWhenPaused)
            }
            TimerStatus.RUNNING -> {
                active.root.visibility = View.VISIBLE
                custom.root.visibility = View.GONE
                active.tvActiveBadge.setText(R.string.timer_running_badge)
                active.btnPauseResume.setText(R.string.timer_pause)
                active.tvEndsAt.visibility = View.VISIBLE
                active.tvEndsAt.text = getString(
                    R.string.timer_ends_at,
                    TimeFormatters.formatTimeShort(state.endWallClockMs, prefs.use24Hour)
                )
                renderCountdown(state, state.currentRemainingMs(SystemClock.elapsedRealtime()))
            }
        }
    }

    private fun renderCountdown(state: TimerState, remainingMs: Long) {
        active.tvRemaining.text = TimeFormatters.formatDuration(remainingMs)
        val longText = active.tvRemaining.text.length > 5
        val dimensId = if (longText) R.dimen.timer_remaining_text_long else R.dimen.timer_remaining_text
        active.tvRemaining.setTextSize(
            TypedValue.COMPLEX_UNIT_PX,
            resources.getDimension(dimensId)
        )
        if (state.label.isNotBlank()) {
            active.tvActiveLabel.text = state.label
            active.tvActiveLabel.visibility = View.VISIBLE
        } else {
            active.tvActiveLabel.visibility = View.GONE
        }
        val total = state.totalDurationMs.coerceAtLeast(1L)
        active.ringTimer.setProgress((remainingMs.toDouble() / total.toDouble()).toFloat())
    }

    private companion object {
        const val POMODORO_DURATION_MS = 1_500_000L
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
