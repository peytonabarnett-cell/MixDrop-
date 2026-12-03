package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ExportFormat
import com.example.model.MashupMode
import com.example.model.PlaybackTarget
import com.example.model.StudioTab
import com.example.model.TrackSlot
import com.example.model.formatTimeMs
import com.example.ui.MashupUiState
import com.example.ui.theme.DeckCoral
import com.example.ui.theme.DeckCyan
import com.example.ui.theme.MashupLime
import com.example.ui.theme.MashupLimeInk
import com.example.ui.theme.MashupLimeMuted
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioConsole
import com.example.ui.theme.StudioDeckSurface
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary

@Composable
fun UploadTabContent(
    uiState: MashupUiState,
    isWideLayout: Boolean,
    onPickTrack1: () -> Unit,
    onPickTrack2: () -> Unit,
    onClearTrack: (Int) -> Unit,
    onSoloToggle: (Int) -> Unit,
    onVolumeChange: (Int, Float) -> Unit,
    onSpeedChange: (Int, Float) -> Unit,
    onTrimChange: (Int, Long, Long) -> Unit,
    onGoToCombine: () -> Unit,
) {
    if (isWideLayout) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            TrackDeckCard(
                track = uiState.track1,
                isSoloPlaying = uiState.timeline.activeTarget == PlaybackTarget.TRACK_1 &&
                    uiState.timeline.isPlaying,
                soloPositionMs = if (uiState.timeline.activeTarget == PlaybackTarget.TRACK_1) {
                    uiState.timeline.positionMs
                } else {
                    0L
                },
                onUploadClick = onPickTrack1,
                onClearClick = { onClearTrack(1) },
                onSoloToggle = { onSoloToggle(1) },
                onVolumeChange = { onVolumeChange(1, it) },
                onSpeedChange = { onSpeedChange(1, it) },
                onTrimChange = { s, e -> onTrimChange(1, s, e) },
                modifier = Modifier.weight(1f),
            )
            TrackDeckCard(
                track = uiState.track2,
                isSoloPlaying = uiState.timeline.activeTarget == PlaybackTarget.TRACK_2 &&
                    uiState.timeline.isPlaying,
                soloPositionMs = if (uiState.timeline.activeTarget == PlaybackTarget.TRACK_2) {
                    uiState.timeline.positionMs
                } else {
                    0L
                },
                onUploadClick = onPickTrack2,
                onClearClick = { onClearTrack(2) },
                onSoloToggle = { onSoloToggle(2) },
                onVolumeChange = { onVolumeChange(2, it) },
                onSpeedChange = { onSpeedChange(2, it) },
                onTrimChange = { s, e -> onTrimChange(2, s, e) },
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        TrackDeckCard(
            track = uiState.track1,
            isSoloPlaying = uiState.timeline.activeTarget == PlaybackTarget.TRACK_1 &&
                uiState.timeline.isPlaying,
            soloPositionMs = if (uiState.timeline.activeTarget == PlaybackTarget.TRACK_1) {
                uiState.timeline.positionMs
            } else {
                0L
            },
            onUploadClick = onPickTrack1,
            onClearClick = { onClearTrack(1) },
            onSoloToggle = { onSoloToggle(1) },
            onVolumeChange = { onVolumeChange(1, it) },
            onSpeedChange = { onSpeedChange(1, it) },
            onTrimChange = { s, e -> onTrimChange(1, s, e) },
        )
        TrackDeckCard(
            track = uiState.track2,
            isSoloPlaying = uiState.timeline.activeTarget == PlaybackTarget.TRACK_2 &&
                uiState.timeline.isPlaying,
            soloPositionMs = if (uiState.timeline.activeTarget == PlaybackTarget.TRACK_2) {
                uiState.timeline.positionMs
            } else {
                0L
            },
            onUploadClick = onPickTrack2,
            onClearClick = { onClearTrack(2) },
            onSoloToggle = { onSoloToggle(2) },
            onVolumeChange = { onVolumeChange(2, it) },
            onSpeedChange = { onSpeedChange(2, it) },
            onTrimChange = { s, e -> onTrimChange(2, s, e) },
        )
    }

    AnimatedVisibility(visible = uiState.bothLoaded) {
        Button(
            onClick = onGoToCombine,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("go_to_combine_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = MashupLimeMuted,
                contentColor = MashupLime,
            ),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(
                text = stringResource(R.string.action_next_combine),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun CombineTabContent(
    uiState: MashupUiState,
    onGoToUpload: () -> Unit,
    onModeChange: (MashupMode) -> Unit,
    onTrack2DelayChange: (Long) -> Unit,
    onLoopShorterChange: (Boolean) -> Unit,
    onCrossfadeChange: (Long) -> Unit,
    onOutputTitleChange: (String) -> Unit,
    onFormatChange: (ExportFormat) -> Unit,
    onPlayMashupToggle: () -> Unit,
    onSeekMashup: (Long) -> Unit,
    onCombineClick: () -> Unit,
    onCancelCombine: () -> Unit,
    onPlayCombinedToggle: (String, Long) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TrackSummaryPill(
            track = uiState.track1,
            accent = DeckCyan,
            onClick = onGoToUpload,
            modifier = Modifier.weight(1f),
        )
        TrackSummaryPill(
            track = uiState.track2,
            accent = DeckCoral,
            onClick = onGoToUpload,
            modifier = Modifier.weight(1f),
        )
    }

    if (!uiState.bothLoaded) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = StudioConsole,
            border = BorderStroke(1.dp, StudioBorder),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = MashupLime,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = stringResource(R.string.combine_need_two_tracks),
                    style = MaterialTheme.typography.bodyLarge,
                    color = StudioTextSecondary,
                )
                OutlinedButton(
                    onClick = onGoToUpload,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("back_to_upload_button"),
                    border = BorderStroke(1.dp, MashupLime),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MashupLime),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.tab_upload))
                }
            }
        }
    } else {
        MashupMixerCard(
            track1 = uiState.track1,
            track2 = uiState.track2,
            config = uiState.config,
            timeline = uiState.timeline,
            bothLoaded = uiState.bothLoaded,
            estimatedDurationMs = uiState.estimatedMashupDurationMs,
            onModeChange = onModeChange,
            onTrack2DelayChange = onTrack2DelayChange,
            onLoopShorterChange = onLoopShorterChange,
            onCrossfadeChange = onCrossfadeChange,
            onOutputTitleChange = onOutputTitleChange,
            onFormatChange = onFormatChange,
            onPlayMashupToggle = onPlayMashupToggle,
            onSeekMashup = onSeekMashup,
        )

        CombineActionCard(
            combineState = uiState.combineState,
            isUpToDate = uiState.isCombinedUpToDate,
            timeline = uiState.timeline,
            onCombineClick = onCombineClick,
            onCancelCombine = onCancelCombine,
            onPlayCombinedToggle = onPlayCombinedToggle,
        )
    }
}

@Composable
private fun TrackSummaryPill(
    track: TrackSlot,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("summary_track_${track.slotIndex}"),
        shape = MaterialTheme.shapes.medium,
        color = StudioDeckSurface,
        border = BorderStroke(1.dp, if (track.isLoaded) accent.copy(alpha = 0.5f) else StudioBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (track.isLoaded) accent else StudioTextSecondary.copy(alpha = 0.4f)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (track.isLoaded) track.displayName else "Track ${track.slotIndex} missing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (track.isLoaded) StudioTextPrimary else StudioTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (track.isLoaded) formatTimeMs(track.effectiveDurationMs) else "Tap to upload",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (track.isLoaded) accent else StudioTextSecondary,
                )
            }
        }
    }
}

@Composable
fun StudioBottomNavigationBar(
    activeTab: StudioTab,
    loadedCount: Int,
    bothLoaded: Boolean,
    onSelectTab: (StudioTab) -> Unit,
) {
    NavigationBar(
        containerColor = StudioConsole,
        contentColor = StudioTextPrimary,
        tonalElevation = 8.dp,
    ) {
        NavigationBarItem(
            selected = activeTab == StudioTab.UPLOAD,
            onClick = { onSelectTab(StudioTab.UPLOAD) },
            modifier = Modifier.testTag("nav_tab_upload"),
            icon = {
                BadgedBox(
                    badge = {
                        if (loadedCount > 0) {
                            Badge(
                                containerColor = if (bothLoaded) MashupLime else DeckCyan,
                                contentColor = MashupLimeInk,
                            ) {
                                Text("$loadedCount/2")
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = stringResource(R.string.tab_upload),
                    )
                }
            },
            label = {
                Text(
                    text = stringResource(R.string.tab_upload),
                    style = MaterialTheme.typography.labelLarge,
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MashupLime,
                selectedTextColor = MashupLime,
                indicatorColor = MashupLimeMuted,
                unselectedIconColor = StudioTextSecondary,
                unselectedTextColor = StudioTextSecondary,
            ),
        )

        NavigationBarItem(
            selected = activeTab == StudioTab.COMBINE,
            onClick = { onSelectTab(StudioTab.COMBINE) },
            modifier = Modifier.testTag("nav_tab_combine"),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesomeMotion,
                    contentDescription = stringResource(R.string.tab_combine),
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.tab_combine),
                    style = MaterialTheme.typography.labelLarge,
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MashupLime,
                selectedTextColor = MashupLime,
                indicatorColor = MashupLimeMuted,
                unselectedIconColor = StudioTextSecondary,
                unselectedTextColor = StudioTextSecondary,
            ),
        )
    }
}

@Composable
fun StudioNavigationRail(
    activeTab: StudioTab,
    loadedCount: Int,
    bothLoaded: Boolean,
    onSelectTab: (StudioTab) -> Unit,
) {
    NavigationRail(
        containerColor = StudioConsole,
        contentColor = StudioTextPrimary,
        modifier = Modifier.statusBarsPadding(),
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        NavigationRailItem(
            selected = activeTab == StudioTab.UPLOAD,
            onClick = { onSelectTab(StudioTab.UPLOAD) },
            modifier = Modifier.testTag("nav_tab_upload"),
            icon = {
                BadgedBox(
                    badge = {
                        if (loadedCount > 0) {
                            Badge(
                                containerColor = if (bothLoaded) MashupLime else DeckCyan,
                                contentColor = MashupLimeInk,
                            ) {
                                Text("$loadedCount/2")
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = stringResource(R.string.tab_upload),
                    )
                }
            },
            label = { Text(stringResource(R.string.tab_upload)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MashupLime,
                selectedTextColor = MashupLime,
                indicatorColor = MashupLimeMuted,
                unselectedIconColor = StudioTextSecondary,
                unselectedTextColor = StudioTextSecondary,
            ),
        )

        NavigationRailItem(
            selected = activeTab == StudioTab.COMBINE,
            onClick = { onSelectTab(StudioTab.COMBINE) },
            modifier = Modifier.testTag("nav_tab_combine"),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesomeMotion,
                    contentDescription = stringResource(R.string.tab_combine),
                )
            },
            label = { Text(stringResource(R.string.tab_combine)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MashupLime,
                selectedTextColor = MashupLime,
                indicatorColor = MashupLimeMuted,
                unselectedIconColor = StudioTextSecondary,
                unselectedTextColor = StudioTextSecondary,
            ),
        )
    }
}

@Composable
fun StudioHeaderBanner(
    hasAnyLoaded: Boolean,
    onReset: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_wave_1796308242484),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            alpha = 0.52f,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            StudioObsidian.copy(alpha = 0.45f),
                            StudioObsidian.copy(alpha = 0.78f),
                            StudioObsidian,
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MashupLimeMuted),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = MashupLime,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = StudioTextPrimary,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF1A222F))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.studio_badge_free),
                            style = MaterialTheme.typography.labelSmall,
                            color = MashupLime,
                        )
                    }
                    if (hasAnyLoaded) {
                        TextButton(
                            onClick = onReset,
                            modifier = Modifier.testTag("reset_studio_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = StudioTextSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.action_reset_studio),
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioTextSecondary,
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.studio_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = StudioTextSecondary,
            )
        }
    }
}
