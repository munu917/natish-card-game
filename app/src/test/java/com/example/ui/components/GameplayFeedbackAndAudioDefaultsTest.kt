package com.example.ui.components

import com.example.audio.AudioSettings
import com.example.audio.GameAudioManager
import com.example.audio.IllegalMoveFeedbackGate
import java.util.concurrent.atomic.AtomicLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameplayFeedbackAndAudioDefaultsTest {

    @Test
    fun hapticFeedbackOnlyTriggersWhenVibratorIsSupported() {
        assertTrue(HapticFeedbackHelper.shouldVibrate(hasVibrator = true))
        assertFalse(HapticFeedbackHelper.shouldVibrate(hasVibrator = false))
    }

    @Test
    fun audioSettingsEnableLowVolumeIllegalMoveToneAndKeepNormalCardSfxMuted() {
        val defaults = AudioSettings()
        assertTrue(defaults.illegalMoveSoundEnabled)
        assertTrue(defaults.musicEnabled)
        assertFalse(defaults.sfxEnabled)
        assertEquals(0f, defaults.sfxVolume, 0.0001f)
        assertTrue(GameAudioManager.ILLEGAL_MOVE_VOLUME in 0.05f..0.35f)
    }

    @Test
    fun illegalMoveGatePreventsRepeatedSoundsWithinSingleGestureCooldown() {
        val lastTriggerMs = AtomicLong(0L)
        val cooldownMs = GameAudioManager.ILLEGAL_MOVE_COOLDOWN_MS

        assertTrue(IllegalMoveFeedbackGate.tryAcquire(lastTriggerMs, nowMs = 1_000L, cooldownMs = cooldownMs))
        assertFalse(IllegalMoveFeedbackGate.tryAcquire(lastTriggerMs, nowMs = 1_050L, cooldownMs = cooldownMs))
        assertFalse(IllegalMoveFeedbackGate.tryAcquire(lastTriggerMs, nowMs = 1_000L + cooldownMs - 1L, cooldownMs = cooldownMs))
        assertTrue(IllegalMoveFeedbackGate.tryAcquire(lastTriggerMs, nowMs = 1_000L + cooldownMs, cooldownMs = cooldownMs))
    }
}
