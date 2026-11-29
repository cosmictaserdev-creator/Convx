/**
 * Convx Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.convx.music.playback.haptics

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.abs

/**
 * A swipe's haptics that build up toward its commit point.
 *
 * Soft ticks grow stronger at each step; crossing the commit point gives one strong, sharp pulse.
 * Pulses follow the system's touch feedback setting.
 */
class SwipeProgressHaptic(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private val passed = BooleanArray(STEPS.size)
    private var committed = false
    private var lastTick = 0L

    /** Reports the swipe's travel as a share of its commit distance; 1 or more commits on release. */
    fun update(progress: Float) {
        val value = abs(progress)
        if (committed && value < 1f - HYSTERESIS) committed = false
        for (i in STEPS.indices) {
            if (passed[i] && value < STEPS[i] - HYSTERESIS) passed[i] = false
        }
        if (value >= 1f) {
            passed.fill(true)
            if (committed) return
            committed = true
            lastTick = SystemClock.uptimeMillis()
            pulse(1f, 0.9f)
            return
        }
        var reached = -1
        for (i in STEPS.indices) {
            if (!passed[i] && value >= STEPS[i]) {
                passed[i] = true
                reached = i
            }
        }
        if (reached < 0) return
        val now = SystemClock.uptimeMillis()
        if (lastTick != 0L && now - lastTick < MIN_INTERVAL_MS) return
        lastTick = now
        val step = STEPS[reached]
        pulse(0.2f + 0.3f * step, 0.2f + 0.2f * step)
    }

    /** Ends the swipe: the next one starts with every step armed. */
    fun reset() {
        passed.fill(false)
        committed = false
        lastTick = 0L
    }

    private fun pulse(intensity: Float, sharpness: Float) {
        val motor = vibrator ?: return
        if (Build.VERSION.SDK_INT < 26 || !motor.hasVibrator() || intensity <= 0f) return
        runCatching {
            val effect = composed(motor, intensity, sharpness)
                ?: if (motor.hasAmplitudeControl()) {
                    VibrationEffect.createOneShot(
                        (20 + 20 * (1 - sharpness)).toLong(),
                        (MIN_AMPLITUDE + (255 - MIN_AMPLITUDE) * intensity).toInt().coerceIn(MIN_AMPLITUDE, 255),
                    )
                } else if (intensity >= 0.35f) {
                    VibrationEffect.createOneShot((25 + 25 * intensity).toLong(), VibrationEffect.DEFAULT_AMPLITUDE)
                } else {
                    return
                }
            if (Build.VERSION.SDK_INT >= 33) {
                motor.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                @Suppress("DEPRECATION")
                motor.vibrate(
                    effect,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            }
        }
    }

    private fun composed(motor: Vibrator, intensity: Float, sharpness: Float): VibrationEffect? {
        if (Build.VERSION.SDK_INT < 31) return null
        val primitive = if (sharpness < 0.5f) {
            VibrationEffect.Composition.PRIMITIVE_THUD
        } else {
            VibrationEffect.Composition.PRIMITIVE_CLICK
        }
        if (!motor.areAllPrimitivesSupported(primitive)) return null
        return VibrationEffect.startComposition().addPrimitive(primitive, intensity).compose()
    }

    private companion object {
        val STEPS = floatArrayOf(0.3f, 0.55f, 0.8f)
        const val MIN_INTERVAL_MS = 70L
        const val HYSTERESIS = 0.1f
        const val MIN_AMPLITUDE = 70
    }
}
