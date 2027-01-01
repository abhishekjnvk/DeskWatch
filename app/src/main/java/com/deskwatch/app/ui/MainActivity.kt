package com.deskwatch.app.ui

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.deskwatch.app.R
import com.deskwatch.app.alarm.AlarmTimeCalculator
import com.deskwatch.app.core.BurnInShifter
import com.deskwatch.app.core.ImmersiveHelper
import com.deskwatch.app.core.OrientationSensor
import com.deskwatch.app.core.TimeFormatters
import com.deskwatch.app.data.AlarmStore
import com.deskwatch.app.data.Prefs
import com.deskwatch.app.data.TimerStatus
import com.deskwatch.app.data.TimerStore
import com.deskwatch.app.databinding.ActivityMainBinding
import com.deskwatch.app.timer.TimerScheduler
import java.util.Calendar
import kotlin.math.abs

class MainActivity : AppCompatActivity(), SensorEventListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: Prefs
    private lateinit var alarmStore: AlarmStore
    private lateinit var timerStore: TimerStore
    private lateinit var gestureDetector: GestureDetector

    private var sensorManager: SensorManager? = null
    private var orientationSensor: OrientationSensor? = null
    private var lightSensor: Sensor? = null
    private var sensorBrightness: Int? = null
    private var lastLightUpdateMs = 0L

    private val handler = Handler(Looper.getMainLooper())
    private var tickActive = false
    private var minuteTickCounter = 0L
    private var lastNightActive = false

    private var batteryPercent = 100
    private var batteryTempC = 0f
    private var isCharging = false
    private var isLcdSleeping = false
    private var isThermalThrottled = false

    // Gesture tracking for vertical-swipe brightness & horizontal swipe navigation
    private var touchDownX = 0f
    private var touchDownY = 0f
    private var touchStartBrightness = 18
    private var isDraggingBrightness = false
    private var isHorizontalSwipe = false
    private var manualBrightnessOverride: Int? = null

    private val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)

    private val hideNavRunnable = Runnable {
        binding.navOverlay.visibility = View.GONE
    }

    private val hideToastRunnable = Runnable {
        binding.tvBrightnessToast.visibility = View.GONE
    }

    private val lcdSleepRunnable = Runnable {
        val timeout = prefs.lcdPeekTimeoutMs()
        if (timeout > 0L) {
            isLcdSleeping = true
            binding.lcdBlackoutView.visibility = View.VISIBLE
            hideNavImmediately()
            stopSecondTicker()
            unregisterLightSensor()
            ImmersiveHelper.applyScreenBrightness(window, 1)
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private val secondTickRunnable = object : Runnable {
        override fun run() {
            if (!tickActive || isLcdSleeping || isThermalThrottled) {
                stopSecondTicker()
                return
            }
            renderClock()
            val timerRunning = renderTimerPill()
            if (!prefs.showSeconds && (!timerRunning || !prefs.timerShowSecondsAod)) {
                stopSecondTicker()
                return
            }
            val delay = 1000L - (System.currentTimeMillis() % 1000L)
            handler.postDelayed(this, delay.coerceIn(200L, 1000L))
        }
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_TIME_TICK,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED -> {
                    minuteTickCounter++
                    val nowNight = isNightModeActive()
                    if (nowNight != lastNightActive) {
                        // Reset any temporary swipe override when day/night boundary crosses
                        lastNightActive = nowNight
                        manualBrightnessOverride = null
                    }
                    if (!isLcdSleeping) {
                        renderAll()
                        applyPowerPolicy()
                        updateSecondTickerState()
                    }
                }
            }
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateBatteryFromIntent(intent)
            if (!isLcdSleeping) {
                renderBattery()
                applyPowerPolicy()
                updateSecondTickerState()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        applyRequestedOrientation()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        alarmStore = AlarmStore(this)
        timerStore = TimerStore(this)
        minuteTickCounter = System.currentTimeMillis() / 60_000L
        lastNightActive = isNightModeActive()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

        setupGestureDetector()
        setupNavigation()
        setupTouchGestures()
        ImmersiveHelper.enterFullscreen(window)
    }

    override fun onResume() {
        super.onResume()
        applyRequestedOrientation()
        startOrientationSensor()

        ImmersiveHelper.enterFullscreen(window)
        registerReceivers()

        val stickyBattery = registerReceiver(null, batteryFilter)
        if (stickyBattery != null) updateBatteryFromIntent(stickyBattery)

        manualBrightnessOverride = null
        lastNightActive = isNightModeActive()
        wakeFromLcdSleep()
        registerLightSensorIfNeeded()
        renderAll()
        applyPowerPolicy()
        updateSecondTickerState()
        resetLcdSleepTimer()
    }

    override fun onPause() {
        super.onPause()
        stopOrientationSensor()
        stopSecondTicker()
        handler.removeCallbacks(hideNavRunnable)
        handler.removeCallbacks(hideToastRunnable)
        handler.removeCallbacks(lcdSleepRunnable)
        unregisterLightSensor()
        unregisterReceivers()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            ImmersiveHelper.enterFullscreen(window)
        }
    }

    private fun setupGestureDetector() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (!isLcdSleeping) {
                    toggleNavOverlay()
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isLcdSleeping) return false
                val spec = prefs.quickTimerSpec()
                if (spec != null) {
                    val autoBreak = if (spec.first == 1_500_000L) prefs.pomodoroBreakMs() else 0L
                    TimerScheduler.start(this@MainActivity, spec.first, spec.second, autoBreak)
                    renderTimerPill()
                    updateSecondTickerState()
                    showToast(getString(R.string.quick_timer_started, spec.second))
                } else {
                    toggleNavOverlay()
                }
                return true
            }
        })
    }

    private fun setupNavigation() {
        binding.btnNavTimer.setOnClickListener {
            hideNavImmediately()
            startActivity(Intent(this, TimerActivity::class.java))
        }
        binding.btnNavAlarm.setOnClickListener {
            hideNavImmediately()
            startActivity(Intent(this, AlarmActivity::class.java))
        }
        binding.btnNavSettings.setOnClickListener {
            hideNavImmediately()
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        binding.pillAlarm.setOnClickListener {
            startActivity(Intent(this, AlarmActivity::class.java))
        }
        binding.pillTimer.setOnClickListener {
            startActivity(Intent(this, TimerActivity::class.java))
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTouchGestures() {
        val density = resources.displayMetrics.density
        val dragThresholdPx = 24f * density
        val swipeNavThresholdPx = 95f * density

        binding.rootContainer.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                if (isLcdSleeping) {
                    wakeFromLcdSleep()
                    resetLcdSleepTimer()
                    return@setOnTouchListener true
                }
                resetLcdSleepTimer()
                touchDownX = event.rawX
                touchDownY = event.rawY
                touchStartBrightness = currentTargetBrightness()
                isDraggingBrightness = false
                isHorizontalSwipe = false
            }

            if (isLcdSleeping) return@setOnTouchListener true

            gestureDetector.onTouchEvent(event)

            when (event.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = event.rawX - touchDownX
                    val deltaY = touchDownY - event.rawY
                    if (!isDraggingBrightness && !isHorizontalSwipe) {
                        if (abs(deltaY) > dragThresholdPx && abs(deltaY) > abs(deltaX)) {
                            isDraggingBrightness = true
                        } else if (abs(deltaX) > dragThresholdPx && abs(deltaX) > abs(deltaY)) {
                            isHorizontalSwipe = true
                        }
                    }
                    if (isDraggingBrightness) {
                        val heightPx = binding.rootContainer.height.coerceAtLeast(300)
                        val percentDelta = ((deltaY / (heightPx * 0.65f)) * 100f).toInt()
                        val newBrightness = (touchStartBrightness + percentDelta).coerceIn(1, 100)
                        manualBrightnessOverride = newBrightness
                        ImmersiveHelper.applyScreenBrightness(window, newBrightness)
                        showToast(getString(R.string.brightness_indicator, newBrightness))
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isDraggingBrightness) {
                        manualBrightnessOverride?.let { chosen ->
                            if (isNightModeActive()) {
                                prefs.nightBrightness = chosen
                            } else {
                                prefs.aodBrightness = chosen
                            }
                        }
                        // Clear override after persisting so night-mode & light sensor still adapt later
                        manualBrightnessOverride = null
                    } else if (isHorizontalSwipe) {
                        val deltaX = event.rawX - touchDownX
                        if (deltaX < -swipeNavThresholdPx) {
                            startActivity(Intent(this, TimerActivity::class.java))
                        } else if (deltaX > swipeNavThresholdPx) {
                            startActivity(Intent(this, AlarmActivity::class.java))
                        }
                    }
                    true
                }
                else -> true
            }
        }
    }

    private fun wakeFromLcdSleep() {
        if (isLcdSleeping) {
            isLcdSleeping = false
            binding.lcdBlackoutView.visibility = View.GONE
            registerLightSensorIfNeeded()
            renderAll()
            applyPowerPolicy()
            updateSecondTickerState()
        }
    }

    private fun resetLcdSleepTimer() {
        handler.removeCallbacks(lcdSleepRunnable)
        val timeout = prefs.lcdPeekTimeoutMs()
        if (timeout > 0L) {
            handler.postDelayed(lcdSleepRunnable, timeout)
        }
    }

    private fun toggleNavOverlay() {
        if (binding.navOverlay.visibility == View.VISIBLE) {
            hideNavImmediately()
        } else {
            binding.navOverlay.visibility = View.VISIBLE
            handler.removeCallbacks(hideNavRunnable)
            handler.postDelayed(hideNavRunnable, NAV_AUTO_HIDE_MS)
        }
    }

    private fun hideNavImmediately() {
        handler.removeCallbacks(hideNavRunnable)
        binding.navOverlay.visibility = View.GONE
    }

    private fun showToast(text: String) {
        binding.tvBrightnessToast.text = text
        binding.tvBrightnessToast.visibility = View.VISIBLE
        handler.removeCallbacks(hideToastRunnable)
        handler.postDelayed(hideToastRunnable, 1600L)
    }

    private fun registerLightSensorIfNeeded() {
        if (prefs.lightSensorAutoDim && lightSensor != null && !isLcdSleeping) {
            sensorManager?.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun unregisterLightSensor() {
        sensorManager?.unregisterListener(this)
        sensorBrightness = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_LIGHT || isLcdSleeping) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastLightUpdateMs < 3_000L) return
        lastLightUpdateMs = now

        val lux = event.values.firstOrNull() ?: return
        val target = when {
            lux < 5f -> prefs.nightBrightness.coerceAtMost(6)
            lux < 30f -> 10
            lux < 150f -> 22
            else -> prefs.aodBrightness
        }
        val capped = if (isThermalThrottled) target.coerceAtMost(THERMAL_BRIGHTNESS_CAP) else target
        val prev = sensorBrightness
        if (prev == null || abs(prev - capped) >= 3) {
            sensorBrightness = capped
            if (manualBrightnessOverride == null) {
                ImmersiveHelper.applyScreenBrightness(window, capped)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /**
     * Applies the orientation lock. Units that follow the phone are driven by [OrientationSensor]
     * rather than the platform, so Auto keeps rotating while the system rotation lock is on.
     */
    private fun applyRequestedOrientation() {
        if (!prefs.usesSensorOrientation()) {
            stopOrientationSensor()
        }
        // While following the phone, always pin a concrete orientation. Handing control back to
        // a platform sensor mode lets the framework rotate on its own — on a phone lying flat
        // that shows up as the clock flipping back and forth, because gravity cannot decide and
        // only [OrientationSensor]'s hysteresis keeps it still.
        val desired = when {
            !prefs.usesSensorOrientation() -> prefs.resolvedOrientation()
            !hasAccelerometer() -> prefs.resolvedOrientation()
            prefs.lastSensorRotation >= 0 ->
                OrientationSensor.screenOrientationFor(prefs.lastSensorRotation)
            // No decision yet (phone flat on a desk): hold the calm default instead of guessing.
            prefs.orientationLock == Prefs.ORIENT_SENSOR_LANDSCAPE ->
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        if (requestedOrientation != desired) {
            requestedOrientation = desired
        }
    }

    private fun hasAccelerometer(): Boolean {
        val manager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        return manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    }

    private fun startOrientationSensor() {
        if (!prefs.usesSensorOrientation()) {
            stopOrientationSensor()
            return
        }
        if (orientationSensor != null) return
        val sensor = OrientationSensor(
            context = this,
            landscapeOnly = prefs.orientationLock == Prefs.ORIENT_SENSOR_LANDSCAPE
        ) { rotation ->
            prefs.lastSensorRotation = rotation
            val screenOrientation = OrientationSensor.screenOrientationFor(rotation)
            if (requestedOrientation != screenOrientation) {
                requestedOrientation = screenOrientation
            }
        }
        if (sensor.isAvailable) {
            val stored = prefs.lastSensorRotation
            sensor.start(if (stored >= 0) stored else currentDisplayRotation())
            orientationSensor = sensor
        }
    }

    private fun stopOrientationSensor() {
        orientationSensor?.stop()
        orientationSensor = null
    }

    private fun currentDisplayRotation(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.rotation
        }
    }

    private fun registerReceivers() {
        val timeFilter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(timeReceiver, timeFilter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(batteryReceiver, batteryFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(timeReceiver, timeFilter)
            @Suppress("DEPRECATION")
            registerReceiver(batteryReceiver, batteryFilter)
        }
    }

    private fun unregisterReceivers() {
        runCatching { unregisterReceiver(timeReceiver) }
        runCatching { unregisterReceiver(batteryReceiver) }
    }

    private fun updateBatteryFromIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        if (level >= 0) {
            batteryPercent = ((level * 100f) / scale).toInt().coerceIn(0, 100)
        }
        val rawTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        batteryTempC = rawTemp / 10f
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        // Hysteresis prevents rapid toggling around 42°C (throttle on >=42°C, release <=39°C)
        isThermalThrottled = if (prefs.tempWarningEnabled) {
            if (isThermalThrottled) batteryTempC > THERMAL_RELEASE_C else batteryTempC >= THERMAL_THROTTLE_C
        } else {
            false
        }
    }

    private fun isNightModeActive(): Boolean {
        if (!prefs.nightDimEnabled) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return TimeFormatters.isWithinNightWindow(hour, prefs.nightStartHour, prefs.nightEndHour)
    }

    private fun currentTargetBrightness(): Int {
        manualBrightnessOverride?.let { return it }
        val base = if (prefs.lightSensorAutoDim && sensorBrightness != null) {
            sensorBrightness!!
        } else if (isNightModeActive()) {
            prefs.nightBrightness
        } else {
            prefs.aodBrightness
        }
        return if (isThermalThrottled) base.coerceAtMost(THERMAL_BRIGHTNESS_CAP) else base
    }

    private fun applyPowerPolicy() {
        ImmersiveHelper.applyScreenBrightness(window, currentTargetBrightness())

        val lowBatteryTriggered = prefs.lowBatteryAutoSleep && !isCharging && batteryPercent < 15
        val chargingRuleAllowsOn = !prefs.keepOnChargingOnly || isCharging
        val shouldKeepScreenOn = chargingRuleAllowsOn && !lowBatteryTriggered

        if (shouldKeepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        if (lowBatteryTriggered) {
            binding.tvLowBatteryWarning.text = getString(R.string.low_battery_blackout, batteryPercent)
            binding.tvLowBatteryWarning.visibility = View.VISIBLE
        } else {
            binding.tvLowBatteryWarning.visibility = View.GONE
        }
    }

    private fun updateSecondTickerState() {
        if (isLcdSleeping || isThermalThrottled) {
            stopSecondTicker()
            return
        }
        val timerState = timerStore.loadState()
        val needsTimerSeconds = timerState.status == TimerStatus.RUNNING && prefs.timerShowSecondsAod
        val needsClockSeconds = prefs.showSeconds
        if (needsClockSeconds || needsTimerSeconds) {
            startSecondTicker()
        } else {
            stopSecondTicker()
        }
    }

    private fun startSecondTicker() {
        if (tickActive) return
        tickActive = true
        handler.post(secondTickRunnable)
    }

    private fun stopSecondTicker() {
        tickActive = false
        handler.removeCallbacks(secondTickRunnable)
    }

    private fun renderAll() {
        renderClock()
        renderBattery()
        renderNextAlarm()
        renderTimerPill()
        applyBurnInShift()
    }

    private fun renderClock() {
        val timerState = timerStore.loadState()
        val activeTimerMs = when (timerState.status) {
            TimerStatus.RUNNING -> timerState.currentRemainingMs(SystemClock.elapsedRealtime())
            TimerStatus.PAUSED -> timerState.remainingMsWhenPaused
            TimerStatus.IDLE -> null
        }
        val timerMs = if (activeTimerMs != null && activeTimerMs > 0L) activeTimerMs else null

        ClockFaceRenderer.render(
            context = this,
            binding = binding,
            prefs = prefs,
            cal = Calendar.getInstance(),
            isNightActive = isNightModeActive(),
            forceHideSeconds = isThermalThrottled,
            activeTimerRemainingMs = timerMs
        )
    }

    private fun renderBattery() {
        if (!prefs.showBattery) {
            binding.tvBattery.visibility = View.GONE
            binding.tvBatteryHealth.visibility = View.GONE
            return
        }
        binding.tvBattery.visibility = View.VISIBLE
        binding.tvBattery.text = if (isCharging) {
            getString(R.string.battery_charging_format, batteryPercent)
        } else {
            getString(R.string.battery_format, batteryPercent)
        }
        val colorRes = when {
            batteryPercent < 15 && !isCharging -> R.color.danger
            isNightModeActive() && prefs.nightAmberShift -> R.color.accent_red
            else -> R.color.text_secondary
        }
        binding.tvBattery.setTextColor(ContextCompat.getColor(this, colorRes))

        when {
            prefs.tempWarningEnabled && batteryTempC >= 40f -> {
                binding.tvBatteryHealth.text = getString(R.string.battery_temp_warning, batteryTempC.toInt())
                binding.tvBatteryHealth.setTextColor(ContextCompat.getColor(this, R.color.danger))
                binding.tvBatteryHealth.visibility = View.VISIBLE
            }
            prefs.chargeReminder80 && isCharging && batteryPercent >= 80 -> {
                binding.tvBatteryHealth.text = getString(R.string.battery_unplug_hint)
                binding.tvBatteryHealth.setTextColor(ContextCompat.getColor(this, R.color.accent_amber))
                binding.tvBatteryHealth.visibility = View.VISIBLE
            }
            else -> binding.tvBatteryHealth.visibility = View.GONE
        }
    }

    private fun renderNextAlarm() {
        if (!prefs.showNextAlarm) {
            binding.pillAlarm.visibility = View.GONE
            return
        }
        val next = AlarmTimeCalculator.findNextUpcoming(alarmStore.loadAll(), System.currentTimeMillis())
        if (next == null) {
            binding.pillAlarm.visibility = View.GONE
        } else {
            binding.pillAlarm.visibility = View.VISIBLE
            binding.tvNextAlarm.text = TimeFormatters.formatTimeShort(next.first.hour, next.first.minute, prefs.use24Hour)
        }
    }

    private fun renderTimerPill(): Boolean {
        val state = timerStore.loadState()
        return when (state.status) {
            TimerStatus.IDLE -> {
                binding.pillTimer.visibility = View.GONE
                false
            }
            TimerStatus.PAUSED -> {
                binding.pillTimer.visibility = View.VISIBLE
                binding.tvActiveTimer.text = TimeFormatters.formatDuration(state.remainingMsWhenPaused)
                false
            }
            TimerStatus.RUNNING -> {
                val remaining = state.currentRemainingMs(SystemClock.elapsedRealtime())
                if (remaining <= 0L) {
                    binding.pillTimer.visibility = View.GONE
                    false
                } else {
                    binding.pillTimer.visibility = View.VISIBLE
                    // Minutes:seconds (plus hours when long), unless the user opted out or the
                    // phone is too hot to keep redrawing every second.
                    binding.tvActiveTimer.text = if (!prefs.timerShowSecondsAod || isThermalThrottled) {
                        TimeFormatters.formatDurationCoarse(remaining)
                    } else {
                        TimeFormatters.formatDuration(remaining)
                    }
                    true
                }
            }
        }
    }

    private fun applyBurnInShift() {
        val container = binding.burnInContainer
        val parent = binding.rootContainer
        val night = isNightModeActive()
        if (parent.width == 0 || container.width == 0) {
            container.post {
                BurnInShifter.apply(container, parent, minuteTickCounter, prefs, isNightModeActive())
            }
            return
        }
        BurnInShifter.apply(container, parent, minuteTickCounter, prefs, night)
    }

    companion object {
        private const val NAV_AUTO_HIDE_MS = 5_000L
        private const val THERMAL_THROTTLE_C = 42f
        private const val THERMAL_RELEASE_C = 39f
        private const val THERMAL_BRIGHTNESS_CAP = 5
    }
}
