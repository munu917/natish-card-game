package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.util.Log
import com.example.R
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

enum class GameSoundEffect {
    CARD_SELECT,
    CARD_PLAY,
    TRICK_WIN,
    TRICK_LOSE,
    MATCH_WIN,
    MATCH_LOSE,
    TRUMP_REVEAL,
    ILLEGAL_MOVE
}

/**
 * Manages relaxing looping background music (via gapless AudioTrack streaming)
 * and low-latency gameplay sound effects (via SoundPool) with independent controls
 * and safe lifecycle resource cleanup.
 */
class GameAudioManager(context: Context) {

    private val appContext = context.applicationContext

    private val released = AtomicBoolean(false)
    private val settingsRef = AtomicReference(AudioSettings())
    private val gameplayActive = AtomicBoolean(false)
    private val lifecyclePaused = AtomicBoolean(false)

    // SoundPool SFX
    private val soundPool: SoundPool
    private val sfxSampleIds = ConcurrentHashMap<GameSoundEffect, Int>()
    private val loadedSampleIds = ConcurrentHashMap.newKeySet<Int>()

    // Looping BGM thread & track
    private val bgmLock = Any()
    private var bgmThread: Thread? = null
    private val bgmRunning = AtomicBoolean(false)
    @Volatile
    private var activeBgmTrack: AudioTrack? = null
    @Volatile
    private var cachedBgmData: WavPcmData? = null

    private val lastIllegalMoveSoundMs = AtomicLong(0L)

    init {
        val sfxAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(sfxAttributes)
            .build()

        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedSampleIds.add(sampleId)
            }
        }

        preloadSfx()
    }

    private fun preloadSfx() {
        val rawMap = mapOf(
            GameSoundEffect.CARD_SELECT to R.raw.sfx_card_select,
            GameSoundEffect.CARD_PLAY to R.raw.sfx_card_play,
            GameSoundEffect.TRICK_WIN to R.raw.sfx_trick_win,
            GameSoundEffect.TRICK_LOSE to R.raw.sfx_trick_lose,
            GameSoundEffect.MATCH_WIN to R.raw.sfx_match_win,
            GameSoundEffect.MATCH_LOSE to R.raw.sfx_match_lose,
            GameSoundEffect.TRUMP_REVEAL to R.raw.sfx_trump_reveal,
            GameSoundEffect.ILLEGAL_MOVE to R.raw.sfx_illegal_move
        )
        rawMap.forEach { (effect, resId) ->
            try {
                val id = soundPool.load(appContext, resId, 1)
                if (id > 0) {
                    sfxSampleIds[effect] = id
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to preload SFX $effect", t)
            }
        }
    }

    fun updateSettings(settings: AudioSettings) {
        if (released.get()) return
        settingsRef.set(settings)
        syncMusicPlaybackState()
        val track = activeBgmTrack
        if (track != null) {
            try {
                val vol = if (settings.musicEnabled) settings.musicVolume.coerceIn(0f, 1f) else 0f
                track.setVolume(vol)
            } catch (_: Throwable) {
            }
        }
    }

    fun setGameplayActive(active: Boolean) {
        if (released.get()) return
        gameplayActive.set(active)
        syncMusicPlaybackState()
    }

    fun setLifecyclePaused(paused: Boolean) {
        if (released.get()) return
        lifecyclePaused.set(paused)
        syncMusicPlaybackState()
    }

    fun playSfx(effect: GameSoundEffect) {
        if (effect == GameSoundEffect.ILLEGAL_MOVE) {
            playIllegalMoveError()
            return
        }
        if (released.get()) return
        val settings = settingsRef.get()
        if (!settings.sfxEnabled || settings.sfxVolume <= 0.005f) return

        val sampleId = sfxSampleIds[effect] ?: return
        if (sampleId !in loadedSampleIds) return
        val gainMultiplier = when (effect) {
            GameSoundEffect.CARD_SELECT -> 0.42f
            GameSoundEffect.CARD_PLAY -> 0.65f
            GameSoundEffect.TRICK_WIN -> 0.72f
            GameSoundEffect.TRICK_LOSE -> 0.50f
            GameSoundEffect.TRUMP_REVEAL -> 0.78f
            GameSoundEffect.MATCH_WIN -> 0.80f
            GameSoundEffect.MATCH_LOSE -> 0.60f
            GameSoundEffect.ILLEGAL_MOVE -> ILLEGAL_MOVE_VOLUME
        }
        val playVolume = (settings.sfxVolume.coerceIn(0f, 1f) * gainMultiplier).coerceIn(0f, 1f)
        if (playVolume <= 0.005f) return
        try {
            soundPool.play(sampleId, playVolume, playVolume, 1, 0, 1.0f)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to play SFX $effect", t)
        }
    }

    fun playIllegalMoveError() {
        if (released.get()) return
        val settings = settingsRef.get()
        if (!settings.illegalMoveSoundEnabled) return

        val nowMs = System.nanoTime() / 1_000_000L
        if (!IllegalMoveFeedbackGate.tryAcquire(lastIllegalMoveSoundMs, nowMs, ILLEGAL_MOVE_COOLDOWN_MS)) {
            return
        }

        val sampleId = sfxSampleIds[GameSoundEffect.ILLEGAL_MOVE] ?: return
        if (sampleId !in loadedSampleIds) return
        try {
            soundPool.play(sampleId, ILLEGAL_MOVE_VOLUME, ILLEGAL_MOVE_VOLUME, 1, 0, 1.0f)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to play illegal move SFX", t)
        }
    }

    private fun shouldPlayMusic(): Boolean {
        val settings = settingsRef.get()
        return !released.get() &&
            gameplayActive.get() &&
            !lifecyclePaused.get() &&
            settings.musicEnabled &&
            settings.musicVolume > 0.005f
    }

    private fun syncMusicPlaybackState() {
        if (shouldPlayMusic()) {
            startMusicIfNeeded()
        } else {
            stopMusicLoop()
        }
    }

    private fun startMusicIfNeeded() {
        synchronized(bgmLock) {
            if (released.get() || bgmRunning.get()) return
            bgmRunning.set(true)
            bgmThread = thread(
                start = true,
                isDaemon = true,
                name = "CourtPieceBgmLoop"
            ) {
                var track: AudioTrack? = null
                try {
                    val wav = cachedBgmData ?: loadBgmWav().also { cachedBgmData = it }
                    if (wav == null || wav.samples.isEmpty() || !bgmRunning.get()) {
                        return@thread
                    }

                    val minBuf = AudioTrack.getMinBufferSize(
                        wav.sampleRateHz,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    ).coerceAtLeast(CHUNK_SAMPLES * 8 * 2)

                    track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(wav.sampleRateHz)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(minBuf)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()

                    activeBgmTrack = track
                    val initialSettings = settingsRef.get()
                    val initialVol = if (initialSettings.musicEnabled) initialSettings.musicVolume.coerceIn(0f, 1f) else 0f
                    track.setVolume(initialVol)
                    track.play()

                    val chunk = ShortArray(CHUNK_SAMPLES)
                    var cursor = 0
                    val samples = wav.samples
                    val total = samples.size

                    while (bgmRunning.get() && !released.get()) {
                        var written = 0
                        while (written < CHUNK_SAMPLES) {
                            val remainingInChunk = CHUNK_SAMPLES - written
                            val remainingInWav = total - cursor
                            val toCopy = minOf(remainingInChunk, remainingInWav)
                            System.arraycopy(samples, cursor, chunk, written, toCopy)
                            cursor += toCopy
                            if (cursor >= total) cursor = 0
                            written += toCopy
                        }
                        val result = track.write(chunk, 0, CHUNK_SAMPLES)
                        if (result < 0) {
                            break
                        }
                    }
                } catch (t: Throwable) {
                    Log.w(TAG, "BGM playback stopped", t)
                } finally {
                    activeBgmTrack = null
                    bgmRunning.set(false)
                    try {
                        track?.pause()
                        track?.flush()
                        track?.release()
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    private fun stopMusicLoop() {
        synchronized(bgmLock) {
            bgmRunning.set(false)
            try {
                activeBgmTrack?.pause()
            } catch (_: Throwable) {
            }
            val t = bgmThread
            bgmThread = null
            if (t != null && t !== Thread.currentThread()) {
                try {
                    t.join(250L)
                } catch (_: InterruptedException) {
                }
            }
        }
    }

    private fun loadBgmWav(): WavPcmData? {
        return try {
            appContext.resources.openRawResource(R.raw.bgm_court_lounge).use { stream ->
                parseWavPcm16Mono(stream)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load BGM wav resource", t)
            null
        }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        gameplayActive.set(false)
        stopMusicLoop()
        cachedBgmData = null
        loadedSampleIds.clear()
        sfxSampleIds.clear()
        try {
            soundPool.release()
        } catch (_: Throwable) {
        }
    }

    private data class WavPcmData(
        val sampleRateHz: Int,
        val samples: ShortArray
    )

    private fun parseWavPcm16Mono(input: InputStream): WavPcmData? {
        val bytes = input.readBytes()
        if (bytes.size < 44) return null
        if (String(bytes, 0, 4, Charsets.US_ASCII) != "RIFF") return null
        if (String(bytes, 8, 4, Charsets.US_ASCII) != "WAVE") return null

        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12
        var sampleRate = 22050
        var dataOffset = -1
        var dataSize = 0

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buffer.getInt(offset + 4)
            val payloadStart = offset + 8
            if (chunkSize < 0 || payloadStart + chunkSize > bytes.size) break

            if (chunkId == "fmt " && chunkSize >= 16) {
                sampleRate = buffer.getInt(payloadStart + 4)
            } else if (chunkId == "data") {
                dataOffset = payloadStart
                dataSize = chunkSize
                break
            }
            offset = payloadStart + chunkSize + (chunkSize and 1)
        }

        if (dataOffset < 0 || dataSize < 2) return null
        val sampleCount = dataSize / 2
        val shorts = ShortArray(sampleCount)
        buffer.position(dataOffset)
        buffer.asShortBuffer().get(shorts)
        return WavPcmData(sampleRateHz = sampleRate, samples = shorts)
    }

    companion object {
        private const val TAG = "GameAudioManager"
        private const val CHUNK_SAMPLES = 1024
        internal const val ILLEGAL_MOVE_VOLUME = 0.25f
        internal const val ILLEGAL_MOVE_COOLDOWN_MS = 260L
    }
}

internal object IllegalMoveFeedbackGate {
    fun tryAcquire(lastTriggerMs: AtomicLong, nowMs: Long, cooldownMs: Long): Boolean {
        while (true) {
            val prev = lastTriggerMs.get()
            if (prev != 0L && (nowMs - prev) < cooldownMs) {
                return false
            }
            if (lastTriggerMs.compareAndSet(prev, nowMs)) {
                return true
            }
        }
    }
}
