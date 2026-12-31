package com.deskwatch.app.core

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import com.deskwatch.app.data.Prefs

/**
 * Lets every screen rotate with the phone the same way the clock does, instead of sitting in
 * whichever orientation the system rotation lock happens to be in.
 *
 * Rotation is decided by [OrientationSensor] (accelerometer + hysteresis), so it works with the
 * system rotation lock on, and it never flap-flops between orientations. The decided rotation is
 * persisted through [Prefs.lastSensorRotation], which also means the next screen opens in the
 * orientation the previous one was showing instead of snapping back.
 */
class RotationFollower(private val activity: Activity) {

    private val prefs = Prefs(activity)
    private var sensor: OrientationSensor? = null

    /** Call before `setContentView` so the very first frame is already the right way round. */
    fun applyInitialOrientation() {
        val desired = initialRequestedOrientation(
            sensorMode = prefs.usesSensorOrientation(),
            platformOrientation = prefs.resolvedOrientation(),
            hasAccelerometer = hasAccelerometer(),
            lastSensorRotation = prefs.lastSensorRotation,
            landscapeOnly = prefs.orientationLock == Prefs.ORIENT_SENSOR_LANDSCAPE,
            displayRotation = displayRotation()
        )
        if (activity.requestedOrientation != desired) {
            activity.requestedOrientation = desired
        }
    }

    /** Call from `onResume`: from here the screen follows the device. */
    fun start() {
        applyInitialOrientation()
        if (!prefs.usesSensorOrientation() || sensor != null) return
        val follower = OrientationSensor(
            context = activity,
            landscapeOnly = prefs.orientationLock == Prefs.ORIENT_SENSOR_LANDSCAPE
        ) { rotation ->
            prefs.lastSensorRotation = rotation
            val screenOrientation = OrientationSensor.screenOrientationFor(rotation)
            if (activity.requestedOrientation != screenOrientation) {
                activity.requestedOrientation = screenOrientation
            }
        }
        if (follower.isAvailable) {
            val stored = prefs.lastSensorRotation
            follower.start(if (stored >= 0) stored else displayRotation())
            sensor = follower
        }
    }

    /** Call from `onPause`: stop listening without forcing anything back to portrait. */
    fun stop() {
        sensor?.stop()
        sensor = null
    }

    private fun hasAccelerometer(): Boolean {
        val manager = activity.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        return manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
    }

    @Suppress("DEPRECATION")
    private fun displayRotation(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display?.rotation ?: Surface.ROTATION_0
        } else {
            activity.windowManager.defaultDisplay.rotation
        }
    }

    companion object {
        /**
         * Pure decision, kept free of framework state so it can be unit tested. Mirrors the
         * clock's own rule so a child screen opens exactly as the clock is laid out.
         */
        fun initialRequestedOrientation(
            sensorMode: Boolean,
            platformOrientation: Int,
            hasAccelerometer: Boolean,
            lastSensorRotation: Int,
            landscapeOnly: Boolean,
            displayRotation: Int
        ): Int = when {
            // Fixed orientation somewhere in settings: match it.
            !sensorMode || !hasAccelerometer -> platformOrientation
            lastSensorRotation >= 0 -> OrientationSensor.screenOrientationFor(lastSensorRotation)
            landscapeOnly -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            // No decision recorded yet: adopt whatever the display is showing right now.
            else -> OrientationSensor.screenOrientationFor(displayRotation)
        }
    }
}
