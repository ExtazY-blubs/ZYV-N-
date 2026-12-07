package com.example.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.LyriaDurationMode
import com.example.ai.MusicGenUiState
import com.example.audio.FormatUtils
import com.example.data.local.SonicCapsuleEntity
import com.example.data.local.ThemeMode
import com.example.data.local.TrackEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.DownloadTaskState
import com.example.data.remote.NetworkMetrics
import com.example.ui.components.EditorialCoverArt
import com.example.ui.theme.DotGothicFont
import com.example.ui.theme.PlusJakartaFont
import com.example.ui.theme.SmokedObsidian
import com.example.ui.theme.ZyvenTheme

@Composable
fun ProfileSettingsSheetContent(
    prefs: UserPreferences,
    totalTracks: Int,
    cachedBytes: Long,
    metrics: NetworkMetrics,
    capsules: List<SonicCapsuleEntity>,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleOfflineFirst: (Boolean) -> Unit,
    onToggleScrobble: (Boolean) -> Unit,
    onScanLocal: () -> Unit,
    onPlayMemoryReel: () -> Unit,
    onDeleteCapsule: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit
) {
    val palette = ZyvenTheme.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("profile_settings_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("PROFILE, THEME & SONIC JOURNAL", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)

        // Day | Night | System Theme Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = prefs.themeMode == mode,
                    onClick = { onSelectTheme(mode) },
                    label = {
                        Text(
                            text = when (mode) {
                                ThemeMode.DAY -> "Day"
                                ThemeMode.NIGHT -> "Night OLED"
                                ThemeMode.SYSTEM -> "System"
                            },
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier.weight(1f).testTag("theme_mode_${mode.name.lowercase()}")
                )
            }
        }

        // Offline Caching & Async Processing Telemetry Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SmokedObsidian)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("OFFLINE CACHE & ASYNC ENGINE", fontFamily = DotGothicFont, fontSize = 11.sp, color = Color.White)
                Text(
                    text = if (metrics.isOnline && !prefs.offlineFirstMode) "HYBRID ONLINE" else "OFFLINE READY",
                    fontFamily = DotGothicFont,
                    fontSize = 10.sp,
                    color = Color(0xFF4ADE80)
                )
            }
            Text(
                text = "ROOM INDEX: $totalTracks TRACKS • DISK CACHE: ${FormatUtils.formatBytes(cachedBytes)}",
                fontFamily = DotGothicFont,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.78f)
            )
            Text(
                text = "CACHE HITS: ${metrics.cacheHits} • ASYNC FETCHES: ${metrics.networkFetches} • COROUTINE IO/FFT",
                fontFamily = DotGothicFont,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.65f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Strict Offline-Only Mode", fontSize = 12.sp, color = Color.White)
                Switch(checked = prefs.offlineFirstMode, onCheckedChange = onToggleOfflineFirst)
            }
        }

        // Signature Feature #5: Sonic Polaroids & Memory Reel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surfaceCard)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(palette.telemetryRed))
                    Text("SONIC JOURNAL (${capsules.size})", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.inkPrimary)
                }
                Button(
                    onClick = onPlayMemoryReel,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.brandIndigo),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("play_memory_reel_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Memory Reel", fontSize = 11.sp, color = Color.White)
                }
            }

            capsules.forEach { cap ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SmokedObsidian)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${cap.trackTitle} • ${FormatUtils.formatTimestamp(cap.startMs)}–${FormatUtils.formatTimestamp(cap.endMs)}",
                            fontFamily = DotGothicFont,
                            fontSize = 10.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteCapsule(cap.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete capsule", tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                        }
                    }
                    Text("\"${cap.lyricSnippet}\"", fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f))
                    Text("${cap.note} • ${cap.codecLabel}", fontFamily = DotGothicFont, fontSize = 9.sp, color = palette.brandIndigo)
                }
            }
        }

        // Local Folders, Scrobbling, and SAF JSON Backup/Restore
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surfaceCard)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("ListenBrainz / Last.fm Scrobbling", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.inkPrimary)
                Text("Queues plays offline, syncs when online", fontSize = 11.sp, color = palette.inkSecondary)
            }
            Switch(checked = prefs.scrobbleListenBrainz, onCheckedChange = onToggleScrobble)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = onScanLocal,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Scan Local", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onExportBackup,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) { Text("JSON Export", fontSize = 12.sp) }
            OutlinedButton(
                onClick = onImportBackup,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            ) { Text("Restore", fontSize = 12.sp) }
        }
    }
}

@Composable
fun DownloadsCacheSheetContent(
    cachedTracks: List<TrackEntity>,
    uncachedTracks: List<TrackEntity>,
    totalCachedBytes: Long,
    cacheCapMb: Long,
    downloads: Map<String, DownloadTaskState>,
    downloadsPaused: Boolean,
    onSetCapMb: (Long) -> Unit,
    onTogglePauseAll: () -> Unit,
    onPinTrack: (TrackEntity) -> Unit,
    onRemoveCachedTrack: (String) -> Unit
) {
    val palette = ZyvenTheme.colors
    val capBytes = (cacheCapMb * 1024L * 1024L).coerceAtLeast(1L)
    val usageFraction = (totalCachedBytes.toFloat() / capBytes.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("downloads_cache_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("OFFLINE SIMPLECACHE & DOWNLOADS", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)
            OutlinedButton(onClick = onTogglePauseAll, shape = RoundedCornerShape(12.dp)) {
                Icon(if (downloadsPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (downloadsPaused) "Resume" else "Pause", fontSize = 11.sp)
            }
        }

        // Storage usage + Cap selector (500MB / 2GB / 5GB)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surfaceCard)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("LRU CACHE FOOTPRINT", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
                Text("${FormatUtils.formatBytes(totalCachedBytes)} / ${if (cacheCapMb >= 1024L) "${cacheCapMb / 1024L} GB" else "$cacheCapMb MB"}", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.inkPrimary)
            }
            LinearProgressIndicator(
                progress = { usageFraction },
                color = palette.brandIndigo,
                trackColor = palette.surfacePill,
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(500L to "500MB", 2048L to "2GB", 5120L to "5GB").forEach { (mb, label) ->
                    FilterChip(
                        selected = cacheCapMb == mb,
                        onClick = { onSetCapMb(mb) },
                        label = { Text(label, fontFamily = DotGothicFont, fontSize = 11.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Active async downloads
        val activeDownloads = downloads.values.filter { !it.isCompleted }
        if (activeDownloads.isNotEmpty()) {
            Text("ACTIVE ASYNC TRANSFERS", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.telemetryRed)
            activeDownloads.forEach { task ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceCard)
                        .padding(10.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(task.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.inkPrimary)
                        Text("${(task.progress * 100).toInt()}%", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.brandIndigo)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { task.progress }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        Text("PINNED OFFLINE (${cachedTracks.size})", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
        cachedTracks.take(8).forEach { track ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceCard)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EditorialCoverArt(seed = track.artworkSeed, artworkUrl = track.artworkUrl, contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${track.codec} • ${FormatUtils.formatBytes(track.cachedBytes)}", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
                }
                IconButton(onClick = { onRemoveCachedTrack(track.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Evict cache", tint = palette.inkSecondary)
                }
            }
        }

        if (uncachedTracks.isNotEmpty()) {
            Text("AVAILABLE TO PIN OFFLINE", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
            uncachedTracks.take(4).forEach { track ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surfaceCard)
                        .clickable { onPinTrack(track) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialCoverArt(seed = track.artworkSeed, artworkUrl = track.artworkUrl, contentDescription = null, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, fontSize = 13.sp, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(track.artist, fontSize = 11.sp, color = palette.inkSecondary)
                    }
                    Icon(Icons.Rounded.CloudDownload, contentDescription = "Pin offline", tint = palette.brandIndigo)
                }
            }
        }
    }
}

@Composable
fun SourceHubSheetContent(
    activeSourceLabel: String,
    isSyncing: Boolean,
    savedPluginJson: String,
    onSelectSource: (String) -> Unit,
    onSyncNow: () -> Unit,
    onSavePluginJson: (String) -> Unit
) {
    val palette = ZyvenTheme.colors
    var pluginJson by remember(savedPluginJson) {
        mutableStateOf(
            savedPluginJson.ifBlank {
                """{"name":"Custom Hi-Res Feed","baseUrl":"https://discoveryprovider.audius.co/v1","format":"FLAC"}"""
            }
        )
    }

    val providers = listOf(
        Triple("Audius Live", "Zero-Key Free Streaming", "Full tracks, trending charts & async search"),
        Triple("Radio Browser", "40,000+ Live Stations", "Global zero-key lossless & AAC streams"),
        Triple("Connect Spotify", "Spotify PKCE Importer", "Import playlist tracklists into ZYVÉN Vault"),
        Triple("OpenSubsonic", "Self-Hosted Navidrome", "Connect personal FLAC / ALAC media servers")
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("source_hub_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("UNIFIED SOURCE HUB", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)
            OutlinedButton(onClick = onSyncNow, enabled = !isSyncing, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isSyncing) "Syncing..." else "Async Sync", fontSize = 11.sp)
            }
        }

        providers.forEach { (label, badge, desc) ->
            val selected = activeSourceLabel.equals(label, ignoreCase = true)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) palette.brandIndigo.copy(alpha = 0.14f) else palette.surfaceCard)
                    .border(
                        1.dp,
                        if (selected) palette.brandIndigo else Color.Transparent,
                        RoundedCornerShape(16.dp)
                    )
                    .clickable { onSelectSource(label) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.inkPrimary)
                    Text(badge, fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.brandIndigo)
                    Text(desc, fontSize = 11.sp, color = palette.inkSecondary)
                }
                Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = if (selected) palette.brandIndigo else palette.inkSecondary
                )
            }
        }

        Text("MODULAR MUSICSOURCEPLUGIN JSON", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
        OutlinedTextField(
            value = pluginJson,
            onValueChange = { pluginJson = it },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { onSavePluginJson(pluginJson) },
            colors = ButtonDefaults.buttonColors(containerColor = SmokedObsidian),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("APPLY JSON SOURCE CONFIG", fontFamily = DotGothicFont, color = Color.White)
        }
    }
}

@Composable
fun QuickAddSheetContent(
    musicGenState: MusicGenUiState,
    onGenerateMusic: (prompt: String, mode: LyriaDurationMode, bpm: Int) -> Unit,
    onPlayGeneratedTrack: (TrackEntity) -> Unit,
    onResetMusicGen: () -> Unit,
    onCreatePlaylist: (title: String, subtitle: String, isSmart: Boolean, rule: String) -> Unit,
    onImportUrl: (url: String, title: String, artist: String) -> Unit,
    onScanLocalStorage: () -> Unit
) {
    val palette = ZyvenTheme.colors
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Generate AI, 1 = Playlist, 2 = Import
    var plTitle by remember { mutableStateOf("") }
    var plSubtitle by remember { mutableStateOf("") }
    var isSmart by remember { mutableStateOf(false) }
    var smartRule by remember { mutableStateOf("CODEC == FLAC") }
    var streamUrl by remember { mutableStateOf("") }
    var streamTitle by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("quick_add_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("CREATE, GENERATE & INGEST", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)

        // Clean 3-tab segmented switcher: Generate AI | Playlist | Import
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Generate AI", "Playlist", "Import").forEachIndexed { idx, label ->
                FilterChip(
                    selected = activeTab == idx,
                    onClick = { activeTab = idx },
                    label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.weight(1f).testTag("quick_add_tab_$idx")
                )
            }
        }

        when (activeTab) {
            0 -> {
                LyriaMusicStudioSection(
                    musicGenState = musicGenState,
                    onGenerateMusic = onGenerateMusic,
                    onPlayGeneratedTrack = onPlayGeneratedTrack,
                    onResetState = onResetMusicGen
                )
            }

            1 -> {
                // New Playlist / Smart Rules
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceCard)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("CREATE PLAYLIST / SMART RULE", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
                    OutlinedTextField(
                        value = plTitle,
                        onValueChange = { plTitle = it },
                        placeholder = { Text("Playlist title (e.g. Nocturne Hi-Res)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = plSubtitle,
                        onValueChange = { plSubtitle = it },
                        placeholder = { Text("Subtitle / vibe") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smart Dynamic Rule", fontSize = 13.sp, color = palette.inkPrimary)
                        Switch(checked = isSmart, onCheckedChange = { isSmart = it })
                    }
                    if (isSmart) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("CODEC == FLAC", "BPM >= 120", "LIKED").forEach { rule ->
                                FilterChip(
                                    selected = smartRule == rule,
                                    onClick = { smartRule = rule },
                                    label = { Text(rule, fontFamily = DotGothicFont, fontSize = 10.sp) }
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            onCreatePlaylist(plTitle.ifBlank { "Midnight Mix" }, plSubtitle, isSmart, smartRule)
                            plTitle = ""
                            plSubtitle = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.brandIndigo),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("quick_add_create_playlist")
                    ) {
                        Text("Create Playlist", color = Color.White)
                    }
                }
            }

            else -> {
                // Import Direct Stream URL / M3U
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfaceCard)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("IMPORT STREAM URL / M3U8", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        placeholder = { Text("https://... (.mp3 / .flac / .m3u8)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = streamTitle,
                        onValueChange = { streamTitle = it },
                        placeholder = { Text("Track or Station Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            if (streamUrl.isNotBlank()) {
                                onImportUrl(streamUrl, streamTitle, "Imported Stream")
                                streamUrl = ""
                                streamTitle = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add & Play Stream") }
                }

                // Local Audio MediaStore Scanner (Permission requested ONLY when tapped!)
                Button(
                    onClick = onScanLocalStorage,
                    colors = ButtonDefaults.buttonColors(containerColor = SmokedObsidian),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("quick_add_scan_local")
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SCAN LOCAL AUDIO STORAGE", fontFamily = DotGothicFont, color = Color.White)
                }
            }
        }
    }
}
