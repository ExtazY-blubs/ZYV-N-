package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest

/**
 * Editorial Artwork Renderer:
 * 1. Renders bespoke procedural album/portrait/avatar compositions immediately on frame 1 (100% offline).
 * 2. Smoothly upgrades via Coil disk-cached AsyncImage whenever a remote artworkUrl is available.
 */
@Composable
fun EditorialCoverArt(
    seed: Int,
    artworkUrl: String = "",
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        ProceduralAlbumArt(
            seed = seed,
            modifier = Modifier.fillMaxSize()
        )
        if (artworkUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun ProceduralAlbumArt(
    seed: Int,
    modifier: Modifier = Modifier
) {
    val variant = ((seed % 15) + 15) % 15
    Canvas(modifier = modifier.background(Color(0xFF141622))) {
        val w = size.width
        val h = size.height

        when (variant) {
            1 -> {
                // Warm sepia nocturnal club portrait (Marc Demarco Rock & Roll vibe)
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF5D3A1A), Color(0xFF281509), Color(0xFF120B07)),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFE09F3E).copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(w * 0.52f, h * 0.42f),
                        radius = w * 0.58f
                    )
                )
                // Studio silhouette shoulders + head
                drawCircle(Color(0xFF1E1008).copy(alpha = 0.78f), radius = w * 0.19f, center = Offset(w * 0.5f, h * 0.44f))
                drawOval(
                    Color(0xFF190E08).copy(alpha = 0.86f),
                    topLeft = Offset(w * 0.22f, h * 0.62f),
                    size = Size(w * 0.56f, h * 0.48f)
                )
                // Handwritten top chalk stroke accent
                val script = Path().apply {
                    moveTo(w * 0.14f, h * 0.20f)
                    cubicTo(w * 0.34f, h * 0.13f, w * 0.62f, h * 0.24f, w * 0.86f, h * 0.16f)
                }
                drawPath(script, Color(0xFFF6EFE6).copy(alpha = 0.82f), style = Stroke(width = w * 0.025f))
            }
            2 -> {
                // Midnight street headlights ("Between The Lines")
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1A222D), Color(0xFF0E1319), Color(0xFF07090D))
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFFFD166).copy(alpha = 0.75f), Color.Transparent),
                        center = Offset(w * 0.32f, h * 0.34f),
                        radius = w * 0.28f
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFFF9F1C).copy(alpha = 0.65f), Color.Transparent),
                        center = Offset(w * 0.68f, h * 0.36f),
                        radius = w * 0.24f
                    )
                )
                // Road perspective lines
                drawLine(Color(0x55FFFFFF), Offset(w * 0.5f, h * 0.52f), Offset(0f, h), strokeWidth = 3f)
                drawLine(Color(0x55FFFFFF), Offset(w * 0.5f, h * 0.52f), Offset(w, h), strokeWidth = 3f)
                drawLine(Color(0xAAFF4D6D), Offset(w * 0.18f, h * 0.54f), Offset(w * 0.82f, h * 0.54f), strokeWidth = 4f)
            }
            3 -> {
                // Synthwave neon sunset over cyber grid
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0D0826), Color(0xFF3A0CA3), Color(0xFFF72585), Color(0xFF140F38))
                    )
                )
                drawCircle(
                    Brush.verticalGradient(listOf(Color(0xFFFFD60A), Color(0xFFFF4D6D))),
                    radius = w * 0.27f,
                    center = Offset(w * 0.5f, h * 0.42f)
                )
                // Mountain silhouette
                val mtn = Path().apply {
                    moveTo(0f, h * 0.68f)
                    lineTo(w * 0.25f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.65f)
                    lineTo(w * 0.72f, h * 0.51f)
                    lineTo(w, h * 0.68f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(mtn, Color(0xFF0F1035))
                // Perspective horizon grid
                for (i in 1..4) {
                    val y = h * (0.68f + i * 0.08f)
                    drawLine(Color(0x664CC9F0), Offset(0f, y), Offset(w, y), strokeWidth = 2f)
                }
            }
            4 -> {
                // Monochrome studio fog ("Echo")
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF595D66), Color(0xFF2B2E36), Color(0xFF111216))
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(w * 0.42f, h * 0.48f),
                        radius = w * 0.48f
                    )
                )
                drawCircle(Color(0xFF181A20).copy(alpha = 0.72f), radius = w * 0.24f, center = Offset(w * 0.36f, h * 0.46f))
            }
            5 -> {
                // Dramatic monochrome corridor + crimson glow ("WALK" / Hero 2026)
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF1D1E24), Color(0xFF3E404A), Color(0xFF0B0C10)),
                        start = Offset(0f, 0f),
                        end = Offset(w, h)
                    )
                )
                // Diagonal light beam
                val beam = Path().apply {
                    moveTo(w * 0.55f, 0f)
                    lineTo(w, 0f)
                    lineTo(w * 0.72f, h)
                    lineTo(w * 0.25f, h)
                    close()
                }
                drawPath(beam, Color.White.copy(alpha = 0.16f))
                // Crimson editorial ribbon at top
                drawRect(
                    Color(0xFFD90429).copy(alpha = 0.78f),
                    topLeft = Offset(w * 0.22f, h * 0.14f),
                    size = Size(w * 0.56f, h * 0.14f)
                )
                // Lone walking silhouette
                drawCircle(Color(0xFF090A0D), radius = w * 0.045f, center = Offset(w * 0.47f, h * 0.46f))
                drawRoundRect(
                    Color(0xFF090A0D),
                    topLeft = Offset(w * 0.43f, h * 0.51f),
                    size = Size(w * 0.08f, h * 0.25f),
                    cornerRadius = CornerRadius(8f, 8f)
                )
            }
            6 -> {
                // Golden sunflower horizon (Meadow Boy)
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color(0xFFFF9F1C), Color(0xFFFFBF69), Color(0xFF52796F))
                    )
                )
                drawCircle(Color(0xFFFFF3B0).copy(alpha = 0.85f), radius = w * 0.18f, center = Offset(w * 0.68f, h * 0.3f))
                drawRect(
                    Brush.verticalGradient(listOf(Color(0xFF386641), Color(0xFF1B4332))),
                    topLeft = Offset(0f, h * 0.62f),
                    size = Size(w, h * 0.38f)
                )
                // Warm golden blossoms
                for (i in 0..7) {
                    val x = w * (0.08f + i * 0.12f)
                    val y = h * (0.76f + (i % 2) * 0.10f)
                    drawCircle(Color(0xFFF4A261), radius = w * 0.055f, center = Offset(x, y))
                    drawCircle(Color(0xFF4A2511), radius = w * 0.025f, center = Offset(x, y))
                }
            }
            7 -> {
                // Deep sapphire ocean pier (SOS Horizon)
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0D2B45), Color(0xFF1D4E78), Color(0xFF081C2E))
                    )
                )
                for (i in 0..8) {
                    val y = h * (0.15f + i * 0.1f)
                    drawLine(
                        Color.White.copy(alpha = 0.11f),
                        Offset(w * 0.08f, y),
                        Offset(w * 0.92f, y + 6f),
                        strokeWidth = 2.5f
                    )
                }
                // Diving board pier
                drawRect(Color(0xFFE9ECEF), topLeft = Offset(w * 0.44f, h * 0.62f), size = Size(w * 0.56f, h * 0.055f))
                drawCircle(Color(0xFF11151C), radius = w * 0.08f, center = Offset(w * 0.48f, h * 0.49f))
            }
            8 -> {
                // Chrome & Gold split helmet visor (Random Access)
                drawRect(Color(0xFF0F1016))
                drawCircle(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFE5E7EB), Color(0xFF6B7280), Color(0xFFF59E0B), Color(0xFF78350F))
                    ),
                    radius = w * 0.33f,
                    center = Offset(w * 0.5f, h * 0.5f)
                )
                drawRoundRect(
                    Color(0xFF0B0C10),
                    topLeft = Offset(w * 0.25f, h * 0.42f),
                    size = Size(w * 0.5f, h * 0.15f),
                    cornerRadius = CornerRadius(24f, 24f)
                )
                drawLine(Color(0xFF0B0C10), Offset(w * 0.5f, h * 0.16f), Offset(w * 0.5f, h * 0.84f), strokeWidth = 4f)
            }
            9 -> {
                // Midnight vinyl sleeve + protruding black LP disc
                drawRect(Brush.linearGradient(listOf(Color(0xFF2E3A59), Color(0xFF15192B))))
                drawCircle(Color(0xFF0A0B0F), radius = w * 0.30f, center = Offset(w * 0.68f, h * 0.52f))
                drawCircle(Color(0xFF2A2E45), radius = w * 0.23f, center = Offset(w * 0.68f, h * 0.52f), style = Stroke(2f))
                drawCircle(Color(0xFF8A85FF), radius = w * 0.08f, center = Offset(w * 0.68f, h * 0.52f))
                drawRoundRect(
                    Brush.linearGradient(listOf(Color(0xFF1D3557), Color(0xFF457B9D), Color(0xFF10131F))),
                    topLeft = Offset(w * 0.14f, h * 0.20f),
                    size = Size(w * 0.52f, h * 0.60f),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
            10 -> {
                // Emerald / Violet theatrical cinema poster
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF1B4332), Color(0xFF3A0CA3), Color(0xFF7209B7), Color(0xFF10002B))
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFF52B788).copy(alpha = 0.68f), Color.Transparent),
                        center = Offset(w * 0.28f, h * 0.38f),
                        radius = w * 0.45f
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFF72585).copy(alpha = 0.62f), Color.Transparent),
                        center = Offset(w * 0.74f, h * 0.42f),
                        radius = w * 0.45f
                    )
                )
            }
            11 -> {
                // Pastel rose monochrome portrait (IGOR aesthetic)
                drawRect(Color(0xFFF3B6CE))
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFF3A3A3D), Color(0xFF141418)),
                        center = Offset(w * 0.5f, h * 0.44f),
                        radius = w * 0.28f
                    ),
                    radius = w * 0.24f,
                    center = Offset(w * 0.5f, h * 0.44f)
                )
                drawOval(
                    Color(0xFF151519),
                    topLeft = Offset(w * 0.16f, h * 0.68f),
                    size = Size(w * 0.68f, h * 0.42f)
                )
            }
            12 -> {
                // Dark obsidian + twin glowing aperture portals
                drawRect(Color(0xFF121216))
                drawRect(
                    Brush.verticalGradient(listOf(Color(0xFF4CC9F0), Color(0xFF4361EE))),
                    topLeft = Offset(w * 0.16f, h * 0.22f),
                    size = Size(w * 0.28f, h * 0.56f)
                )
                drawRect(
                    Brush.verticalGradient(listOf(Color(0xFFF72585), Color(0xFFFF9F1C))),
                    topLeft = Offset(w * 0.56f, h * 0.22f),
                    size = Size(w * 0.28f, h * 0.56f)
                )
                drawRect(
                    Color(0xFF121216),
                    topLeft = Offset(w * 0.35f, h * 0.14f),
                    size = Size(w * 0.30f, h * 0.72f)
                )
            }
            13 -> {
                // Gilded sky monolith
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color(0xFF8ECAE6), Color(0xFFE9C46A), Color(0xFF264653))
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFFFFD166), Color(0xFFC97B18), Color(0xFF6B3E07)),
                        center = Offset(w * 0.5f, h * 0.55f),
                        radius = w * 0.34f
                    ),
                    radius = w * 0.30f,
                    center = Offset(w * 0.5f, h * 0.58f)
                )
            }
            14 -> {
                // Amber botanical warm glow (Pop Sauce / Amber Wings)
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFFFF9F1C), Color(0xFFE76F51), Color(0xFF2A9D8F))
                    )
                )
                drawCircle(Color(0xFFFFE66D).copy(alpha = 0.55f), radius = w * 0.34f, center = Offset(w * 0.32f, h * 0.35f))
                drawCircle(Color(0xFF264653).copy(alpha = 0.65f), radius = w * 0.26f, center = Offset(w * 0.68f, h * 0.62f))
            }
            else -> {
                // Velvet twilight indigo aurora (0 / 15)
                drawRect(
                    Brush.linearGradient(
                        listOf(Color(0xFF191B3A), Color(0xFF3B387C), Color(0xFF0E101F))
                    )
                )
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color(0xFF8A85FF).copy(alpha = 0.62f), Color.Transparent),
                        center = Offset(w * 0.55f, h * 0.38f),
                        radius = w * 0.55f
                    )
                )
                drawCircle(
                    Color.White.copy(alpha = 0.14f),
                    radius = w * 0.28f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = 3f)
                )
            }
        }
    }
}
