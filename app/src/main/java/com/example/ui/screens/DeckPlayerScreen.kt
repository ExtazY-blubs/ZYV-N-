package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.audio.FftForensicsReport
import com.example.data.local.TrackEntity
import com.example.ui.PlaybackState
import com.example.ui.components.DottedTransportPill
import com.example.ui.components.EditorialCoverArt
import com.example.ui.components.FannedDeckCarousel
import com.example.ui.components.RingedPlanetIcon
import com.example.ui.theme.PlusJakartaFont
import com.example.ui.theme.SacramentoFont
import com.example.ui.theme.ZyvenTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DeckPlayerScreen(
    tracks: List<TrackEntity>,
    deckIndex: Int,
    playback: PlaybackState,
    connectedSourceLabel: String,
    isBsideFlipped: Boolean,
    forensicsReport: FftForensicsReport?,
    scrollTopTrigger: Int,
    onBackClick: () -> Unit,
    onLogoTap: () -> Unit,
    onLogoLongPress: () -> Unit,
    onPlanetTap: () -> Unit,
    onPlanetLongPress: () -> Unit,
    onSourcePillTap: () -> Unit,
    onSourcePillLongPress: () -> Unit,
    onDeckSnap: (Int) -> Unit,
    onCenterCardTap: () -> Unit,
    onFlipToggle: () -> Unit,
    onTrackContextOpen: (TrackEntity) -> Unit,
    onPrevClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onSwipeUpFullPlayer: () -> Unit,
    onFlywheelRotate: (Float, Float) -> Unit,
    onFlywheelRelease: () -> Unit,
    onRankedCardClick: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ZyvenTheme.colors
    val listState = rememberLazyListState()
    val focusedTrack = tracks.getOrNull(deckIndex) ?: playback.currentTrack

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
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(bottom = 112.dp)
    ) {
        // 1. Top Bar: 42dp Back | Script ZYVÉN | 42dp Ringed Planet
        item(key = "deck_topbar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("deck_back_button")
                        .clickable(role = Role.Button, onClick = onBackClick),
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
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_button),
                            tint = palette.inkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.brand_wordmark),
                    fontFamily = SacramentoFont,
                    fontSize = 31.sp,
                    color = palette.brandIndigo,
                    modifier = Modifier
                        .testTag("deck_logo_wordmark")
                        .combinedClickable(
                            onClick = onLogoTap,
                            onLongClick = onLogoLongPress
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("deck_planet_button")
                        .combinedClickable(
                            role = Role.Button,
                            onClick = onPlanetTap,
                            onLongClick = onPlanetLongPress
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
                        RingedPlanetIcon(tint = palette.brandIndigo)
                    }
                }
            }
        }

        // 2. Centered 34dp Source Connector Pill ("Connect Spotify")
        item(key = "deck_source_pill") {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(palette.surfacePill)
                    .testTag("deck_source_pill")
                    .combinedClickable(
                        role = Role.Button,
                        onClick = onSourcePillTap,
                        onLongClick = onSourcePillLongPress
                    )
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = connectedSourceLabel,
                    fontFamily = PlusJakartaFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = palette.inkSecondary
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // 3. 3D Fanned Card Deck + Vinyl B-Side Flip
        item(key = "deck_carousel") {
            FannedDeckCarousel(
                tracks = tracks,
                currentIndex = deckIndex,
                isFlipped = isBsideFlipped,
                forensicsReport = forensicsReport,
                onSnapToIndex = onDeckSnap,
                onCenterTap = onCenterCardTap,
                onFlipToggle = onFlipToggle,
                onCenterLongPress = onTrackContextOpen
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        // 4. Centered Track Metadata
        item(key = "deck_metadata") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = focusedTrack?.artist ?: "Marc Demarco",
                    fontFamily = PlusJakartaFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = focusedTrack?.title ?: "Rock And Roll Night Club",
                    fontFamily = PlusJakartaFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${focusedTrack?.year ?: 2010}  •  ${focusedTrack?.albumTrackCount ?: 10} Tracks",
                    fontFamily = PlusJakartaFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 5. Compact 24-Dot Transport Pill + Weighted Flywheel
        item(key = "deck_transport") {
            DottedTransportPill(
                isPlaying = playback.isPlaying,
                progress = playback.progress,
                flywheelScrubbing = playback.flywheelScrubbing,
                flywheelPreviewMs = playback.flywheelPreviewMs,
                onPrevClick = onPrevClick,
                onPlayPauseClick = onPlayPauseClick,
                onNextClick = onNextClick,
                onSwipeUpOpenFullPlayer = onSwipeUpFullPlayer,
                onFlywheelRotate = onFlywheelRotate,
                onFlywheelRelease = onFlywheelRelease
            )
            Spacer(modifier = Modifier.height(22.dp))
        }

        // 6. Ranked Portrait Strip (136dp x 184dp, bold white numerals 1, 2, 3...)
        item(key = "deck_ranked_strip") {
            val ranked = tracks.sortedByDescending { it.playCount }.take(8)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(ranked, key = { _, t -> "ranked_${t.id}" }) { index, track ->
                    Box(
                        modifier = Modifier
                            .width(136.dp)
                            .height(184.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { onRankedCardClick(track) }
                            .testTag("ranked_portrait_${index + 1}")
                    ) {
                        EditorialCoverArt(
                            seed = track.artworkSeed,
                            artworkUrl = track.artworkUrl,
                            contentDescription = track.title,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.42f),
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.28f)
                                        )
                                    )
                                )
                        )
                        Text(
                            text = "${index + 1}",
                            fontFamily = PlusJakartaFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 12.dp, top = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
