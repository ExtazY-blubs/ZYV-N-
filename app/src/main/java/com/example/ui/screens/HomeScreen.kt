package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.PlaylistEntity
import com.example.ui.components.EditorialCoverArt
import com.example.ui.theme.PlusJakartaFont
import com.example.ui.theme.SacramentoFont
import com.example.ui.theme.ZyvenTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    heroPlaylists: List<PlaylistEntity>,
    blastPlaylists: List<PlaylistEntity>,
    dayPlaylists: List<PlaylistEntity>,
    scrollTopTrigger: Int,
    onAvatarTap: () -> Unit,
    onAvatarLongPress: () -> Unit,
    onLogoTap: () -> Unit,
    onLogoLongPress: () -> Unit,
    onBellTap: () -> Unit,
    onBellLongPress: () -> Unit,
    onPlaylistPlay: (PlaylistEntity) -> Unit,
    onPlaylistOpenDeck: (PlaylistEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ZyvenTheme.colors
    val listState = rememberLazyListState()

    LaunchedEffect(scrollTopTrigger) {
        if (scrollTopTrigger > 0) {
            listState.animateScrollToItem(0)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 112.dp)
    ) {
        // 1. Top Bar (56dp height, 18dp horizontal padding)
        item(key = "home_topbar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 42dp Circular Avatar + 6dp Indigo Dot
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_avatar_button")
                        .combinedClickable(
                            role = Role.Button,
                            onClick = onAvatarTap,
                            onLongClick = onAvatarLongPress
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(42.dp)) {
                        EditorialCoverArt(
                            seed = 4,
                            contentDescription = stringResource(R.string.cd_profile_avatar),
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 1.dp, y = (-1).dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(palette.brandIndigoGlow)
                                .border(1.dp, palette.bgCanvas, CircleShape)
                        )
                    }
                }

                // Centered Script Wordmark ZYVÉN (28sp)
                Text(
                    text = stringResource(R.string.brand_wordmark),
                    fontFamily = SacramentoFont,
                    fontSize = 31.sp,
                    color = palette.brandIndigo,
                    modifier = Modifier
                        .testTag("home_logo_wordmark")
                        .combinedClickable(
                            onClick = onLogoTap,
                            onLongClick = onLogoLongPress
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )

                // 42dp Circular Soft-Surface Bell Button + 6dp Indigo Dot
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("home_bell_button")
                        .combinedClickable(
                            role = Role.Button,
                            onClick = onBellTap,
                            onLongClick = onBellLongPress
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceCard),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = stringResource(R.string.cd_downloads_bell),
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-8).dp, y = 8.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.brandIndigoGlow)
                        )
                    }
                }
            }
        }

        // 2. Hero Carousel (peeking ~78% viewport width, 14dp gap)
        item(key = "home_hero_carousel") {
            Spacer(modifier = Modifier.height(10.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cardWidth = (maxWidth * 0.78f).coerceAtMost(330.dp)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(heroPlaylists, key = { it.id }) { item ->
                        HeroPlaylistCard(
                            playlist = item,
                            cardWidth = cardWidth,
                            onCardClick = { onPlaylistOpenDeck(item) },
                            onPlayClick = { onPlaylistPlay(item) }
                        )
                    }
                }
            }
        }

        // 3. BLAST TODAY Section
        item(key = "home_blast_header") {
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.section_blast_today),
                fontFamily = PlusJakartaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 0.6.sp,
                color = palette.brandIndigo,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        item(key = "home_blast_row") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(blastPlaylists, key = { it.id }) { item ->
                    BlastTodayCard(
                        playlist = item,
                        onCardClick = { onPlaylistOpenDeck(item) },
                        onPlayClick = { onPlaylistPlay(item) }
                    )
                }
            }
        }

        // 4. PLAYLIST OF THE DAY Section
        item(key = "home_day_header") {
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.section_playlist_of_day),
                fontFamily = PlusJakartaFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 0.6.sp,
                color = palette.brandIndigo,
                modifier = Modifier.padding(horizontal = 18.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        item(key = "home_day_row") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(dayPlaylists, key = { it.id }) { item ->
                    DayPlaylistSquareCard(
                        playlist = item,
                        onClick = { onPlaylistPlay(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroPlaylistCard(
    playlist: PlaylistEntity,
    cardWidth: androidx.compose.ui.unit.Dp,
    onCardClick: () -> Unit,
    onPlayClick: () -> Unit
) {
    val palette = ZyvenTheme.colors
    Column(
        modifier = Modifier
            .width(cardWidth)
            .testTag("hero_card_${playlist.id}")
    ) {
        Text(
            text = playlist.eyebrow.uppercase(),
            fontFamily = PlusJakartaFont,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            letterSpacing = 0.7.sp,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = playlist.title,
            fontFamily = PlusJakartaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = playlist.subtitle,
            fontFamily = SacramentoFont,
            fontSize = 20.sp,
            color = palette.brandIndigo,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.offset(y = (-2).dp)
        )
        Spacer(modifier = Modifier.height(6.dp))

        // 174dp tall, 22dp rounded artwork card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(174.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = palette.cardShadow,
                    spotColor = palette.cardShadow
                )
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onCardClick)
        ) {
            EditorialCoverArt(
                seed = playlist.artworkSeed,
                artworkUrl = playlist.artworkUrl,
                contentDescription = playlist.title,
                modifier = Modifier.fillMaxSize()
            )
            // Bottom dark gradient scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.32f),
                                0.45f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.78f)
                            )
                        )
                    )
            )
            // Top-left white title
            Text(
                text = playlist.title,
                fontFamily = PlusJakartaFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            )
            // Bottom-left 2-line description
            Text(
                text = playlist.description,
                fontFamily = PlusJakartaFont,
                fontWeight = FontWeight.Normal,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 14.dp, bottom = 14.dp, end = 66.dp)
            )
            // Bottom-right 42dp frosted play circle with indigo triangle
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f))
                    .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                    .testTag("hero_play_${playlist.id}")
                    .clickable(onClick = onPlayClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = palette.brandIndigoGlow,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun BlastTodayCard(
    playlist: PlaylistEntity,
    onCardClick: () -> Unit,
    onPlayClick: () -> Unit
) {
    val palette = ZyvenTheme.colors
    val ringColor = Color(playlist.ringColorHex)

    Column(
        modifier = Modifier
            .width(172.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(palette.surfaceCard)
            .clickable(onClick = onCardClick)
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .testTag("blast_card_${playlist.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Circular cover with 4dp ring + 3 overlapping 26dp mini bubbles + 99+ counter + Play pill
        Box(
            modifier = Modifier
                .size(116.dp),
            contentAlignment = Alignment.Center
        ) {
            // 92dp circular main cover + 4dp colored ring
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .border(4.dp, ringColor, CircleShape)
                    .padding(4.dp)
                    .clip(CircleShape)
            ) {
                EditorialCoverArt(
                    seed = playlist.artworkSeed,
                    artworkUrl = playlist.artworkUrl,
                    contentDescription = playlist.title,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top-right mini bubble 1
            EditorialCoverArt(
                seed = playlist.artworkSeed + 3,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-6).dp, y = 4.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, palette.surfaceCard, CircleShape)
            )
            // Right mini bubble 2
            EditorialCoverArt(
                seed = playlist.artworkSeed + 6,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = (-2).dp, y = 4.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, palette.surfaceCard, CircleShape)
            )
            // Bottom-left mini bubble 3
            EditorialCoverArt(
                seed = playlist.artworkSeed + 9,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = 2.dp, y = (-14).dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, palette.surfaceCard, CircleShape)
            )

            // 99+ counter badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 0.dp, y = 20.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            ) {
                Text(
                    text = playlist.tagLabel,
                    fontFamily = PlusJakartaFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 9.sp,
                    color = Color.White
                )
            }

            // Frosted Play pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = 0.dp, y = (-2).dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.42f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onPlayClick)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "Play",
                    fontFamily = PlusJakartaFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = playlist.eyebrow.uppercase(),
            fontFamily = PlusJakartaFont,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 0.5.sp,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = playlist.title,
            fontFamily = PlusJakartaFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = playlist.subtitle,
            fontFamily = PlusJakartaFont,
            fontWeight = FontWeight.Normal,
            fontSize = 10.sp,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DayPlaylistSquareCard(
    playlist: PlaylistEntity,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(156.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("day_playlist_${playlist.id}")
    ) {
        EditorialCoverArt(
            seed = playlist.artworkSeed,
            artworkUrl = playlist.artworkUrl,
            contentDescription = playlist.title,
            modifier = Modifier.fillMaxSize()
        )
        // Top-left frosted pill tag ("Album", "Song")
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.36f))
                .border(0.75.dp, Color.White.copy(alpha = 0.38f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp)
        ) {
            Text(
                text = playlist.tagLabel,
                fontFamily = PlusJakartaFont,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = Color.White
            )
        }
    }
}
