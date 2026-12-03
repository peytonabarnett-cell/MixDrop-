package com.example.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.model.MashupConfig
import com.example.model.MashupTimelineCalculator
import com.example.model.PlaybackTarget
import com.example.model.TimelineState
import com.example.model.TrackSlot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

class MashupPreviewPlayer(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val audioAttrs = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private val player1: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(audioAttrs, false)
        .build()

    private val player2: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(audioAttrs, false)
        .build()

    private val exportPlayer: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(audioAttrs, true)
        .build()

    private var loadedUri1: Uri? = null
    private var loadedUri2: Uri? = null
    private var loadedExportPath: String? = null

    private var tickJob: Job? = null
    private var mashupStartWallMs: Long = 0L
    private var mashupPauseOffsetMs: Long = 0L

    private val _timeline = MutableStateFlow(TimelineState())
    val timeline: StateFlow<TimelineState> = _timeline.asStateFlow()

    private var currentTrack1: TrackSlot = TrackSlot(1)
    private var currentTrack2: TrackSlot = TrackSlot(2)
    private var currentConfig: MashupConfig = MashupConfig()

    fun updateSources(
        track1: TrackSlot,
        track2: TrackSlot,
        config: MashupConfig,
    ) {
        currentTrack1 = track1
        currentTrack2 = track2
        currentConfig = config

        if (track1.uri != loadedUri1) {
            loadedUri1 = track1.uri
            if (track1.uri != null) {
                player1.setMediaItem(MediaItem.fromUri(track1.uri))
                player1.prepare()
            } else {
                player1.stop()
                player1.clearMediaItems()
            }
            if (_timeline.value.activeTarget == PlaybackTarget.TRACK_1 ||
                _timeline.value.activeTarget == PlaybackTarget.MASHUP
            ) {
                stopAll()
            }
        }

        if (track2.uri != loadedUri2) {
            loadedUri2 = track2.uri
            if (track2.uri != null) {
                player2.setMediaItem(MediaItem.fromUri(track2.uri))
                player2.prepare()
            } else {
                player2.stop()
                player2.clearMediaItems()
            }
            if (_timeline.value.activeTarget == PlaybackTarget.TRACK_2 ||
                _timeline.value.activeTarget == PlaybackTarget.MASHUP
            ) {
                stopAll()
            }
        }

        // Apply live parameter updates while playing
        if (_timeline.value.activeTarget == PlaybackTarget.TRACK_1) {
            player1.volume = track1.volume.coerceIn(0f, 1.5f)
            player1.setPlaybackSpeed(track1.speed)
        } else if (_timeline.value.activeTarget == PlaybackTarget.TRACK_2) {
            player2.volume = track2.volume.coerceIn(0f, 1.5f)
            player2.setPlaybackSpeed(track2.speed)
        } else if (_timeline.value.activeTarget == PlaybackTarget.MASHUP) {
            val total = MashupTimelineCalculator.computeTotalDurationMs(track1, track2, config)
            _timeline.value = _timeline.value.copy(durationMs = total)
        }
    }

    fun toggleSoloTrack(slotIndex: Int) {
        val target = if (slotIndex == 1) PlaybackTarget.TRACK_1 else PlaybackTarget.TRACK_2
        val track = if (slotIndex == 1) currentTrack1 else currentTrack2
        val player = if (slotIndex == 1) player1 else player2
        if (!track.isLoaded) return

        val state = _timeline.value
        if (state.activeTarget == target && state.isPlaying) {
            player.pause()
            tickJob?.cancel()
            _timeline.value = state.copy(isPlaying = false)
            return
        }

        val resumePos = if (state.activeTarget == target) state.positionMs else 0L
        stopPlayersExcept(target)
        player.setPlaybackSpeed(track.speed)
        player.volume = track.volume.coerceIn(0f, 1.5f)
        player.seekTo(track.trimStartMs + (resumePos * track.speed).toLong())
        player.play()

        _timeline.value = TimelineState(
            activeTarget = target,
            isPlaying = true,
            positionMs = resumePos,
            durationMs = track.effectiveDurationMs,
        )
        startSoloTicker(target, track, player)
    }

    fun toggleMashupPreview() {
        if (!currentTrack1.isLoaded || !currentTrack2.isLoaded) return
        val state = _timeline.value
        if (state.activeTarget == PlaybackTarget.MASHUP && state.isPlaying) {
            mashupPauseOffsetMs = state.positionMs
            player1.pause()
            player2.pause()
            tickJob?.cancel()
            _timeline.value = state.copy(isPlaying = false)
            return
        }

        val total = MashupTimelineCalculator.computeTotalDurationMs(
            currentTrack1,
            currentTrack2,
            currentConfig,
        )
        val resumeMs = if (state.activeTarget == PlaybackTarget.MASHUP && state.positionMs < total) {
            state.positionMs
        } else {
            0L
        }
        startMashupAt(resumeMs, total)
    }

    fun seekMashup(positionMs: Long) {
        if (!currentTrack1.isLoaded || !currentTrack2.isLoaded) return
        val total = MashupTimelineCalculator.computeTotalDurationMs(
            currentTrack1,
            currentTrack2,
            currentConfig,
        )
        val clamped = positionMs.coerceIn(0L, total)
        if (_timeline.value.activeTarget == PlaybackTarget.MASHUP && _timeline.value.isPlaying) {
            startMashupAt(clamped, total)
        } else {
            mashupPauseOffsetMs = clamped
            _timeline.value = TimelineState(
                activeTarget = PlaybackTarget.MASHUP,
                isPlaying = false,
                positionMs = clamped,
                durationMs = total,
            )
        }
    }

    fun togglePlayExported(filePath: String, durationMs: Long) {
        val state = _timeline.value
        if (state.activeTarget == PlaybackTarget.EXPORTED && state.isPlaying && loadedExportPath == filePath) {
            exportPlayer.pause()
            tickJob?.cancel()
            _timeline.value = state.copy(isPlaying = false)
            return
        }

        stopPlayersExcept(PlaybackTarget.EXPORTED)
        if (loadedExportPath != filePath) {
            loadedExportPath = filePath
            exportPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(filePath))))
            exportPlayer.prepare()
        } else if (exportPlayer.playbackState == Player.STATE_ENDED) {
            exportPlayer.seekTo(0L)
        }
        exportPlayer.play()

        _timeline.value = TimelineState(
            activeTarget = PlaybackTarget.EXPORTED,
            isPlaying = true,
            positionMs = exportPlayer.currentPosition.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(1L),
        )

        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                delay(50L)
                val pos = exportPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exportPlayer.duration.takeIf { it > 0L } ?: durationMs
                if (exportPlayer.playbackState == Player.STATE_ENDED || !exportPlayer.isPlaying && pos >= dur) {
                    _timeline.value = TimelineState(
                        activeTarget = PlaybackTarget.EXPORTED,
                        isPlaying = false,
                        positionMs = 0L,
                        durationMs = dur,
                    )
                    exportPlayer.seekTo(0L)
                    break
                } else {
                    _timeline.value = _timeline.value.copy(
                        positionMs = pos,
                        durationMs = dur,
                    )
                }
            }
        }
    }

    fun stopAll() {
        tickJob?.cancel()
        player1.pause()
        player2.pause()
        exportPlayer.pause()
        mashupPauseOffsetMs = 0L
        _timeline.value = TimelineState()
    }

    fun release() {
        tickJob?.cancel()
        player1.release()
        player2.release()
        exportPlayer.release()
    }

    private fun stopPlayersExcept(target: PlaybackTarget) {
        tickJob?.cancel()
        if (target != PlaybackTarget.TRACK_1 && target != PlaybackTarget.MASHUP) player1.pause()
        if (target != PlaybackTarget.TRACK_2 && target != PlaybackTarget.MASHUP) player2.pause()
        if (target != PlaybackTarget.EXPORTED) exportPlayer.pause()
    }

    private fun startSoloTicker(
        target: PlaybackTarget,
        track: TrackSlot,
        player: ExoPlayer,
    ) {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                delay(40L)
                val sourcePos = player.currentPosition
                val elapsedEffective = ((sourcePos - track.trimStartMs) / track.speed).toLong().coerceAtLeast(0L)
                val dur = track.effectiveDurationMs
                if (sourcePos >= track.trimEndMs || player.playbackState == Player.STATE_ENDED) {
                    player.pause()
                    _timeline.value = TimelineState(
                        activeTarget = target,
                        isPlaying = false,
                        positionMs = 0L,
                        durationMs = dur,
                    )
                    break
                } else {
                    _timeline.value = TimelineState(
                        activeTarget = target,
                        isPlaying = true,
                        positionMs = elapsedEffective.coerceAtMost(dur),
                        durationMs = dur,
                    )
                }
            }
        }
    }

    private fun startMashupAt(startPosMs: Long, totalDurationMs: Long) {
        stopPlayersExcept(PlaybackTarget.MASHUP)
        mashupPauseOffsetMs = startPosMs
        mashupStartWallMs = System.currentTimeMillis() - startPosMs

        syncPlayersToMashupTime(startPosMs, forceSeek = true)

        _timeline.value = TimelineState(
            activeTarget = PlaybackTarget.MASHUP,
            isPlaying = true,
            positionMs = startPosMs,
            durationMs = totalDurationMs,
        )

        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                val nowPos = System.currentTimeMillis() - mashupStartWallMs
                val total = MashupTimelineCalculator.computeTotalDurationMs(
                    currentTrack1,
                    currentTrack2,
                    currentConfig,
                )
                if (nowPos >= total) {
                    player1.pause()
                    player2.pause()
                    mashupPauseOffsetMs = 0L
                    _timeline.value = TimelineState(
                        activeTarget = PlaybackTarget.MASHUP,
                        isPlaying = false,
                        positionMs = 0L,
                        durationMs = total,
                    )
                    break
                }

                syncPlayersToMashupTime(nowPos, forceSeek = false)
                _timeline.value = TimelineState(
                    activeTarget = PlaybackTarget.MASHUP,
                    isPlaying = true,
                    positionMs = nowPos,
                    durationMs = total,
                )
                delay(40L)
            }
        }
    }

    private fun syncPlayersToMashupTime(timeMs: Long, forceSeek: Boolean) {
        val d1 = currentTrack1.effectiveDurationMs
        val d2 = currentTrack2.effectiveDurationMs
        val gains = MashupTimelineCalculator.evaluateAtMashupTime(
            timeMs = timeMs,
            d1 = d1,
            d2 = d2,
            track1Volume = currentTrack1.volume,
            track2Volume = currentTrack2.volume,
            config = currentConfig,
        )

        syncSingleDeck(
            player = player1,
            track = currentTrack1,
            active = gains.track1Active,
            gain = gains.gain1,
            offsetEffectiveMs = gains.track1OffsetMs,
            forceSeek = forceSeek,
        )
        syncSingleDeck(
            player = player2,
            track = currentTrack2,
            active = gains.track2Active,
            gain = gains.gain2,
            offsetEffectiveMs = gains.track2OffsetMs,
            forceSeek = forceSeek,
        )
    }

    private fun syncSingleDeck(
        player: ExoPlayer,
        track: TrackSlot,
        active: Boolean,
        gain: Float,
        offsetEffectiveMs: Long,
        forceSeek: Boolean,
    ) {
        if (!active) {
            if (player.isPlaying) player.pause()
            player.volume = 0f
            return
        }

        player.volume = gain.coerceIn(0f, 1.0f)
        player.setPlaybackSpeed(track.speed)
        val expectedSourcePos = (track.trimStartMs + (offsetEffectiveMs * track.speed).toLong())
            .coerceIn(track.trimStartMs, track.trimEndMs)

        val drift = abs(player.currentPosition - expectedSourcePos)
        if (forceSeek || drift > 280L) {
            player.seekTo(expectedSourcePos)
        }
        if (!player.isPlaying) {
            player.play()
        }
    }
}
