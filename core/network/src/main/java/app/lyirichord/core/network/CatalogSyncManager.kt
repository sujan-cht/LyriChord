package app.lyirichord.core.network

import app.lyirichord.core.database.repository.CatalogRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates manifest sync from CDN/backend into local Room storage and
 * submits community lyric sheets with graceful offline fallback.
 */
@Singleton
class CatalogSyncManager @Inject constructor(
    private val api: LyiriChordApi,
    private val repository: CatalogRepository,
) {
    suspend fun syncCatalogFromManifest(): Result<Int> = runCatching {
        val manifest = api.getManifest()
        repository.mergeRemoteCatalog(manifest.songs)
        manifest.songs.size
    }

    suspend fun submitCommunitySheet(
        songName: String,
        artistCommunity: String,
        album: String,
        languageCommunity: String,
        lyricsText: String,
        photoUris: List<String>,
    ): Result<String> {
        val saved = repository.saveSubmission(
            songName = songName,
            artistCommunity = artistCommunity,
            album = album,
            languageCommunity = languageCommunity,
            lyricsText = lyricsText,
            photoUris = photoUris,
            status = "PENDING",
        )
        return runCatching {
            val response = api.submitLyrics(
                SubmissionRequest(
                    songName = songName,
                    artistCommunity = artistCommunity,
                    album = album,
                    languageCommunity = languageCommunity,
                    lyricsText = lyricsText,
                    photoCount = photoUris.size,
                ),
            )
            repository.markSubmissionSynced(saved.id)
            response.id
        }.recover {
            // Kept safely in Room offline queue when network is unreachable.
            saved.id
        }
    }
}
