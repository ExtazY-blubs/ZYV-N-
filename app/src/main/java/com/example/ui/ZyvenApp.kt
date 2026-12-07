package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.LiquidGlassDock3
import com.example.ui.components.LiquidGlassDock5
import com.example.ui.screens.DeckPlayerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.VaultGridScreen
import com.example.ui.sheets.AudiophileDspSheetContent
import com.example.ui.sheets.DownloadsCacheSheetContent
import com.example.ui.sheets.FullPlayerSheetContent
import com.example.ui.sheets.LikedSongsSheetContent
import com.example.ui.sheets.MultiQueueSheetContent
import com.example.ui.sheets.ProfileSettingsSheetContent
import com.example.ui.sheets.QuickAddSheetContent
import com.example.ui.sheets.SmartAudioSheetContent
import com.example.ui.sheets.SmartMatchSheetContent
import com.example.ui.sheets.SourceHubSheetContent
import com.example.ui.sheets.TrackContextSheetContent
import com.example.ui.sheets.VoiceLiveSheetContent
import com.example.ui.theme.DotGothicFont
import com.example.ui.theme.SmokedObsidian
import com.example.ui.theme.ZyvenAppTheme
import com.example.ui.theme.ZyvenTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZyvenAppRoot(
    viewModel: ZyvenViewModel,
    onSystemDarkChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val activeSheet by viewModel.activeSheet.collectAsStateWithLifecycle()
    val vaultTab by viewModel.vaultTab.collectAsStateWithLifecycle()
    val vaultGridMode by viewModel.vaultGridMode.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchFocusTrigger by viewModel.searchFocusTrigger.collectAsStateWithLifecycle()
    val scrollTopTrigger by viewModel.scrollTopTrigger.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val deckIndex by viewModel.deckIndex.collectAsStateWithLifecycle()
    val isBsideFlipped by viewModel.isBsideFlipped.collectAsStateWithLifecycle()
    val forensicsReport by viewModel.forensicsReport.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyricsLines.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isSyncingOnline by viewModel.isSyncingOnline.collectAsStateWithLifecycle()
    val needsNotificationPerm by viewModel.needsNotificationPermission.collectAsStateWithLifecycle()

    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val filteredVaultTracks by viewModel.filteredVaultTracks.collectAsStateWithLifecycle()
    val likedTracks by viewModel.likedTracks.collectAsStateWithLifecycle()
    val cachedTracks by viewModel.cachedTracks.collectAsStateWithLifecycle()
    val totalCachedBytes by viewModel.totalCachedBytes.collectAsStateWithLifecycle()
    val allPlaylists by viewModel.allPlaylists.collectAsStateWithLifecycle()
    val queues by viewModel.queues.collectAsStateWithLifecycle()
    val capsules by viewModel.capsules.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val downloadsPaused by viewModel.downloadsPaused.collectAsStateWithLifecycle()
    val syncMetrics by viewModel.syncMetrics.collectAsStateWithLifecycle()
    val sensorTelemetry by viewModel.sensorTelemetry.collectAsStateWithLifecycle()
    val gravityCoords by viewModel.gravityCoords.collectAsStateWithLifecycle()
    val musicGenState by viewModel.musicGenState.collectAsStateWithLifecycle()
    val smartMatchState by viewModel.smartMatchState.collectAsStateWithLifecycle()
    val voiceLiveState by viewModel.voiceLiveState.collectAsStateWithLifecycle()

    // Strict on-demand runtime permission launchers (zero cold-launch popups!)
    var promptedNotifOnce by remember { mutableStateOf(false) }
    var selectedSmartMatchBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> viewModel.consumeNotificationPromptFlag() }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.scanLocalStorage()
        else viewModel.showBanner("Audio permission denied — use URL or SAF import")
    }

    val activityRecLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.setSensorOption(stride = true)
        else viewModel.showBanner("Activity recognition denied — Stride-Sync stays off")
    }

    val recordAudioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startVoiceConversation()
        else viewModel.showBanner("Microphone permission is needed for Live Voice DJ")
    }

    // Zero-permission Android Photo Picker for cover art Smart Match (scaled <= 1024px)
    val coverArtPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val raw = BitmapFactory.decodeStream(stream)
                            if (raw != null && (raw.width > 1024 || raw.height > 1024)) {
                                val scale = 1024f / maxOf(raw.width, raw.height)
                                Bitmap.createScaledBitmap(
                                    raw,
                                    (raw.width * scale).toInt().coerceAtLeast(1),
                                    (raw.height * scale).toInt().coerceAtLeast(1),
                                    true
                                )
                            } else raw
                        }
                    }.getOrNull()
                }
                if (bmp != null) {
                    selectedSmartMatchBitmap = bmp
                    viewModel.showBanner("Cover art loaded for Smart Match")
                }
            }
        }
    }

    // 1-Click SAF JSON Export & Backup/M3U8 Restore launchers
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.exportBackupJson()
                withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                }
                viewModel.showBanner("Exported ZYVÉN JSON backup")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (!content.isNullOrBlank()) {
                    viewModel.importBackupOrM3u(content)
                }
            }
        }
    }

    // Request POST_NOTIFICATIONS only on first user-initiated playback (API 33+)
    LaunchedEffect(needsNotificationPerm) {
        if (needsNotificationPerm && !promptedNotifOnce) {
            promptedNotifOnce = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.consumeNotificationPromptFlag()
                }
            } else {
                viewModel.consumeNotificationPromptFlag()
            }
        }
    }

    val requestLocalAudioScan: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) viewModel.scanLocalStorage()
            else audioPermLauncher.launch(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            viewModel.scanLocalStorage()
        }
    }

    val requestStrideSyncToggle: (Boolean) -> Unit = { enable ->
        if (!enable) {
            viewModel.setSensorOption(stride = false)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) viewModel.setSensorOption(stride = true)
            else activityRecLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        } else {
            viewModel.setSensorOption(stride = true)
        }
    }

    val requestVoiceConversationStart: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.startVoiceConversation()
        else recordAudioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    ZyvenAppTheme(themeMode = prefs.themeMode) {
        val palette = ZyvenTheme.colors
        LaunchedEffect(palette.isDark) {
            onSystemDarkChanged(palette.isDark)
        }

        // Handle hardware/gesture back cleanly on sub-screens
        BackHandler(enabled = currentScreen != PrimaryScreen.HOME && activeSheet == ActiveSheet.None) {
            viewModel.navigateTo(PrimaryScreen.HOME)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.bgCanvas),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
            ) {
                // Primary Pixel-Locked Screen Canvas
                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(180)) },
                    label = "primaryScreenTransition"
                ) { screen ->
                    when (screen) {
                        PrimaryScreen.HOME -> {
                            val hero = remember(allPlaylists) { allPlaylists.filter { it.section == "HERO" } }
                            val blast = remember(allPlaylists) { allPlaylists.filter { it.section == "BLAST" } }
                            val dayPl = remember(allPlaylists) { allPlaylists.filter { it.section == "DAY_PLAYLIST" } }
                            HomeScreen(
                                heroPlaylists = hero,
                                blastPlaylists = blast,
                                dayPlaylists = dayPl,
                                scrollTopTrigger = scrollTopTrigger,
                                onAvatarTap = { viewModel.openSheet(ActiveSheet.ProfileSettings) },
                                onAvatarLongPress = { viewModel.toggleDayNightInstant(palette.isDark) },
                                onLogoTap = { viewModel.scrollCurrentToTop() },
                                onLogoLongPress = { viewModel.toggleDayNightInstant(palette.isDark) },
                                onBellTap = { viewModel.openSheet(ActiveSheet.DownloadsCache) },
                                onBellLongPress = { viewModel.togglePauseDownloads() },
                                onPlaylistPlay = { viewModel.playPlaylist(it) },
                                onPlaylistOpenDeck = {
                                    viewModel.playPlaylist(it)
                                    viewModel.navigateTo(PrimaryScreen.DECK)
                                }
                            )
                        }

                        PrimaryScreen.DECK -> {
                            DeckPlayerScreen(
                                tracks = allTracks,
                                deckIndex = deckIndex,
                                playback = playback,
                                connectedSourceLabel = prefs.connectedSourceLabel,
                                isBsideFlipped = isBsideFlipped,
                                forensicsReport = forensicsReport,
                                scrollTopTrigger = scrollTopTrigger,
                                onBackClick = { viewModel.navigateTo(PrimaryScreen.HOME) },
                                onLogoTap = { viewModel.scrollCurrentToTop() },
                                onLogoLongPress = { viewModel.toggleDayNightInstant(palette.isDark) },
                                onPlanetTap = { viewModel.openSheet(ActiveSheet.SmartAudio) },
                                onPlanetLongPress = { viewModel.toggleSmartCrossfadeQuick() },
                                onSourcePillTap = { viewModel.openSheet(ActiveSheet.SourceHub) },
                                onSourcePillLongPress = { viewModel.syncOnlineNow() },
                                onDeckSnap = { idx -> viewModel.onDeckSnappedTo(idx, allTracks) },
                                onCenterCardTap = { viewModel.openSheet(ActiveSheet.FullPlayer) },
                                onFlipToggle = { viewModel.toggleBsideFlip() },
                                onTrackContextOpen = { track -> viewModel.openSheet(ActiveSheet.TrackContext(track)) },
                                onPrevClick = { viewModel.skipPrevious() },
                                onPlayPauseClick = { viewModel.togglePlayPause() },
                                onNextClick = { viewModel.skipNext() },
                                onSwipeUpFullPlayer = { viewModel.openSheet(ActiveSheet.FullPlayer) },
                                onFlywheelRotate = { d, v -> viewModel.onFlywheelRotate(d, v) },
                                onFlywheelRelease = { viewModel.onFlywheelRelease() },
                                onRankedCardClick = { track ->
                                    viewModel.playTrack(track, allTracks)
                                }
                            )
                        }

                        PrimaryScreen.VAULT -> {
                            VaultGridScreen(
                                tracks = filteredVaultTracks,
                                playlists = allPlaylists,
                                activeTab = vaultTab,
                                gridMode = vaultGridMode,
                                searchQuery = searchQuery,
                                searchFocusTrigger = searchFocusTrigger,
                                onSortClick = { viewModel.cycleSortOrder() },
                                onTabSelected = { viewModel.setVaultTab(it) },
                                onGridCycleClick = { viewModel.cycleGridMode() },
                                onGridLongPressFolders = { viewModel.jumpToFoldersMode() },
                                onSearchQueryChange = { viewModel.onSearchQueryChanged(it) },
                                onTrackClick = { track ->
                                    viewModel.playTrack(track, filteredVaultTracks.ifEmpty { allTracks })
                                    viewModel.navigateTo(PrimaryScreen.DECK)
                                },
                                onTrackLongPress = { track -> viewModel.openSheet(ActiveSheet.TrackContext(track)) },
                                onPlaylistClick = { pl ->
                                    viewModel.playPlaylist(pl)
                                    viewModel.navigateTo(PrimaryScreen.DECK)
                                }
                            )
                        }
                    }
                }

                // Floating Pixel-Locked Liquid-Glass Bottom Dock (Dock5 on Home/Deck, Dock3 on Vault)
                if (currentScreen == PrimaryScreen.VAULT) {
                    LiquidGlassDock3(
                        isPlaying = playback.isPlaying,
                        onLayersClick = { viewModel.navigateTo(PrimaryScreen.HOME) },
                        onQueueClick = { viewModel.openSheet(ActiveSheet.MultiQueue) },
                        onVinylClick = { viewModel.openSheet(ActiveSheet.FullPlayer) },
                        onVinylLongPress = { viewModel.togglePlayPause() },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                } else {
                    LiquidGlassDock5(
                        activeScreen = currentScreen,
                        onHomeClick = { viewModel.navigateTo(PrimaryScreen.HOME) },
                        onDeckToggleClick = { viewModel.toggleDeckAndVault() },
                        onHeartLongPress = { viewModel.openSheet(ActiveSheet.LikedSongs) },
                        onAddClick = { viewModel.openSheet(ActiveSheet.QuickAdd) },
                        onAddLongPress = { viewModel.quickAddCurrentToPlaylist() },
                        onDiamondClick = { viewModel.openSheet(ActiveSheet.AudiophileDsp) },
                        onDiamondLongPress = { viewModel.toggleEqBypass() },
                        onSearchClick = { viewModel.openSearchVault() },
                        onSearchLongPress = { viewModel.openSheet(ActiveSheet.VoiceLive) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                // Ephemeral Dot-Matrix Telemetry Toast (only appears briefly on explicit actions)
                AnimatedVisibility(
                    visible = statusBanner != null,
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 62.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(SmokedObsidian.copy(alpha = 0.92f))
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            fontFamily = DotGothicFont,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Precision Frosted Modal Bottom Sheets
        if (activeSheet != ActiveSheet.None) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { viewModel.closeSheet() },
                sheetState = sheetState,
                containerColor = palette.bgCanvas,
                contentColor = palette.inkPrimary,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            ) {
                when (val sheet = activeSheet) {
                    ActiveSheet.ProfileSettings -> ProfileSettingsSheetContent(
                        prefs = prefs,
                        totalTracks = allTracks.size,
                        cachedBytes = totalCachedBytes,
                        metrics = syncMetrics,
                        capsules = capsules,
                        onSelectTheme = { viewModel.setThemeMode(it) },
                        onToggleOfflineFirst = { viewModel.setOfflineFirstMode(it) },
                        onToggleScrobble = { viewModel.setScrobbleListenBrainz(it) },
                        onScanLocal = requestLocalAudioScan,
                        onPlayMemoryReel = {
                            viewModel.closeSheet()
                            viewModel.playMemoryReel()
                        },
                        onDeleteCapsule = { viewModel.deleteCapsule(it) },
                        onExportBackup = { exportBackupLauncher.launch("zyven_backup.json") },
                        onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "audio/x-mpegurl", "text/*")) }
                    )

                    ActiveSheet.DownloadsCache -> DownloadsCacheSheetContent(
                        cachedTracks = cachedTracks,
                        uncachedTracks = allTracks.filterNot { it.isCachedOffline },
                        totalCachedBytes = totalCachedBytes,
                        cacheCapMb = prefs.cacheCapMb,
                        downloads = downloads,
                        downloadsPaused = downloadsPaused,
                        onSetCapMb = { viewModel.setCacheCapMb(it) },
                        onTogglePauseAll = { viewModel.togglePauseDownloads() },
                        onPinTrack = { viewModel.pinTrackOffline(it) },
                        onRemoveCachedTrack = { viewModel.removeOfflineTrack(it) }
                    )

                    ActiveSheet.SmartAudio -> SmartAudioSheetContent(
                        tracks = allTracks,
                        gravityX = gravityCoords.first,
                        gravityY = gravityCoords.second,
                        prefs = prefs,
                        telemetry = sensorTelemetry,
                        onGravityChange = { x, y -> viewModel.updateGravityReticle(x, y) },
                        onToggleStrideSync = requestStrideSyncToggle,
                        onToggleFaceDownSleep = { viewModel.setSensorOption(faceDown = it) },
                        onTogglePocketChord = { viewModel.setSensorOption(pocket = it) },
                        onSpeedPitchChange = { s, p -> viewModel.setSpeedPitch(s, p) },
                        onOpenSmartMatch = { viewModel.openSheet(ActiveSheet.SmartMatch) },
                        onOpenVoiceLive = { viewModel.openSheet(ActiveSheet.VoiceLive) }
                    )

                    ActiveSheet.SourceHub -> SourceHubSheetContent(
                        activeSourceLabel = prefs.connectedSourceLabel,
                        isSyncing = isSyncingOnline,
                        savedPluginJson = prefs.activePluginJson,
                        onSelectSource = { viewModel.connectSource(it) },
                        onSyncNow = { viewModel.syncOnlineNow() },
                        onSavePluginJson = { viewModel.savePluginJson(it) }
                    )

                    ActiveSheet.QuickAdd -> QuickAddSheetContent(
                        musicGenState = musicGenState,
                        onGenerateMusic = { p, mode, bpm -> viewModel.generateMusicWithLyria(p, mode, bpm) },
                        onPlayGeneratedTrack = { track ->
                            viewModel.playTrack(track, listOf(track) + allTracks)
                            viewModel.closeSheet()
                        },
                        onResetMusicGen = { viewModel.resetMusicGenState() },
                        onCreatePlaylist = { t, sub, smart, rule ->
                            viewModel.createPlaylist(t, sub, smart, rule)
                            viewModel.closeSheet()
                        },
                        onImportUrl = { url, title, artist ->
                            viewModel.importStreamUrl(url, title, artist)
                            viewModel.closeSheet()
                        },
                        onScanLocalStorage = requestLocalAudioScan
                    )

                    ActiveSheet.AudiophileDsp -> AudiophileDspSheetContent(
                        currentTrack = playback.currentTrack,
                        prefs = prefs,
                        onToggleEqBypass = { viewModel.toggleEqBypass() },
                        onUpdateEqBand = { idx, db -> viewModel.updateEqBand(idx, db) },
                        onApplyAutoEq = { viewModel.applyAutoEqPreset(it) },
                        onSetOutputProfile = { viewModel.setOutputProfile(it) },
                        onSetReplayGain = { en, db -> viewModel.setReplayGain(en, db) },
                        onSetSmartCrossfade = { en, sec, trim -> viewModel.setSmartCrossfade(en, sec, trim) }
                    )

                    ActiveSheet.FullPlayer -> FullPlayerSheetContent(
                        playback = playback,
                        lyrics = lyrics,
                        forensics = forensicsReport,
                        onPlayPause = { viewModel.togglePlayPause() },
                        onPrev = { viewModel.skipPrevious() },
                        onNext = { viewModel.skipNext() },
                        onSeek = { viewModel.seekTo(it) },
                        onFlywheelRotate = { d, v -> viewModel.onFlywheelRotate(d, v) },
                        onFlywheelRelease = { viewModel.onFlywheelRelease() },
                        onToggleLike = { viewModel.toggleLikeTrack(it) },
                        onPinOffline = { viewModel.pinTrackOffline(it) },
                        onCaptureCapsule = { note -> viewModel.captureSonicCapsule(note) },
                        onMatchSimilar = {
                            viewModel.openSheet(ActiveSheet.SmartMatch)
                            viewModel.runSmartMatchForCurrentTrack()
                        }
                    )

                    ActiveSheet.MultiQueue -> MultiQueueSheetContent(
                        playback = playback,
                        savedQueues = queues,
                        onPlayTrackFromQueue = { track ->
                            viewModel.playTrack(track, playback.queue)
                        },
                        onSaveQueueSnapshot = { viewModel.saveCurrentQueueSnapshot(it) },
                        onLoadSavedQueue = { viewModel.loadSavedQueue(it) },
                        onDeleteSavedQueue = { viewModel.deleteSavedQueue(it) }
                    )

                    is ActiveSheet.TrackContext -> TrackContextSheetContent(
                        track = sheet.track,
                        onAddToQueue = {
                            viewModel.addTrackToQueue(it)
                            viewModel.closeSheet()
                        },
                        onPinOffline = {
                            viewModel.pinTrackOffline(it)
                            viewModel.closeSheet()
                        },
                        onSaveTags = { t, a, alb, yr ->
                            viewModel.updateTrackTags(sheet.track.id, t, a, alb, yr)
                            viewModel.closeSheet()
                        }
                    )

                    ActiveSheet.LikedSongs -> LikedSongsSheetContent(
                        likedTracks = likedTracks,
                        onPlayTrack = { track ->
                            viewModel.playTrack(track, likedTracks)
                            viewModel.closeSheet()
                        }
                    )

                    ActiveSheet.SmartMatch -> SmartMatchSheetContent(
                        state = smartMatchState,
                        currentTrack = playback.currentTrack,
                        selectedCoverBitmap = selectedSmartMatchBitmap,
                        onPickCoverArt = {
                            coverArtPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClearCoverArt = { selectedSmartMatchBitmap = null },
                        onRunVibeOrArtMatch = { vibe, bmp -> viewModel.runSmartMatchByVibeOrImage(vibe, bmp) },
                        onMatchCurrentTrack = { viewModel.runSmartMatchForCurrentTrack() },
                        onPlayMatch = { track, queue ->
                            viewModel.playTrack(track, queue)
                            viewModel.closeSheet()
                        },
                        onQueueMatch = { track -> viewModel.addTrackToQueue(track) }
                    )

                    ActiveSheet.VoiceLive -> VoiceLiveSheetContent(
                        state = voiceLiveState,
                        currentTrack = playback.currentTrack,
                        onStartVoice = requestVoiceConversationStart,
                        onStopVoice = { viewModel.stopVoiceConversation() },
                        onSendQuickPrompt = { prompt -> viewModel.sendVoiceQuickPrompt(prompt) }
                    )

                    ActiveSheet.None -> Unit
                }
            }
        }
    }
}
