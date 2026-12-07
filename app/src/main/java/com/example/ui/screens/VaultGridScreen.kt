package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.PlaylistEntity
import com.example.data.local.TrackEntity
import com.example.ui.VaultGridMode
import com.example.ui.VaultTab
import com.example.ui.components.EditorialCoverArt
import com.example.ui.theme.DotGothicFont
import com.example.ui.theme.PlusJakartaFont
import com.example.ui.theme.ZyvenTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VaultGridScreen(
    tracks: List<TrackEntity>,
    playlists: List<PlaylistEntity>,
    activeTab: VaultTab,
    gridMode: VaultGridMode,
    searchQuery: String,
    searchFocusTrigger: Int,
    onSortClick: () -> Unit,
    onTabSelected: (VaultTab) -> Unit,
    onGridCycleClick: () -> Unit,
    onGridLongPressFolders: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTrackClick: (TrackEntity) -> Unit,
    onTrackLongPress: (TrackEntity) -> Unit,
    onPlaylistClick: (PlaylistEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ZyvenTheme.colors
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(searchFocusTrigger) {
        if (searchFocusTrigger > 0) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgCanvas)
            .statusBarsPadding()
    ) {
        // 1. Top Bar: 42dp Sort | Segmented (Albums | Playlists) | 42dp Grid Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Sort button (↓↑)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("vault_sort_button")
                    .clickable(role = Role.Button, onClick = onSortClick),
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
                        imageVector = Icons.Rounded.SwapVert,
                        contentDescription = stringResource(R.string.cd_sort_library),
                        tint = palette.brandIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Segmented Pill Toggle (Albums | Playlists) with sliding elevated capsule
            BoxWithConstraints(
                modifier = Modifier
                    .width(194.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(palette.surfacePill)
                    .padding(3.dp)
            ) {
                val halfW = maxWidth / 2
                val indicatorOffset by animateDpAsState(
                    targetValue = if (activeTab == VaultTab.ALBUMS) 0.dp else halfW,
                    animationSpec = spring(stiffness = 420f),
                    label = "vaultTabSlide"
                )

                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(halfW)
                        .fillMaxHeight()
                        .shadow(4.dp, RoundedCornerShape(16.dp), ambientColor = palette.cardShadow)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surfacePillActive)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("vault_tab_albums")
                            .clickable { onTabSelected(VaultTab.ALBUMS) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.tab_albums),
                            fontFamily = PlusJakartaFont,
                            fontWeight = if (activeTab == VaultTab.ALBUMS) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 13.sp,
                            color = if (activeTab == VaultTab.ALBUMS) palette.inkPrimary else palette.inkSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("vault_tab_playlists")
                            .clickable { onTabSelected(VaultTab.PLAYLISTS) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.tab_playlists),
                            fontFamily = PlusJakartaFont,
                            fontWeight = if (activeTab == VaultTab.PLAYLISTS) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 13.sp,
                            color = if (activeTab == VaultTab.PLAYLISTS) palette.inkPrimary else palette.inkSecondary
                        )
                    }
                }
            }

            // 4-Square Grid Button (⊞)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("vault_grid_button")
                    .combinedClickable(
                        role = Role.Button,
                        onClick = onGridCycleClick,
                        onLongClick = onGridLongPressFolders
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
                        imageVector = if (gridMode == VaultGridMode.FOLDERS) Icons.Rounded.Folder else Icons.Rounded.GridView,
                        contentDescription = stringResource(R.string.cd_grid_mode),
                        tint = palette.brandIndigo,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // 2. Full-Width 44dp Rounded Search Capsule with centered magnifying glass + Search...
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(palette.surfacePill)
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(palette.brandIndigo),
                textStyle = TextStyle(
                    fontFamily = PlusJakartaFont,
                    fontSize = 14.sp,
                    color = palette.inkPrimary,
                    textAlign = if (searchQuery.isEmpty()) TextAlign.Center else TextAlign.Start
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("vault_search_input"),
                decorationBox = { innerTextField ->
                    if (searchQuery.isEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.inkPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.hint_search),
                                fontFamily = PlusJakartaFont,
                                fontSize = 14.sp,
                                color = palette.inkSecondary
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = palette.brandIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                innerTextField()
                            }
                        }
                    }
                }
            )
        }

        // 3. Vault Content: 3-Column Pure Artwork Mosaic (default), 2-Column Gallery, or Direct Folder Browser
        when {
            gridMode == VaultGridMode.FOLDERS -> {
                val grouped = tracks.groupBy { it.folderPath.ifBlank { "/Music" } }.entries.toList()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(grouped, key = { it.key }) { (folder, folderTracks) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.surfaceCard)
                                .clickable { folderTracks.firstOrNull()?.let(onTrackClick) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            EditorialCoverArt(
                                seed = folderTracks.firstOrNull()?.artworkSeed ?: 1,
                                artworkUrl = folderTracks.firstOrNull()?.artworkUrl.orEmpty(),
                                contentDescription = folder,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder,
                                    fontFamily = DotGothicFont,
                                    fontSize = 13.sp,
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${folderTracks.size} tracks • ${folderTracks.firstOrNull()?.codec ?: "FLAC"}",
                                    fontFamily = PlusJakartaFont,
                                    fontSize = 11.sp,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            activeTab == VaultTab.PLAYLISTS -> {
                val filteredPlaylists = if (searchQuery.isBlank()) playlists else playlists.filter {
                    it.title.contains(searchQuery, true) || it.subtitle.contains(searchQuery, true)
                }
                val columns = if (gridMode == VaultGridMode.TWO_COL) 2 else 3
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(filteredPlaylists, key = { "pl_${it.id}" }) { pl ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { onPlaylistClick(pl) }
                                .testTag("vault_playlist_${pl.id}")
                        ) {
                            EditorialCoverArt(
                                seed = pl.artworkSeed,
                                artworkUrl = pl.artworkUrl,
                                contentDescription = pl.title,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            else -> {
                // Default 3-Column Pure Artwork Mosaic: 5dp spacing, 12dp outer padding, 9dp corner radius, ZERO text captions!
                val columns = if (gridMode == VaultGridMode.TWO_COL) 2 else 3
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("vault_mosaic_grid"),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(tracks, key = { it.id }) { track ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .combinedClickable(
                                    onClick = { onTrackClick(track) },
                                    onLongClick = { onTrackLongPress(track) }
                                )
                                .testTag("vault_tile_${track.id}")
                        ) {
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
    }
}
