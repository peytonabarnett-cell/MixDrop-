package com.example.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class InspectedMedia(
    val displayName: String,
    val mediaKind: MediaKind,
    val mimeType: String,
    val durationMs: Long,
    val sampleRate: Int,
    val channelCount: Int,
    val waveform: List<Float>,
)

object MediaInspector {
    private const val WAVEFORM_BARS = 64

    suspend fun inspect(
        context: Context,
        uri: Uri,
    ): InspectedMedia = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri).orEmpty()
        val displayName = queryDisplayName(context, uri) ?: "Track_${System.currentTimeMillis()}"

        val extractor = MediaExtractor()
        var audioTrackIndex = -1
        var audioFormat: MediaFormat? = null
        var hasVideoTrack = false
        var durationMs = 0L
        var sampleRate = 44100
        var channelCount = 2
        var audioMime = ""

        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val trackMime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (trackMime.startsWith("video/")) {
                    hasVideoTrack = true
                } else if (trackMime.startsWith("audio/") && audioTrackIndex == -1) {
                    audioTrackIndex = i
                    audioFormat = format
                    audioMime = trackMime
                }
            }

            if (audioTrackIndex == -1 || audioFormat == null) {
                throw IllegalArgumentException("NO_AUDIO_TRACK")
            }

            if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                durationMs = audioFormat.getLong(MediaFormat.KEY_DURATION) / 1000L
            }
            if (audioFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                sampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            }
            if (audioFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                channelCount = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            }

            if (durationMs <= 0L) {
                durationMs = readDurationFromRetriever(context, uri)
            }
            if (durationMs <= 0L) {
                throw IllegalArgumentException("INVALID_DURATION")
            }

            val mediaKind = if (hasVideoTrack || rawMime.startsWith("video/")) {
                MediaKind.VIDEO
            } else {
                MediaKind.AUDIO
            }

            val waveform = extractWaveformPeaks(
                extractor = extractor,
                trackIndex = audioTrackIndex,
                format = audioFormat,
                audioMime = audioMime,
                durationMs = durationMs,
            )

            InspectedMedia(
                displayName = displayName,
                mediaKind = mediaKind,
                mimeType = rawMime.ifBlank { audioMime },
                durationMs = durationMs,
                sampleRate = sampleRate,
                channelCount = channelCount,
                waveform = waveform,
            )
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun readDurationFromRetriever(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractWaveformPeaks(
        extractor: MediaExtractor,
        trackIndex: Int,
        format: MediaFormat,
        audioMime: String,
        durationMs: Long,
    ): List<Float> {
        val fallback = List(WAVEFORM_BARS) { idx ->
            val t = idx.toFloat() / WAVEFORM_BARS
            (0.28f + 0.45f * abs(kotlin.math.sin(t * 14f)) + 0.15f * abs(kotlin.math.cos(t * 31f))).coerceIn(0.15f, 0.95f)
        }
        var codec: MediaCodec? = null
        return try {
            extractor.selectTrack(trackIndex)
            codec = MediaCodec.createDecoderByType(audioMime)
            codec.configure(format, null, null, 0)
            codec.start()

            val peaks = FloatArray(WAVEFORM_BARS)
            val bufferInfo = MediaCodec.BufferInfo()
            var isFloatPcm = false
            val durationUs = max(1L, durationMs * 1000L)

            for (bar in 0 until WAVEFORM_BARS) {
                val targetUs = (durationUs * bar) / WAVEFORM_BARS
                extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()

                var maxAmp = 0f
                var decodedFrames = 0
                var attempts = 0

                while (decodedFrames < 2 && attempts < 14) {
                    attempts++
                    val inIdx = codec.dequeueInputBuffer(3_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 3_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            isFloatPcm = outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                                outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val rms = computeBufferRms(outBuf, isFloatPcm)
                                maxAmp = max(maxAmp, rms)
                                decodedFrames++
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
                peaks[bar] = maxAmp
            }

            val peakMax = peaks.maxOrNull() ?: 0f
            if (peakMax <= 0.001f) {
                fallback
            } else {
                peaks.map { (it / peakMax).coerceIn(0.12f, 1.0f) }
            }
        } catch (_: Exception) {
            fallback
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
        }
    }

    private fun computeBufferRms(buffer: ByteBuffer, isFloatPcm: Boolean): Float {
        val ordered = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
        var sumSq = 0.0
        var count = 0
        if (isFloatPcm) {
            val floats = ordered.asFloatBuffer()
            while (floats.hasRemaining()) {
                val v = floats.get().toDouble().coerceIn(-1.0, 1.0)
                sumSq += v * v
                count++
            }
        } else {
            val shorts = ordered.asShortBuffer()
            while (shorts.hasRemaining()) {
                val v = shorts.get().toDouble() / 32768.0
                sumSq += v * v
                count++
            }
        }
        if (count == 0) return 0f
        return sqrt(sumSq / count).toFloat()
    }
}
