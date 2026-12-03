package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MediaKind
import com.example.model.TrackSlot
import com.example.model.formatTimeMs
import com.example.ui.theme.DeckCoral
import com.example.ui.theme.DeckCoralMuted
import com.example.ui.theme.DeckCyan
import com.example.ui.theme.DeckCyanMuted
import com.example.ui.theme.MashupLime
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioConsole
import com.example.ui.theme.StudioDeckSurface
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import kotlin.math.roundToInt

@Composable
fun TrackDeckCard(
    track: TrackSlot,
    isSoloPlaying: Boolean,
    soloPositionMs: Long,
    onUploadClick: () -> Unit,
    onClearClick: () -> Unit,
    onSoloToggle: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onTrimChange: (Long, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (track.slotIndex == 1) DeckCyan else DeckCoral
    val accentMuted = if (track.slotIndex == 1) DeckCyanMuted else DeckCoralMuted
    val deckLabel = if (track.slotIndex == 1) {
        stringResource(R.string.deck_1_label)
    } else {
        stringResource(R.string.deck_2_label)
    }

    var showFineTune by rememberSaveable(track.slotIndex) { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = StudioConsole,
        border = BorderStroke(
            width = if (track.isLoaded) 1.5.dp else 1.dp,
            color = if (track.isLoaded) accent.copy(alpha = 0.55f) else StudioBorder,
        ),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Deck Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Text(
                        text = deckLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                    )
                    if (track.isLoaded) {
                        val kindIcon = if (track.mediaKind == MediaKind.VIDEO) {
                            Icons.Rounded.VideoFile
                        } else {
                            Icons.Rounded.AudioFile
                        }
                        val kindLabel = if (track.mediaKind == MediaKind.VIDEO) {
                            stringResource(R.string.badge_video)
                        } else {
                            stringResource(R.string.badge_audio)
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(accentMuted)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = kindIcon,
                                contentDescription = kindLabel,
                                tint = accent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = kindLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                            )
                        }
                    }
                }

                if (track.isLoaded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = formatTimeMs(track.effectiveDurationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioTextPrimary,
                        )
                        IconButton(
                            onClick = onClearClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clear_track_${track.slotIndex}_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.remove_file_cd),
                                tint = StudioTextSecondary,
                            )
                        }
                    }
                }
            }

            when {
                track.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(StudioDeckSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "Analyzing audio stream…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioTextSecondary,
                            )
                        }
                    }
                }

                !track.isLoaded -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(StudioDeckSurface)
                            .border(1.dp, StudioBorder, MaterialTheme.shapes.medium)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onUploadClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("upload_track_${track.slotIndex}_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = StudioObsidian,
                            ),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.upload_file_button),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = stringResource(R.string.empty_deck_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioTextSecondary,
                        )
                    }
                }

                else -> {
                    // File title + Audition button + Replace button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = onSoloToggle,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("solo_track_${track.slotIndex}_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (isSoloPlaying) accent else StudioElevated,
                                contentColor = if (isSoloPlaying) StudioObsidian else accent,
                            ),
                        ) {
                            Icon(
                                imageVector = if (isSoloPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isSoloPlaying) {
                                    stringResource(R.string.action_audition_pause)
                                } else {
                                    stringResource(R.string.action_audition_play)
                                },
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${track.sampleRate / 1000}kHz • ${if (track.channelCount == 1) "Mono" else "Stereo"} • ${formatTimeMs(track.trimStartMs)}–${formatTimeMs(track.trimEndMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = onUploadClick,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("replace_track_${track.slotIndex}_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            border = BorderStroke(1.dp, StudioBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioTextPrimary),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.replace_file_button),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    // Waveform Canvas
                    TrackWaveformCanvas(
                        waveform = track.waveform,
                        durationMs = track.durationMs,
                        trimStartMs = track.trimStartMs,
                        trimEndMs = track.trimEndMs,
                        playheadOffsetMs = if (isSoloPlaying) soloPositionMs else null,
                        speed = track.speed,
                        accentColor = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(StudioDeckSurface)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )

                    // Primary Volume Slider + Fine-tune toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.label_volume),
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Slider(
                            value = track.volume,
                            onValueChange = onVolumeChange,
                            valueRange = 0f..1.5f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent,
                                inactiveTrackColor = StudioElevated,
                            ),
                        )
                        Text(
                            text = "${(track.volume * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioTextPrimary,
                            modifier = Modifier.width(44.dp),
                        )
                        FilledTonalIconButton(
                            onClick = { showFineTune = !showFineTune },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("tune_track_${track.slotIndex}_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (showFineTune) accentMuted else StudioElevated,
                                contentColor = if (showFineTune) accent else StudioTextSecondary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Trim and speed controls",
                            )
                        }
                    }

                    // Expandable Trim & Speed Controls
                    AnimatedVisibility(visible = showFineTune) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(StudioDeckSurface)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCut,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.label_trim_range),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = StudioTextPrimary,
                                    )
                                }
                                Text(
                                    text = "${formatTimeMs(track.trimStartMs)} – ${formatTimeMs(track.trimEndMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                )
                            }

                            RangeSlider(
                                value = track.trimStartMs.toFloat()..track.trimEndMs.toFloat(),
                                onValueChange = { range ->
                                    onTrimChange(range.start.toLong(), range.endInclusive.toLong())
                                },
                                valueRange = 0f..track.durationMs.toFloat().coerceAtLeast(1000f),
                                colors = SliderDefaults.colors(
                                    thumbColor = accent,
                                    activeTrackColor = accent,
                                    inactiveTrackColor = StudioElevated,
                                ),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = stringResource(R.string.label_speed),
                                    tint = accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.label_speed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StudioTextPrimary,
                                )
                                Slider(
                                    value = track.speed,
                                    onValueChange = onSpeedChange,
                                    valueRange = 0.75f..1.25f,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = accent,
                                        activeTrackColor = accent,
                                        inactiveTrackColor = StudioElevated,
                                    ),
                                )
                                Text(
                                    text = "%.2fx".format(track.speed),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    modifier = Modifier.width(46.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackWaveformCanvas(
    waveform: List<Float>,
    durationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long,
    playheadOffsetMs: Long?,
    speed: Float,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (waveform.isEmpty() || durationMs <= 0L) return@Canvas
        val barCount = waveform.size
        val stepX = size.width / barCount
        val barWidth = (stepX * 0.62f).coerceAtLeast(2f)
        val centerY = size.height / 2f

        val startFrac = (trimStartMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        val endFrac = (trimEndMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)

        waveform.forEachIndexed { index, amp ->
            val posFrac = index.toFloat() / barCount.toFloat()
            val inTrim = posFrac in startFrac..endFrac
            val barColor = if (inTrim) accentColor else accentColor.copy(alpha = 0.22f)
            val barH = (amp * size.height * 0.92f).coerceAtLeast(4f)
            val x = index * stepX + (stepX - barWidth) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }

        // Trim boundary markers
        val startX = startFrac * size.width
        val endX = endFrac * size.width
        drawLine(
            color = StudioTextPrimary.copy(alpha = 0.7f),
            start = Offset(startX, 0f),
            end = Offset(startX, size.height),
            strokeWidth = 2f,
        )
        drawLine(
            color = StudioTextPrimary.copy(alpha = 0.7f),
            start = Offset(endX, 0f),
            end = Offset(endX, size.height),
            strokeWidth = 2f,
        )

        if (playheadOffsetMs != null) {
            val sourcePos = trimStartMs + (playheadOffsetMs * speed).toLong()
            val playX = (sourcePos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) * size.width
            drawLine(
                color = MashupLime,
                start = Offset(playX, 0f),
                end = Offset(playX, size.height),
                strokeWidth = 3f,
            )
        }
    }
}
