package com.deskwatch.app.ui

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.deskwatch.app.R
import com.deskwatch.app.alarm.AlarmScheduler
import com.deskwatch.app.core.BurnInShifter
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.core.RotationFollower
import com.deskwatch.app.databinding.ActivityMainBinding
import com.deskwatch.app.databinding.ActivitySettingsBinding
import com.deskwatch.app.databinding.DialogBatteryAlertsBinding
import com.deskwatch.app.databinding.DialogPixelShiftBinding
import java.util.Calendar
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    /** Keeps this screen rotating with the phone, exactly like the clock home screen. */
    private val rotationFollower by lazy { RotationFollower(this) }
    private var facePreview: ActivityMainBinding? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // Start in the orientation the clock shows, then follow the phone like the clock does.
        rotationFollower.applyInitialOrientation()
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = Prefs(this)

        binding.btnBack.setOnClickListener { finish() }
        setupFaceThumbnail()
        bindValues()
        bindListeners()
    }

    override fun onResume() {
        super.onResume()
        rotationFollower.start()
        // The face page applies changes while this screen sits in the back stack.
        bindValues()
    }

    override fun onPause() {
        super.onPause()
        rotationFollower.stop()
    }

    /** Live miniature on the watch-face row, so the current face is obvious without opening it. */
    private fun setupFaceThumbnail() {
        val preview = ActivityMainBinding.inflate(layoutInflater, binding.previewFaceHost, true)
        preview.infoPillsRow.visibility = View.GONE
        preview.tvLowBatteryWarning.visibility = View.GONE
        preview.navOverlay.visibility = View.GONE
        preview.root.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        facePreview = preview
    }

    private fun bindValues() {
        val styles = resources.getStringArray(R.array.clock_styles)
        val accents = resources.getStringArray(R.array.accent_colors)
        val orientations = resources.getStringArray(R.array.orientation_options)
        val lcdTimeouts = resources.getStringArray(R.array.lcd_timeout_options)
        val volActions = resources.getStringArray(R.array.volume_action_options)
        val quickTimers = resources.getStringArray(R.array.quick_timer_options)

        binding.tvClockStyleValue.text = styles.getOrElse(prefs.clockStyle) { styles[0] }
        binding.tvOrientationValue.text = orientations.getOrElse(prefs.orientationLock) { orientations[0] }
        binding.tvLcdTimeoutValue.text = lcdTimeouts.getOrElse(prefs.lcdPeekTimeoutIndex) { lcdTimeouts[0] }
        binding.tvDoubleTapTimerValue.text = quickTimers.getOrElse(prefs.doubleTapQuickTimerIndex) { quickTimers[0] }
        binding.tvVolumeActionValue.text = volActions.getOrElse(prefs.volumeButtonAction) { volActions[0] }
        binding.tvPomodoroBreakValue.text = pomodoroBreakLabel()

        binding.switch24h.isChecked = prefs.use24Hour
        binding.switchSeconds.isChecked = prefs.showSeconds
        binding.switchDate.isChecked = prefs.showDate
        binding.switchBattery.isChecked = prefs.showBattery
        binding.switchNextAlarm.isChecked = prefs.showNextAlarm

        binding.seekAodBrightness.progress = (prefs.aodBrightness - 1).coerceIn(0, 99)
        binding.tvAodBrightnessValue.text = "${prefs.aodBrightness}%"

        binding.switchBurnIn.isChecked = prefs.burnInProtection
        binding.tvPixelShiftValue.text = pixelShiftSummary()
        binding.switchLightSensor.isChecked = prefs.lightSensorAutoDim
        binding.switchNightDim.isChecked = prefs.nightDimEnabled
        binding.nightSection.visibility = if (prefs.nightDimEnabled) View.VISIBLE else View.GONE
        binding.tvNightHoursValue.text = formatNightWindow()

        binding.seekNightBrightness.progress = (prefs.nightBrightness - 1).coerceIn(0, 49)
        binding.tvNightBrightnessValue.text = "${prefs.nightBrightness}%"
        binding.switchNightAmber.isChecked = prefs.nightAmberShift

        binding.switchChargingOnly.isChecked = prefs.keepOnChargingOnly
        binding.switchLowBatt.isChecked = prefs.lowBatteryAutoSleep
        binding.tvBatteryAlertsValue.text = batteryAlertsSummary()
        binding.switchTimerSaver.isChecked = prefs.timerShowSecondsAod

        bindAccentDots(accents)
        renderFaceThumbnail()
    }

    private fun renderFaceThumbnail() {
        val preview = facePreview ?: return
        ClockFaceRenderer.render(
            context = this,
            binding = preview,
            prefs = prefs,
            cal = Calendar.getInstance(),
            isNightActive = false,
            forceHideSeconds = true
        )
    }

    private fun bindAccentDots(accents: Array<String>) {
        ACCENT_COLORS.forEachIndexed { index, colorRes ->
            val dot: ImageView = when (index) {
                0 -> binding.dotAccent0
                1 -> binding.dotAccent1
                2 -> binding.dotAccent2
                3 -> binding.dotAccent3
                else -> binding.dotAccent4
            }
            val selected = prefs.accentColorIndex == index
            dot.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(this, colorRes))
            dot.contentDescription = accents.getOrElse(index) { "" }
            dot.alpha = if (selected) 1f else 0.55f
            dot.background = if (selected) {
                ContextCompat.getDrawable(this, R.drawable.bg_dot_ring)
            } else {
                null
            }
            dot.setOnClickListener {
                prefs.accentColorIndex = index
                bindValues()
            }
        }
    }

    @SuppressLint("BatteryLife")
    private fun bindListeners() {
        val orientations = resources.getStringArray(R.array.orientation_options)
        val lcdTimeouts = resources.getStringArray(R.array.lcd_timeout_options)
        val volActions = resources.getStringArray(R.array.volume_action_options)
        val quickTimers = resources.getStringArray(R.array.quick_timer_options)
        val breakOptions = resources.getStringArray(R.array.pomodoro_break_options)

        binding.rowClockStyle.setOnClickListener {
            startActivity(Intent(this, ClockFaceActivity::class.java))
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
        binding.rowPomodoroBreak.setOnClickListener {
            val current = pomodoroBreakIndex()
            showPickerDialog(R.string.setting_pomodoro_break, breakOptions, current) {
                prefs.pomodoroBreakMinutes = POMODORO_BREAK_MINUTES[it]
                binding.tvPomodoroBreakValue.text = pomodoroBreakLabel()
            }
        }

        binding.rowPixelShift.setOnClickListener { showPixelShiftDialog() }
        binding.rowBatteryAlerts.setOnClickListener { showBatteryAlertsDialog() }
        binding.rowNightHours.setOnClickListener { showNightWindowDialog() }

        binding.switch24h.setOnCheckedChangeListener { _, checked -> prefs.use24Hour = checked }
        binding.switchSeconds.setOnCheckedChangeListener { _, checked -> prefs.showSeconds = checked }
        binding.switchDate.setOnCheckedChangeListener { _, checked ->
            prefs.showDate = checked
            renderFaceThumbnail()
        }
        binding.switchBattery.setOnCheckedChangeListener { _, checked -> prefs.showBattery = checked }
        binding.switchNextAlarm.setOnCheckedChangeListener { _, checked -> prefs.showNextAlarm = checked }

        binding.seekAodBrightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val percent = progress + 1
                binding.tvAodBrightnessValue.text = "$percent%"
                if (fromUser) prefs.aodBrightness = percent
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        })

        binding.switchBurnIn.setOnCheckedChangeListener { _, checked ->
            prefs.burnInProtection = checked
            renderFaceThumbnail()
        }
        binding.switchLightSensor.setOnCheckedChangeListener { _, checked -> prefs.lightSensorAutoDim = checked }
        binding.switchNightDim.setOnCheckedChangeListener { _, checked ->
            prefs.nightDimEnabled = checked
            binding.nightSection.visibility = if (checked) View.VISIBLE else View.GONE
        }
        binding.switchNightAmber.setOnCheckedChangeListener { _, checked -> prefs.nightAmberShift = checked }

        binding.seekNightBrightness.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                val percent = progress + 1
                binding.tvNightBrightnessValue.text = "$percent%"
                if (fromUser) prefs.nightBrightness = percent
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        })

        binding.switchChargingOnly.setOnCheckedChangeListener { _, checked -> prefs.keepOnChargingOnly = checked }
        binding.switchLowBatt.setOnCheckedChangeListener { _, checked -> prefs.lowBatteryAutoSleep = checked }
        binding.switchTimerSaver.setOnCheckedChangeListener { _, checked -> prefs.timerShowSecondsAod = checked }

        binding.rowDreamSettings.setOnClickListener {
            runCatching { startActivity(Intent(Settings.ACTION_DREAM_SETTINGS)) }
                .onFailure {
                    Toast.makeText(this, R.string.settings_unavailable, Toast.LENGTH_SHORT).show()
                }
        }

        binding.rowExactAlarm.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (AlarmScheduler.canScheduleExact(this)) {
                    Toast.makeText(this, R.string.settings_exact_granted, Toast.LENGTH_SHORT).show()
                } else {
                    runCatching {
                        startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:$packageName")
                        })
                    }
                }
            } else {
                Toast.makeText(this, R.string.settings_exact_always, Toast.LENGTH_SHORT).show()
            }
        }

        binding.rowFullScreenIntent.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (nm.canUseFullScreenIntent()) {
                    Toast.makeText(this, R.string.settings_fullscreen_granted, Toast.LENGTH_SHORT).show()
                } else {
                    runCatching {
                        startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                            data = Uri.parse("package:$packageName")
                        })
                    }
                }
            } else {
                Toast.makeText(this, R.string.settings_fullscreen_always, Toast.LENGTH_SHORT).show()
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
                Toast.makeText(this, R.string.settings_battery_always, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Pixel shift is four knobs; they live behind one row so the list stays short. */
    private fun showPixelShiftDialog() {
        val dialogBinding = DialogPixelShiftBinding.inflate(layoutInflater)
        val patterns = resources.getStringArray(R.array.pixel_shift_patterns)
        val ranges = resources.getStringArray(R.array.pixel_shift_ranges)

        dialogBinding.switchPixelShiftAlpha.isChecked = prefs.pixelShiftAlphaBreathing
        dialogBinding.tvPixelShiftPatternValue.text = patterns[prefs.pixelShiftPattern]
        dialogBinding.tvPixelShiftRangeValue.text = ranges[prefs.pixelShiftRange]

        dialogBinding.switchPixelShiftAlpha.setOnCheckedChangeListener { _, checked ->
            prefs.pixelShiftAlphaBreathing = checked
        }
        dialogBinding.rowPixelShiftPattern.setOnClickListener {
            showPickerDialog(R.string.setting_pixel_shift_pattern, patterns, prefs.pixelShiftPattern) {
                prefs.pixelShiftPattern = it
                dialogBinding.tvPixelShiftPatternValue.text = patterns[it]
                binding.tvPixelShiftValue.text = pixelShiftSummary()
            }
        }
        dialogBinding.rowPixelShiftRange.setOnClickListener {
            showPickerDialog(R.string.setting_pixel_shift_range, ranges, prefs.pixelShiftRange) {
                prefs.pixelShiftRange = it
                dialogBinding.tvPixelShiftRangeValue.text = ranges[it]
                binding.tvPixelShiftValue.text = pixelShiftSummary()
            }
        }
        dialogBinding.rowTestPixelShift.setOnClickListener { testPixelShiftStep() }

        AlertDialog.Builder(this)
            .setTitle(R.string.setting_pixel_shift)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.alarm_save, null)
            .show()
    }

    private fun showBatteryAlertsDialog() {
        val dialogBinding = DialogBatteryAlertsBinding.inflate(layoutInflater)
        dialogBinding.switchTempWarning.isChecked = prefs.tempWarningEnabled
        dialogBinding.switchChargeReminder.isChecked = prefs.chargeReminder80

        dialogBinding.switchTempWarning.setOnCheckedChangeListener { _, checked ->
            prefs.tempWarningEnabled = checked
            binding.tvBatteryAlertsValue.text = batteryAlertsSummary()
        }
        dialogBinding.switchChargeReminder.setOnCheckedChangeListener { _, checked ->
            prefs.chargeReminder80 = checked
            binding.tvBatteryAlertsValue.text = batteryAlertsSummary()
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.setting_battery_alerts)
            .setView(dialogBinding.root)
            .setPositiveButton(R.string.alarm_save, null)
            .show()
    }

    private fun testPixelShiftStep() {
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

    private fun pixelShiftSummary(): String {
        val patterns = resources.getStringArray(R.array.pixel_shift_patterns)
        val ranges = resources.getStringArray(R.array.pixel_shift_ranges)
        val pattern = patterns.getOrElse(prefs.pixelShiftPattern) { patterns[0] }
        val range = ranges.getOrElse(prefs.pixelShiftRange) { ranges[0] }
        return getString(R.string.setting_value_pair, pattern, range)
    }

    private fun batteryAlertsSummary(): String {
        val enabled = buildList {
            if (prefs.tempWarningEnabled) add(getString(R.string.setting_battery_alert_heat))
            if (prefs.chargeReminder80) add(getString(R.string.setting_battery_alert_charge))
        }
        return if (enabled.isEmpty()) getString(R.string.setting_off) else enabled.joinToString(" · ")
    }

    private fun pomodoroBreakIndex(): Int {
        val index = POMODORO_BREAK_MINUTES.indexOf(prefs.pomodoroBreakMinutes)
        return if (index >= 0) index else 1
    }

    private fun pomodoroBreakLabel(): String {
        val minutes = prefs.pomodoroBreakMinutes
        if (minutes <= 0) return getString(R.string.setting_off)
        val index = POMODORO_BREAK_MINUTES.indexOf(minutes)
        return if (index >= 0) {
            resources.getStringArray(R.array.pomodoro_break_options)[index]
        } else {
            getString(R.string.setting_minutes_format, minutes)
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
        return getString(R.string.setting_night_window_format, prefs.nightStartHour, prefs.nightEndHour)
    }

    companion object {
        private val ACCENT_COLORS = intArrayOf(
            R.color.accent_amber,
            R.color.accent_white,
            R.color.accent_red,
            R.color.accent_cyan,
            R.color.accent_mint
        )

        /** Mirrors `R.array.pomodoro_break_options`. */
        private val POMODORO_BREAK_MINUTES = intArrayOf(0, 5, 10, 15, 20)
    }
}
