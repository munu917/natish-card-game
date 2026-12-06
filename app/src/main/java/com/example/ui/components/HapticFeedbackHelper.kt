package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Safe haptic feedback helper for illegal card play attempts.
 * Checks hardware availability and handles devices without vibration support gracefully.
 */
object HapticFeedbackHelper {

    private const val ILLEGAL_MOVE_DURATION_MS = 45L
    private const val ILLEGAL_MOVE_AMPLITUDE = 90

    internal fun shouldVibrate(hasVibrator: Boolean): Boolean = hasVibrator

    fun triggerIllegalMoveVibration(context: Context) {
        try {
            val vibrator = resolveVibrator(context) ?: return
            if (!shouldVibrate(vibrator.hasVibrator())) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amplitude = if (vibrator.hasAmplitudeControl()) {
                    ILLEGAL_MOVE_AMPLITUDE
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                vibrator.vibrate(
                    VibrationEffect.createOneShot(ILLEGAL_MOVE_DURATION_MS, amplitude)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ILLEGAL_MOVE_DURATION_MS)
            }
        } catch (_: Throwable) {
            // Gracefully ignore on devices or profiles restricting vibration
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
