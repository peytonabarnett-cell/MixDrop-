package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ExportState
import com.example.model.StudioTab
import com.example.ui.components.CombineTabContent
import com.example.ui.components.ExportStudioBar
import com.example.ui.components.ExportSuccessCard
import com.example.ui.components.StudioBottomNavigationBar
import com.example.ui.components.StudioHeaderBanner
import com.example.ui.components.StudioNavigationRail
import com.example.ui.components.UploadTabContent
import com.example.ui.theme.MashupLime
import com.example.ui.theme.MashupLimeMuted
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioErrorContainer
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioTextPrimary
import java.io.File

@Composable
fun MashupScreen(
    viewModel: MashupViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    BackHandler(enabled = uiState.activeTab == StudioTab.COMBINE) {
        viewModel.selectTab(StudioTab.UPLOAD)
    }

    val pickTrack1Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.onFilePicked(slotIndex = 1, uri = uri)
        }
    }

    val pickTrack2Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.onFilePicked(slotIndex = 2, uri = uri)
        }
    }

    val saveCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(uiState.config.exportFormat.mimeType),
    ) { destUri ->
        if (destUri != null) {
            viewModel.saveCopyToUri(destUri)
        }
    }

    val supportedMimeTypes = arrayOf("audio/*", "video/*")
    val loadedCount = (if (uiState.track1.isLoaded) 1 else 0) + (if (uiState.track2.isLoaded) 1 else 0)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideLayout = maxWidth >= 720.dp

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioObsidian),
        ) {
            if (isWideLayout) {
                StudioNavigationRail(
                    activeTab = uiState.activeTab,
                    loadedCount = loadedCount,
                    bothLoaded = uiState.bothLoaded,
                    onSelectTab = { viewModel.selectTab(it) },
                )
            }

            Scaffold(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                containerColor = StudioObsidian,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (uiState.activeTab == StudioTab.COMBINE || uiState.bothLoaded) {
                            ExportStudioBar(
                                bothLoaded = uiState.bothLoaded,
                                exportState = uiState.exportState,
                                onExportClick = { viewModel.startExport() },
                                onCancelExport = { viewModel.cancelExport() },
                                includeNavBarInsets = isWideLayout,
                            )
                        }
                        if (!isWideLayout) {
                            StudioBottomNavigationBar(
                                activeTab = uiState.activeTab,
                                loadedCount = loadedCount,
                                bothLoaded = uiState.bothLoaded,
                                onSelectTab = { viewModel.selectTab(it) },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StudioHeaderBanner(
                        hasAnyLoaded = uiState.track1.isLoaded || uiState.track2.isLoaded,
                        onReset = { viewModel.resetStudio() },
                    )

                    Column(
                        modifier = Modifier
                            .widthIn(max = 1040.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        val errorMsg = uiState.bannerError ?: (uiState.exportState as? ExportState.Error)?.message
                        AnimatedVisibility(visible = errorMsg != null) {
                            if (errorMsg != null) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = StudioErrorContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = StudioError,
                                        )
                                        Text(
                                            text = errorMsg,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = StudioTextPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = {
                                            viewModel.clearBanner()
                                            if (uiState.exportState is ExportState.Error) {
                                                viewModel.dismissExportResult()
                                            }
                                        }) {
                                            Text("OK", color = StudioError)
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = uiState.bannerNotice != null) {
                            uiState.bannerNotice?.let { notice ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MashupLimeMuted,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = notice,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MashupLime,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = { viewModel.clearBanner() }) {
                                            Text("OK", color = MashupLime)
                                        }
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = uiState.exportState is ExportState.Success) {
                            val success = uiState.exportState as? ExportState.Success
                            if (success != null) {
                                ExportSuccessCard(
                                    result = success,
                                    timeline = uiState.timeline,
                                    onPlayToggle = {
                                        viewModel.togglePlayExported(success.cacheFilePath, success.durationMs)
                                    },
                                    onSaveCopyClick = {
                                        saveCopyLauncher.launch(success.fileName)
                                    },
                                    onShareClick = {
                                        val cacheFile = File(success.cacheFilePath)
                                        if (cacheFile.exists()) {
                                            val shareUri = FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                cacheFile,
                                            )
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = success.mimeType
                                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Share Mashup"),
                                            )
                                        }
                                    },
                                    onDismiss = { viewModel.dismissExportResult() },
                                )
                            }
                        }

                        when (uiState.activeTab) {
                            StudioTab.UPLOAD -> {
                                UploadTabContent(
                                    uiState = uiState,
                                    isWideLayout = isWideLayout,
                                    onPickTrack1 = { pickTrack1Launcher.launch(supportedMimeTypes) },
                                    onPickTrack2 = { pickTrack2Launcher.launch(supportedMimeTypes) },
                                    onClearTrack = { viewModel.clearTrack(it) },
                                    onSoloToggle = { viewModel.toggleSoloTrack(it) },
                                    onVolumeChange = { slot, vol -> viewModel.updateVolume(slot, vol) },
                                    onSpeedChange = { slot, spd -> viewModel.updateSpeed(slot, spd) },
                                    onTrimChange = { slot, s, e -> viewModel.updateTrimRange(slot, s, e) },
                                    onGoToCombine = { viewModel.selectTab(StudioTab.COMBINE) },
                                )
                            }

                            StudioTab.COMBINE -> {
                                CombineTabContent(
                                    uiState = uiState,
                                    onGoToUpload = { viewModel.selectTab(StudioTab.UPLOAD) },
                                    onModeChange = { viewModel.updateMode(it) },
                                    onTrack2DelayChange = { viewModel.updateTrack2Delay(it) },
                                    onLoopShorterChange = { viewModel.updateLoopShorter(it) },
                                    onCrossfadeChange = { viewModel.updateCrossfadeDuration(it) },
                                    onOutputTitleChange = { viewModel.updateOutputTitle(it) },
                                    onFormatChange = { viewModel.updateExportFormat(it) },
                                    onPlayMashupToggle = { viewModel.toggleMashupPreview() },
                                    onSeekMashup = { viewModel.seekMashup(it) },
                                    onCombineClick = { viewModel.combineSongs() },
                                    onCancelCombine = { viewModel.cancelCombine() },
                                    onPlayCombinedToggle = { path, dur ->
                                        viewModel.togglePlayExported(path, dur)
                                    },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}
