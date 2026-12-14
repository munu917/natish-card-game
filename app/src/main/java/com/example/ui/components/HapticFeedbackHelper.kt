package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Safe haptic feedback helper for card selection, trick wins, and illegal card play attempts.
 * Checks hardware availability and handles devices without vibration support gracefully.
 */
object HapticFeedbackHelper {

    private const val CARD_TAP_DURATION_MS = 14L
    private const val CARD_TAP_AMPLITUDE = 42
    private const val TRICK_WIN_DURATION_MS = 28L
    private const val TRICK_WIN_AMPLITUDE = 76
    private const val ILLEGAL_MOVE_DURATION_MS = 45L
    private const val ILLEGAL_MOVE_AMPLITUDE = 90

    internal fun shouldVibrate(hasVibrator: Boolean): Boolean = hasVibrator

    fun triggerCardTapHaptic(context: Context) {
        triggerOneShot(context, CARD_TAP_DURATION_MS, CARD_TAP_AMPLITUDE)
    }

    fun triggerTrickWinHaptic(context: Context) {
        triggerOneShot(context, TRICK_WIN_DURATION_MS, TRICK_WIN_AMPLITUDE)
    }

    fun triggerIllegalMoveVibration(context: Context) {
        triggerOneShot(context, ILLEGAL_MOVE_DURATION_MS, ILLEGAL_MOVE_AMPLITUDE)
    }

    private fun triggerOneShot(context: Context, durationMs: Long, targetAmplitude: Int) {
        try {
            val vibrator = resolveVibrator(context) ?: return
            if (!shouldVibrate(vibrator.hasVibrator())) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amplitude = if (vibrator.hasAmplitudeControl()) {
                    targetAmplitude
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                vibrator.vibrate(
                    VibrationEffect.createOneShot(durationMs, amplitude)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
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
