package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.CombineState
import com.example.model.ExportFormat
import com.example.model.ExportState
import com.example.model.MashupConfig
import com.example.model.MashupMode
import com.example.model.MashupTimelineCalculator
import com.example.model.TrackSlot
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

class MashupExporter(
    private val context: Context,
) {
    companion object {
        private const val COMBINED_WAVEFORM_BARS = 64

        fun buildConfigSignature(
            track1: TrackSlot,
            track2: TrackSlot,
            config: MashupConfig,
        ): String {
            return listOf(
                track1.uri?.toString().orEmpty(),
                track1.trimStartMs,
                track1.trimEndMs,
                (track1.volume * 100).toInt(),
                (track1.speed * 100).toInt(),
                track2.uri?.toString().orEmpty(),
                track2.trimStartMs,
                track2.trimEndMs,
                (track2.volume * 100).toInt(),
                (track2.speed * 100).toInt(),
                config.mode.name,
                config.crossfadeDurationMs,
                config.track2DelayMs,
                config.loopShorterTrack,
                config.outputTitle.trim(),
                config.exportFormat.name,
            ).joinToString("|")
        }
    }

    suspend fun combineTracks(
        track1: TrackSlot,
        track2: TrackSlot,
        config: MashupConfig,
        onProgress: (stage: String, progress: Float) -> Unit,
    ): CombineState.Ready = withContext(Dispatchers.IO) {
        val workDir = File(context.cacheDir, "mixdrop_work").apply { mkdirs() }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val pcm1File = File(workDir, "track1.pcm")
        val pcm2File = File(workDir, "track2.pcm")

        val cleanTitle = sanitizeFileName(config.outputTitle.ifBlank { "MixDrop_Mashup" })
        val fileName = "${cleanTitle}_${System.currentTimeMillis() % 10000}.${config.exportFormat.extension}"
        val cacheOutputFile = File(exportDir, fileName)

        try {
            onProgress("Decoding Track 1…", 0.05f)
            val frames1 = decodeTrackToNormalizedPcm(
                track = track1,
                outFile = pcm1File,
                onDecodeProgress = { frac ->
                    onProgress("Decoding Track 1…", 0.05f + frac * 0.30f)
                },
            )

            onProgress("Decoding Track 2…", 0.35f)
            val frames2 = decodeTrackToNormalizedPcm(
                track = track2,
                outFile = pcm2File,
                onDecodeProgress = { frac ->
                    onProgress("Decoding Track 2…", 0.35f + frac * 0.30f)
                },
            )

            if (frames1 <= 0L || frames2 <= 0L) {
                throw IllegalStateException("One of the selected files yielded empty audio.")
            }

            onProgress("Combining into ${config.exportFormat.label}…", 0.68f)
            val waveformBuckets = FloatArray(COMBINED_WAVEFORM_BARS)
            val totalFramesMixed = mixAndEncode(
                pcm1File = pcm1File,
                frames1 = frames1,
                pcm2File = pcm2File,
                frames2 = frames2,
                track1Volume = track1.volume,
                track2Volume = track2.volume,
                config = config,
                outputFile = cacheOutputFile,
                waveformBuckets = waveformBuckets,
                onEncodeProgress = { frac ->
                    onProgress("Combining into ${config.exportFormat.label}…", 0.68f + frac * 0.30f)
                },
            )

            val peak = waveformBuckets.maxOrNull() ?: 0f
            val normalizedWaveform = if (peak > 0.001f) {
                waveformBuckets.map { (it / peak).coerceIn(0.12f, 1.0f) }
            } else {
                List(COMBINED_WAVEFORM_BARS) { 0.3f }
            }

            val durationMs = (totalFramesMixed * 1000L) / AudioPcmMixer.TARGET_SAMPLE_RATE
            onProgress("Combined!", 1.0f)

            CombineState.Ready(
                filePath = cacheOutputFile.absolutePath,
                fileName = fileName,
                sizeBytes = cacheOutputFile.length(),
                durationMs = durationMs,
                mimeType = config.exportFormat.mimeType,
                combinedWaveform = normalizedWaveform,
                configSignature = buildConfigSignature(track1, track2, config),
            )
        } catch (ce: CancellationException) {
            cacheOutputFile.delete()
            throw ce
        } finally {
            pcm1File.delete()
            pcm2File.delete()
        }
    }

    suspend fun saveCombinedToDevice(
        combined: CombineState.Ready,
    ): ExportState.Success = withContext(Dispatchers.IO) {
        val sourceFile = File(combined.filePath)
        if (!sourceFile.exists()) {
            throw IllegalStateException("Combined file missing; please re-combine.")
        }
        val (savedUri, locationLabel) = saveToDeviceStorage(
            sourceFile = sourceFile,
            fileName = combined.fileName,
            mimeType = combined.mimeType,
        )
        ExportState.Success(
            outputUri = savedUri,
            fileName = combined.fileName,
            sizeBytes = combined.sizeBytes,
            durationMs = combined.durationMs,
            savedLocationLabel = locationLabel,
            cacheFilePath = combined.filePath,
            mimeType = combined.mimeType,
        )
    }

    suspend fun exportMashup(
        track1: TrackSlot,
        track2: TrackSlot,
        config: MashupConfig,
        onProgress: (stage: String, progress: Float) -> Unit,
    ): ExportState.Success {
        val combined = combineTracks(track1, track2, config, onProgress)
        onProgress("Saving to device storage…", 0.98f)
        val result = saveCombinedToDevice(combined)
        onProgress("Done!", 1.0f)
        return result
    }

    private suspend fun decodeTrackToNormalizedPcm(
        track: TrackSlot,
        outFile: File,
        onDecodeProgress: (Float) -> Unit,
    ): Long {
        val uri = track.uri ?: throw IllegalArgumentException("Missing track URI")
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var totalOutFrames = 0L

        try {
            extractor.setDataSource(context, uri, null)
            var trackIndex = -1
            var format: MediaFormat? = null
            var mime = ""
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val m = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (m.startsWith("audio/")) {
                    trackIndex = i
                    format = f
                    mime = m
                    break
                }
            }
            if (trackIndex == -1 || format == null) {
                throw IllegalArgumentException("No audio stream found in ${track.displayName}")
            }

            extractor.selectTrack(trackIndex)
            val startUs = max(0L, track.trimStartMs) * 1000L
            val endUs = max(startUs + 100_000L, track.trimEndMs * 1000L)
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            var currentSampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                track.sampleRate
            }
            var currentChannels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                track.channelCount
            }
            var isFloatPcm = false

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val trimSpanUs = max(1L, endUs - startUs)

            BufferedOutputStream(FileOutputStream(outFile), 65536).use { outStream ->
                val writeByteBuf = ByteBuffer.allocate(65536).order(ByteOrder.LITTLE_ENDIAN)

                while (!outputDone) {
                    currentCoroutineContext().ensureActive()

                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                            val sampleTimeUs = extractor.sampleTime
                            if (sampleSize < 0 || sampleTimeUs > endUs + 500_000L) {
                                codec.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                currentSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            }
                            if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                currentChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            }
                            isFloatPcm = outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                                outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            val ptsUs = bufferInfo.presentationTimeUs

                            if (outBuf != null && bufferInfo.size > 0 && ptsUs >= startUs && ptsUs <= endUs) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                val rawShorts = extractShorts(outBuf, isFloatPcm)
                                val resampled = AudioPcmMixer.resampleToTargetStereo(
                                    input = rawShorts,
                                    srcSampleRate = currentSampleRate,
                                    srcChannels = currentChannels,
                                    speed = track.speed,
                                )
                                if (resampled.isNotEmpty()) {
                                    writeShortsToStream(resampled, outStream, writeByteBuf)
                                    totalOutFrames += (resampled.size / AudioPcmMixer.TARGET_CHANNELS)
                                }
                                val frac = ((ptsUs - startUs).toFloat() / trimSpanUs.toFloat()).coerceIn(0f, 1f)
                                onDecodeProgress(frac)
                            }

                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0 || ptsUs > endUs) {
                                outputDone = true
                            }
                        }
                    }
                }
                outStream.flush()
            }
            return totalOutFrames
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun extractShorts(buffer: ByteBuffer, isFloatPcm: Boolean): ShortArray {
        val ordered = buffer.slice().order(ByteOrder.LITTLE_ENDIAN)
        return if (isFloatPcm) {
            val fb = ordered.asFloatBuffer()
            val arr = ShortArray(fb.remaining())
            for (i in arr.indices) {
                val f = fb.get().coerceIn(-1f, 1f)
                arr[i] = (f * 32767f).toInt().toShort()
            }
            arr
        } else {
            val sb = ordered.asShortBuffer()
            val arr = ShortArray(sb.remaining())
            sb.get(arr)
            arr
        }
    }

    private fun writeShortsToStream(
        shorts: ShortArray,
        outStream: BufferedOutputStream,
        scratchBuf: ByteBuffer,
    ) {
        var offset = 0
        val maxShortsPerPass = scratchBuf.capacity() / 2
        while (offset < shorts.size) {
            val count = min(maxShortsPerPass, shorts.size - offset)
            scratchBuf.clear()
            for (i in 0 until count) {
                scratchBuf.putShort(shorts[offset + i])
            }
            outStream.write(scratchBuf.array(), 0, count * 2)
            offset += count
        }
    }

    private suspend fun mixAndEncode(
        pcm1File: File,
        frames1: Long,
        pcm2File: File,
        frames2: Long,
        track1Volume: Float,
        track2Volume: Float,
        config: MashupConfig,
        outputFile: File,
        waveformBuckets: FloatArray,
        onEncodeProgress: (Float) -> Unit,
    ): Long {
        val sr = AudioPcmMixer.TARGET_SAMPLE_RATE
        val d1Ms = (frames1 * 1000L) / sr
        val d2Ms = (frames2 * 1000L) / sr
        val delayFrames = (max(0L, config.track2DelayMs) * sr) / 1000L
        val xfMs = MashupTimelineCalculator.computeEffectiveCrossfadeMs(d1Ms, d2Ms, config.crossfadeDurationMs)
        val xfFrames = (xfMs * sr) / 1000L

        val totalOutputFrames = when (config.mode) {
            MashupMode.LAYER -> max(frames1, delayFrames + frames2)
            MashupMode.CROSSFADE -> max(frames1, frames1 + frames2 - xfFrames)
            MashupMode.SEQUENCE -> frames1 + frames2
        }.coerceAtLeast(1L)

        return when (config.exportFormat) {
            ExportFormat.WAV -> mixToWav(
                pcm1File, frames1, pcm2File, frames2,
                track1Volume, track2Volume, config,
                delayFrames, xfFrames, totalOutputFrames,
                outputFile, waveformBuckets, onEncodeProgress,
            )
            ExportFormat.M4A -> mixToM4a(
                pcm1File, frames1, pcm2File, frames2,
                track1Volume, track2Volume, config,
                delayFrames, xfFrames, totalOutputFrames,
                outputFile, waveformBuckets, onEncodeProgress,
            )
        }
    }

    private suspend fun mixToWav(
        pcm1File: File,
        frames1: Long,
        pcm2File: File,
        frames2: Long,
        track1Volume: Float,
        track2Volume: Float,
        config: MashupConfig,
        delayFrames: Long,
        xfFrames: Long,
        totalOutputFrames: Long,
        outputFile: File,
        waveformBuckets: FloatArray,
        onEncodeProgress: (Float) -> Unit,
    ): Long {
        val pcmDataBytes = totalOutputFrames * 4L
        BufferedOutputStream(FileOutputStream(outputFile), 65536).use { out ->
            out.write(AudioPcmMixer.buildWavHeader(pcmDataBytes))
            val chunkByteBuf = ByteBuffer.allocate(4096 * 4).order(ByteOrder.LITTLE_ENDIAN)

            streamMixFrames(
                pcm1File = pcm1File,
                frames1 = frames1,
                pcm2File = pcm2File,
                frames2 = frames2,
                track1Volume = track1Volume,
                track2Volume = track2Volume,
                config = config,
                delayFrames = delayFrames,
                xfFrames = xfFrames,
                totalOutputFrames = totalOutputFrames,
                chunkFrames = 4096,
                waveformBuckets = waveformBuckets,
                onMixedChunk = { mixedShorts, frameCount ->
                    chunkByteBuf.clear()
                    for (i in 0 until frameCount * 2) {
                        chunkByteBuf.putShort(mixedShorts[i])
                    }
                    out.write(chunkByteBuf.array(), 0, frameCount * 4)
                },
                onProgress = onEncodeProgress,
            )
            out.flush()
        }
        return totalOutputFrames
    }

    private suspend fun mixToM4a(
        pcm1File: File,
        frames1: Long,
        pcm2File: File,
        frames2: Long,
        track1Volume: Float,
        track2Volume: Float,
        config: MashupConfig,
        delayFrames: Long,
        xfFrames: Long,
        totalOutputFrames: Long,
        outputFile: File,
        waveformBuckets: FloatArray,
        onEncodeProgress: (Float) -> Unit,
    ): Long {
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            AudioPcmMixer.TARGET_SAMPLE_RATE,
            AudioPcmMixer.TARGET_CHANNELS,
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var audioTrackIndex = -1
        val bufferInfo = MediaCodec.BufferInfo()
        var encodedFrames = 0L

        fun drainEncoder(endOfStream: Boolean) {
            while (true) {
                val outIdx = encoder.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (!endOfStream) break
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        if (!muxerStarted) {
                            audioTrackIndex = muxer.addTrack(encoder.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 &&
                            (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                            muxerStarted
                        ) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(audioTrackIndex, outBuf, bufferInfo)
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                    }
                }
            }
        }

        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            val scratchBytes = ByteArray(1024 * 4)
            streamMixFrames(
                pcm1File = pcm1File,
                frames1 = frames1,
                pcm2File = pcm2File,
                frames2 = frames2,
                track1Volume = track1Volume,
                track2Volume = track2Volume,
                config = config,
                delayFrames = delayFrames,
                xfFrames = xfFrames,
                totalOutputFrames = totalOutputFrames,
                chunkFrames = 1024,
                waveformBuckets = waveformBuckets,
                onMixedChunk = { mixedShorts, frameCount ->
                    val bytesNeeded = frameCount * 4
                    val bb = ByteBuffer.wrap(scratchBytes, 0, bytesNeeded).order(ByteOrder.LITTLE_ENDIAN)
                    for (i in 0 until frameCount * 2) {
                        bb.putShort(mixedShorts[i])
                    }
                    var byteOffset = 0
                    while (byteOffset < bytesNeeded) {
                        val inIdx = encoder.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = encoder.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                inBuf.clear()
                                val toCopy = min(inBuf.remaining(), bytesNeeded - byteOffset)
                                inBuf.put(scratchBytes, byteOffset, toCopy)
                                val ptsUs = (encodedFrames * 1_000_000L) / AudioPcmMixer.TARGET_SAMPLE_RATE
                                encoder.queueInputBuffer(inIdx, 0, toCopy, ptsUs, 0)
                                byteOffset += toCopy
                                encodedFrames += (toCopy / 4L)
                            }
                        }
                        drainEncoder(endOfStream = false)
                    }
                },
                onProgress = onEncodeProgress,
            )

            // Signal EOS
            var eosQueued = false
            while (!eosQueued) {
                val inIdx = encoder.dequeueInputBuffer(10_000L)
                if (inIdx >= 0) {
                    val ptsUs = (encodedFrames * 1_000_000L) / AudioPcmMixer.TARGET_SAMPLE_RATE
                    encoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    eosQueued = true
                }
            }
            drainEncoder(endOfStream = true)
            return totalOutputFrames
        } finally {
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }
    }

    private suspend fun streamMixFrames(
        pcm1File: File,
        frames1: Long,
        pcm2File: File,
        frames2: Long,
        track1Volume: Float,
        track2Volume: Float,
        config: MashupConfig,
        delayFrames: Long,
        xfFrames: Long,
        totalOutputFrames: Long,
        chunkFrames: Int,
        waveformBuckets: FloatArray,
        onMixedChunk: (ShortArray, Int) -> Unit,
        onProgress: (Float) -> Unit,
    ) {
        val raf1 = RandomAccessFile(pcm1File, "r")
        val raf2 = RandomAccessFile(pcm2File, "r")
        try {
            val mixed = ShortArray(chunkFrames * 2)
            val buf1 = ByteArray(chunkFrames * 4)
            val buf2 = ByteArray(chunkFrames * 4)
            val shortBuf1 = ShortArray(chunkFrames * 2)
            val shortBuf2 = ShortArray(chunkFrames * 2)

            var framePos = 0L
            while (framePos < totalOutputFrames) {
                currentCoroutineContext().ensureActive()
                val count = min(chunkFrames.toLong(), totalOutputFrames - framePos).toInt()

                readPcmWindow(
                    raf = raf1,
                    totalSrcFrames = frames1,
                    startOutputFrame = framePos,
                    count = count,
                    trackOffsetFrame = 0L,
                    loop = config.mode == MashupMode.LAYER && config.loopShorterTrack && frames1 < totalOutputFrames,
                    byteScratch = buf1,
                    outShorts = shortBuf1,
                )

                val t2Offset = when (config.mode) {
                    MashupMode.LAYER -> delayFrames
                    MashupMode.CROSSFADE -> frames1 - xfFrames
                    MashupMode.SEQUENCE -> frames1
                }
                val t2Loop = config.mode == MashupMode.LAYER &&
                    config.loopShorterTrack &&
                    (delayFrames + frames2) < totalOutputFrames

                readPcmWindow(
                    raf = raf2,
                    totalSrcFrames = frames2,
                    startOutputFrame = framePos,
                    count = count,
                    trackOffsetFrame = t2Offset,
                    loop = t2Loop,
                    byteScratch = buf2,
                    outShorts = shortBuf2,
                )

                for (i in 0 until count) {
                    val globalFrame = framePos + i
                    val (g1, g2) = computeFrameGains(
                        globalFrame = globalFrame,
                        frames1 = frames1,
                        frames2 = frames2,
                        vol1 = track1Volume,
                        vol2 = track2Volume,
                        config = config,
                        delayFrames = delayFrames,
                        xfFrames = xfFrames,
                        totalOutputFrames = totalOutputFrames,
                    )

                    val s1L = shortBuf1[i * 2]
                    val s1R = shortBuf1[i * 2 + 1]
                    val s2L = shortBuf2[i * 2]
                    val s2R = shortBuf2[i * 2 + 1]

                    val outL = AudioPcmMixer.mixSamplesSoftLimit(s1L, g1, s2L, g2)
                    val outR = AudioPcmMixer.mixSamplesSoftLimit(s1R, g1, s2R, g2)
                    mixed[i * 2] = outL
                    mixed[i * 2 + 1] = outR

                    if (waveformBuckets.isNotEmpty()) {
                        val bucket = ((globalFrame * waveformBuckets.size) / totalOutputFrames)
                            .toInt()
                            .coerceIn(0, waveformBuckets.lastIndex)
                        val peakSample = max(abs(outL.toInt()), abs(outR.toInt())) / 32768f
                        if (peakSample > waveformBuckets[bucket]) {
                            waveformBuckets[bucket] = peakSample
                        }
                    }
                }

                onMixedChunk(mixed, count)
                framePos += count
                onProgress((framePos.toFloat() / totalOutputFrames.toFloat()).coerceIn(0f, 1f))
            }
        } finally {
            runCatching { raf1.close() }
            runCatching { raf2.close() }
        }
    }

    private fun readPcmWindow(
        raf: RandomAccessFile,
        totalSrcFrames: Long,
        startOutputFrame: Long,
        count: Int,
        trackOffsetFrame: Long,
        loop: Boolean,
        byteScratch: ByteArray,
        outShorts: ShortArray,
    ) {
        outShorts.fill(0, 0, count * 2)
        if (totalSrcFrames <= 0L) return

        for (i in 0 until count) {
            val outFrame = startOutputFrame + i
            val relFrame = outFrame - trackOffsetFrame
            if (relFrame < 0L) continue
            val srcFrame = if (loop) {
                relFrame % totalSrcFrames
            } else {
                if (relFrame >= totalSrcFrames) continue else relFrame
            }

            // Fast contiguous batch read when inside bounds and non-wrapping
            if (i == 0 && !loop && relFrame + count <= totalSrcFrames) {
                raf.seek(srcFrame * 4L)
                val bytesToRead = count * 4
                raf.readFully(byteScratch, 0, bytesToRead)
                ByteBuffer.wrap(byteScratch, 0, bytesToRead)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asShortBuffer()
                    .get(outShorts, 0, count * 2)
                return
            }

            raf.seek(srcFrame * 4L)
            raf.readFully(byteScratch, 0, 4)
            val bb = ByteBuffer.wrap(byteScratch, 0, 4).order(ByteOrder.LITTLE_ENDIAN)
            outShorts[i * 2] = bb.short
            outShorts[i * 2 + 1] = bb.short
        }
    }

    private fun computeFrameGains(
        globalFrame: Long,
        frames1: Long,
        frames2: Long,
        vol1: Float,
        vol2: Float,
        config: MashupConfig,
        delayFrames: Long,
        xfFrames: Long,
        totalOutputFrames: Long,
    ): Pair<Float, Float> {
        return when (config.mode) {
            MashupMode.LAYER -> {
                val g1Active = if (config.loopShorterTrack && frames1 < totalOutputFrames) {
                    true
                } else {
                    globalFrame < frames1
                }
                val rel2 = globalFrame - delayFrames
                val g2Active = if (config.loopShorterTrack && delayFrames + frames2 < totalOutputFrames) {
                    rel2 >= 0L
                } else {
                    rel2 in 0L until frames2
                }
                (if (g1Active) vol1 else 0f) to (if (g2Active) vol2 else 0f)
            }
            MashupMode.CROSSFADE -> {
                val xfStart = frames1 - xfFrames
                val fade1 = when {
                    globalFrame >= frames1 -> 0f
                    xfFrames > 0L && globalFrame >= xfStart -> {
                        1f - ((globalFrame - xfStart).toFloat() / xfFrames.toFloat()).coerceIn(0f, 1f)
                    }
                    else -> 1f
                }
                val fade2 = when {
                    globalFrame < xfStart -> 0f
                    globalFrame - xfStart >= frames2 -> 0f
                    xfFrames > 0L && globalFrame < frames1 -> {
                        ((globalFrame - xfStart).toFloat() / xfFrames.toFloat()).coerceIn(0f, 1f)
                    }
                    else -> 1f
                }
                (vol1 * fade1) to (vol2 * fade2)
            }
            MashupMode.SEQUENCE -> {
                val g1 = if (globalFrame < frames1) vol1 else 0f
                val g2 = if (globalFrame >= frames1 && globalFrame - frames1 < frames2) vol2 else 0f
                g1 to g2
            }
        }
    }

    private fun saveToDeviceStorage(
        sourceFile: File,
        fileName: String,
        mimeType: String,
    ): Pair<Uri, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MixDrop")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create file in Downloads")

            resolver.openOutputStream(uri)?.use { dst ->
                BufferedInputStream(FileInputStream(sourceFile), 65536).use { src ->
                    src.copyTo(dst)
                }
            } ?: throw IllegalStateException("Unable to write to Downloads")

            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri to "Downloads/MixDrop/$fileName"
        } else {
            val appMusicDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
            val destFile = File(appMusicDir, fileName)
            sourceFile.copyTo(destFile, overwrite = true)
            return Uri.fromFile(destFile) to "Music/$fileName"
        }
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "MixDrop_Mashup" }
    }
}
