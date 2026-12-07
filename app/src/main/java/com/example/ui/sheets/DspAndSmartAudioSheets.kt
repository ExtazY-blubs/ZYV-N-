package com.example.ui.sheets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AutoEqPreset
import com.example.audio.AutoEqPresets
import com.example.audio.SonicGravityEngine
import com.example.data.local.AudioOutputProfile
import com.example.data.local.TrackEntity
import com.example.data.local.UserPreferences
import com.example.hardware.SensorTelemetryState
import com.example.ui.theme.DotGothicFont
import com.example.ui.theme.PlusJakartaFont
import com.example.ui.theme.SmokedObsidian
import com.example.ui.theme.ZyvenTheme

/**
 * Signature Feature #6: Exposed Signal-Chain Rack
 * [SOURCE] -> [GAIN] -> [EQ/AUTOEQ] -> [BRIDGE] -> [OUT]
 */
@Composable
fun AudiophileDspSheetContent(
    currentTrack: TrackEntity?,
    prefs: UserPreferences,
    onToggleEqBypass: () -> Unit,
    onUpdateEqBand: (Int, Float) -> Unit,
    onApplyAutoEq: (AutoEqPreset) -> Unit,
    onSetOutputProfile: (AudioOutputProfile) -> Unit,
    onSetReplayGain: (Boolean, Float) -> Unit,
    onSetSmartCrossfade: (Boolean, Float, Boolean) -> Unit
) {
    val palette = ZyvenTheme.colors
    val nodes = listOf("SOURCE", "GAIN", "EQ/AUTOEQ", "BRIDGE", "OUT")
    var selectedNode by remember { mutableIntStateOf(2) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("audiophile_dsp_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("EXPOSED SIGNAL-CHAIN RACK", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (prefs.eqEnabled) "DSP ON" else "BYPASS", fontFamily = DotGothicFont, fontSize = 10.sp, color = if (prefs.eqEnabled) palette.brandIndigo else palette.inkSecondary)
                Switch(checked = prefs.eqEnabled, onCheckedChange = { onToggleEqBypass() })
            }
        }

        // Interactive Signal-Chain Block Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            nodes.forEachIndexed { idx, label ->
                val active = idx == selectedNode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) SmokedObsidian else palette.surfaceCard)
                        .border(
                            1.dp,
                            if (active) palette.brandIndigo else palette.inkSecondary.copy(alpha = 0.2f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { selectedNode = idx }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("dsp_node_$label")
                ) {
                    Text(
                        text = "[$label]",
                        fontFamily = DotGothicFont,
                        fontSize = 11.sp,
                        color = if (active) Color.White else palette.inkPrimary
                    )
                }
                if (idx < nodes.lastIndex) {
                    Text("→", fontFamily = DotGothicFont, fontSize = 12.sp, color = palette.inkSecondary)
                }
            }
        }

        // Expanded Node Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(palette.surfaceCard)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedNode) {
                0 -> {
                    Text("SOURCE TELEMETRY", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.brandIndigo)
                    Text(
                        text = "CODEC: ${currentTrack?.codec ?: "FLAC"} ${currentTrack?.bitDepth ?: 24}-BIT / ${(currentTrack?.sampleRateHz ?: 96000) / 1000.0}kHz",
                        fontFamily = DotGothicFont,
                        fontSize = 12.sp,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "BITRATE: ${currentTrack?.bitrateKbps ?: 2480} KBPS • PIPELINE: 32-BIT FLOAT PCM",
                        fontFamily = DotGothicFont,
                        fontSize = 11.sp,
                        color = palette.inkSecondary
                    )
                    Text(
                        text = "CACHE: ${if (currentTrack?.isCachedOffline == true) "LOCAL DISK HIT (0ms)" else "SIMPLECACHE STREAMING"}",
                        fontFamily = DotGothicFont,
                        fontSize = 11.sp,
                        color = palette.inkSecondary
                    )
                }
                1 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("REPLAYGAIN NORMALIZATION", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.inkPrimary)
                            Text("Target -14 LUFS loudness lock", fontSize = 11.sp, color = palette.inkSecondary)
                        }
                        Switch(
                            checked = prefs.replayGainEnabled,
                            onCheckedChange = { onSetReplayGain(it, prefs.replayGainPreampDb) }
                        )
                    }
                    Text(
                        text = "PREAMP GAIN: ${"%+.1f".format(prefs.replayGainPreampDb)} dB",
                        fontFamily = DotGothicFont,
                        fontSize = 11.sp,
                        color = palette.brandIndigo
                    )
                    Slider(
                        value = prefs.replayGainPreampDb,
                        onValueChange = { onSetReplayGain(prefs.replayGainEnabled, it) },
                        valueRange = -6f..6f,
                        colors = SliderDefaults.colors(thumbColor = palette.brandIndigo, activeTrackColor = palette.brandIndigo)
                    )
                }
                2 -> {
                    Text("AUTOEQ TARGET CURVES", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.brandIndigo)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AutoEqPresets.all.forEach { preset ->
                            FilterChip(
                                selected = prefs.autoEqPreset == preset.name,
                                onClick = { onApplyAutoEq(preset) },
                                label = { Text(preset.name, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("10-BAND GRAPHIC EQ (±12 dB)", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.inkSecondary)
                    // Compact interactive 10-band equalizer matrix
                    AutoEqPresets.freqLabels.forEachIndexed { idx, freq ->
                        val gain = prefs.eqBandsDb.getOrElse(idx) { 0f }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = freq.padStart(3),
                                fontFamily = DotGothicFont,
                                fontSize = 10.sp,
                                color = palette.inkSecondary,
                                modifier = Modifier.width(34.dp)
                            )
                            Slider(
                                value = gain,
                                onValueChange = { onUpdateEqBand(idx, it) },
                                valueRange = -12f..12f,
                                modifier = Modifier.weight(1f).height(26.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.brandIndigo,
                                    activeTrackColor = palette.brandIndigo
                                )
                            )
                            Text(
                                text = "%+.1f".format(gain),
                                fontFamily = DotGothicFont,
                                fontSize = 10.sp,
                                color = palette.inkPrimary,
                                modifier = Modifier.width(38.dp)
                            )
                        }
                    }
                }
                3 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("SMART BRIDGE CROSSFADE", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.inkPrimary)
                            Text("Beat-aligned harmonic transition", fontSize = 11.sp, color = palette.inkSecondary)
                        }
                        Switch(
                            checked = prefs.smartCrossfadeEnabled,
                            onCheckedChange = { onSetSmartCrossfade(it, prefs.smartCrossfadeSec, prefs.silenceTrimEnabled) }
                        )
                    }
                    Text(
                        text = "CROSSFADE WINDOW: ${"%.1f".format(prefs.smartCrossfadeSec)}s",
                        fontFamily = DotGothicFont,
                        fontSize = 11.sp,
                        color = palette.brandIndigo
                    )
                    Slider(
                        value = prefs.smartCrossfadeSec,
                        onValueChange = { onSetSmartCrossfade(prefs.smartCrossfadeEnabled, it, prefs.silenceTrimEnabled) },
                        valueRange = 0f..12f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SMART SILENCE TRIM", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.inkPrimary)
                        Switch(
                            checked = prefs.silenceTrimEnabled,
                            onCheckedChange = { onSetSmartCrossfade(prefs.smartCrossfadeEnabled, prefs.smartCrossfadeSec, it) }
                        )
                    }
                }
                else -> {
                    Text("PER-DEVICE OUTPUT PROFILE", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.brandIndigo)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AudioOutputProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = prefs.outputProfile == profile,
                                onClick = { onSetOutputProfile(profile) },
                                label = { Text(profile.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Text(
                        text = "ACTIVE ROUTING: ${prefs.outputProfile.label.uppercase()} • ZERO RESAMPLE DRIFT",
                        fontFamily = DotGothicFont,
                        fontSize = 10.sp,
                        color = palette.inkSecondary
                    )
                }
            }
        }
    }
}

/**
 * Signature Features #3 (2D Sonic Gravity Field 11x11 Dot-Matrix Radar)
 * & #4 (100% Opt-In Ambient Context & Motion Engine: Stride-Sync, Face-Down Sleep, Pocket Chord).
 */
@Composable
fun SmartAudioSheetContent(
    tracks: List<TrackEntity>,
    gravityX: Float,
    gravityY: Float,
    prefs: UserPreferences,
    telemetry: SensorTelemetryState,
    onGravityChange: (Float, Float) -> Unit,
    onToggleStrideSync: (Boolean) -> Unit,
    onToggleFaceDownSleep: (Boolean) -> Unit,
    onTogglePocketChord: (Boolean) -> Unit,
    onSpeedPitchChange: (Float, Float) -> Unit,
    onOpenSmartMatch: () -> Unit = {},
    onOpenVoiceLive: () -> Unit = {}
) {
    val palette = ZyvenTheme.colors
    val rankedPreview = remember(tracks, gravityX, gravityY, telemetry.liveCadenceBpm, prefs.strideSyncEnabled) {
        SonicGravityEngine.rankTracksByGravity(
            tracks,
            gravityX,
            gravityY,
            telemetry.liveCadenceBpm.takeIf { it > 0 && prefs.strideSyncEnabled }
        ).take(3)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("smart_audio_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("2D SONIC GRAVITY FIELD", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)
            Text(
                text = "X:${(gravityX * 100).toInt()} Y:${(gravityY * 100).toInt()}",
                fontFamily = DotGothicFont,
                fontSize = 11.sp,
                color = palette.inkSecondary
            )
        }

        // AI Studio Quick Actions: Multimodal Smart Match + Live Voice DJ
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenSmartMatch,
                colors = ButtonDefaults.buttonColors(containerColor = palette.brandIndigo),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("smart_audio_open_smart_match")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Smart Match", fontSize = 12.sp, color = Color.White)
            }
            OutlinedButton(
                onClick = onOpenVoiceLive,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("smart_audio_open_voice_live")
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, tint = palette.brandIndigo, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Live Voice DJ", fontSize = 12.sp, color = palette.brandIndigo)
            }
        }

        // Monochrome 11x11 Dot-Matrix Radar with Magnetic Reticle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(SmokedObsidian)
                .padding(14.dp)
                .testTag("sonic_gravity_radar")
        ) {
            Text("BRIGHT", fontFamily = DotGothicFont, fontSize = 9.sp, color = Color.White.copy(alpha = 0.55f), modifier = Modifier.align(Alignment.TopCenter))
            Text("DARK", fontFamily = DotGothicFont, fontSize = 9.sp, color = Color.White.copy(alpha = 0.55f), modifier = Modifier.align(Alignment.BottomCenter))
            Text("CALM", fontFamily = DotGothicFont, fontSize = 9.sp, color = Color.White.copy(alpha = 0.55f), modifier = Modifier.align(Alignment.CenterStart))
            Text("INTENSE", fontFamily = DotGothicFont, fontSize = 9.sp, color = Color.White.copy(alpha = 0.55f), modifier = Modifier.align(Alignment.CenterEnd))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = 26.dp, vertical = 14.dp)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / size.width).coerceIn(0f, 1f)
                            val ny = (1f - (offset.y / size.height)).coerceIn(0f, 1f)
                            onGravityChange(nx, ny)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                            val ny = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                            onGravityChange(nx, ny)
                        }
                    }
            ) {
                val grid = 11
                val dx = size.width / (grid - 1)
                val dy = size.height / (grid - 1)

                // 11x11 dot matrix
                for (ix in 0 until grid) {
                    for (iy in 0 until grid) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.22f),
                            radius = 1.6.dp.toPx(),
                            center = Offset(ix * dx, iy * dy)
                        )
                    }
                }

                // Plot track vector dots from Room
                tracks.forEach { t ->
                    val px = t.energyX * size.width
                    val py = (1f - t.brightnessY) * size.height
                    drawCircle(
                        color = palette.brandIndigoGlow.copy(alpha = 0.78f),
                        radius = 3.2.dp.toPx(),
                        center = Offset(px, py)
                    )
                }

                // Magnetic reticle
                val rx = gravityX * size.width
                val ry = (1f - gravityY) * size.height
                drawCircle(color = palette.telemetryRed.copy(alpha = 0.22f), radius = 20.dp.toPx(), center = Offset(rx, ry))
                drawCircle(color = Color.White, radius = 10.dp.toPx(), center = Offset(rx, ry), style = Stroke(1.6.dp.toPx()))
                drawCircle(color = palette.telemetryRed, radius = 4.dp.toPx(), center = Offset(rx, ry))
            }
        }

        // Euclidean Auto-DJ Queue Preview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surfaceCard)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("AUTO-DJ EUCLIDEAN NEXT UP", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.brandIndigo)
            rankedPreview.forEachIndexed { idx, t ->
                Text(
                    text = "${idx + 1}. ${t.title} — ${t.artist} (${t.bpm} BPM)",
                    fontFamily = PlusJakartaFont,
                    fontSize = 12.sp,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Ambient Context & Motion Engine (100% opt-in, zero idle drain)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surfaceCard)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (telemetry.strideSyncActive || telemetry.faceDownSleepArmed) palette.telemetryRed else palette.inkSecondary)
                )
                Text("AMBIENT MOTION ENGINE (ZERO IDLE DRAIN)", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.inkPrimary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Stride-Sync Cadence", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.inkPrimary)
                    Text(
                        text = if (telemetry.liveCadenceBpm > 0) "Live cadence: ${telemetry.liveCadenceBpm} BPM (±6 match)" else "Matches ±6 BPM tracks to walking pace",
                        fontSize = 11.sp,
                        color = palette.inkSecondary
                    )
                }
                Switch(checked = prefs.strideSyncEnabled, onCheckedChange = onToggleStrideSync)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Face-Down Album-End Sleep", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.inkPrimary)
                    Text(
                        text = if (telemetry.isDeviceFaceDown) "Face-down detected • 5s fade armed" else "Place phone face-down to fade out at track end",
                        fontSize = 11.sp,
                        color = palette.inkSecondary
                    )
                }
                Switch(checked = prefs.faceDownSleepEnabled, onCheckedChange = onToggleFaceDownSleep)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pocket Chord Bookmark", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.inkPrimary)
                    Text("Quick-lock 15s Sonic Polaroid from pocket", fontSize = 11.sp, color = palette.inkSecondary)
                }
                Switch(checked = prefs.pocketChordEnabled, onCheckedChange = onTogglePocketChord)
            }
        }

        // Speed & Pitch Control
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surfaceCard)
                .padding(14.dp)
        ) {
            Text("SPEED ${"%.2f".format(prefs.playbackSpeed)}x • PITCH ${"%.2f".format(prefs.playbackPitch)}x", fontFamily = DotGothicFont, fontSize = 11.sp, color = palette.brandIndigo)
            Slider(
                value = prefs.playbackSpeed,
                onValueChange = { onSpeedPitchChange(it, prefs.playbackPitch) },
                valueRange = 0.5f..2.0f
            )
            Slider(
                value = prefs.playbackPitch,
                onValueChange = { onSpeedPitchChange(prefs.playbackSpeed, it) },
                valueRange = 0.5f..2.0f
            )
        }
    }
}
