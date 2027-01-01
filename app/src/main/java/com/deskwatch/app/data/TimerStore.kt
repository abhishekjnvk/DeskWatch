package com.deskwatch.app.data

import android.content.Context
import com.deskwatch.app.core.StorageHelper
import com.deskwatch.app.core.TimeFormatters
import org.json.JSONArray
import org.json.JSONObject

class TimerStore(context: Context) {

    private val sp = StorageHelper.getDevicePrefs(context, PREFS_NAME)

    fun loadState(): TimerState {
        val statusName = sp.getString(KEY_STATUS, TimerStatus.IDLE.name) ?: TimerStatus.IDLE.name
        val status = runCatching { TimerStatus.valueOf(statusName) }.getOrDefault(TimerStatus.IDLE)
        return TimerState(
            status = status,
            totalDurationMs = sp.getLong(KEY_TOTAL_MS, 0L),
            remainingMsWhenPaused = sp.getLong(KEY_REMAINING_PAUSED_MS, 0L),
            endElapsedRealtimeMs = sp.getLong(KEY_END_ELAPSED_MS, 0L),
            endWallClockMs = sp.getLong(KEY_END_WALL_MS, 0L),
            label = sp.getString(KEY_LABEL, "") ?: "",
            autoBreakMs = sp.getLong(KEY_AUTO_BREAK_MS, 0L)
        )
    }

    fun saveState(state: TimerState) {
        sp.edit()
            .putString(KEY_STATUS, state.status.name)
            .putLong(KEY_TOTAL_MS, state.totalDurationMs)
            .putLong(KEY_REMAINING_PAUSED_MS, state.remainingMsWhenPaused)
            .putLong(KEY_END_ELAPSED_MS, state.endElapsedRealtimeMs)
            .putLong(KEY_END_WALL_MS, state.endWallClockMs)
            .putString(KEY_LABEL, state.label)
            .putLong(KEY_AUTO_BREAK_MS, state.autoBreakMs)
            .apply()
    }

    fun clearState() {
        saveState(TimerState())
    }

    fun loadRecentPresets(): List<TimerPreset> {
        val raw = sp.getString(KEY_RECENT_TIMERS, null) ?: return DEFAULT_RECENTS
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<TimerPreset>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    TimerPreset(
                        id = o.optString("id", "recent_$i"),
                        label = o.optString("label", ""),
                        durationMs = o.optLong("durationMs", 300_000L),
                        isBuiltIn = false
                    )
                )
            }
            if (list.isEmpty()) DEFAULT_RECENTS else list.take(3)
        }.getOrDefault(DEFAULT_RECENTS)
    }

    fun recordRecentTimer(durationMs: Long, label: String) {
        if (durationMs <= 0L) return
        val cleanLabel = label.trim().ifEmpty { TimeFormatters.formatPresetLabel(durationMs) }
        val newPreset = TimerPreset(
            id = "recent_${durationMs}_${cleanLabel.hashCode()}",
            label = cleanLabel,
            durationMs = durationMs,
            isBuiltIn = false
        )
        val current = loadRecentPresets().toMutableList()
        current.removeAll { it.durationMs == durationMs && it.label == cleanLabel }
        current.add(0, newPreset)
        val trimmed = current.take(3)

        val arr = JSONArray()
        for (p in trimmed) {
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("label", p.label)
                put("durationMs", p.durationMs)
            })
        }
        sp.edit().putString(KEY_RECENT_TIMERS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "deskwatch_timer"
        private const val KEY_STATUS = "status"
        private const val KEY_TOTAL_MS = "total_ms"
        private const val KEY_REMAINING_PAUSED_MS = "remaining_paused_ms"
        private const val KEY_END_ELAPSED_MS = "end_elapsed_ms"
        private const val KEY_END_WALL_MS = "end_wall_ms"
        private const val KEY_LABEL = "label"
        private const val KEY_AUTO_BREAK_MS = "auto_break_ms"
        private const val KEY_RECENT_TIMERS = "recent_timers_json"

        val DEFAULT_RECENTS = listOf(
            TimerPreset("r_5m", "5 min", 300_000L, false),
            TimerPreset("r_15m", "15 min", 900_000L, false),
            TimerPreset("r_25m", "Pomodoro", 1_500_000L, false)
        )
    }
}
