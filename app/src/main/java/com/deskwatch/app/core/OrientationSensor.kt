package com.deskwatch.app.core

import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Surface
import kotlin.math.abs

/**
 * Rotates the clock with the phone's physical orientation **even when the system rotation lock
 * is on**, which `SCREEN_ORIENTATION_SENSOR*` cannot be relied on to do across OEM ROMs.
 *
 * Stability matters more than responsiveness for a desk clock, so this is deliberately slow:
 * a reading must be unambiguous (30° away from the diagonal, not lying flat), identical for
 * [SETTLE_MS], and arrive at least [COOLDOWN_MS] after the previous change. The decided rotation
 * is handed back through [onRotation] so the caller can persist it and survive recreation.
 */
class OrientationSensor(
    context: Context,
    private val landscapeOnly: Boolean,
    private val onRotation: (Int) -> Unit
) : SensorEventListener {

    private val sensorManager = context.applicationContext
        .getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var running = false
    private var currentRotation = Surface.ROTATION_0
    private var candidateRotation = ROTATION_UNKNOWN
    private var candidateSinceMs = 0L
    private var lastAppliedMs = 0L

    val isAvailable: Boolean get() = accelerometer != null

    fun start(initialRotation: Int = Surface.ROTATION_0) {
        if (running) return
        val sensor = accelerometer ?: return
        currentRotation = if (initialRotation == ROTATION_UNKNOWN) {
            Surface.ROTATION_0
        } else {
            initialRotation
        }
        candidateRotation = ROTATION_UNKNOWN
        running = true
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun stop() {
        if (!running) return
        running = false
        candidateRotation = ROTATION_UNKNOWN
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!running || event.values.size < 3) return
        val rotation = rotationFor(
            event.values[0],
            event.values[1],
            event.values[2],
            currentRotation
        )
        if (rotation == ROTATION_UNKNOWN) {
            // Lying (nearly) flat on a desk or tilted near a diagonal: keep what we have.
            candidateRotation = ROTATION_UNKNOWN
            return
        }

        val resolved = if (landscapeOnly && !isLandscape(rotation)) {
            if (rotation == Surface.ROTATION_180) Surface.ROTATION_270 else Surface.ROTATION_90
        } else {
            rotation
        }
        if (resolved == currentRotation) {
            candidateRotation = ROTATION_UNKNOWN
            return
        }

        val now = SystemClock.elapsedRealtime()
        // Ignore the shake that follows a rotation change (the user is still moving the phone).
        if (now - lastAppliedMs < COOLDOWN_MS) return

        if (resolved != candidateRotation) {
            candidateRotation = resolved
            candidateSinceMs = now
            return
        }
        if (now - candidateSinceMs >= SETTLE_MS) {
            currentRotation = resolved
            lastAppliedMs = now
            candidateRotation = ROTATION_UNKNOWN
            onRotation(resolved)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        /** No usable rotation: the phone is flat, or tilted too close to a diagonal. */
        const val ROTATION_UNKNOWN = -1

        private const val SETTLE_MS = 1_000L
        private const val COOLDOWN_MS = 1_500L

        /** Below this the phone is too close to lying flat to tell which side is up. */
        private const val FLAT_RATIO = 0.8f

        /** Tilt needed to leave portrait, and to come back to it, in degrees from vertical. */
        private const val PORTRAIT_TO_LANDSCAPE_DEGREES = 55f
        private const val LANDSCAPE_TO_PORTRAIT_DEGREES = 35f

        /** Similar margins before accepting the mirrored side, so edges never flip-flop. */
        private const val LANDSCAPE_SIDE_FLIP_DEGREES = 65f
        private const val PORTRAIT_SIDE_FLIP_DEGREES = 25f

        /**
         * Physical rotation from the accelerometer axes, matching the framework's own
         * `OrientationEventListener` math: it reports degrees as `90 - atan2(-y, x)` and the
         * display rotation runs opposite the sensor, so x > 0 is [Surface.ROTATION_90].
         *
         * @param currentRotation the rotation currently shown, used for hysteresis: leaving
         *   portrait needs [PORTRAIT_TO_LANDSCAPE_DEGREES] of tilt but returning needs only
         *   [LANDSCAPE_TO_PORTRAIT_DEGREES], so a phone parked near the diagonal never
         *   oscillates between the two.
         * @return a [Surface] rotation, or [ROTATION_UNKNOWN] when the phone is lying flat.
         */
        fun rotationFor(
            accelX: Float,
            accelY: Float,
            accelZ: Float,
            currentRotation: Int = ROTATION_UNKNOWN
        ): Int {
            val magnitude = kotlin.math.sqrt(
                accelX * accelX + accelY * accelY + accelZ * accelZ
            )
            if (magnitude <= 0f) return ROTATION_UNKNOWN
            if (abs(accelZ) / magnitude > FLAT_RATIO) return ROTATION_UNKNOWN

            // 0° = portrait upright, 90° = on its side
            val tiltDegrees = Math.toDegrees(
                kotlin.math.atan2(abs(accelX), abs(accelY)).toDouble()
            ).toFloat()
            val currentlyLandscape = isLandscape(currentRotation)
            val landscapeNow = when {
                currentRotation == ROTATION_UNKNOWN -> tiltDegrees > 45f
                currentlyLandscape -> tiltDegrees > LANDSCAPE_TO_PORTRAIT_DEGREES
                else -> tiltDegrees > PORTRAIT_TO_LANDSCAPE_DEGREES
            }

            if (!landscapeNow) {
                val side = if (accelY >= 0f) Surface.ROTATION_0 else Surface.ROTATION_180
                val portraitSideFlip = currentRotation == Surface.ROTATION_0 &&
                    side == Surface.ROTATION_180 ||
                    currentRotation == Surface.ROTATION_180 && side == Surface.ROTATION_0
                if (portraitSideFlip && tiltDegrees > PORTRAIT_SIDE_FLIP_DEGREES) {
                    return currentRotation
                }
                return side
            }

            val side = if (accelX > 0f) Surface.ROTATION_90 else Surface.ROTATION_270
            val landscapeSideFlip = isLandscape(currentRotation) && side != currentRotation
            if (landscapeSideFlip && tiltDegrees < LANDSCAPE_SIDE_FLIP_DEGREES) {
                return currentRotation
            }
            return side
        }

        fun isLandscape(rotation: Int): Boolean =
            rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270

        fun screenOrientationFor(rotation: Int): Int = when (rotation) {
            Surface.ROTATION_90 -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            Surface.ROTATION_180 -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT
            Surface.ROTATION_270 -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
}
