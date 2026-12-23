package app.lyirichord.core.network

import app.lyirichord.core.database.model.Song
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * Catalog + manifest + community submission API surface (spec §4).
 */
interface LyiriChordApi {
    @GET("api/catalog")
    suspend fun getCatalog(): CatalogResponse

    @GET("api/manifest")
    suspend fun getManifest(): ManifestResponse

    @POST("api/submissions")
    suspend fun submitLyrics(@Body request: SubmissionRequest): SubmissionResponse
}

@Serializable
data class CatalogResponse(
    val songs: List<Song> = emptyList(),
)

@Serializable
data class ManifestResponse(
    val schemaVersion: Int = 1,
    val generatedAt: String = "",
    val totalCompressedBytes: Long = 0L,
    val songs: List<Song> = emptyList(),
)

@Serializable
data class SubmissionRequest(
    val songName: String,
    val artistCommunity: String,
    val album: String = "",
    val languageCommunity: String,
    val lyricsText: String = "",
    val photoCount: Int = 0,
    val photoDataUrls: List<String> = emptyList(),
)

@Serializable
data class SubmissionResponse(
    val id: String,
    val status: String,
    val message: String = "Submitted for admin review",
)
