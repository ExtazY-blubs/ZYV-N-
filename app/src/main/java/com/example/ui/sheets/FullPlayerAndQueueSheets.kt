package com.example.ui.sheets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.FftForensicsReport
import com.example.audio.FormatUtils
import com.example.audio.LrcLine
import com.example.audio.LrcParser
import com.example.data.local.QueueEntity
import com.example.data.local.TrackEntity
import com.example.ui.PlaybackState
import com.example.ui.components.EditorialCoverArt
import com.example.ui.theme.DotGothicFont
import com.example.ui.theme.PlusJakartaFont
import com.example.ui.theme.SmokedObsidian
import com.example.ui.theme.ZyvenTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FullPlayerSheetContent(
    playback: PlaybackState,
    lyrics: List<LrcLine>,
    forensics: FftForensicsReport?,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onFlywheelRotate: (Float, Float) -> Unit,
    onFlywheelRelease: () -> Unit,
    onToggleLike: (TrackEntity) -> Unit,
    onPinOffline: (TrackEntity) -> Unit,
    onCaptureCapsule: (String) -> Unit,
    onMatchSimilar: () -> Unit = {}
) {
    val palette = ZyvenTheme.colors
    val track = playback.currentTrack ?: return
    var showLyrics by remember { mutableStateOf(false) }
    var capsuleNote by remember { mutableStateOf("") }
    val activeLyricIdx = remember(lyrics, playback.positionMs) {
        LrcParser.activeLineIndex(lyrics, playback.positionMs)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp)
            .testTag("full_player_sheet"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Dot-matrix telemetry status strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceCard)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (playback.isPlaying) palette.telemetryRed else palette.inkSecondary)
                )
                Text(
                    text = "${track.codec} ${track.bitDepth}B/${track.sampleRateHz / 1000}KHZ • ${track.bpm} BPM",
                    fontFamily = DotGothicFont,
                    fontSize = 11.sp,
                    color = palette.inkPrimary
                )
            }
            Text(
                text = if (track.isCachedOffline) "OFFLINE PINNED" else track.sourceType,
                fontFamily = DotGothicFont,
                fontSize = 10.sp,
                color = palette.brandIndigo
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Artwork OR Synced LRCLIB Karaoke View
        if (!showLyrics) {
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                EditorialCoverArt(
                    seed = track.artworkSeed,
                    artworkUrl = track.artworkUrl,
                    contentDescription = track.title,
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(SmokedObsidian)
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "LRCLIB SYNCED KARAOKE (ROOM CACHED)",
                    fontFamily = DotGothicFont,
                    fontSize = 10.sp,
                    color = palette.telemetryRed
                )
                lyrics.forEachIndexed { idx, line ->
                    val isCurrent = idx == activeLyricIdx
                    Text(
                        text = line.text,
                        fontFamily = PlusJakartaFont,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        fontSize = if (isCurrent) 16.sp else 13.sp,
                        color = if (isCurrent) Color.White else Color.White.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSeek(line.timestampMs) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Title + Like + Offline Pin
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    fontFamily = PlusJakartaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • ${track.album}",
                    fontFamily = PlusJakartaFont,
                    fontSize = 13.sp,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = { onPinOffline(track) },
                modifier = Modifier.testTag("full_player_pin_offline")
            ) {
                Icon(
                    imageVector = if (track.isCachedOffline) Icons.Rounded.CheckCircle else Icons.Rounded.CloudDownload,
                    contentDescription = "Pin track offline",
                    tint = if (track.isCachedOffline) palette.brandIndigo else palette.inkSecondary
                )
            }
            IconButton(
                onClick = { onToggleLike(track) },
                modifier = Modifier.testTag("full_player_like")
            ) {
                Icon(
                    imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Toggle like",
                    tint = if (track.isLiked) palette.telemetryRed else palette.inkSecondary
                )
            }
        }

        // Scrub Slider + Dot-Matrix Timestamps
        Slider(
            value = playback.progress,
            onValueChange = { frac -> onSeek((frac * playback.durationMs).toLong()) },
            colors = SliderDefaults.colors(
                thumbColor = palette.brandIndigo,
                activeTrackColor = palette.brandIndigo,
                inactiveTrackColor = palette.surfacePill
            ),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = FormatUtils.formatTimestamp(playback.positionMs),
                fontFamily = DotGothicFont,
                fontSize = 11.sp,
                color = palette.inkSecondary
            )
            Text(
                text = if (playback.flywheelScrubbing) "FLYWHEEL ${FormatUtils.formatTimestamp(playback.flywheelPreviewMs)}" else (forensics?.verdict?.badge ?: "LOSSLESS READY"),
                fontFamily = DotGothicFont,
                fontSize = 10.sp,
                color = if (playback.flywheelScrubbing) palette.telemetryRed else palette.brandIndigo
            )
            Text(
                text = FormatUtils.formatTimestamp(playback.durationMs),
                fontFamily = DotGothicFont,
                fontSize = 11.sp,
                color = palette.inkSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Main Transport + Interactive Weighted Haptic Flywheel Dial
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = palette.inkPrimary, modifier = Modifier.size(30.dp))
            }

            // Large 74dp Haptic Flywheel Dial Play/Pause
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceCard)
                    .clickable(onClick = onPlayPause)
                    .pointerInput(Unit) {
                        var lastAngle: Float? = null
                        var lastTime = 0L
                        detectDragGestures(
                            onDragStart = { pos ->
                                lastAngle = atan2(pos.y - size.height / 2f, pos.x - size.width / 2f)
                                lastTime = System.currentTimeMillis()
                            },
                            onDragEnd = { lastAngle = null; onFlywheelRelease() },
                            onDragCancel = { lastAngle = null; onFlywheelRelease() },
                            onDrag = { change, _ ->
                                change.consume()
                                val ang = atan2(change.position.y - size.height / 2f, change.position.x - size.width / 2f)
                                val now = System.currentTimeMillis()
                                val prev = lastAngle
                                if (prev != null) {
                                    var delta = ang - prev
                                    if (delta > PI) delta -= (2 * PI).toFloat()
                                    if (delta < -PI) delta += (2 * PI).toFloat()
                                    val dt = ((now - lastTime).coerceAtLeast(16L)) / 1000f
                                    if (kotlin.math.abs(delta) > 0.12f) {
                                        onFlywheelRotate(delta, delta / dt)
                                        lastAngle = ang
                                        lastTime = now
                                    }
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(66.dp)) {
                    val count = 24
                    val r = size.minDimension * 0.45f
                    val active = (playback.progress * count).toInt()
                    for (i in 0 until count) {
                        val a = (-90.0 + i * (360.0 / count)) * PI / 180.0
                        val pt = Offset(size.width / 2f + (r * cos(a)).toFloat(), size.height / 2f + (r * sin(a)).toFloat())
                        drawCircle(
                            color = when {
                                playback.flywheelScrubbing && i <= active -> palette.telemetryRed
                                i <= active -> palette.brandIndigo
                                else -> palette.inkSecondary.copy(alpha = 0.28f)
                            },
                            radius = if (i <= active) 2.2.dp.toPx() else 1.5.dp.toPx(),
                            center = pt
                        )
                    }
                }
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or pause",
                    tint = palette.brandIndigo,
                    modifier = Modifier.size(30.dp)
                )
            }

            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = palette.inkPrimary, modifier = Modifier.size(30.dp))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Action Row: Karaoke Lyrics Toggle + [●] CAPSULE Sonic Polaroid Capture
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { showLyrics = !showLyrics },
                modifier = Modifier.weight(1f).testTag("full_player_lyrics_toggle"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = if (showLyrics) "Cover Art" else "Synced Lyrics",
                    fontFamily = PlusJakartaFont,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary
                )
            }
            Button(
                onClick = {
                    onCaptureCapsule(capsuleNote)
                    capsuleNote = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = SmokedObsidian),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).testTag("capture_capsule_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(palette.telemetryRed)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "CAPSULE",
                    fontFamily = DotGothicFont,
                    fontSize = 12.sp,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = capsuleNote,
            onValueChange = { capsuleNote = it },
            placeholder = { Text("Optional Sonic Polaroid memory note...", fontSize = 12.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onMatchSimilar,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().testTag("full_player_match_similar")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = palette.brandIndigo, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Match Similar Tracks (Smart Vector)",
                fontFamily = PlusJakartaFont,
                fontWeight = FontWeight.SemiBold,
                color = palette.brandIndigo
            )
        }
    }
}

@Composable
fun MultiQueueSheetContent(
    playback: PlaybackState,
    savedQueues: List<QueueEntity>,
    onPlayTrackFromQueue: (TrackEntity) -> Unit,
    onSaveQueueSnapshot: (String) -> Unit,
    onLoadSavedQueue: (QueueEntity) -> Unit,
    onDeleteSavedQueue: (String) -> Unit
) {
    val palette = ZyvenTheme.colors
    var newQueueName by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("multi_queue_sheet")
    ) {
        Text(
            text = "MULTI-QUEUE ENGINE",
            fontFamily = DotGothicFont,
            fontSize = 13.sp,
            color = palette.brandIndigo
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Save current queue snapshot
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newQueueName,
                onValueChange = { newQueueName = it },
                placeholder = { Text("Save active queue as...", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    onSaveQueueSnapshot(newQueueName.ifBlank { "Session ${savedQueues.size + 1}" })
                    newQueueName = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.brandIndigo),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save queue", tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "SAVED INDEPENDENT QUEUES (${savedQueues.size})",
            fontFamily = DotGothicFont,
            fontSize = 10.sp,
            color = palette.inkSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))

        savedQueues.forEach { q ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceCard)
                    .clickable { onLoadSavedQueue(q) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = palette.brandIndigo)
                    Column {
                        Text(q.name, fontFamily = PlusJakartaFont, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.inkPrimary)
                        val count = q.trackIdsCsv.split(",").count { it.isNotBlank() }
                        Text("$count tracks • Room persisted", fontFamily = DotGothicFont, fontSize = 10.sp, color = palette.inkSecondary)
                    }
                }
                IconButton(onClick = { onDeleteSavedQueue(q.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete queue", tint = palette.inkSecondary)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "UP NEXT (${playback.queue.size})",
            fontFamily = DotGothicFont,
            fontSize = 10.sp,
            color = palette.inkSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            itemsIndexed(playback.queue, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                val isCurrent = track.id == playback.currentTrack?.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCurrent) palette.brandIndigo.copy(alpha = 0.14f) else palette.surfaceCard)
                        .clickable { onPlayTrackFromQueue(track) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialCoverArt(
                        seed = track.artworkSeed,
                        artworkUrl = track.artworkUrl,
                        contentDescription = track.title,
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            fontFamily = PlusJakartaFont,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp,
                            color = if (isCurrent) palette.brandIndigo else palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} • ${track.bpm} BPM",
                            fontFamily = PlusJakartaFont,
                            fontSize = 11.sp,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "#${idx + 1}",
                        fontFamily = DotGothicFont,
                        fontSize = 10.sp,
                        color = palette.inkSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun TrackContextSheetContent(
    track: TrackEntity,
    onAddToQueue: (TrackEntity) -> Unit,
    onPinOffline: (TrackEntity) -> Unit,
    onSaveTags: (String, String, String, Int) -> Unit
) {
    val palette = ZyvenTheme.colors
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var yearText by remember(track.id) { mutableStateOf(track.year.toString()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("TRACK ACTIONS & TAG EDITOR", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onAddToQueue(track) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.brandIndigo),
                modifier = Modifier.weight(1f)
            ) { Text("Queue Next", color = Color.White) }
            OutlinedButton(
                onClick = { onPinOffline(track) },
                modifier = Modifier.weight(1f)
            ) { Text(if (track.isCachedOffline) "Cached Offline" else "Pin Offline") }
        }
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Track Title") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("Album") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = yearText, onValueChange = { yearText = it }, label = { Text("Year") }, modifier = Modifier.width(96.dp))
        }
        Button(
            onClick = { onSaveTags(title, artist, album, yearText.toIntOrNull() ?: track.year) },
            colors = ButtonDefaults.buttonColors(containerColor = SmokedObsidian),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("SAVE METADATA TAGS", fontFamily = DotGothicFont, color = Color.White)
        }
    }
}

@Composable
fun LikedSongsSheetContent(
    likedTracks: List<TrackEntity>,
    onPlayTrack: (TrackEntity) -> Unit
) {
    val palette = ZyvenTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text("LIKED TRACKS (${likedTracks.size})", fontFamily = DotGothicFont, fontSize = 13.sp, color = palette.brandIndigo)
        Spacer(modifier = Modifier.height(10.dp))
        if (likedTracks.isEmpty()) {
            Text("Tap the heart inside Full Player to save favorite tracks.", color = palette.inkSecondary, fontSize = 13.sp)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(likedTracks, key = { it.id }) { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surfaceCard)
                            .clickable { onPlayTrack(track) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorialCoverArt(
                            seed = track.artworkSeed,
                            artworkUrl = track.artworkUrl,
                            contentDescription = track.title,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = palette.inkPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist} • ${track.codec}", fontSize = 11.sp, color = palette.inkSecondary)
                        }
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = palette.telemetryRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
