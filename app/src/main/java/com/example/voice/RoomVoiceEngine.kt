package com.example.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.model.VoiceFrame
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * Full-duplex voice engine supporting simultaneous capture + multi-speaker mixing playback.
 * Uses Android voice communication routing (AEC, NS, AGC) and 8 kHz G.711 mu-law packets.
 */
class RoomVoiceEngine(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val capturing = AtomicBoolean(false)
    private val playbackRunning = AtomicBoolean(false)
    private val speakerMuted = AtomicBoolean(false)
    private val seqCounter = AtomicLong(0L)

    private var captureThread: Thread? = null
    private var playbackThread: Thread? = null

    private val speakerQueues = ConcurrentHashMap<String, ArrayDeque<Short>>()
    private val lastPlayedSeqByUid = ConcurrentHashMap<String, Long>()
    private val mutedPeers = ConcurrentHashMap.newKeySet<String>()

    private var previousAudioMode: Int? = null
    private var previousSpeakerphoneOn: Boolean? = null

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun setSpeakerMuted(muted: Boolean) {
        speakerMuted.set(muted)
        if (muted) {
            speakerQueues.values.forEach { q -> synchronized(q) { q.clear() } }
        }
    }

    fun setMutedPeers(uids: Set<String>) {
        mutedPeers.clear()
        mutedPeers.addAll(uids)
        uids.forEach { uid ->
            speakerQueues[uid]?.let { q -> synchronized(q) { q.clear() } }
        }
    }

    fun startPlaybackIfNeeded() {
        if (!playbackRunning.compareAndSet(false, true)) return
        configureCommunicationAudioMode()

        playbackThread = thread(
            start = true,
            isDaemon = true,
            name = "CourtPieceVoicePlayback"
        ) {
            var track: AudioTrack? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    AudioCodec.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(AudioCodec.CHUNK_SAMPLES * 8 * 2)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(AudioCodec.SAMPLE_RATE_HZ)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()
                val mixBuffer = ShortArray(AudioCodec.CHUNK_SAMPLES)
                val tempAccum = IntArray(AudioCodec.CHUNK_SAMPLES)

                while (playbackRunning.get()) {
                    if (speakerMuted.get()) {
                        Thread.sleep(40L)
                        continue
                    }

                    tempAccum.fill(0)
                    var anyActiveSamples = false

                    val iterator = speakerQueues.entries.iterator()
                    while (iterator.hasNext()) {
                        val (uid, queue) = iterator.next()
                        if (uid in mutedPeers) continue
                        synchronized(queue) {
                            if (queue.isNotEmpty()) {
                                anyActiveSamples = true
                                var idx = 0
                                while (idx < AudioCodec.CHUNK_SAMPLES && queue.isNotEmpty()) {
                                    tempAccum[idx] += queue.removeFirst().toInt()
                                    idx++
                                }
                            }
                        }
                    }

                    if (anyActiveSamples) {
                        for (i in 0 until AudioCodec.CHUNK_SAMPLES) {
                            mixBuffer[i] = tempAccum[i].coerceIn(
                                Short.MIN_VALUE.toInt(),
                                Short.MAX_VALUE.toInt()
                            ).toShort()
                        }
                        track.write(mixBuffer, 0, mixBuffer.size, AudioTrack.WRITE_BLOCKING)
                    } else {
                        Thread.sleep(20L)
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Voice playback loop stopped: ${t.message}")
            } finally {
                try {
                    track?.pause()
                    track?.flush()
                    track?.release()
                } catch (_: Throwable) {
                }
                playbackRunning.set(false)
            }
        }
    }

    fun enqueueRemoteFrames(speakerUid: String, frames: List<VoiceFrame>) {
        if (speakerMuted.get() || speakerUid in mutedPeers || frames.isEmpty()) return

        val lastSeq = lastPlayedSeqByUid[speakerUid] ?: 0L
        val orderedNew = frames
            .filter { it.seq > lastSeq && it.data.isNotBlank() }
            .sortedBy { it.seq }
        if (orderedNew.isEmpty()) return

        val queue = speakerQueues.getOrPut(speakerUid) { ArrayDeque(MAX_SPEAKER_QUEUE_SAMPLES) }
        var newestSeq = lastSeq
        orderedNew.forEach { frame ->
            val raw = AudioCodec.fromBase64(frame.data)
            if (raw.isNotEmpty()) {
                val pcm = AudioCodec.decodeMuLaw(raw)
                synchronized(queue) {
                    while (queue.size + pcm.size > MAX_SPEAKER_QUEUE_SAMPLES && queue.isNotEmpty()) {
                        queue.removeFirst()
                    }
                    for (sample in pcm) {
                        queue.addLast(sample)
                    }
                }
            }
            if (frame.seq > newestSeq) newestSeq = frame.seq
        }
        lastPlayedSeqByUid[speakerUid] = newestSeq
    }

    fun clearSpeakerState(speakerUid: String) {
        speakerQueues.remove(speakerUid)
        lastPlayedSeqByUid.remove(speakerUid)
    }

    fun startCapture(
        onLevelUpdate: (speaking: Boolean, audioLevel: Double) -> Unit,
        onPacketReady: (seq: Long, base64Data: String, audioLevel: Double, speaking: Boolean) -> Unit,
        onCaptureError: (String) -> Unit
    ) {
        if (!hasMicPermission()) {
            onCaptureError("Microphone permission is required to talk.")
            return
        }
        if (!capturing.compareAndSet(false, true)) return
        configureCommunicationAudioMode()

        captureThread = thread(
            start = true,
            isDaemon = true,
            name = "CourtPieceVoiceCapture"
        ) {
            var recorder: AudioRecord? = null
            var aec: AcousticEchoCanceler? = null
            var ns: NoiseSuppressor? = null
            var agc: AutomaticGainControl? = null

            try {
                val minBuf = AudioRecord.getMinBufferSize(
                    AudioCodec.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(AudioCodec.CHUNK_SAMPLES * 8 * 2)

                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    AudioCodec.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )

                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    onCaptureError("Unable to initialize device microphone.")
                    return@thread
                }

                val sessionId = recorder.audioSessionId
                if (AcousticEchoCanceler.isAvailable()) {
                    aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                }
                if (NoiseSuppressor.isAvailable()) {
                    ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                }
                if (AutomaticGainControl.isAvailable()) {
                    agc = AutomaticGainControl.create(sessionId)?.apply { enabled = true }
                }

                recorder.startRecording()

                val chunkBuf = ShortArray(AudioCodec.CHUNK_SAMPLES)
                val packetSamples = ShortArray(AudioCodec.CHUNK_SAMPLES * AudioCodec.PACKET_CHUNKS)
                var packetCursor = 0
                var packetPeakRms = 0.0
                var hangoverPackets = 0
                var wasSpeaking = false

                while (capturing.get()) {
                    val readCount = recorder.read(chunkBuf, 0, chunkBuf.size)
                    if (readCount <= 0) continue

                    val rms = AudioCodec.computeNormalizedRms(chunkBuf, readCount)
                    if (rms > packetPeakRms) packetPeakRms = rms
                    val chunkSpeech = AudioCodec.isSpeechActive(rms)
                    onLevelUpdate(chunkSpeech || hangoverPackets > 0, (rms * 4.5).coerceIn(0.0, 1.0))

                    val copyLen = minOf(readCount, packetSamples.size - packetCursor)
                    System.arraycopy(chunkBuf, 0, packetSamples, packetCursor, copyLen)
                    packetCursor += copyLen

                    if (packetCursor >= packetSamples.size) {
                        val activeSpeech = AudioCodec.isSpeechActive(packetPeakRms)
                        if (activeSpeech) {
                            hangoverPackets = HANGOVER_PACKETS_COUNT
                        } else if (hangoverPackets > 0) {
                            hangoverPackets--
                        }

                        val shouldTransmit = activeSpeech || hangoverPackets > 0
                        if (shouldTransmit) {
                            val seq = seqCounter.incrementAndGet()
                            val encoded = AudioCodec.toBase64(
                                AudioCodec.encodeMuLaw(packetSamples, packetCursor)
                            )
                            val uiLevel = (packetPeakRms * 4.5).coerceIn(0.0, 1.0)
                            onPacketReady(seq, encoded, uiLevel, true)
                            wasSpeaking = true
                        } else if (wasSpeaking) {
                            val seq = seqCounter.incrementAndGet()
                            onPacketReady(seq, "", 0.0, false)
                            wasSpeaking = false
                        }

                        packetCursor = 0
                        packetPeakRms = 0.0
                    }
                }
            } catch (sec: SecurityException) {
                Log.w(TAG, "Mic permission revoked: ${sec.message}")
                onCaptureError("Microphone permission was denied.")
            } catch (t: Throwable) {
                Log.w(TAG, "Voice capture stopped: ${t.message}")
                if (capturing.get()) {
                    onCaptureError("Microphone audio unavailable on this device.")
                }
            } finally {
                capturing.set(false)
                try {
                    aec?.release()
                    ns?.release()
                    agc?.release()
                    recorder?.stop()
                    recorder?.release()
                } catch (_: Throwable) {
                }
                onLevelUpdate(false, 0.0)
            }
        }
    }

    fun stopCapture() {
        capturing.set(false)
        captureThread?.interrupt()
        captureThread = null
    }

    fun release() {
        stopCapture()
        playbackRunning.set(false)
        playbackThread?.interrupt()
        playbackThread = null
        speakerQueues.clear()
        lastPlayedSeqByUid.clear()
        restoreAudioMode()
    }

    private fun configureCommunicationAudioMode() {
        val am = audioManager ?: return
        try {
            if (previousAudioMode == null) {
                previousAudioMode = am.mode
                previousSpeakerphoneOn = am.isSpeakerphoneOn
            }
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.isSpeakerphoneOn = true
        } catch (_: Throwable) {
        }
    }

    private fun restoreAudioMode() {
        val am = audioManager ?: return
        try {
            previousAudioMode?.let { am.mode = it }
            previousSpeakerphoneOn?.let { am.isSpeakerphoneOn = it }
        } catch (_: Throwable) {
        } finally {
            previousAudioMode = null
            previousSpeakerphoneOn = null
        }
    }

    private companion object {
        const val TAG = "RoomVoiceEngine"
        const val HANGOVER_PACKETS_COUNT = 2
        const val MAX_SPEAKER_QUEUE_SAMPLES = AudioCodec.SAMPLE_RATE_HZ * 2 // 2 seconds max jitter buffer
    }
}
