package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ExportFormat
import com.example.model.MashupConfig
import com.example.model.MashupMode
import com.example.model.MashupTimelineCalculator
import com.example.model.PlaybackTarget
import com.example.model.TimelineState
import com.example.model.TrackSlot
import com.example.model.formatTimeMs
import com.example.ui.theme.DeckCoral
import com.example.ui.theme.DeckCyan
import com.example.ui.theme.MashupLime
import com.example.ui.theme.MashupLimeInk
import com.example.ui.theme.MashupLimeMuted
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioConsole
import com.example.ui.theme.StudioDeckSurface
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun MashupMixerCard(
    track1: TrackSlot,
    track2: TrackSlot,
    config: MashupConfig,
    timeline: TimelineState,
    bothLoaded: Boolean,
    estimatedDurationMs: Long,
    onModeChange: (MashupMode) -> Unit,
    onTrack2DelayChange: (Long) -> Unit,
    onLoopShorterChange: (Boolean) -> Unit,
    onCrossfadeChange: (Long) -> Unit,
    onOutputTitleChange: (String) -> Unit,
    onFormatChange: (ExportFormat) -> Unit,
    onPlayMashupToggle: () -> Unit,
    onSeekMashup: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMashupPlaying = timeline.activeTarget == PlaybackTarget.MASHUP && timeline.isPlaying
    val currentPosMs = if (timeline.activeTarget == PlaybackTarget.MASHUP) timeline.positionMs else 0L

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = StudioConsole,
        border = BorderStroke(
            width = if (bothLoaded) 1.5.dp else 1.dp,
            color = if (bothLoaded) MashupLime.copy(alpha = 0.45f) else StudioBorder,
        ),
        tonalElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesomeMotion,
                        contentDescription = null,
                        tint = MashupLime,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.mixer_section_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = StudioTextPrimary,
                    )
                }

                if (bothLoaded) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MashupLimeMuted)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = formatTimeMs(estimatedDurationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = MashupLime,
                        )
                    }
                }
            }

            // Combine Mode Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ModePill(
                    title = stringResource(R.string.mode_layer),
                    icon = Icons.Rounded.Layers,
                    selected = config.mode == MashupMode.LAYER,
                    onClick = { onModeChange(MashupMode.LAYER) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_layer_button"),
                )
                ModePill(
                    title = stringResource(R.string.mode_crossfade),
                    icon = Icons.Rounded.CompareArrows,
                    selected = config.mode == MashupMode.CROSSFADE,
                    onClick = { onModeChange(MashupMode.CROSSFADE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_crossfade_button"),
                )
                ModePill(
                    title = stringResource(R.string.mode_sequence),
                    icon = Icons.Rounded.QueueMusic,
                    selected = config.mode == MashupMode.SEQUENCE,
                    onClick = { onModeChange(MashupMode.SEQUENCE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode_sequence_button"),
                )
            }

            // Mode-specific parameters
            when (config.mode) {
                MashupMode.LAYER -> {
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
                            Text(
                                text = stringResource(R.string.label_track2_offset),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioTextPrimary,
                            )
                            Text(
                                text = "+${formatTimeMs(config.track2DelayMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = DeckCoral,
                            )
                        }
                        Slider(
                            value = config.track2DelayMs.toFloat(),
                            onValueChange = { onTrack2DelayChange((it / 500f).roundToInt() * 500L) },
                            valueRange = 0f..30_000f,
                            colors = SliderDefaults.colors(
                                thumbColor = DeckCoral,
                                activeTrackColor = DeckCoral,
                                inactiveTrackColor = StudioElevated,
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.label_loop_shorter),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioTextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = config.loopShorterTrack,
                                onCheckedChange = onLoopShorterChange,
                                modifier = Modifier.testTag("loop_shorter_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MashupLimeInk,
                                    checkedTrackColor = MashupLime,
                                ),
                            )
                        }
                    }
                }

                MashupMode.CROSSFADE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(StudioDeckSurface)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.label_crossfade_duration),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioTextPrimary,
                            )
                            Text(
                                text = "${(config.crossfadeDurationMs / 1000f).roundToInt()}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = MashupLime,
                            )
                        }
                        Slider(
                            value = config.crossfadeDurationMs.toFloat(),
                            onValueChange = { onCrossfadeChange((it / 500f).roundToInt() * 500L) },
                            valueRange = 1000f..12_000f,
                            colors = SliderDefaults.colors(
                                thumbColor = MashupLime,
                                activeTrackColor = MashupLime,
                                inactiveTrackColor = StudioElevated,
                            ),
                        )
                    }
                }

                MashupMode.SEQUENCE -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(StudioDeckSurface)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = "Track 1 plays completely, then transitions straight into Track 2.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioTextSecondary,
                        )
                    }
                }
            }

            // Live Combined Timeline + Preview Player
            if (!bothLoaded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(StudioDeckSurface)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.preview_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextSecondary,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(StudioDeckSurface)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.preview_mashup_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = StudioTextPrimary,
                        )
                        Text(
                            text = "${formatTimeMs(currentPosMs)} / ${formatTimeMs(estimatedDurationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MashupLime,
                        )
                    }

                    CombinedTimelineCanvas(
                        track1 = track1,
                        track2 = track2,
                        config = config,
                        totalDurationMs = estimatedDurationMs,
                        playheadMs = currentPosMs,
                        onSeek = onSeekMashup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                    )

                    Button(
                        onClick = onPlayMashupToggle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("play_mashup_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMashupPlaying) StudioElevated else MashupLimeMuted,
                            contentColor = MashupLime,
                        ),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = if (isMashupPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isMashupPlaying) {
                                stringResource(R.string.action_pause_mashup)
                            } else {
                                stringResource(R.string.action_play_mashup)
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            // Output Filename & Format
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = config.outputTitle,
                    onValueChange = onOutputTitleChange,
                    label = { Text(stringResource(R.string.label_output_name)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("output_title_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MashupLime,
                        unfocusedBorderColor = StudioBorder,
                        focusedLabelColor = MashupLime,
                        unfocusedLabelColor = StudioTextSecondary,
                        focusedTextColor = StudioTextPrimary,
                        unfocusedTextColor = StudioTextPrimary,
                        cursorColor = MashupLime,
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.label_format),
                        style = MaterialTheme.typography.bodyMedium,
                        color = StudioTextSecondary,
                    )
                    ExportFormat.entries.forEach { format ->
                        val selected = config.exportFormat == format
                        FilterChip(
                            selected = selected,
                            onClick = { onFormatChange(format) },
                            label = {
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            modifier = Modifier.testTag("format_${format.extension}_chip"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MashupLimeMuted,
                                selectedLabelColor = MashupLime,
                                containerColor = StudioDeckSurface,
                                labelColor = StudioTextSecondary,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = StudioBorder,
                                selectedBorderColor = MashupLime,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModePill(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(56.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MashupLimeMuted else StudioDeckSurface,
        border = BorderStroke(1.dp, if (selected) MashupLime else StudioBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MashupLime else StudioTextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) MashupLime else StudioTextSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CombinedTimelineCanvas(
    track1: TrackSlot,
    track2: TrackSlot,
    config: MashupConfig,
    totalDurationMs: Long,
    playheadMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeTotal = max(1L, totalDurationMs).toFloat()
    val d1 = track1.effectiveDurationMs
    val d2 = track2.effectiveDurationMs

    Canvas(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(StudioObsidian)
            .pointerInput(totalDurationMs) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onSeek((frac * totalDurationMs).toLong())
                }
            },
    ) {
        val pad = 8.dp.toPx()
        val laneH = (size.height - pad * 3f) / 2f

        // Track 1 block(s)
        val t1Width = (d1 / safeTotal) * size.width
        drawRoundRect(
            color = DeckCyan.copy(alpha = 0.85f),
            topLeft = Offset(0f, pad),
            size = Size(t1Width.coerceAtLeast(4f), laneH),
            cornerRadius = CornerRadius(6f, 6f),
        )
        if (config.mode == MashupMode.LAYER && config.loopShorterTrack && d1 < totalDurationMs && d1 > 0L) {
            var cursor = d1
            while (cursor < totalDurationMs) {
                val x = (cursor / safeTotal) * size.width
                val w = (minOf(d1, totalDurationMs - cursor) / safeTotal) * size.width
                drawRoundRect(
                    color = DeckCyan.copy(alpha = 0.42f),
                    topLeft = Offset(x, pad),
                    size = Size(w.coerceAtLeast(3f), laneH),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                cursor += d1
            }
        }

        // Track 2 block(s)
        val xf = MashupTimelineCalculator.computeEffectiveCrossfadeMs(d1, d2, config.crossfadeDurationMs)
        val t2StartMs = when (config.mode) {
            MashupMode.LAYER -> config.track2DelayMs
            MashupMode.CROSSFADE -> d1 - xf
            MashupMode.SEQUENCE -> d1
        }
        val t2StartX = (t2StartMs / safeTotal) * size.width
        val t2Width = (d2 / safeTotal) * size.width
        val lane2Top = pad * 2f + laneH

        drawRoundRect(
            color = DeckCoral.copy(alpha = 0.85f),
            topLeft = Offset(t2StartX, lane2Top),
            size = Size(t2Width.coerceAtLeast(4f), laneH),
            cornerRadius = CornerRadius(6f, 6f),
        )
        if (config.mode == MashupMode.LAYER && config.loopShorterTrack && (t2StartMs + d2) < totalDurationMs && d2 > 0L) {
            var cursor = t2StartMs + d2
            while (cursor < totalDurationMs) {
                val x = (cursor / safeTotal) * size.width
                val w = (minOf(d2, totalDurationMs - cursor) / safeTotal) * size.width
                drawRoundRect(
                    color = DeckCoral.copy(alpha = 0.42f),
                    topLeft = Offset(x, lane2Top),
                    size = Size(w.coerceAtLeast(3f), laneH),
                    cornerRadius = CornerRadius(6f, 6f),
                )
                cursor += d2
            }
        }

        // Playhead
        val playX = (playheadMs / safeTotal).coerceIn(0f, 1f) * size.width
        drawLine(
            color = MashupLime,
            start = Offset(playX, 0f),
            end = Offset(playX, size.height),
            strokeWidth = 3.dp.toPx(),
        )
        drawCircle(
            color = MashupLime,
            radius = 5.dp.toPx(),
            center = Offset(playX, 6.dp.toPx()),
        )
    }
}
