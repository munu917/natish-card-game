package com.example.voice

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class AudioCodecTest {

    @Test
    fun muLawRoundTripPreservesSpeechSineWave() {
        val sampleCount = AudioCodec.CHUNK_SAMPLES * AudioCodec.PACKET_CHUNKS
        val input = ShortArray(sampleCount) { i ->
            val t = i.toDouble() / AudioCodec.SAMPLE_RATE_HZ
            (12000.0 * sin(2.0 * PI * 440.0 * t)).toInt().toShort()
        }

        val encoded = AudioCodec.encodeMuLaw(input)
        assertEquals(sampleCount, encoded.size)

        val decoded = AudioCodec.decodeMuLaw(encoded)
        assertEquals(sampleCount, decoded.size)

        var maxErr = 0
        for (i in input.indices) {
            val err = abs(input[i].toInt() - decoded[i].toInt())
            if (err > maxErr) maxErr = err
        }
        // Standard G.711 mu-law quantization error on a 12,000 amplitude sine is small (< 450 on 32768 scale)
        assertTrue("Expected low quantization error, got $maxErr", maxErr < 450)
    }

    @Test
    fun base64RoundTripHandlesAllLengths() {
        assertEquals("", AudioCodec.toBase64(ByteArray(0)))
        assertEquals(0, AudioCodec.fromBase64("").size)

        for (len in listOf(1, 2, 3, 4, 5, 1919, 1920)) {
            val raw = ByteArray(len) { idx -> ((idx * 37 + 13) and 0xFF).toByte() }
            val b64 = AudioCodec.toBase64(raw)
            val decoded = AudioCodec.fromBase64(b64)
            assertArrayEquals("Mismatch for length $len", raw, decoded)
        }
    }

    @Test
    fun vadDetectsSilenceVersusSpeech() {
        val silence = ShortArray(AudioCodec.CHUNK_SAMPLES) { 12 }
        val silenceRms = AudioCodec.computeNormalizedRms(silence)
        assertTrue(silenceRms in 0.0..0.002)
        assertFalse(AudioCodec.isSpeechActive(silenceRms))

        val speech = ShortArray(AudioCodec.CHUNK_SAMPLES) { i ->
            (3500.0 * sin(2.0 * PI * 300.0 * i / AudioCodec.SAMPLE_RATE_HZ)).toInt().toShort()
        }
        val speechRms = AudioCodec.computeNormalizedRms(speech)
        assertTrue("Speech RMS expected > threshold, got $speechRms", speechRms > AudioCodec.SPEECH_THRESHOLD_RMS)
        assertTrue(AudioCodec.isSpeechActive(speechRms))
    }
}
