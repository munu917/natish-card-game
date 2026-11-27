package com.example.voice

import kotlin.math.sqrt

/**
 * Stateless G.711 mu-law speech codec (8 kHz mono -> 8 KB/s) with energy VAD
 * and pure-Kotlin Base64 transport encoding (compatible with minSdk 24 and JVM tests).
 */
object AudioCodec {

    const val SAMPLE_RATE_HZ = 8000
    const val CHUNK_SAMPLES = 160 // 20 ms at 8 kHz
    const val PACKET_CHUNKS = 12 // 240 ms per packet (~1,920 bytes raw)
    const val SPEECH_THRESHOLD_RMS = 0.018

    private const val MULAW_BIAS = 0x84
    private const val MULAW_MAX = 0x7FFF

    private val muLawDecodeTable = ShortArray(256) { idx ->
        val inv = idx.inv() and 0xFF
        val sign = inv and 0x80
        val exponent = (inv shr 4) and 0x07
        val mantissa = inv and 0x0F
        var sample = ((mantissa shl 3) + MULAW_BIAS) shl exponent
        sample -= MULAW_BIAS
        (if (sign != 0) -sample else sample).toShort()
    }

    fun encodeMuLawSample(sample: Short): Byte {
        var pcm = sample.toInt()
        val sign = if (pcm < 0) {
            pcm = -pcm
            0x80
        } else {
            0
        }
        if (pcm > MULAW_MAX) pcm = MULAW_MAX
        pcm += MULAW_BIAS

        var exponent = 7
        var mask = 0x4000
        while (exponent > 0 && (pcm and mask) == 0) {
            exponent--
            mask = mask shr 1
        }
        val mantissa = (pcm shr (exponent + 3)) and 0x0F
        val encoded = (sign or (exponent shl 4) or mantissa).inv() and 0xFF
        return encoded.toByte()
    }

    fun encodeMuLaw(pcm: ShortArray, length: Int = pcm.size): ByteArray {
        val count = length.coerceIn(0, pcm.size)
        val out = ByteArray(count)
        for (i in 0 until count) {
            out[i] = encodeMuLawSample(pcm[i])
        }
        return out
    }

    fun decodeMuLaw(ulaw: ByteArray): ShortArray {
        val out = ShortArray(ulaw.size)
        for (i in ulaw.indices) {
            out[i] = muLawDecodeTable[ulaw[i].toInt() and 0xFF]
        }
        return out
    }

    fun computeNormalizedRms(pcm: ShortArray, length: Int = pcm.size): Double {
        val count = length.coerceIn(0, pcm.size)
        if (count == 0) return 0.0
        var sumSq = 0.0
        for (i in 0 until count) {
            val norm = pcm[i].toDouble() / 32768.0
            sumSq += norm * norm
        }
        return sqrt(sumSq / count).coerceIn(0.0, 1.0)
    }

    fun isSpeechActive(rms: Double): Boolean = rms >= SPEECH_THRESHOLD_RMS

    private const val B64_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private val B64_DECODE = IntArray(256) { -1 }.apply {
        for (i in B64_ALPHABET.indices) {
            this[B64_ALPHABET[i].code] = i
        }
    }

    fun toBase64(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val hasB2 = i + 2 < bytes.size
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(B64_ALPHABET[(triple ushr 18) and 0x3F])
            out.append(B64_ALPHABET[(triple ushr 12) and 0x3F])
            out.append(if (hasB1) B64_ALPHABET[(triple ushr 6) and 0x3F] else '=')
            out.append(if (hasB2) B64_ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    fun fromBase64(encoded: String): ByteArray {
        if (encoded.isEmpty()) return ByteArray(0)
        val clean = encoded.trim()
        if (clean.length % 4 != 0) return ByteArray(0)
        val padding = when {
            clean.endsWith("==") -> 2
            clean.endsWith("=") -> 1
            else -> 0
        }
        val outLen = (clean.length / 4) * 3 - padding
        if (outLen <= 0) return ByteArray(0)
        val out = ByteArray(outLen)
        var outIdx = 0
        var i = 0
        while (i < clean.length) {
            val c0 = B64_DECODE[clean[i].code and 0xFF]
            val c1 = B64_DECODE[clean[i + 1].code and 0xFF]
            val c2 = if (clean[i + 2] == '=') 0 else B64_DECODE[clean[i + 2].code and 0xFF]
            val c3 = if (clean[i + 3] == '=') 0 else B64_DECODE[clean[i + 3].code and 0xFF]
            if (c0 < 0 || c1 < 0 || c2 < 0 || c3 < 0) return ByteArray(0)

            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIdx < outLen) out[outIdx++] = ((triple shr 16) and 0xFF).toByte()
            if (outIdx < outLen) out[outIdx++] = ((triple shr 8) and 0xFF).toByte()
            if (outIdx < outLen) out[outIdx++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }
}
