package app.lyirichord.feature.home.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lyirichord.core.audio.BulkDownloadState
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.designsystem.components.LyiriChordEmblem
import app.lyirichord.core.designsystem.theme.LyiriChordColors
import app.lyirichord.core.designsystem.theme.emerald

private val communities = listOf(
    "All",
    "Chakma (চাকমা)",
    "Marma (মারমা)",
    "Tripura (ত্রিপুরা)",
    "Santali",
    "Garo",
    "Tanchangya",
)

/**
 * Home Screen — spec §3, Screen Group A, item 1.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToPlayer: (String) -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToSubmit: () -> Unit = {},
    onNavigateToBrowseTab: (Int) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSettingsDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LyiriChordEmblem(size = 26.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "LyiriChord",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = LyiriChordColors.TextPrimary,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onNavigateToBrowseTab(0) }) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Quick Search",
                            tint = LyiriChordColors.TextPrimary,
                        )
                    }
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings",
                            tint = LyiriChordColors.TextSecondary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                GlobalSearchBar(
                    query = state.searchQuery,
                    onQueryChange = viewModel::onSearchQueryChange,
                )
            }
            item {
                AnimatedVisibility(visible = !state.bannerDismissed && (state.pendingDownloadMb > 0 || state.bulkDownloadState.isDownloading)) {
                    OfflineSyncBanner(
                        pendingMb = state.pendingDownloadMb,
                        bulkState = state.bulkDownloadState,
                        onDismiss = viewModel::onDismissBanner,
                        onDownloadAll = viewModel::onDownloadAllClick,
                    )
                }
            }
            item {
                CategoryGrid(
                    artistCount = state.artistCount,
                    albumCount = state.albumCount,
                    chordCount = state.chordCount,
                    songbookCount = state.songbookCount,
                    onCategoryClick = onNavigateToBrowseTab,
                )
            }
            item {
                CommunitiesFilterRow(
                    selected = state.selectedCommunity,
                    onSelected = viewModel::onCommunitySelected,
                )
            }
            item {
                RecentlyPlayedRow(
                    songs = state.filteredSongs,
                    onSongTap = { id ->
                        viewModel.onSongOpened(id)
                        onNavigateToPlayer(id)
                    },
                )
            }
            item {
                CommunityContributionBanner(onClick = onNavigateToSubmit)
            }
        }
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = LyiriChordColors.DarkSlatePine,
            title = { Text("Sync & Offline Settings", color = LyiriChordColors.TextPrimary) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Download over Wi-Fi only", color = LyiriChordColors.TextPrimary)
                        Text(
                            "Preserve mobile data for Opus pack sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = LyiriChordColors.TextSecondary,
                        )
                    }
                    Switch(
                        checked = state.wifiOnlyDownload,
                        onCheckedChange = { viewModel.onToggleWifiOnly() },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("Done", color = emerald)
                }
            },
        )
    }
}

@Composable
private fun GlobalSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(LyiriChordColors.MutedCharcoalTeal)
            .border(1.dp, LyiriChordColors.BorderSubtle, RoundedCornerShape(28.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = LyiriChordColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search songs, artists, community, languages...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LyiriChordColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = LyiriChordColors.TextPrimary),
                cursorBrush = SolidColor(emerald),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(20.dp)) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Clear",
                    tint = LyiriChordColors.TextSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun OfflineSyncBanner(
    pendingMb: Int,
    bulkState: BulkDownloadState,
    onDismiss: () -> Unit,
    onDownloadAll: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = LyiriChordColors.DeepTeal.copy(alpha = 0.45f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(emerald.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = null,
                        tint = emerald,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (bulkState.isDownloading) "Downloading offline pack..." else "Download all songs",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LyiriChordColors.TextPrimary,
                    )
                    Text(
                        text = if (bulkState.isDownloading) {
                            "${bulkState.completedCount} of ${bulkState.totalCount} songs cached"
                        } else {
                            "Download every song once and use the app without internet ($pendingMb MB)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LyiriChordColors.TextSecondary,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss",
                        tint = LyiriChordColors.TextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { if (bulkState.isDownloading) bulkState.progress else 0.18f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = emerald,
                trackColor = LyiriChordColors.MutedCharcoalTeal,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Not now", color = LyiriChordColors.TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onDownloadAll,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = emerald,
                        contentColor = LyiriChordColors.ObsidianCharcoal,
                    ),
                ) {
                    Icon(
                        imageVector = if (bulkState.isDownloading) Icons.Filled.Pause else Icons.Filled.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (bulkState.isDownloading) "Pause" else "Download All",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryGrid(
    artistCount: Int,
    albumCount: Int,
    chordCount: Int,
    songbookCount: Int,
    onCategoryClick: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CategoryCard(
                title = "Artists",
                count = artistCount.toString(),
                icon = Icons.Filled.Person,
                onClick = { onCategoryClick(0) },
                modifier = Modifier.weight(1f),
            )
            CategoryCard(
                title = "Albums",
                count = albumCount.toString(),
                icon = Icons.Filled.Album,
                onClick = { onCategoryClick(1) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CategoryCard(
                title = "Guitar Chords",
                count = "$chordCount+",
                icon = Icons.Filled.MusicNote,
                onClick = { onCategoryClick(2) },
                modifier = Modifier.weight(1f),
            )
            CategoryCard(
                title = "Songbooks",
                count = songbookCount.toString(),
                icon = Icons.Filled.MenuBook,
                onClick = { onCategoryClick(3) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CategoryCard(
    title: String,
    count: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = LyiriChordColors.DarkSlatePine),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(LyiriChordColors.DeepTeal),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = emerald, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = LyiriChordColors.TextPrimary,
                )
                Text(
                    text = count,
                    style = MaterialTheme.typography.bodySmall,
                    color = emerald,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun CommunitiesFilterRow(
    selected: String,
    onSelected: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Indigenous Communities",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = LyiriChordColors.TextPrimary,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(communities) { label ->
                val isActive = label == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isActive) emerald else LyiriChordColors.MutedCharcoalTeal)
                        .clickable { onSelected(label) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isActive) LyiriChordColors.ObsidianCharcoal else LyiriChordColors.TextPrimary,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentlyPlayedRow(
    songs: List<SongEntity>,
    onSongTap: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Recently Played & Featured",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = LyiriChordColors.TextPrimary,
            )
            Text(
                text = "${songs.size} songs",
                style = MaterialTheme.typography.bodySmall,
                color = LyiriChordColors.TextSecondary,
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(songs, key = { it.id }) { song ->
                Card(
                    modifier = Modifier
                        .width(156.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSongTap(song.id) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = LyiriChordColors.DarkSlatePine),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(LyiriChordColors.DeepTeal.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LibraryMusic,
                                contentDescription = null,
                                tint = emerald,
                                modifier = Modifier.size(34.dp),
                            )
                            if (song.isDownloaded) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Offline cached",
                                    tint = emerald,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(18.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${song.title} (${song.titleNative})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = LyiriChordColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${song.artist} · ${song.defaultKey}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LyiriChordColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityContributionBanner(onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = LyiriChordColors.DarkSlatePine),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(emerald.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.EditNote,
                    contentDescription = null,
                    tint = emerald,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Share lyrics & chords",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = LyiriChordColors.TextPrimary,
                )
                Text(
                    text = "Send us lyrics for a future update",
                    style = MaterialTheme.typography.bodySmall,
                    color = LyiriChordColors.TextSecondary,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = LyiriChordColors.TextSecondary,
            )
        }
    }
}
