package com.example.ui.sheets

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.LyriaDurationMode
import com.example.ai.MusicGenUiState
import com.example.ai.SmartMatchUiState
import com.example.ai.VoiceLiveUiState
import com.example.data.local.TrackEntity
import com.example.ui.components.EditorialCoverArt
import com.example.ui.theme.DotGothicFont
import com.example.ui.theme.PlusJakartaFont
import com.example.ui.theme.SmokedObsidian
import com.example.ui.theme.ZyvenTheme
import kotlin.math.sin

/**
 * Lyria 3 AI Music Studio section embedded inside QuickAddSheetContent.
 * Defaults to 30s Clips (`lyria-3-clip-preview`) with an instant toggle to Full Tracks (`lyria-3-pro-preview`).
 */
@Composable
fun LyriaMusicStudioSection(
    musicGenState: MusicGenUiState,
    onGenerateMusic: (prompt: String, mode: LyriaDurationMode, bpm: Int) -> Unit,
    onPlayGeneratedTrack: (TrackEntity) -> Unit,
    onResetState: () -> Unit
) {
    val palette = ZyvenTheme.colors
    var prompt by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(LyriaDurationMode.CLIP_30S) }
    var bpm by remember { mutableFloatStateOf(114f) }

    val quickPrompts = listOf(
        "Midnight rain lo-fi electric piano",
        "Analog synthwave highway drive",
        "Warm acoustic neo-soul groove",
        "Deep minimal house club bass"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surfaceCard)
            .padding(14.dp)
            .testTag("lyria_music_studio"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(palette.telemetryRed))
                Text("LYRIA 3 AI STUDIO", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.inkPrimary)
            }
            Text(
                text = selectedMode.modelName.uppercase(),
                fontFamily = DotGothicFont,
                fontSize = 9.sp,
                color = palette.brandIndigo
            )
        }

        // Default 30s Clip vs Full Track toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LyriaDurationMode.entries.forEach { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { selectedMode = mode },
                    label = {
                        Text(
                            text = if (mode == LyriaDurationMode.CLIP_30S) "30s Clip (Fast)" else "Full Track (Pro)",
                            fontFamily = PlusJakartaFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lyria_mode_${mode.name.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            placeholder = { Text("Describe mood, genre, instruments...", fontSize = 12.sp) },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("lyria_prompt_input")
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickPrompts.forEach { suggestion ->
                FilterChip(
                    selected = prompt == suggestion,
                    onClick = { prompt = suggestion },
                    label = { Text(suggestion, fontSize = 11.sp) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("TARGET TEMPO", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
            Text("${bpm.toInt()} BPM", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.brandIndigo)
        }
        Slider(
            value = bpm,
            onValueChange = { bpm = it },
            valueRange = 70f..165f,
            colors = SliderDefaults.colors(
                thumbColor = palette.brandIndigo,
                activeTrackColor = palette.brandIndigo
            )
        )

        val isBusy = musicGenState is MusicGenUiState.Generating
        Button(
            onClick = { onGenerateMusic(prompt, selectedMode, bpm.toInt()) },
            enabled = !isBusy,
            colors = ButtonDefaults.buttonColors(containerColor = palette.brandIndigo),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("lyria_generate_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("COMPOSING AUDIO...", fontFamily = DotGothicFont, fontSize = 12.sp, color = Color.White)
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (selectedMode == LyriaDurationMode.CLIP_30S) "GENERATE 30S CLIP" else "GENERATE FULL TRACK",
                    fontFamily = DotGothicFont,
                    fontSize = 12.sp,
                    color = Color.White
                )
            }
        }

        when (musicGenState) {
            is MusicGenUiState.Generating -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SmokedObsidian)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "SYNTHESIZING VIA ${musicGenState.mode.modelName.uppercase()} • \"${musicGenState.prompt}\"",
                        fontFamily = DotGothicFont,
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            is MusicGenUiState.Success -> {
                val track = musicGenState.track
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SmokedObsidian)
                        .border(1.dp, palette.brandIndigo.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("GENERATED & SAVED TO VAULT", fontFamily = DotGothicFont, fontSize = 9.sp, color = Color(0xFF4ADE80))
                            Text(track.title, fontFamily = PlusJakartaFont, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                            Text("${track.artist} • ${track.bpm} BPM • ${track.codec}", fontFamily = DotGothicFont, fontSize = 10.sp, color = Color.White.copy(alpha = 0.7f))
                        }
                        IconButton(
                            onClick = { onPlayGeneratedTrack(track) },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(palette.brandIndigo)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play generated track", tint = Color.White)
                        }
                    }
                    if (musicGenState.notes.isNotBlank()) {
                        Text(musicGenState.notes, fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            is MusicGenUiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.telemetryRed.copy(alpha = 0.12f))
                        .border(1.dp, palette.telemetryRed.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(musicGenState.message, fontSize = 12.sp, color = palette.inkPrimary)
                    OutlinedButton(onClick = onResetState, shape = RoundedCornerShape(10.dp)) {
                        Text("Dismiss", fontSize = 11.sp)
                    }
                }
            }

            MusicGenUiState.Idle -> Unit
        }
    }
}

/**
 * Multimodal Smart Search & Match sheet:
 * Combines Vibe Text prompts, Cover Art Image matching (zero-permission Photo Picker),
 * and Currently Playing Track acoustic cosine-similarity matching.
 */
@Composable
fun SmartMatchSheetContent(
    state: SmartMatchUiState,
    currentTrack: TrackEntity?,
    selectedCoverBitmap: Bitmap?,
    onPickCoverArt: () -> Unit,
    onClearCoverArt: () -> Unit,
    onRunVibeOrArtMatch: (vibeText: String, bitmap: Bitmap?) -> Unit,
    onMatchCurrentTrack: () -> Unit,
    onPlayMatch: (TrackEntity, List<TrackEntity>) -> Unit,
    onQueueMatch: (TrackEntity) -> Unit
) {
    val palette = ZyvenTheme.colors
    var vibeText by remember { mutableStateOf("") }
    val moodChips = listOf(
        "Neon midnight synth",
        "Warm analog vinyl soul",
        "Rainy ambient focus",
        "High energy club bass"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("smart_match_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("MULTIMODAL SMART SEARCH & MATCH", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)
            Text("COSINE VECTOR", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
        }

        // Vibe text input + quick chips
        OutlinedTextField(
            value = vibeText,
            onValueChange = { vibeText = it },
            placeholder = { Text("Describe a vibe, scene, or sonic texture...", fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("smart_match_vibe_input")
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            moodChips.forEach { chip ->
                FilterChip(
                    selected = vibeText == chip,
                    onClick = { vibeText = chip },
                    label = { Text(chip, fontSize = 11.sp) }
                )
            }
        }

        // Cover Art Picker + Match Current Track row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onPickCoverArt,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("smart_match_pick_art_button")
            ) {
                Icon(Icons.Rounded.ImageSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (selectedCoverBitmap != null) "Change Art" else "Cover Art", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onMatchCurrentTrack,
                enabled = currentTrack != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("smart_match_current_track_button")
            ) {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Now Playing", fontSize = 12.sp)
            }
        }

        // Selected Cover Art Thumbnail Preview
        if (selectedCoverBitmap != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceCard)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    bitmap = selectedCoverBitmap.asImageBitmap(),
                    contentDescription = "Selected cover art for Smart Match",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("COVER ART ATTACHED", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.brandIndigo)
                    Text("Gemini Vision will analyze visual mood & palette", fontSize = 11.sp, color = palette.inkSecondary)
                }
                IconButton(onClick = onClearCoverArt) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove image", tint = palette.inkSecondary)
                }
            }
        }

        Button(
            onClick = { onRunVibeOrArtMatch(vibeText, selectedCoverBitmap) },
            enabled = state !is SmartMatchUiState.Matching,
            colors = ButtonDefaults.buttonColors(containerColor = palette.brandIndigo),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("smart_match_run_button")
        ) {
            if (state is SmartMatchUiState.Matching) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("MATCHING VECTORS...", fontFamily = DotGothicFont, fontSize = 12.sp, color = Color.White)
            } else {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("FIND SIMILAR TRACKS", fontFamily = DotGothicFont, fontSize = 12.sp, color = Color.White)
            }
        }

        // Results / Loading / Error panel
        when (state) {
            is SmartMatchUiState.Matching -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SmokedObsidian)
                        .padding(14.dp)
                ) {
                    Text(state.label, fontFamily = DotGothicFont, fontSize = 11.sp, color = Color.White)
                }
            }

            is SmartMatchUiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.telemetryRed.copy(alpha = 0.12f))
                        .border(1.dp, palette.telemetryRed.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text(state.message, fontSize = 12.sp, color = palette.inkPrimary)
                }
            }

            is SmartMatchUiState.Results -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SmokedObsidian)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("MATCHED: ${state.queryLabel.uppercase()}", fontFamily = DotGothicFont, fontSize = 10.sp, color = Color(0xFF4ADE80))
                    Text(state.vibeSummary, fontFamily = PlusJakartaFont, fontWeight = FontWeight.Medium, fontSize = 12.sp, color = Color.White)
                }

                val matchedTracks = remember(state.matches) { state.matches.map { it.track } }
                state.matches.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surfaceCard)
                            .clickable { onPlayMatch(item.track, matchedTracks) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorialCoverArt(
                            seed = item.track.artworkSeed,
                            artworkUrl = item.track.artworkUrl,
                            contentDescription = item.track.title,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.track.title,
                                fontFamily = PlusJakartaFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.track.artist} • ${item.reason}",
                                fontSize = 11.sp,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.brandIndigo.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${item.similarityPercent}%",
                                fontFamily = DotGothicFont,
                                fontSize = 10.sp,
                                color = palette.brandIndigo
                            )
                        }
                        IconButton(onClick = { onQueueMatch(item.track) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.QueueMusic, contentDescription = "Queue track", tint = palette.inkSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            SmartMatchUiState.Idle -> {
                Text(
                    text = "Tip: Combine a vibe description with any album artwork photo, or tap Now Playing for instant cosine-similarity matching.",
                    fontSize = 12.sp,
                    color = palette.inkSecondary
                )
            }
        }
    }
}

/**
 * Real-Time Voice Conversation DJ powered by `gemini-4-live` (Firebase AI Logic LiveSession).
 * Requests RECORD_AUDIO strictly on explicit user tap.
 */
@Composable
fun VoiceLiveSheetContent(
    state: VoiceLiveUiState,
    currentTrack: TrackEntity?,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onSendQuickPrompt: (String) -> Unit
) {
    val palette = ZyvenTheme.colors
    val isActive = state is VoiceLiveUiState.Active
    val isConnecting = state is VoiceLiveUiState.Connecting
    val amplitude = (state as? VoiceLiveUiState.Active)?.amplitude ?: 0.12f

    val quickPrompts = listOf(
        "Explain this track's vibe",
        "Suggest late-night FLAC albums",
        "Recommend something calmer",
        "What tempo pairs next?"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("voice_live_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isActive) palette.telemetryRed else palette.inkSecondary)
                )
                Text("ZYVÉN LIVE VOICE DJ", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)
            }
            Text("GEMINI-4-LIVE", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
        }

        // Smoked Obsidian Monochrome Dot-Matrix Live Equalizer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SmokedObsidian)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when (state) {
                    VoiceLiveUiState.Disconnected -> "READY • TAP MIC TO OPEN FULL-DUPLEX VOICE"
                    VoiceLiveUiState.Connecting -> "CONNECTING TO GEMINI-4-LIVE..."
                    is VoiceLiveUiState.Active -> state.statusLabel
                    is VoiceLiveUiState.Error -> "LIVE SESSION INTERRUPTED"
                },
                fontFamily = DotGothicFont,
                fontSize = 10.sp,
                color = if (isActive) Color(0xFF4ADE80) else Color.White.copy(alpha = 0.72f)
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
            ) {
                val cols = 19
                val rows = 7
                val colStep = size.width / (cols - 1)
                val rowStep = size.height / (rows - 1)
                val midRow = (rows - 1) / 2f

                for (c in 0 until cols) {
                    val normX = c.toFloat() / (cols - 1)
                    val envelope = sin(normX * Math.PI).toFloat()
                    val wave = if (isActive) {
                        (amplitude * envelope * (0.65f + 0.35f * sin((c * 0.9 + amplitude * 8).toDouble()).toFloat()))
                    } else {
                        0.14f * envelope
                    }
                    val activeSpan = wave * midRow

                    for (r in 0 until rows) {
                        val dist = kotlin.math.abs(r - midRow)
                        val lit = dist <= activeSpan + 0.35f
                        val dotColor = when {
                            lit && isActive && dist < 1.1f -> palette.telemetryRed
                            lit && isActive -> Color.White
                            else -> Color.White.copy(alpha = 0.18f)
                        }
                        drawCircle(
                            color = dotColor,
                            radius = if (lit && isActive) 2.6.dp.toPx() else 1.7.dp.toPx(),
                            center = Offset(c * colStep, r * rowStep)
                        )
                    }
                }
            }

            if (currentTrack != null) {
                Text(
                    text = "CONTEXT: ${currentTrack.title} — ${currentTrack.artist}",
                    fontFamily = DotGothicFont,
                    fontSize = 9.sp,
                    color = Color.White.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Primary Start / Stop Voice Conversation Button
        Button(
            onClick = { if (isActive || isConnecting) onStopVoice() else onStartVoice() },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isActive) palette.telemetryRed else palette.brandIndigo
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("voice_live_toggle_button")
        ) {
            when {
                isConnecting -> {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("CONNECTING LIVE AUDIO...", fontFamily = DotGothicFont, color = Color.White)
                }
                isActive -> {
                    Icon(Icons.Rounded.Stop, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("END LIVE CONVERSATION", fontFamily = DotGothicFont, color = Color.White)
                }
                else -> {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("START VOICE CONVERSATION", fontFamily = DotGothicFont, color = Color.White)
                }
            }
        }

        if (state is VoiceLiveUiState.Error) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.telemetryRed.copy(alpha = 0.12f))
                    .border(1.dp, palette.telemetryRed.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(state.message, fontSize = 12.sp, color = palette.inkPrimary)
                OutlinedButton(onClick = onStartVoice, shape = RoundedCornerShape(10.dp)) {
                    Text("Retry Connection", fontSize = 11.sp)
                }
            }
        }

        // Quick Conversation Nudges when active
        if (state is VoiceLiveUiState.Active) {
            Text("QUICK VOICE NUDGES", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickPrompts.forEach { p ->
                    FilterChip(
                        selected = false,
                        onClick = { onSendQuickPrompt(p) },
                        label = { Text(p, fontSize = 11.sp) }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceCard)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.brandIndigo, modifier = Modifier.size(16.dp))
                    Text("SESSION LOG", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.brandIndigo)
                }
                state.transcript.takeLast(6).forEach { line ->
                    Text(
                        text = "${line.speaker}: ${line.text}",
                        fontSize = 12.sp,
                        color = palette.inkPrimary
                    )
                }
            }
        }
    }
}
