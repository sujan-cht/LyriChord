package app.lyirichord.feature.home.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lyirichord.core.audio.BulkDownloadState
import app.lyirichord.core.audio.OfflineDownloadManager
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.database.repository.CatalogRepository
import app.lyirichord.core.network.CatalogSyncManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val searchQuery: String = "",
    val selectedCommunity: String = "All",
    val bannerDismissed: Boolean = false,
    val wifiOnlyDownload: Boolean = false,
    val songs: List<SongEntity> = emptyList(),
    val filteredSongs: List<SongEntity> = emptyList(),
    val artistCount: Int = 0,
    val albumCount: Int = 0,
    val chordCount: Int = 96,
    val songbookCount: Int = 0,
    val pendingDownloadMb: Int = 0,
    val bulkDownloadState: BulkDownloadState = BulkDownloadState(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: CatalogRepository,
    private val downloadManager: OfflineDownloadManager,
    private val syncManager: CatalogSyncManager,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCommunity = MutableStateFlow("All")
    private val bannerDismissed = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeSongs(),
        repository.observeSetlists(),
        downloadManager.bulkState,
        searchQuery,
        selectedCommunity,
    ) { songs, setlists, bulk, query, community ->
        val filtered = songs.filter { song ->
            val matchesCommunity = community == "All" ||
                community.startsWith(song.community, ignoreCase = true)
            val q = query.trim()
            val matchesQuery = q.isEmpty() ||
                song.title.contains(q, ignoreCase = true) ||
                song.titleNative.contains(q, ignoreCase = true) ||
                song.artist.contains(q, ignoreCase = true) ||
                song.community.contains(q, ignoreCase = true)
            matchesCommunity && matchesQuery
        }
        val pendingBytes = songs.filter { !it.isDownloaded }.sumOf { it.compressedSizeBytes }
        HomeUiState(
            searchQuery = query,
            selectedCommunity = community,
            bannerDismissed = bannerDismissed.value,
            wifiOnlyDownload = bulk.wifiOnly,
            songs = songs,
            filteredSongs = filtered,
            artistCount = songs.map { it.artist }.distinct().size,
            albumCount = songs.map { it.album }.distinct().size,
            chordCount = songs.flatMap { it.chordTimeline.map { c -> c.chord } }.distinct().size.coerceAtLeast(12),
            songbookCount = setlists.size,
            pendingDownloadMb = (pendingBytes / (1024L * 1024L)).toInt().coerceAtLeast(if (pendingBytes > 0) 1 else 0),
            bulkDownloadState = bulk,
        )
    }.combine(bannerDismissed) { state, dismissed ->
        state.copy(bannerDismissed = dismissed)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            syncManager.syncCatalogFromManifest()
        }
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onCommunitySelected(community: String) {
        selectedCommunity.value = community
    }

    fun onDismissBanner() {
        bannerDismissed.value = true
    }

    fun onDownloadAllClick() {
        val st = downloadManager.bulkState.value
        if (st.isDownloading) {
            downloadManager.pauseBulkDownload()
        } else {
            downloadManager.enqueueDownloadAll()
        }
    }

    fun onToggleWifiOnly() {
        downloadManager.setWifiOnly(!downloadManager.bulkState.value.wifiOnly)
    }

    fun onSongOpened(songId: String) {
        viewModelScope.launch {
            repository.markPlayed(songId)
        }
    }
}
