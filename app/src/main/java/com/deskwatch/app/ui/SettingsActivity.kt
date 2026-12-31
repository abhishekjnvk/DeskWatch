package com.deskwatch.app.ui

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.deskwatch.app.R
import com.deskwatch.app.alarm.AlarmScheduler
import com.deskwatch.app.core.BurnInShifter
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.databinding.ActivitySettingsBinding
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        binding.btnBack.setOnClickListener { finish() }
        bindValues()
        bindListeners()
    }

    private fun bindValues() {
        val styles = resources.getStringArray(R.array.clock_styles)
        val accents = resources.getStringArray(R.array.accent_colors)
        val orientations = resources.getStringArray(R.array.orientation_options)
        val lcdTimeouts = resources.getStringArray(R.array.lcd_timeout_options)
        val volActions = resources.getStringArray(R.array.volume_action_options)
        val quickTimers = resources.getStringArray(R.array.quick_timer_options)

        binding.tvClockStyleValue.text = styles.getOrElse(prefs.clockStyle) { styles[0] }
        binding.tvAccentColorValue.text = accents.getOrElse(prefs.accentColorIndex) { accents[0] }
        binding.tvOrientationValue.text = orientations.getOrElse(prefs.orientationLock) { orientations[0] }

        binding.switch24h.isChecked = prefs.use24Hour
        binding.switchSeconds.isChecked = prefs.showSeconds
        binding.switchDate.isChecked = prefs.showDate
        binding.switchBattery.isChecked = prefs.showBattery
        binding.switchNextAlarm.isChecked = prefs.showNextAlarm

        binding.seekAodBrightness.progress = (prefs.aodBrightness - 1).coerceIn(0, 99)
        binding.tvAodBrightnessValue.text = "${prefs.aodBrightness}%"

        val shiftPatterns = resources.getStringArray(R.array.pixel_shift_patterns)
        val shiftRanges = resources.getStringArray(R.array.pixel_shift_ranges)

        binding.switchBurnIn.isChecked = prefs.burnInProtection
        binding.tvPixelShiftPatternValue.text = shiftPatterns.getOrElse(prefs.pixelShiftPattern) { shiftPatterns[0] }
        binding.tvPixelShiftRangeValue.text = shiftRanges.getOrElse(prefs.pixelShiftRange) { shiftRanges[1] }
        binding.switchPixelShiftAlpha.isChecked = prefs.pixelShiftAlphaBreathing
        binding.switchLightSensor.isChecked = prefs.lightSensorAutoDim
        binding.switchNightDim.isChecked = prefs.nightDimEnabled
        binding.tvNightHoursValue.text = formatNightWindow()

        binding.seekNightBrightness.progress = (prefs.nightBrightness - 1).coerceIn(0, 49)
        binding.tvNightBrightnessValue.text = "${prefs.nightBrightness}%"
        binding.switchNightAmber.isChecked = prefs.nightAmberShift

        binding.switchChargingOnly.isChecked = prefs.keepOnChargingOnly
        binding.switchLowBatt.isChecked = prefs.lowBatteryAutoSleep
        binding.tvLcdTimeoutValue.text = lcdTimeouts.getOrElse(prefs.lcdPeekTimeoutIndex) { lcdTimeouts[0] }
        binding.switchTempWarning.isChecked = prefs.tempWarningEnabled
        binding.switchChargeReminder.isChecked = prefs.chargeReminder80
        binding.switchTimerSaver.isChecked = prefs.timerUltraSaverAod

        binding.tvDoubleTapTimerValue.text = quickTimers.getOrElse(prefs.doubleTapQuickTimerIndex) { quickTimers[0] }
        binding.tvVolumeActionValue.text = volActions.getOrElse(prefs.volumeButtonAction) { volActions[0] }
        binding.switchPomodoroBreak.isChecked = prefs.pomodoroAutoBreak
    }

    @SuppressLint("BatteryLife")
    private fun bindListeners() {
        val styles = resources.getStringArray(R.array.clock_styles)
        val accents = resources.getStringArray(R.array.accent_colors)
        val orientations = resources.getStringArray(R.array.orientation_options)
        val lcdTimeouts = resources.getStringArray(R.array.lcd_timeout_options)
        val volActions = resources.getStringArray(R.array.volume_action_options)
        val quickTimers = resources.getStringArray(R.array.quick_timer_options)
        val shiftPatterns = resources.getStringArray(R.array.pixel_shift_patterns)
        val shiftRanges = resources.getStringArray(R.array.pixel_shift_ranges)

        binding.rowClockStyle.setOnClickListener {
            showPickerDialog(R.string.setting_clock_style, styles, prefs.clockStyle) {
                prefs.clockStyle = it
                binding.tvClockStyleValue.text = styles[it]
            }
        }
        binding.rowAccentColor.setOnClickListener {
            showPickerDialog(R.string.setting_accent_color, accents, prefs.accentColorIndex) {
                prefs.accentColorIndex = it
                binding.tvAccentColorValue.text = accents[it]
            }
        }
        binding.rowOrientation.setOnClickListener {
            showPickerDialog(R.string.setting_orientation, orientations, prefs.orientationLock) {
                prefs.orientationLock = it
                binding.tvOrientationValue.text = orientations[it]
            }
        }
        binding.rowLcdTimeout.setOnClickListener {
            showPickerDialog(R.string.setting_lcd_timeout, lcdTimeouts, prefs.lcdPeekTimeoutIndex) {
                prefs.lcdPeekTimeoutIndex = it
                binding.tvLcdTimeoutValue.text = lcdTimeouts[it]
            }
        }
        binding.rowDoubleTapTimer.setOnClickListener {
            showPickerDialog(R.string.setting_double_tap_timer, quickTimers, prefs.doubleTapQuickTimerIndex) {
                prefs.doubleTapQuickTimerIndex = it
                binding.tvDoubleTapTimerValue.text = quickTimers[it]
            }
        }
        binding.rowVolumeAction.setOnClickListener {
            showPickerDialog(R.string.setting_volume_action, volActions, prefs.volumeButtonAction) {
                prefs.volumeButtonAction = it
                binding.tvVolumeActionValue.text = volActions[it]
            }
        }
        binding.rowPixelShiftPattern.setOnClickListener {
            showPickerDialog(R.string.setting_pixel_shift_pattern, shiftPatterns, prefs.pixelShiftPattern) {
                prefs.pixelShiftPattern = it
                binding.tvPixelShiftPatternValue.text = shiftPatterns[it]
            }
        }
        binding.rowPixelShiftRange.setOnClickListener {
            showPickerDialog(R.string.setting_pixel_shift_range, shiftRanges, prefs.pixelShiftRange) {
                prefs.pixelShiftRange = it
                binding.tvPixelShiftRangeValue.text = shiftRanges[it]
            }
        }
        binding.rowTestPixelShift.setOnClickListener {
            prefs.burnInProtection = true
            binding.switchBurnIn.isChecked = true
            prefs.pixelShiftStepOffset += 1L
            val effectiveIndex = (System.currentTimeMillis() / 60_000L) + prefs.pixelShiftStepOffset
            val range = BurnInShifter.Range.fromIndex(prefs.pixelShiftRange)
            val pattern = BurnInShifter.Pattern.fromIndex(prefs.pixelShiftPattern)
            val offset = BurnInShifter.computeOffset(effectiveIndex, range.maxXDp, range.maxYDp, pattern)
            Toast.makeText(
                this,
                getString(R.string.pixel_shift_test_toast, offset.xDp, offset.yDp),
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.switch24h.setOnCheckedChangeListener { _, checked -> prefs.use24Hour = checked }
        binding.switchSeconds.setOnCheckedChangeListener { _, checked -> prefs.showSeconds = checked }
        binding.switchDate.setOnCheckedChangeListener { _, checked -> prefs.showDate = checked }
        binding.switchBattery.setOnCheckedChangeListener { _, checked -> prefs.showBattery = checked }
        binding.switchNextAlarm.setOnCheckedChangeListener { _, checked -> prefs.showNextAlarm = checked }

        binding.seekAodBrightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val valPct = progress + 1
                binding.tvAodBrightnessValue.text = "$valPct%"
                if (fromUser) prefs.aodBrightness = valPct
            }
            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        })

        binding.switchBurnIn.setOnCheckedChangeListener { _, checked -> prefs.burnInProtection = checked }
        binding.switchPixelShiftAlpha.setOnCheckedChangeListener { _, checked -> prefs.pixelShiftAlphaBreathing = checked }
        binding.switchLightSensor.setOnCheckedChangeListener { _, checked -> prefs.lightSensorAutoDim = checked }
        binding.switchNightDim.setOnCheckedChangeListener { _, checked -> prefs.nightDimEnabled = checked }
        binding.switchNightAmber.setOnCheckedChangeListener { _, checked -> prefs.nightAmberShift = checked }
        binding.rowNightHours.setOnClickListener { showNightWindowDialog() }

        binding.seekNightBrightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val valPct = progress + 1
                binding.tvNightBrightnessValue.text = "$valPct%"
                if (fromUser) prefs.nightBrightness = valPct
            }
            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        })

        binding.switchChargingOnly.setOnCheckedChangeListener { _, checked -> prefs.keepOnChargingOnly = checked }
        binding.switchLowBatt.setOnCheckedChangeListener { _, checked -> prefs.lowBatteryAutoSleep = checked }
        binding.switchTempWarning.setOnCheckedChangeListener { _, checked -> prefs.tempWarningEnabled = checked }
        binding.switchChargeReminder.setOnCheckedChangeListener { _, checked -> prefs.chargeReminder80 = checked }
        binding.switchTimerSaver.setOnCheckedChangeListener { _, checked -> prefs.timerUltraSaverAod = checked }
        binding.switchPomodoroBreak.setOnCheckedChangeListener { _, checked -> prefs.pomodoroAutoBreak = checked }

        binding.rowDreamSettings.setOnClickListener {
            runCatching { startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
                .onFailure { Toast.makeText(this, "Screen Saver settings unavailable on this device", Toast.LENGTH_SHORT).show() }
        }

        binding.rowExactAlarm.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (AlarmScheduler.canScheduleExact(this)) {
                    Toast.makeText(this, "Exact alarm permission is granted", Toast.LENGTH_SHORT).show()
                } else {
                    runCatching {
                        startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:$packageName")
                        })
                    }
                }
            } else {
                Toast.makeText(this, "Exact alarms always enabled on this Android version", Toast.LENGTH_SHORT).show()
            }
        }

        binding.rowFullScreenIntent.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.canUseFullScreenIntent()) {
                    Toast.makeText(this, "Full-screen alert permission is granted", Toast.LENGTH_SHORT).show()
                } else {
                    runCatching {
                        startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                            data = Uri.parse("package:$packageName")
                        })
                    }
                }
            } else {
                Toast.makeText(this, "Always allowed on this Android version", Toast.LENGTH_SHORT).show()
            }
        }

        binding.rowBatteryOpt.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                runCatching {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:$packageName")
                    })
                }.onFailure {
                    runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                }
            } else {
                Toast.makeText(this, "Not needed on this Android version", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showPickerDialog(titleRes: Int, items: Array<String>, selected: Int, onPick: (Int) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(titleRes)
            .setSingleChoiceItems(items, selected) { dialog, which ->
                onPick(which)
                dialog.dismiss()
            }
            .show()
    }

    private fun showNightWindowDialog() {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(pad, pad, pad, 0)
            gravity = android.view.Gravity.CENTER
        }

        val startPicker = NumberPicker(this).apply {
            minValue = 0
            maxValue = 23
            value = prefs.nightStartHour
            setFormatter { String.format(Locale.US, "%02d:00", it) }
        }
        val toLabel = TextView(this).apply {
            text = "  to  "
            textSize = 15f
        }
        val endPicker = NumberPicker(this).apply {
            minValue = 0
            maxValue = 23
            value = prefs.nightEndHour
            setFormatter { String.format(Locale.US, "%02d:00", it) }
        }

        container.addView(startPicker)
        container.addView(toLabel)
        container.addView(endPicker)

        AlertDialog.Builder(this)
            .setTitle(R.string.setting_night_hours)
            .setView(container)
            .setPositiveButton(R.string.alarm_save) { _, _ ->
                prefs.nightStartHour = startPicker.value
                prefs.nightEndHour = endPicker.value
                binding.tvNightHoursValue.text = formatNightWindow()
            }
            .setNegativeButton(R.string.alarm_cancel, null)
            .show()
    }

    private fun formatNightWindow(): String {
        return String.format(Locale.US, "%02d:00 – %02d:00", prefs.nightStartHour, prefs.nightEndHour)
    }
}
