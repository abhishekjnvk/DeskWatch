package com.deskwatch.app.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import com.deskwatch.app.R
import com.deskwatch.app.alarm.AlarmScheduler
import com.deskwatch.app.alarm.AlarmTimeCalculator
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.data.AlarmItem
import com.deskwatch.app.data.AlarmStore
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.core.RotationFollower
import com.deskwatch.app.databinding.ActivityAlarmBinding
import com.deskwatch.app.databinding.DialogAlarmEditorBinding
import java.util.Calendar

class AlarmActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAlarmBinding
    private lateinit var alarmStore: AlarmStore
    private lateinit var prefs: Prefs
    /** Keeps this screen rotating with the phone, exactly like the clock home screen. */
    private val rotationFollower by lazy { RotationFollower(this) }

    private lateinit var adapter: AlarmAdapter

    private var pendingRingtoneUri: String = ""
    private var pendingRingtoneNameView: TextView? = null
    private var previewPlayer: MediaPlayer? = null

    private val ringtonePickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            stopSoundPreview()
            pendingRingtoneUri = uri?.toString() ?: ""
            pendingRingtoneNameView?.text = resolveRingtoneTitle(pendingRingtoneUri)
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Optional fallback */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Start in the orientation the clock shows, then follow the phone like the clock does.
        rotationFollower.applyInitialOrientation()
        super.onCreate(savedInstanceState)
        binding = ActivityAlarmBinding.inflate(layoutInflater)
        setContentView(binding.root)

        alarmStore = AlarmStore(this)
        prefs = Prefs(this)

        binding.btnBack.setOnClickListener { finish() }
        binding.fabAddAlarm.setOnClickListener { openEditor(null) }
        binding.btnGrantExact.setOnClickListener { openExactAlarmSettings() }
        binding.btnGrantFullScreen.setOnClickListener { openFullScreenIntentSettings() }

        adapter = AlarmAdapter(
            items = emptyList(),
            use24Hour = prefs.use24Hour,
            onToggle = { alarm, enabled -> toggleAlarm(alarm, enabled) },
            onEdit = { alarm -> openEditor(alarm) },
            onDelete = { alarm -> confirmDelete(alarm) },
            onToggleSkipNext = { alarm -> toggleSkipNext(alarm) }
        )
        // Two columns when the screen is wide, one when it is tall.
        val spanCount = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) 2 else 1
        binding.rvAlarms.layoutManager = GridLayoutManager(this, spanCount)
        binding.rvAlarms.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        rotationFollower.start()
        updatePermissionBanners()
        refreshList()
    }

    override fun onPause() {
        super.onPause()
        rotationFollower.stop()
        stopSoundPreview()
    }

    private fun updatePermissionBanners() {
        val missingExact = !AlarmScheduler.canScheduleExact(this)
        binding.bannerExactAlarm.visibility = if (missingExact) View.VISIBLE else View.GONE

        val missingFullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.canUseFullScreenIntent().not()
        } else {
            false
        }
        binding.bannerFullScreenIntent.visibility = if (missingFullScreen) View.VISIBLE else View.GONE
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.parse("package:$packageName")
                })
            }
        }
    }

    private fun openFullScreenIntentSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = Uri.parse("package:$packageName")
                })
            }
        }
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun refreshList() {
        val list = alarmStore.loadAll()
        adapter.update(list, prefs.use24Hour)
        binding.tvEmptyAlarms.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE

        val now = System.currentTimeMillis()
        val next = AlarmTimeCalculator.findNextUpcoming(list, now)
        if (next != null) {
            binding.tvNextAlarmSummary.visibility = View.VISIBLE
            binding.tvNextAlarmSummary.text = getString(
                R.string.alarm_next_at,
                TimeFormatters.formatTimeShort(next.first.hour, next.first.minute, prefs.use24Hour),
                TimeFormatters.formatTimeUntil(next.second, now)
            )
        } else {
            binding.tvNextAlarmSummary.visibility = View.GONE
        }
    }

    private fun toggleAlarm(alarm: AlarmItem, enabled: Boolean) {
        val updated = alarmStore.upsert(alarm.copy(enabled = enabled, skipNextTriggerMillis = 0L))
        if (enabled) {
            requestNotificationsIfNeeded()
            val trigger = AlarmScheduler.schedule(this, updated)
            if (trigger != null) {
                Toast.makeText(
                    this,
                    getString(R.string.alarm_next_in, TimeFormatters.formatTimeUntil(trigger, System.currentTimeMillis())),
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            AlarmScheduler.cancel(this, updated.id)
        }
        refreshList()
    }

    private fun toggleSkipNext(alarm: AlarmItem) {
        val now = System.currentTimeMillis()
        val updated = if (alarm.isSkipActive(now)) {
            alarmStore.upsert(alarm.copy(skipNextTriggerMillis = 0L))
        } else {
            val rawNext = AlarmTimeCalculator.computeRawNextTriggerMillis(alarm, now)
            alarmStore.upsert(alarm.copy(skipNextTriggerMillis = rawNext))
        }
        val nextTrigger = AlarmScheduler.schedule(this, updated, now)
        if (nextTrigger != null) {
            Toast.makeText(
                this,
                getString(R.string.alarm_next_in, TimeFormatters.formatTimeUntil(nextTrigger, now)),
                Toast.LENGTH_SHORT
            ).show()
        }
        refreshList()
    }

    private fun confirmDelete(alarm: AlarmItem) {
        val formatted = TimeFormatters.formatTimeShort(alarm.hour, alarm.minute, prefs.use24Hour)
        AlertDialog.Builder(this)
            .setTitle(R.string.alarm_delete)
            .setMessage("Delete alarm at $formatted?")
            .setPositiveButton(R.string.alarm_delete) { _, _ ->
                AlarmScheduler.cancel(this, alarm.id)
                alarmStore.delete(alarm.id)
                refreshList()
            }
            .setNegativeButton(R.string.alarm_cancel, null)
            .show()
    }

    private fun startSoundPreview(uriString: String, button: TextView) {
        stopSoundPreview()
        val uri = if (uriString.isNotBlank()) {
            Uri.parse(uriString)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } ?: return

        runCatching {
            previewPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@AlarmActivity, uri)
                isLooping = true
                prepare()
                start()
            }
            button.setText(R.string.alarm_preview_stop)
        }.onFailure {
            Toast.makeText(this, "Unable to preview sound", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopSoundPreview() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
    }

    private fun openEditor(existing: AlarmItem?) {
        val editorBinding = DialogAlarmEditorBinding.inflate(LayoutInflater.from(this))

        val nowCal = Calendar.getInstance()
        val initialHour = existing?.hour ?: nowCal.get(Calendar.HOUR_OF_DAY)
        val initialMin = existing?.minute ?: ((nowCal.get(Calendar.MINUTE) + 5) % 60)

        editorBinding.timePickerAlarm.setIs24HourView(prefs.use24Hour)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            editorBinding.timePickerAlarm.hour = initialHour
            editorBinding.timePickerAlarm.minute = initialMin
        } else {
            @Suppress("DEPRECATION")
            editorBinding.timePickerAlarm.currentHour = initialHour
            @Suppress("DEPRECATION")
            editorBinding.timePickerAlarm.currentMinute = initialMin
        }

        editorBinding.etAlarmLabel.setText(existing?.label ?: "")
        editorBinding.switchVibrate.isChecked = existing?.vibrate ?: true
        editorBinding.switchGentleWake.isChecked = existing?.gentleWake ?: true

        var repeatMask = existing?.repeatDaysMask ?: 0
        var snoozeMinutes = existing?.snoozeMinutes ?: 10
        pendingRingtoneUri = existing?.ringtoneUri ?: ""
        pendingRingtoneNameView = editorBinding.tvRingtoneName
        editorBinding.tvRingtoneName.text = resolveRingtoneTitle(pendingRingtoneUri)
        editorBinding.tvSnoozeValue.text = "$snoozeMinutes min"

        val dayViews = listOf(
            editorBinding.dayMon to AlarmItem.MASK_MON,
            editorBinding.dayTue to AlarmItem.MASK_TUE,
            editorBinding.dayWed to AlarmItem.MASK_WED,
            editorBinding.dayThu to AlarmItem.MASK_THU,
            editorBinding.dayFri to AlarmItem.MASK_FRI,
            editorBinding.daySat to AlarmItem.MASK_SAT,
            editorBinding.daySun to AlarmItem.MASK_SUN
        )

        fun styleDays() {
            val activeBg = ContextCompat.getColor(this, R.color.accent_amber)
            val activeFg = ContextCompat.getColor(this, R.color.oled_black)
            val inactiveFg = ContextCompat.getColor(this, R.color.text_secondary)
            for ((view, mask) in dayViews) {
                val active = (repeatMask and mask) != 0
                if (active) {
                    view.setBackgroundColor(activeBg)
                    view.setTextColor(activeFg)
                } else {
                    view.setBackgroundResource(R.drawable.bg_pill)
                    view.setTextColor(inactiveFg)
                }
            }
        }

        styleDays()
        for ((view, mask) in dayViews) {
            view.setOnClickListener {
                repeatMask = repeatMask xor mask
                styleDays()
            }
        }

        editorBinding.chipOnce.setOnClickListener { repeatMask = 0; styleDays() }
        editorBinding.chipWeekdays.setOnClickListener { repeatMask = AlarmItem.MASK_WEEKDAYS; styleDays() }
        editorBinding.chipWeekends.setOnClickListener { repeatMask = AlarmItem.MASK_WEEKENDS; styleDays() }
        editorBinding.chipDaily.setOnClickListener { repeatMask = AlarmItem.MASK_DAILY; styleDays() }

        editorBinding.btnPreviewSound.setOnClickListener {
            if (previewPlayer != null) {
                stopSoundPreview()
                editorBinding.btnPreviewSound.setText(R.string.alarm_preview_sound)
            } else {
                startSoundPreview(pendingRingtoneUri, editorBinding.btnPreviewSound)
            }
        }

        editorBinding.rowPickRingtone.setOnClickListener {
            stopSoundPreview()
            editorBinding.btnPreviewSound.setText(R.string.alarm_preview_sound)
            val currentUri = if (pendingRingtoneUri.isNotBlank()) {
                Uri.parse(pendingRingtoneUri)
            } else {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            }
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
            }
            ringtonePickerLauncher.launch(intent)
        }

        val snoozeValues = intArrayOf(5, 10, 15, 30)
        val snoozeLabels = resources.getStringArray(R.array.snooze_options)
        editorBinding.rowSnoozeDuration.setOnClickListener {
            val currentIdx = snoozeValues.indexOf(snoozeMinutes).coerceAtLeast(1)
            AlertDialog.Builder(this)
                .setTitle(R.string.alarm_snooze_duration)
                .setSingleChoiceItems(snoozeLabels, currentIdx) { d, which ->
                    snoozeMinutes = snoozeValues[which]
                    editorBinding.tvSnoozeValue.text = snoozeLabels[which]
                    d.dismiss()
                }
                .show()
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) R.string.alarm_add else R.string.alarm_edit)
            .setView(editorBinding.root)
            .setPositiveButton(R.string.alarm_save) { _, _ ->
                stopSoundPreview()
                requestNotificationsIfNeeded()
                val h = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    editorBinding.timePickerAlarm.hour
                } else {
                    @Suppress("DEPRECATION")
                    editorBinding.timePickerAlarm.currentHour
                }
                val m = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    editorBinding.timePickerAlarm.minute
                } else {
                    @Suppress("DEPRECATION")
                    editorBinding.timePickerAlarm.currentMinute
                }
                val saved = alarmStore.upsert(
                    AlarmItem(
                        id = existing?.id ?: 0,
                        hour = h,
                        minute = m,
                        enabled = true,
                        label = editorBinding.etAlarmLabel.text.toString().trim(),
                        repeatDaysMask = repeatMask,
                        snoozeMinutes = snoozeMinutes,
                        vibrate = editorBinding.switchVibrate.isChecked,
                        gentleWake = editorBinding.switchGentleWake.isChecked,
                        ringtoneUri = pendingRingtoneUri,
                        skipNextTriggerMillis = 0L
                    )
                )
                val trigger = AlarmScheduler.schedule(this, saved)
                if (trigger != null) {
                    Toast.makeText(
                        this,
                        getString(R.string.alarm_next_in, TimeFormatters.formatTimeUntil(trigger, System.currentTimeMillis())),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                refreshList()
            }
            .setNegativeButton(R.string.alarm_cancel, null)
            .setOnDismissListener {
                stopSoundPreview()
                pendingRingtoneNameView = null
            }
            .create()

        dialog.show()
        // Landscape leaves barely 250dp of height, so give the form the whole screen there and
        // let the editor layout inside it scroll.
        if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            dialog.window?.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    private fun resolveRingtoneTitle(uriString: String): String {
        if (uriString.isBlank()) return getString(R.string.alarm_sound_default)
        return runCatching {
            val ringtone = RingtoneManager.getRingtone(this, Uri.parse(uriString))
            ringtone?.getTitle(this) ?: getString(R.string.alarm_sound_default)
        }.getOrDefault(getString(R.string.alarm_sound_default))
    }
}
