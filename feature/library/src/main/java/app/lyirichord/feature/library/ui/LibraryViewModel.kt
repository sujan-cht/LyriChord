package app.lyirichord.feature.library.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lyirichord.core.audio.OfflineDownloadManager
import app.lyirichord.core.database.entity.SetlistEntity
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.database.repository.CatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryFilter { ALL, FAVORITES, OFFLINE }

data class LibraryUiState(
    val downloadedCount: Int = 0,
    val downloadedMb: Int = 0,
    val totalCount: Int = 0,
    val favoritesCount: Int = 0,
    val setlists: List<SetlistEntity> = emptyList(),
    val displayedSongs: List<SongEntity> = emptyList(),
    val activeFilter: LibraryFilter = LibraryFilter.ALL,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: CatalogRepository,
    private val downloadManager: OfflineDownloadManager,
) : ViewModel() {

    private val activeFilter = MutableStateFlow(LibraryFilter.ALL)

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.observeSongs(),
        repository.observeSetlists(),
        activeFilter,
    ) { songs, setlists, filter ->
        val downloaded = songs.filter { it.isDownloaded }
        val favorites = songs.filter { it.isFavorite }
        val displayed = when (filter) {
            LibraryFilter.ALL -> songs
            LibraryFilter.FAVORITES -> favorites
            LibraryFilter.OFFLINE -> downloaded
        }
        val bytes = downloaded.sumOf { it.compressedSizeBytes }
        LibraryUiState(
            downloadedCount = downloaded.size,
            downloadedMb = (bytes / (1024L * 1024L)).toInt().coerceAtLeast(if (bytes > 0) 1 else 0),
            totalCount = songs.size,
            favoritesCount = favorites.size,
            setlists = setlists,
            displayedSongs = displayed,
            activeFilter = filter,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(),
    )

    fun setFilter(filter: LibraryFilter) {
        activeFilter.value = if (activeFilter.value == filter) LibraryFilter.ALL else filter
    }

    fun deleteAllDownloads() {
        viewModelScope.launch {
            downloadManager.deleteAllOfflineFiles()
        }
    }

    fun createSetlist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createSetlist(name)
        }
    }

    fun deleteSetlist(id: String) {
        viewModelScope.launch {
            repository.deleteSetlist(id)
        }
    }
}
