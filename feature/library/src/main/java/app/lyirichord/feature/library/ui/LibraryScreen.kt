package app.lyirichord.feature.library.ui

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lyirichord.core.database.entity.SetlistEntity
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.designsystem.theme.LyiriChordColors
import app.lyirichord.core.designsystem.theme.coralRed
import app.lyirichord.core.designsystem.theme.emerald

/**
 * My Library Screen — spec §3, Screen Group A, item 4.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onNavigateToPlayer: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showNewSetlistDialog by remember { mutableStateOf(false) }
    var newSetlistName by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "My Library",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LyiriChordColors.TextPrimary,
                    )
                },
                actions = {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            imageVector = Icons.Filled.Storage,
                            contentDescription = "Manage Storage",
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
                OfflineStorageSummaryCard(
                    downloadedCount = state.downloadedCount,
                    totalCount = state.totalCount,
                    downloadedMb = state.downloadedMb,
                    onManageStorage = { showDeleteConfirm = true },
                )
            }
            item {
                QuickAccessRows(
                    favoritesCount = state.favoritesCount,
                    downloadedCount = state.downloadedCount,
                    activeFilter = state.activeFilter,
                    onFavoritesClick = { viewModel.setFilter(LibraryFilter.FAVORITES) },
                    onOfflineClick = { viewModel.setFilter(LibraryFilter.OFFLINE) },
                )
            }
            item {
                CustomSetlistsRow(
                    setlists = state.setlists,
                    onCreateClick = { showNewSetlistDialog = true },
                    onSetlistClick = { setlist ->
                        val target = setlist.songIds.firstOrNull() ?: state.displayedSongs.firstOrNull()?.id
                        if (target != null) onNavigateToPlayer(target)
                    },
                    onDeleteSetlist = viewModel::deleteSetlist,
                )
            }
            item {
                val heading = when (state.activeFilter) {
                    LibraryFilter.ALL -> "Recently Played (${state.displayedSongs.size})"
                    LibraryFilter.FAVORITES -> "Favorites & Saved (${state.displayedSongs.size})"
                    LibraryFilter.OFFLINE -> "Offline Downloaded (${state.displayedSongs.size})"
                }
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = LyiriChordColors.TextPrimary,
                )
            }
            items(state.displayedSongs, key = { it.id }) { song ->
                LibrarySongRow(
                    song = song,
                    onClick = { onNavigateToPlayer(song.id) },
                )
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = LyiriChordColors.DarkSlatePine,
            title = { Text("Manage Offline Storage", color = LyiriChordColors.TextPrimary) },
            text = {
                Text(
                    text = "Remove ${state.downloadedCount} downloaded Opus tracks (${state.downloadedMb} MB) from device storage? Catalog lyrics and chords stay available offline.",
                    color = LyiriChordColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAllDownloads()
                        showDeleteConfirm = false
                    },
                ) {
                    Text("Delete All", color = coralRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = LyiriChordColors.TextPrimary)
                }
            },
        )
    }

    if (showNewSetlistDialog) {
        AlertDialog(
            onDismissRequest = { showNewSetlistDialog = false },
            containerColor = LyiriChordColors.DarkSlatePine,
            title = { Text("New Custom Setlist", color = LyiriChordColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newSetlistName,
                    onValueChange = { newSetlistName = it },
                    label = { Text("Setlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createSetlist(newSetlistName)
                        newSetlistName = ""
                        showNewSetlistDialog = false
                    },
                ) {
                    Text("Create", color = emerald)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewSetlistDialog = false }) {
                    Text("Cancel", color = LyiriChordColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun OfflineStorageSummaryCard(
    downloadedCount: Int,
    totalCount: Int,
    downloadedMb: Int,
    onManageStorage: () -> Unit,
) {
    val progress = if (totalCount > 0) downloadedCount.toFloat() / totalCount.toFloat() else 0f
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = LyiriChordColors.DarkSlatePine),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Filled.Download, contentDescription = null, tint = emerald)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Downloaded Songs",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = LyiriChordColors.TextPrimary,
                    )
                    Text(
                        text = "$downloadedCount songs · $downloadedMb MB",
                        style = MaterialTheme.typography.bodySmall,
                        color = LyiriChordColors.TextSecondary,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = emerald,
                trackColor = LyiriChordColors.MutedCharcoalTeal,
            )
            FilledTonalButton(
                onClick = onManageStorage,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = LyiriChordColors.MutedCharcoalTeal,
                    contentColor = LyiriChordColors.TextPrimary,
                ),
            ) {
                Icon(imageVector = Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Manage Storage / Delete All")
            }
        }
    }
}

@Composable
private fun QuickAccessRows(
    favoritesCount: Int,
    downloadedCount: Int,
    activeFilter: LibraryFilter,
    onFavoritesClick: () -> Unit,
    onOfflineClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QuickAccessRow(
            icon = Icons.Filled.Favorite,
            label = "Favorites & Saved ($favoritesCount)",
            selected = activeFilter == LibraryFilter.FAVORITES,
            onClick = onFavoritesClick,
        )
        QuickAccessRow(
            icon = Icons.Filled.Download,
            label = "Offline Downloaded ($downloadedCount)",
            selected = activeFilter == LibraryFilter.OFFLINE,
            onClick = onOfflineClick,
        )
    }
}

@Composable
private fun QuickAccessRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) LyiriChordColors.DeepTeal.copy(alpha = 0.55f) else LyiriChordColors.DarkSlatePine)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = emerald)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = LyiriChordColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = LyiriChordColors.TextSecondary,
        )
    }
}

@Composable
private fun CustomSetlistsRow(
    setlists: List<SetlistEntity>,
    onCreateClick: () -> Unit,
    onSetlistClick: (SetlistEntity) -> Unit,
    onDeleteSetlist: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Custom Setlists (${setlists.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = LyiriChordColors.TextPrimary,
            )
            TextButton(onClick = onCreateClick) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null, tint = emerald, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New", color = emerald)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(setlists, key = { it.id }) { setlist ->
                var menuOpen by remember { mutableStateOf(false) }
                Card(
                    modifier = Modifier
                        .width(150.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSetlistClick(setlist) },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = LyiriChordColors.DarkSlatePine),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = setlist.name,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = LyiriChordColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = setlist.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = LyiriChordColors.TextSecondary,
                            )
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(24.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Setlist options",
                                    tint = LyiriChordColors.TextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Delete Setlist", color = coralRed) },
                                    onClick = {
                                        menuOpen = false
                                        onDeleteSetlist(setlist.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibrarySongRow(
    song: SongEntity,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(LyiriChordColors.DarkSlatePine)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(LyiriChordColors.DeepTeal),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = Icons.Filled.LibraryMusic, contentDescription = null, tint = emerald)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = LyiriChordColors.TextPrimary,
            )
            Text(
                text = "${song.artist} · Key: ${song.defaultKey}",
                style = MaterialTheme.typography.bodySmall,
                color = LyiriChordColors.TextSecondary,
            )
        }
        if (song.isDownloaded) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = emerald,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = emerald,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
