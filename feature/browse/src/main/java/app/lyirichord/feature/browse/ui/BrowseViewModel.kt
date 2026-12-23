package app.lyirichord.feature.browse.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lyirichord.core.database.entity.SetlistEntity
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.database.repository.CatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class BrowseRowItem(
    val id: String,
    val title: String,
    val titleNative: String,
    val subtitle: String,
    val community: String,
    val targetSongId: String,
)

data class BrowseUiState(
    val selectedTab: Int = 0,
    val searchQuery: String = "",
    val selectedCommunity: String? = null,
    val rows: List<BrowseRowItem> = emptyList(),
)

@HiltViewModel
class BrowseViewModel @Inject constructor(
    repository: CatalogRepository,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(0)
    private val searchQuery = MutableStateFlow("")
    private val selectedCommunity = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BrowseUiState> = combine(
        repository.observeSongs(),
        repository.observeSetlists(),
        selectedTab,
        searchQuery,
        selectedCommunity,
    ) { songs, setlists, tab, query, community ->
        val filteredSongs = songs.filter { song ->
            val commOk = community == null || song.community.equals(community, ignoreCase = true)
            val q = query.trim()
            val qOk = q.isEmpty() ||
                song.title.contains(q, ignoreCase = true) ||
                song.titleNative.contains(q, ignoreCase = true) ||
                song.artist.contains(q, ignoreCase = true) ||
                song.artistNative.contains(q, ignoreCase = true) ||
                song.album.contains(q, ignoreCase = true) ||
                song.community.contains(q, ignoreCase = true)
            commOk && qOk
        }

        val rows = when (tab) {
            0 -> buildArtistRows(filteredSongs)
            1 -> buildAlbumRows(filteredSongs)
            2 -> buildChordRows(filteredSongs)
            else -> buildSongbookRows(setlists, songs)
        }

        BrowseUiState(
            selectedTab = tab,
            searchQuery = query,
            selectedCommunity = community,
            rows = rows,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BrowseUiState(),
    )

    fun onTabSelected(index: Int) {
        selectedTab.value = index
    }

    fun onSearchChange(query: String) {
        searchQuery.value = query
    }

    fun onCommunityToggle(community: String) {
        selectedCommunity.value = if (selectedCommunity.value == community) null else community
    }

    private fun buildArtistRows(songs: List<SongEntity>): List<BrowseRowItem> =
        songs.groupBy { it.artist }.map { (artist, group) ->
            val first = group.first()
            val albumCount = group.map { it.album }.distinct().size
            BrowseRowItem(
                id = "artist_$artist",
                title = artist,
                titleNative = first.artistNative,
                subtitle = "${group.size} songs, $albumCount ${if (albumCount == 1) "album" else "albums"}",
                community = first.community,
                targetSongId = first.id,
            )
        }

    private fun buildAlbumRows(songs: List<SongEntity>): List<BrowseRowItem> =
        songs.groupBy { it.album }.map { (album, group) ->
            val first = group.first()
            BrowseRowItem(
                id = "album_$album",
                title = album,
                titleNative = first.artist,
                subtitle = "${group.size} tracks · ${first.genre}",
                community = first.community,
                targetSongId = first.id,
            )
        }

    private fun buildChordRows(songs: List<SongEntity>): List<BrowseRowItem> =
        songs.map { song ->
            val uniqueChords = song.chordTimeline.map { it.chord }.distinct().joinToString(" · ")
            BrowseRowItem(
                id = "chord_${song.id}",
                title = "${song.title} (${song.defaultKey})",
                titleNative = song.titleNative,
                subtitle = "Chords: $uniqueChords",
                community = song.community,
                targetSongId = song.id,
            )
        }

    private fun buildSongbookRows(setlists: List<SetlistEntity>, songs: List<SongEntity>): List<BrowseRowItem> {
        val songMap = songs.associateBy { it.id }
        return setlists.map { setlist ->
            val firstSong = setlist.songIds.firstOrNull()?.let { songMap[it] } ?: songs.firstOrNull()
            BrowseRowItem(
                id = setlist.id,
                title = setlist.name,
                titleNative = "",
                subtitle = "${setlist.songIds.size} songs curated",
                community = firstSong?.community ?: "Catalog",
                targetSongId = firstSong?.id ?: "chiga_segen_01",
            )
        }
    }
}
