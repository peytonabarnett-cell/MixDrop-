package com.example.audio

import kotlin.math.floor
import kotlin.math.min
import kotlin.math.tanh

object AudioPcmMixer {
    const val TARGET_SAMPLE_RATE = 44100
    const val TARGET_CHANNELS = 2

    /**
     * Converts interleaved PCM16 frames of [srcSampleRate] and [srcChannels] into
     * 44.1 kHz stereo PCM16 frames, applying [speed] playback ratio via linear interpolation.
     */
    fun resampleToTargetStereo(
        input: ShortArray,
        srcSampleRate: Int,
        srcChannels: Int,
        speed: Float = 1.0f,
    ): ShortArray {
        if (input.isEmpty() || srcSampleRate <= 0 || srcChannels <= 0) return ShortArray(0)
        val srcFrames = input.size / srcChannels
        if (srcFrames <= 0) return ShortArray(0)

        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        val step = (srcSampleRate.toDouble() / TARGET_SAMPLE_RATE.toDouble()) * safeSpeed.toDouble()
        val outFrames = ((srcFrames - 1).coerceAtLeast(1) / step).toInt().coerceAtLeast(1)
        val out = ShortArray(outFrames * TARGET_CHANNELS)

        for (i in 0 until outFrames) {
            val srcPos = i * step
            val idx0 = floor(srcPos).toInt().coerceIn(0, srcFrames - 1)
            val idx1 = min(idx0 + 1, srcFrames - 1)
            val frac = (srcPos - idx0).toFloat()

            val (l0, r0) = readStereoFrame(input, idx0, srcChannels)
            val (l1, r1) = readStereoFrame(input, idx1, srcChannels)

            val l = l0 + (l1 - l0) * frac
            val r = r0 + (r1 - r0) * frac

            out[i * 2] = l.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out[i * 2 + 1] = r.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun readStereoFrame(
        input: ShortArray,
        frameIndex: Int,
        channels: Int,
    ): Pair<Float, Float> {
        val base = frameIndex * channels
        return when {
            channels == 1 -> {
                val mono = input[base].toFloat()
                mono to mono
            }
            channels >= 2 -> {
                input[base].toFloat() to input[base + 1].toFloat()
            }
            else -> 0f to 0f
        }
    }

    /**
     * Mixes two normalized [-1..1] sample values with their respective gains and applies
     * soft-knee tanh limiting above 0.85 to prevent harsh digital clipping.
     */
    fun mixSamplesSoftLimit(
        sampleA: Short,
        gainA: Float,
        sampleB: Short,
        gainB: Float,
    ): Short {
        val a = (sampleA / 32768f) * gainA
        val b = (sampleB / 32768f) * gainB
        val sum = a + b
        val limited = softLimit(sum)
        return (limited * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }

    fun softLimit(sample: Float): Float {
        val absVal = kotlin.math.abs(sample)
        return if (absVal <= 0.85f) {
            sample
        } else {
            val sign = if (sample >= 0f) 1f else -1f
            val excess = (absVal - 0.85f) / 0.15f
            sign * (0.85f + 0.15f * tanh(excess.toDouble()).toFloat())
        }
    }

    fun buildWavHeader(
        pcmDataSizeBytes: Long,
        sampleRate: Int = TARGET_SAMPLE_RATE,
        channels: Int = TARGET_CHANNELS,
        bitsPerSample: Int = 16,
    ): ByteArray {
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = (channels * (bitsPerSample / 8)).toShort()
        val totalDataLen = pcmDataSizeBytes + 36L

        val header = ByteArray(44)
        // RIFF
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        writeIntLE(header, 4, totalDataLen.toInt())
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        // fmt
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        writeIntLE(header, 16, 16)
        writeShortLE(header, 20, 1) // PCM
        writeShortLE(header, 22, channels.toShort())
        writeIntLE(header, 24, sampleRate)
        writeIntLE(header, 28, byteRate)
        writeShortLE(header, 32, blockAlign)
        writeShortLE(header, 34, bitsPerSample.toShort())
        // data
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        writeIntLE(header, 40, pcmDataSizeBytes.toInt())
        return header
    }

    private fun writeIntLE(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = (value and 0xFF).toByte()
        dst[offset + 1] = ((value shr 8) and 0xFF).toByte()
        dst[offset + 2] = ((value shr 16) and 0xFF).toByte()
        dst[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(dst: ByteArray, offset: Int, value: Short) {
        val v = value.toInt()
        dst[offset] = (v and 0xFF).toByte()
        dst[offset + 1] = ((v shr 8) and 0xFF).toByte()
    }
}
