package com.deskwatch.app.data

import android.content.Context
import com.deskwatch.app.core.StorageHelper
import org.json.JSONArray
import org.json.JSONObject

class AlarmStore(context: Context) {

    private val sp = StorageHelper.getDevicePrefs(context, PREFS_NAME)

    fun loadAll(): MutableList<AlarmItem> {
        val raw = sp.getString(KEY_ALARMS, null) ?: return mutableListOf()
        val result = mutableListOf<AlarmItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                result.add(
                    AlarmItem(
                        id = o.getInt("id"),
                        hour = o.getInt("hour"),
                        minute = o.getInt("minute"),
                        enabled = o.optBoolean("enabled", true),
                        label = o.optString("label", ""),
                        repeatDaysMask = o.optInt("repeatDaysMask", 0),
                        snoozeMinutes = o.optInt("snoozeMinutes", 10),
                        vibrate = o.optBoolean("vibrate", true),
                        gentleWake = o.optBoolean("gentleWake", true),
                        ringtoneUri = o.optString("ringtoneUri", ""),
                        skipNextTriggerMillis = o.optLong("skipNextTriggerMillis", 0L)
                    )
                )
            }
        } catch (_: Exception) {
            return mutableListOf()
        }
        return result.sortedWith(compareBy({ it.hour }, { it.minute }, { it.id })).toMutableList()
    }

    fun saveAll(alarms: List<AlarmItem>) {
        val arr = JSONArray()
        for (a in alarms) {
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("hour", a.hour)
                    put("minute", a.minute)
                    put("enabled", a.enabled)
                    put("label", a.label)
                    put("repeatDaysMask", a.repeatDaysMask)
                    put("snoozeMinutes", a.snoozeMinutes)
                    put("vibrate", a.vibrate)
                    put("gentleWake", a.gentleWake)
                    put("ringtoneUri", a.ringtoneUri)
                    put("skipNextTriggerMillis", a.skipNextTriggerMillis)
                }
            )
        }
        sp.edit().putString(KEY_ALARMS, arr.toString()).apply()
    }

    fun upsert(alarm: AlarmItem): AlarmItem {
        val list = loadAll()
        val finalAlarm = if (alarm.id <= 0) alarm.copy(id = nextId()) else alarm
        val idx = list.indexOfFirst { it.id == finalAlarm.id }
        if (idx >= 0) {
            list[idx] = finalAlarm
        } else {
            list.add(finalAlarm)
        }
        saveAll(list)
        return finalAlarm
    }

    fun delete(alarmId: Int) {
        val list = loadAll().filterNot { it.id == alarmId }
        saveAll(list)
    }

    fun getById(alarmId: Int): AlarmItem? = loadAll().firstOrNull { it.id == alarmId }

    private fun nextId(): Int {
        val id = sp.getInt(KEY_NEXT_ID, 1)
        sp.edit().putInt(KEY_NEXT_ID, id + 1).apply()
        return id
    }

    companion object {
        private const val PREFS_NAME = "deskwatch_alarms"
        private const val KEY_ALARMS = "alarms_json"
        private const val KEY_NEXT_ID = "next_alarm_id"
    }
}
