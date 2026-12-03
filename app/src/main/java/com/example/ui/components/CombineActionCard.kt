package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CombineState
import com.example.model.PlaybackTarget
import com.example.model.TimelineState
import com.example.model.formatTimeMs
import com.example.ui.theme.DeckCyan
import com.example.ui.theme.MashupLime
import com.example.ui.theme.MashupLimeInk
import com.example.ui.theme.MashupLimeMuted
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioConsole
import com.example.ui.theme.StudioDeckSurface
import com.example.ui.theme.StudioElevated
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary
import kotlin.math.roundToInt

@Composable
fun CombineActionCard(
    combineState: CombineState,
    isUpToDate: Boolean,
    timeline: TimelineState,
    onCombineClick: () -> Unit,
    onCancelCombine: () -> Unit,
    onPlayCombinedToggle: (filePath: String, durationMs: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = combineState as? CombineState.Ready
    val isPlayingCombined = timeline.activeTarget == PlaybackTarget.EXPORTED && timeline.isPlaying

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = StudioConsole,
        border = BorderStroke(
            width = if (ready != null && isUpToDate) 1.5.dp else 1.dp,
            color = if (ready != null && isUpToDate) MashupLime.copy(alpha = 0.7f) else StudioBorder,
        ),
        tonalElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (combineState) {
                is CombineState.Combining -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = combineState.stage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioTextPrimary,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${(combineState.progress * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = MashupLime,
                            )
                            TextButton(
                                onClick = onCancelCombine,
                                modifier = Modifier.testTag("cancel_combine_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.export_cancel),
                                    color = StudioTextSecondary,
                                )
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { combineState.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(MaterialTheme.shapes.small),
                        color = MashupLime,
                        trackColor = StudioElevated,
                    )
                }

                is CombineState.Ready -> {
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
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MashupLime,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(R.string.combined_song_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioTextPrimary,
                            )
                        }
                        Text(
                            text = if (isUpToDate) "Up to date" else "Settings changed",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUpToDate) MashupLime else DeckCyan,
                        )
                    }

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
                                text = combineState.fileName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${formatTimeMs(combineState.durationMs)} • ${formatCombinedBytes(combineState.sizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeckCyan,
                            )
                        }

                        CombinedWaveformCanvas(
                            waveform = combineState.combinedWaveform,
                            progress = if (timeline.activeTarget == PlaybackTarget.EXPORTED && combineState.durationMs > 0L) {
                                (timeline.positionMs.toFloat() / combineState.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    onPlayCombinedToggle(combineState.filePath, combineState.durationMs)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("play_combined_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MashupLimeMuted,
                                    contentColor = MashupLime,
                                ),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(
                                    imageVector = if (isPlayingCombined) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isPlayingCombined) {
                                        stringResource(R.string.action_pause_combined)
                                    } else {
                                        stringResource(R.string.action_play_combined)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }

                            OutlinedButton(
                                onClick = onCombineClick,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("combine_songs_button"),
                                border = BorderStroke(1.dp, StudioBorder),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioTextPrimary),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = stringResource(R.string.action_recombine_songs))
                            }
                        }
                    }
                }

                else -> {
                    if (combineState is CombineState.Error) {
                        Text(
                            text = combineState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioError,
                        )
                    }
                    Button(
                        onClick = onCombineClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("combine_songs_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeckCyan,
                            contentColor = MashupLimeInk,
                        ),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MergeType,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_combine_songs),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CombinedWaveformCanvas(
    waveform: List<Float>,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (waveform.isEmpty()) return@Canvas
        val barCount = waveform.size
        val stepX = size.width / barCount
        val barWidth = (stepX * 0.64f).coerceAtLeast(2f)
        val centerY = size.height / 2f

        waveform.forEachIndexed { idx, amp ->
            val frac = idx.toFloat() / barCount.toFloat()
            val color = if (frac <= progress && progress > 0f) MashupLime else DeckCyan.copy(alpha = 0.72f)
            val barH = (amp * size.height * 0.9f).coerceAtLeast(4f)
            val x = idx * stepX + (stepX - barWidth) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

private fun formatCombinedBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "%.0f KB".format(kb)
    return "%.1f MB".format(kb / 1024.0)
}
