package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.audio.FftForensicsReport
import com.example.audio.LosslessVerdict
import com.example.data.local.TrackEntity
import com.example.ui.theme.DotGothicFont
import com.example.ui.theme.SmokedBorder
import com.example.ui.theme.SmokedObsidian
import com.example.ui.theme.ZyvenTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Pixel-Locked 3D Fanned Card Deck with Spring Physics + Signature Feature #1:
 * Vertical Drag or Double-Tap flips the center card 180° around Y-axis to reveal
 * the smoked dot-matrix Vinyl B-Side FFT Forensics spec sheet!
 */
@Composable
fun FannedDeckCarousel(
    tracks: List<TrackEntity>,
    currentIndex: Int,
    isFlipped: Boolean,
    forensicsReport: FftForensicsReport?,
    onSnapToIndex: (Int) -> Unit,
    onCenterTap: () -> Unit,
    onFlipToggle: () -> Unit,
    onCenterLongPress: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ZyvenTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffsetPx = remember { Animatable(0f) }

    val flipRotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "vinylFlip"
    )

    if (tracks.isEmpty()) return

    val safeIndex = currentIndex.coerceIn(0, tracks.lastIndex)
    val dragProgress = (dragOffsetPx.value / with(density) { 120.dp.toPx() }).coerceIn(-1f, 1f)

    // Render outer-to-inner so center card sits cleanly on top
    val slotOrder = listOf(-2, 2, -1, 1, 0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .testTag("fanned_deck_carousel")
            .pointerInput(tracks.size, safeIndex) {
                var accumX = 0f
                var accumY = 0f
                detectDragGestures(
                    onDragStart = {
                        accumX = 0f
                        accumY = 0f
                    },
                    onDragCancel = {
                        scope.launch { dragOffsetPx.animateTo(0f, spring()) }
                    },
                    onDragEnd = {
                        val threshold = 64.dp.toPx()
                        if (abs(accumY) > abs(accumX) && abs(accumY) > 48.dp.toPx()) {
                            onFlipToggle()
                        } else if (accumX < -threshold) {
                            onSnapToIndex((safeIndex + 1) % tracks.size)
                        } else if (accumX > threshold) {
                            val prev = if (safeIndex - 1 < 0) tracks.lastIndex else safeIndex - 1
                            onSnapToIndex(prev)
                        }
                        scope.launch {
                            dragOffsetPx.animateTo(
                                0f,
                                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                            )
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumX += dragAmount.x
                        accumY += dragAmount.y
                        if (abs(accumX) >= abs(accumY)) {
                            scope.launch { dragOffsetPx.snapTo(accumX.coerceIn(-220f, 220f)) }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        slotOrder.forEach { rel ->
            val trackIdx = ((safeIndex + rel) % tracks.size + tracks.size) % tracks.size
            val track = tracks[trackIdx]
            val shiftedRel = rel + dragProgress

            // Exact blueprint coordinates:
            // Center: 0dp X, 0dp Y, scale 1.00, rot 0°
            // Inner (±1): ±68dp X, 8dp Y, scale 0.87, rot ±9°
            // Outer (±2): ±122dp X, 18dp Y, scale 0.75, rot ±18°
            val absRel = abs(shiftedRel)
            val txDp = when {
                absRel <= 1f -> shiftedRel * 68f
                else -> (if (shiftedRel >= 0) 1f else -1f) * (68f + (absRel - 1f) * 54f)
            }
            val tyDp = when {
                absRel <= 1f -> absRel * 8f
                else -> 8f + (absRel - 1f) * 10f
            }
            val scale = when {
                absRel <= 1f -> 1.00f - absRel * 0.13f
                else -> (0.87f - (absRel - 1f) * 0.12f).coerceAtLeast(0.68f)
            }
            val rotZ = shiftedRel * 9f
            val isCenter = rel == 0

            val cardModifier = Modifier
                .size(196.dp)
                .zIndex(if (isCenter) 10f else (5f - abs(rel)))
                .graphicsLayer {
                    translationX = txDp.dp.toPx()
                    translationY = tyDp.dp.toPx()
                    scaleX = scale
                    scaleY = scale
                    rotationZ = rotZ
                    if (isCenter) {
                        rotationY = flipRotation
                        cameraDistance = 14f * density.density
                    }
                }
                .shadow(
                    elevation = if (isCenter) 18.dp else 10.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = palette.cardShadow,
                    spotColor = palette.cardShadow
                )
                .clip(RoundedCornerShape(22.dp))
                .then(
                    if (isCenter) {
                        Modifier
                            .testTag("fanned_deck_center_card")
                            .pointerInput(track.id) {
                                detectTapGestures(
                                    onTap = { onCenterTap() },
                                    onDoubleTap = { onFlipToggle() },
                                    onLongPress = { onCenterLongPress(track) }
                                )
                            }
                    } else {
                        Modifier.pointerInput(trackIdx) {
                            detectTapGestures(onTap = { onSnapToIndex(trackIdx) })
                        }
                    }
                )

            Box(modifier = cardModifier) {
                if (isCenter && flipRotation > 90f) {
                    // Counter-rotate back face so dot-matrix text reads cleanly left-to-right
                    VinylBsideForensicsFace(
                        track = track,
                        report = forensicsReport,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationY = 180f }
                    )
                } else {
                    EditorialCoverArt(
                        seed = track.artworkSeed,
                        artworkUrl = track.artworkUrl,
                        contentDescription = track.title,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun VinylBsideForensicsFace(
    track: TrackEntity,
    report: FftForensicsReport?,
    modifier: Modifier = Modifier
) {
    val palette = ZyvenTheme.colors
    val verdictColor = when (report?.verdict) {
        LosslessVerdict.TRUE_LOSSLESS_VERIFIED -> Color(0xFF4ADE80)
        LosslessVerdict.UPSCALED_WARNING -> palette.telemetryRed
        else -> Color(0xFFFBBF24)
    }

    Column(
        modifier = modifier
            .background(SmokedObsidian)
            .border(1.dp, SmokedBorder, RoundedCornerShape(22.dp))
            .padding(12.dp)
            .testTag("vinyl_bside_forensics"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Header row with red hardware dot
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.telemetryRed)
                )
                Text(
                    text = "FFT N=2048 B-SIDE",
                    fontFamily = DotGothicFont,
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            Text(
                text = "${report?.analysisTimeMs ?: 2}ms",
                fontFamily = DotGothicFont,
                fontSize = 9.sp,
                color = Color.White.copy(alpha = 0.55f)
            )
        }

        // Lossless Verdict pill
        Text(
            text = report?.verdict?.badge ?: "ANALYZING SPECTRUM...",
            fontFamily = DotGothicFont,
            fontSize = 10.sp,
            color = verdictColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // 32-bin Dot-Matrix Spectral Roll-Off Analyzer Canvas
        val bins = report?.spectrumBins ?: List(24) { 0.4f }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF151722))
                .padding(horizontal = 4.dp, vertical = 4.dp)
        ) {
            val cols = bins.size.coerceAtLeast(1)
            val rows = 7
            val cellW = size.width / cols
            val cellH = size.height / rows
            val dotR = (minOf(cellW, cellH) * 0.34f).coerceAtLeast(1.4f)

            for (c in 0 until cols) {
                val activeRows = (bins[c] * rows).toInt().coerceIn(1, rows)
                for (r in 0 until rows) {
                    val fromBottom = rows - 1 - r
                    val lit = fromBottom < activeRows
                    val color = when {
                        !lit -> Color.White.copy(alpha = 0.08f)
                        fromBottom >= rows - 2 -> palette.telemetryRed
                        else -> Color.White.copy(alpha = 0.90f)
                    }
                    drawCircle(
                        color = color,
                        radius = dotR,
                        center = Offset(c * cellW + cellW / 2f, r * cellH + cellH / 2f)
                    )
                }
            }
        }

        // Technical Specs & MusicBrainz credits
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "ROLL-OFF ${"%.1f".format(report?.spectralRollOffKhz ?: 22.0f)}kHz • DR ${"%.1f".format(report?.dynamicRangeDb ?: 11.4f)}dB",
                fontFamily = DotGothicFont,
                fontSize = 9.sp,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = report?.codecPath ?: "${track.codec} ${track.bitDepth}B/${track.sampleRateHz / 1000}kHz",
                fontFamily = DotGothicFont,
                fontSize = 8.5.sp,
                color = Color.White.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = report?.musicBrainzCredits?.firstOrNull() ?: "${track.artist} • ${track.bpm} BPM",
                fontFamily = DotGothicFont,
                fontSize = 8.5.sp,
                color = Color.White.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
