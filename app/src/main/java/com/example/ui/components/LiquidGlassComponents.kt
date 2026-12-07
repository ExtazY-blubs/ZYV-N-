package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.PrimaryScreen
import com.example.ui.theme.ZyvenTheme

/**
 * Multi-layered frosted Liquid-Glass surface with top-lit specular highlight gradient,
 * 1dp rim stroke, and Day/Night adaptive depth shadow (API 24-36 safe).
 */
@Composable
fun LiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    elevation: Dp = 14.dp,
    content: @Composable () -> Unit
) {
    val palette = ZyvenTheme.colors
    val specularBrush = Brush.verticalGradient(
        colors = if (palette.isDark) {
            listOf(
                Color.White.copy(alpha = 0.14f),
                palette.glassFill,
                Color(0xCC0D101B)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.84f),
                palette.glassFill,
                Color(0xC9E7ECFA)
            )
        }
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = palette.cardShadow,
                spotColor = palette.cardShadow
            )
            .clip(shape)
            .background(specularBrush)
            .border(width = 1.dp, color = palette.glassStroke, shape = shape),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Pixel-Locked Floating 3-Cluster Liquid Glass Dock for Screen A (Home) & Screen B (Deck).
 * Clusters: [Home] + [Playlist-Heart | Solid Active (+) | Diamond] + [Search]
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassDock5(
    activeScreen: PrimaryScreen,
    onHomeClick: () -> Unit,
    onDeckToggleClick: () -> Unit,
    onHeartLongPress: () -> Unit,
    onAddClick: () -> Unit,
    onAddLongPress: () -> Unit,
    onDiamondClick: () -> Unit,
    onDiamondLongPress: () -> Unit,
    onSearchClick: () -> Unit,
    onSearchLongPress: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = ZyvenTheme.colors

    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Cluster 1: Home circular glass orb
        LiquidGlassSurface(
            shape = CircleShape,
            modifier = Modifier
                .size(54.dp)
                .testTag("dock_home_button")
                .combinedClickable(
                    role = Role.Button,
                    onClick = onHomeClick
                )
        ) {
            Icon(
                imageVector = if (activeScreen == PrimaryScreen.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
                contentDescription = stringResource(R.string.cd_dock_home),
                tint = if (activeScreen == PrimaryScreen.HOME) palette.brandIndigo else palette.inkPrimary,
                modifier = Modifier.size(24.dp)
            )
        }

        // Cluster 2: Center pill [Playlist-Heart | Solid (+) | Diamond]
        LiquidGlassSurface(
            shape = RoundedCornerShape(30.dp),
            modifier = Modifier.height(54.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("dock_deck_button")
                        .combinedClickable(
                            role = Role.Button,
                            onClick = onDeckToggleClick,
                            onLongClick = onHeartLongPress
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = stringResource(R.string.cd_dock_deck),
                        tint = if (activeScreen == PrimaryScreen.DECK) palette.brandIndigo else palette.inkPrimary,
                        modifier = Modifier.size(25.dp)
                    )
                }

                // Solid White / Active elevated (+) button
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .shadow(4.dp, CircleShape, ambientColor = palette.cardShadow, spotColor = palette.cardShadow)
                        .clip(CircleShape)
                        .background(palette.surfacePillActive)
                        .testTag("dock_add_button")
                        .combinedClickable(
                            role = Role.Button,
                            onClick = onAddClick,
                            onLongClick = onAddLongPress
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_dock_add),
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .testTag("dock_dsp_button")
                        .combinedClickable(
                            role = Role.Button,
                            onClick = onDiamondClick,
                            onLongClick = onDiamondLongPress
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Diamond,
                        contentDescription = stringResource(R.string.cd_dock_dsp),
                        tint = palette.inkPrimary,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }

        // Cluster 3: Search circular glass orb (Tap -> Vault Search; Long-Press -> Live Voice DJ)
        LiquidGlassSurface(
            shape = CircleShape,
            modifier = Modifier
                .size(54.dp)
                .testTag("dock_search_button")
                .combinedClickable(
                    role = Role.Button,
                    onClick = onSearchClick,
                    onLongClick = onSearchLongPress
                )
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = stringResource(R.string.cd_dock_search),
                tint = palette.inkPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Pixel-Locked Floating 3-Icon Liquid Glass Pill for Screen C (Vault).
 * Single centered capsule (176dp x 54dp): [Stacked Layers | Note+ | Rotating Vinyl Disc]
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassDock3(
    isPlaying: Boolean,
    onLayersClick: () -> Unit,
    onQueueClick: () -> Unit,
    onVinylClick: () -> Unit,
    onVinylLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ZyvenTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "vinylSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinylAngle"
    )

    LiquidGlassSurface(
        shape = RoundedCornerShape(30.dp),
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 18.dp)
            .width(176.dp)
            .height(54.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .testTag("vault_dock_layers")
                    .combinedClickable(role = Role.Button, onClick = onLayersClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = stringResource(R.string.cd_dock_layers),
                    tint = palette.brandIndigo,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .testTag("vault_dock_queue")
                    .combinedClickable(role = Role.Button, onClick = onQueueClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.QueueMusic,
                    contentDescription = stringResource(R.string.cd_dock_queue),
                    tint = palette.inkPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .testTag("vault_dock_vinyl")
                    .combinedClickable(
                        role = Role.Button,
                        onClick = onVinylClick,
                        onLongClick = onVinylLongPress
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = stringResource(R.string.cd_dock_vinyl),
                    tint = palette.inkPrimary,
                    modifier = Modifier
                        .size(25.dp)
                        .rotate(if (isPlaying) spinAngle else 0f)
                )
            }
        }
    }
}

/**
 * Custom Ringed-Planet / Sparkle Vector Canvas Icon matching Screen B's top-right button.
 */
@Composable
fun RingedPlanetIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.52f
        val r = size.minDimension * 0.23f
        // Planet core
        drawCircle(color = tint, radius = r, center = Offset(cx, cy))
        // Tilted orbital ring
        drawOval(
            color = tint,
            topLeft = Offset(cx - r * 2.05f, cy - r * 0.72f),
            size = androidx.compose.ui.geometry.Size(r * 4.1f, r * 1.45f),
            style = Stroke(width = 2.dp.toPx())
        )
        // Top-right micro sparkle dot
        drawCircle(color = tint, radius = 1.8.dp.toPx(), center = Offset(size.width * 0.80f, size.height * 0.18f))
    }
}
