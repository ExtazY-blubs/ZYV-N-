package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.FormatUtils
import com.example.ui.theme.DotGothicFont
import com.example.ui.theme.SmokedObsidian
import com.example.ui.theme.ZyvenTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact Transport Pill (156dp x 48dp) with custom 24-dot Canvas circular progress ring,
 * Swipe-Up -> FullPlayerSheet, and Hold/Rotate -> Signature Feature #2 Weighted Haptic Flywheel Scrubber!
 */
@Composable
fun DottedTransportPill(
    isPlaying: Boolean,
    progress: Float,
    flywheelScrubbing: Boolean,
    flywheelPreviewMs: Long,
    onPrevClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onSwipeUpOpenFullPlayer: () -> Unit,
    onFlywheelRotate: (deltaRad: Float, angularVelocity: Float) -> Unit,
    onFlywheelRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ZyvenTheme.colors

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Floating Dot-Matrix Timestamp during Weighted Haptic Flywheel Scrubbing
        AnimatedVisibility(
            visible = flywheelScrubbing,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SmokedObsidian)
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "SCRUB ${FormatUtils.formatTimestamp(flywheelPreviewMs)}",
                    fontFamily = DotGothicFont,
                    fontSize = 11.sp,
                    color = Color.White
                )
            }
        }

        Row(
            modifier = Modifier
                .width(156.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surfaceCard)
                .pointerInput(Unit) {
                    var totalY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { totalY = 0f },
                        onDragEnd = {
                            if (totalY < -36.dp.toPx()) {
                                onSwipeUpOpenFullPlayer()
                            }
                        },
                        onVerticalDrag = { _, dragAmount -> totalY += dragAmount }
                    )
                }
                .padding(horizontal = 8.dp)
                .testTag("dotted_transport_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Previous Track
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .testTag("transport_prev_button")
                    .clickable(onClick = onPrevClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastRewind,
                    contentDescription = stringResource(R.string.cd_previous_track),
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Center 34dp Play/Pause Button encircled by Custom 24-Dot Canvas Circular Progress Ring
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .testTag("transport_play_pause_ring")
                    .clickable(onClick = onPlayPauseClick)
                    .pointerInput(Unit) {
                        var lastAngle: Float? = null
                        var lastTimeMs = 0L
                        detectDragGestures(
                            onDragStart = { offset ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                lastAngle = atan2(offset.y - cy, offset.x - cx)
                                lastTimeMs = System.currentTimeMillis()
                            },
                            onDragEnd = {
                                lastAngle = null
                                onFlywheelRelease()
                            },
                            onDragCancel = {
                                lastAngle = null
                                onFlywheelRelease()
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val curAngle = atan2(change.position.y - cy, change.position.x - cx)
                                val now = System.currentTimeMillis()
                                val prev = lastAngle
                                if (prev != null) {
                                    var delta = curAngle - prev
                                    if (delta > PI) delta -= (2.0 * PI).toFloat()
                                    if (delta < -PI) delta += (2.0 * PI).toFloat()
                                    val dtSec = ((now - lastTimeMs).coerceAtLeast(16L)) / 1000f
                                    if (kotlin.math.abs(delta) > 0.14f) {
                                        onFlywheelRotate(delta, delta / dtSec)
                                        lastAngle = curAngle
                                        lastTimeMs = now
                                    }
                                } else {
                                    lastAngle = curAngle
                                    lastTimeMs = now
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(34.dp)) {
                    val dotCount = 24
                    val radius = size.minDimension * 0.45f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val activeDots = (progress.coerceIn(0f, 1f) * dotCount).toInt()

                    for (i in 0 until dotCount) {
                        val angle = (-90.0 + (360.0 / dotCount) * i) * PI / 180.0
                        val x = center.x + (radius * cos(angle)).toFloat()
                        val y = center.y + (radius * sin(angle)).toFloat()
                        val isLit = i <= activeDots
                        drawCircle(
                            color = when {
                                flywheelScrubbing && isLit -> palette.telemetryRed
                                isLit -> palette.brandIndigo
                                else -> palette.inkSecondary.copy(alpha = 0.25f)
                            },
                            radius = if (isLit) 1.55.dp.toPx() else 1.2.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = palette.brandIndigo,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Next Track
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .testTag("transport_next_button")
                    .clickable(onClick = onNextClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FastForward,
                    contentDescription = stringResource(R.string.cd_next_track),
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
