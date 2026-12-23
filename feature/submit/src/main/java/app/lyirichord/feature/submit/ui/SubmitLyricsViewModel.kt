package app.lyirichord.feature.submit.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lyirichord.core.network.CatalogSyncManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubmitLyricsUiState(
    val songName: String = "",
    val artistCommunity: String = "",
    val album: String = "",
    val selectedLanguage: String = "Chakma (চাকমা)",
    val lyricsText: String = "",
    val photoUris: List<String> = emptyList(),
    val isSubmitting: Boolean = false,
    val submittedId: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class SubmitLyricsViewModel @Inject constructor(
    private val syncManager: CatalogSyncManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubmitLyricsUiState())
    val uiState: StateFlow<SubmitLyricsUiState> = _uiState.asStateFlow()

    fun onSongNameChange(value: String) {
        _uiState.value = _uiState.value.copy(songName = value.take(100), errorMessage = null)
    }

    fun onArtistChange(value: String) {
        _uiState.value = _uiState.value.copy(artistCommunity = value.take(100), errorMessage = null)
    }

    fun onAlbumChange(value: String) {
        _uiState.value = _uiState.value.copy(album = value.take(100))
    }

    fun onLanguageSelected(language: String) {
        _uiState.value = _uiState.value.copy(selectedLanguage = language)
    }

    fun onLyricsChange(value: String) {
        _uiState.value = _uiState.value.copy(lyricsText = value)
    }

    fun onPhotosAdded(uris: List<String>) {
        val merged = (_uiState.value.photoUris + uris).distinct().take(10)
        _uiState.value = _uiState.value.copy(photoUris = merged)
    }

    fun onRemovePhoto(uri: String) {
        _uiState.value = _uiState.value.copy(photoUris = _uiState.value.photoUris - uri)
    }

    fun submit() {
        val cur = _uiState.value
        if (cur.songName.isBlank() || cur.artistCommunity.isBlank()) {
            _uiState.value = cur.copy(errorMessage = "Please enter both Song name and Artist / Community.")
            return
        }
        viewModelScope.launch {
            _uiState.value = cur.copy(isSubmitting = true, errorMessage = null)
            val result = syncManager.submitCommunitySheet(
                songName = cur.songName,
                artistCommunity = cur.artistCommunity,
                album = cur.album,
                languageCommunity = cur.selectedLanguage,
                lyricsText = cur.lyricsText,
                photoUris = cur.photoUris,
            )
            result.onSuccess { id ->
                _uiState.value = SubmitLyricsUiState(submittedId = id)
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    errorMessage = err.message ?: "Failed to save submission.",
                )
            }
        }
    }

    fun clearSubmittedBanner() {
        _uiState.value = _uiState.value.copy(submittedId = null)
    }
}
