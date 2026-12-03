package com.example.model

import android.net.Uri
import kotlin.math.max
import kotlin.math.min

enum class MediaKind {
    AUDIO,
    VIDEO,
}

enum class MashupMode {
    LAYER,
    CROSSFADE,
    SEQUENCE,
}

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val label: String,
) {
    M4A(extension = "m4a", mimeType = "audio/mp4", label = "M4A (AAC)"),
    WAV(extension = "wav", mimeType = "audio/wav", label = "WAV (PCM)"),
}

data class TrackSlot(
    val slotIndex: Int,
    val uri: Uri? = null,
    val displayName: String = "",
    val mediaKind: MediaKind = MediaKind.AUDIO,
    val mimeType: String = "",
    val durationMs: Long = 0L,
    val sampleRate: Int = 44100,
    val channelCount: Int = 2,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val volume: Float = 1.0f,
    val speed: Float = 1.0f,
    val waveform: List<Float> = emptyList(),
    val isLoading: Boolean = false,
) {
    val isLoaded: Boolean
        get() = uri != null && durationMs > 0L

    val trimmedSourceDurationMs: Long
        get() = max(0L, trimEndMs - trimStartMs)

    val effectiveDurationMs: Long
        get() = if (speed <= 0f) trimmedSourceDurationMs else (trimmedSourceDurationMs / speed).toLong()
}

data class MashupConfig(
    val mode: MashupMode = MashupMode.LAYER,
    val crossfadeDurationMs: Long = 4000L,
    val track2DelayMs: Long = 0L,
    val loopShorterTrack: Boolean = false,
    val outputTitle: String = "MixDrop_Mashup",
    val exportFormat: ExportFormat = ExportFormat.M4A,
)

enum class StudioTab {
    UPLOAD,
    COMBINE,
}

sealed interface CombineState {
    data object Idle : CombineState

    data class Combining(
        val stage: String,
        val progress: Float,
    ) : CombineState

    data class Ready(
        val filePath: String,
        val fileName: String,
        val sizeBytes: Long,
        val durationMs: Long,
        val mimeType: String,
        val combinedWaveform: List<Float>,
        val configSignature: String,
    ) : CombineState

    data class Error(
        val message: String,
    ) : CombineState
}

sealed interface ExportState {
    data object Idle : ExportState

    data class Exporting(
        val stage: String,
        val progress: Float,
    ) : ExportState

    data class Success(
        val outputUri: Uri,
        val fileName: String,
        val sizeBytes: Long,
        val durationMs: Long,
        val savedLocationLabel: String,
        val cacheFilePath: String,
        val mimeType: String,
    ) : ExportState

    data class Error(
        val message: String,
    ) : ExportState
}

enum class PlaybackTarget {
    NONE,
    TRACK_1,
    TRACK_2,
    MASHUP,
    EXPORTED,
}

data class TimelineState(
    val activeTarget: PlaybackTarget = PlaybackTarget.NONE,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

object MashupTimelineCalculator {
    fun computeTotalDurationMs(
        track1: TrackSlot,
        track2: TrackSlot,
        config: MashupConfig,
    ): Long {
        if (!track1.isLoaded || !track2.isLoaded) return 0L
        val d1 = track1.effectiveDurationMs
        val d2 = track2.effectiveDurationMs
        if (d1 <= 0L || d2 <= 0L) return 0L

        return when (config.mode) {
            MashupMode.LAYER -> {
                if (config.loopShorterTrack) {
                    max(d1, config.track2DelayMs + d2)
                } else {
                    max(d1, config.track2DelayMs + d2)
                }
            }
            MashupMode.CROSSFADE -> {
                val safeCrossfade = min(config.crossfadeDurationMs, min(d1, d2) / 2L)
                max(d1, d1 + d2 - safeCrossfade)
            }
            MashupMode.SEQUENCE -> d1 + d2
        }
    }

    fun computeEffectiveCrossfadeMs(
        d1: Long,
        d2: Long,
        requestedCrossfadeMs: Long,
    ): Long {
        if (d1 <= 0L || d2 <= 0L) return 0L
        return requestedCrossfadeMs.coerceIn(0L, min(d1, d2) / 2L)
    }

    data class FrameGains(
        val gain1: Float,
        val gain2: Float,
        val track1OffsetMs: Long,
        val track2OffsetMs: Long,
        val track1Active: Boolean,
        val track2Active: Boolean,
    )

    fun evaluateAtMashupTime(
        timeMs: Long,
        d1: Long,
        d2: Long,
        track1Volume: Float,
        track2Volume: Float,
        config: MashupConfig,
    ): FrameGains {
        if (d1 <= 0L || d2 <= 0L) {
            return FrameGains(0f, 0f, 0L, 0L, false, false)
        }
        return when (config.mode) {
            MashupMode.LAYER -> {
                val maxLen = max(d1, config.track2DelayMs + d2)
                val t1Active = if (config.loopShorterTrack && d1 < maxLen) {
                    timeMs < maxLen
                } else {
                    timeMs in 0L until d1
                }
                val t1Pos = if (t1Active) timeMs % d1 else 0L

                val t2Raw = timeMs - config.track2DelayMs
                val t2Active = if (config.loopShorterTrack && config.track2DelayMs + d2 < maxLen) {
                    t2Raw >= 0L && timeMs < maxLen
                } else {
                    t2Raw in 0L until d2
                }
                val t2Pos = if (t2Active) t2Raw % d2 else 0L

                FrameGains(
                    gain1 = if (t1Active) track1Volume else 0f,
                    gain2 = if (t2Active) track2Volume else 0f,
                    track1OffsetMs = t1Pos,
                    track2OffsetMs = t2Pos,
                    track1Active = t1Active,
                    track2Active = t2Active,
                )
            }
            MashupMode.CROSSFADE -> {
                val xf = computeEffectiveCrossfadeMs(d1, d2, config.crossfadeDurationMs)
                val xfStart = d1 - xf
                val t1Active = timeMs in 0L until d1
                val t2Active = timeMs >= xfStart && (timeMs - xfStart) < d2

                val fade1 = when {
                    !t1Active -> 0f
                    xf > 0L && timeMs >= xfStart -> {
                        val progress = ((timeMs - xfStart).toFloat() / xf.toFloat()).coerceIn(0f, 1f)
                        1f - progress
                    }
                    else -> 1f
                }
                val fade2 = when {
                    !t2Active -> 0f
                    xf > 0L && timeMs < d1 -> {
                        val progress = ((timeMs - xfStart).toFloat() / xf.toFloat()).coerceIn(0f, 1f)
                        progress
                    }
                    else -> 1f
                }

                FrameGains(
                    gain1 = track1Volume * fade1,
                    gain2 = track2Volume * fade2,
                    track1OffsetMs = if (t1Active) timeMs else 0L,
                    track2OffsetMs = if (t2Active) (timeMs - xfStart) else 0L,
                    track1Active = t1Active,
                    track2Active = t2Active,
                )
            }
            MashupMode.SEQUENCE -> {
                val t1Active = timeMs in 0L until d1
                val t2Active = timeMs >= d1 && (timeMs - d1) < d2
                FrameGains(
                    gain1 = if (t1Active) track1Volume else 0f,
                    gain2 = if (t2Active) track2Volume else 0f,
                    track1OffsetMs = if (t1Active) timeMs else 0L,
                    track2OffsetMs = if (t2Active) (timeMs - d1) else 0L,
                    track1Active = t1Active,
                    track2Active = t2Active,
                )
            }
        }
    }
}

fun formatTimeMs(ms: Long): String {
    val safe = max(0L, ms)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}
