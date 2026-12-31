package com.deskwatch.app.data

import android.content.Context
import com.deskwatch.app.core.StorageHelper
import com.deskwatch.app.core.TimeFormatters
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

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

    fun loadPresets(): List<TimerPreset> {
        val custom = loadCustomPresets()
        return BUILT_IN_PRESETS + custom
    }

    fun addCustomPreset(durationMs: Long, label: String): TimerPreset {
        val cleanLabel = label.trim().ifEmpty { TimeFormatters.formatPresetLabel(durationMs) }
        val preset = TimerPreset(
            id = "custom_${UUID.randomUUID()}",
            label = cleanLabel,
            durationMs = durationMs,
            isBuiltIn = false
        )
        val list = loadCustomPresets().toMutableList()
        list.add(preset)
        saveCustomPresets(list)
        return preset
    }

    fun deleteCustomPreset(id: String) {
        val list = loadCustomPresets().filterNot { it.id == id }
        saveCustomPresets(list)
    }

    private fun loadCustomPresets(): List<TimerPreset> {
        val raw = sp.getString(KEY_CUSTOM_PRESETS, null) ?: return emptyList()
        val result = mutableListOf<TimerPreset>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                result.add(
                    TimerPreset(
                        id = o.getString("id"),
                        label = o.getString("label"),
                        durationMs = o.getLong("durationMs"),
                        isBuiltIn = false
                    )
                )
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return result
    }

    private fun saveCustomPresets(presets: List<TimerPreset>) {
        val arr = JSONArray()
        for (p in presets) {
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("label", p.label)
                    put("durationMs", p.durationMs)
                }
            )
        }
        sp.edit().putString(KEY_CUSTOM_PRESETS, arr.toString()).apply()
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
        private const val KEY_CUSTOM_PRESETS = "custom_presets_json"

        val BUILT_IN_PRESETS = listOf(
            TimerPreset("b_1m", "1 min", 60_000L, true),
            TimerPreset("b_3m", "3 min", 180_000L, true),
            TimerPreset("b_5m", "5 min", 300_000L, true),
            TimerPreset("b_10m", "10 min", 600_000L, true),
            TimerPreset("b_15m", "15 min", 900_000L, true),
            TimerPreset("b_25m", "Pomodoro", 1_500_000L, true),
            TimerPreset("b_30m", "30 min", 1_800_000L, true),
            TimerPreset("b_45m", "45 min", 2_700_000L, true),
            TimerPreset("b_60m", "1 hour", 3_600_000L, true)
        )
    }
}
