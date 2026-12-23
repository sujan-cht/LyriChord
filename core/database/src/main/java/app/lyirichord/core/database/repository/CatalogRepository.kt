package app.lyirichord.core.database.repository

import android.content.Context
import app.lyirichord.core.database.dao.SetlistDao
import app.lyirichord.core.database.dao.SongDao
import app.lyirichord.core.database.dao.SubmissionDao
import app.lyirichord.core.database.entity.SetlistEntity
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.database.entity.SubmissionEntity
import app.lyirichord.core.database.model.Song
import app.lyirichord.core.database.seed.SeedCatalog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val songDao: SongDao,
    private val setlistDao: SetlistDao,
    private val submissionDao: SubmissionDao,
) {
    private val seedMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var seeded = false

    suspend fun ensureSeeded() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            if (songDao.countSongs() == 0) {
                songDao.upsertSongs(SeedCatalog.initialSongs(context))
            }
            if (setlistDao.countSetlists() == 0) {
                setlistDao.upsertSetlists(SeedCatalog.initialSetlists())
            }
            seeded = true
        }
    }

    fun observeSongs(): Flow<List<SongEntity>> =
        songDao.observeAllSongs().onStart { ensureSeeded() }

    fun observeSong(songId: String): Flow<SongEntity?> =
        songDao.observeSong(songId).onStart { ensureSeeded() }

    fun observeSetlists(): Flow<List<SetlistEntity>> =
        setlistDao.observeAllSetlists().onStart { ensureSeeded() }

    fun observeSubmissions(): Flow<List<SubmissionEntity>> =
        submissionDao.observeSubmissions()

    suspend fun getSongOnce(songId: String): SongEntity? {
        ensureSeeded()
        return songDao.getSongOnce(songId)
    }

    suspend fun getAllSongsOnce(): List<SongEntity> {
        ensureSeeded()
        return songDao.getAllSongsOnce()
    }

    suspend fun toggleFavorite(songId: String) {
        val current = songDao.getSongOnce(songId) ?: return
        songDao.setFavorite(songId, !current.isFavorite)
    }

    suspend fun markPlayed(songId: String) {
        songDao.updateLastPlayed(songId, System.currentTimeMillis())
    }

    suspend fun updateDownloadState(
        songId: String,
        downloaded: Boolean,
        localPath: String?,
        progress: Float,
    ) {
        songDao.updateDownloadState(songId, downloaded, localPath, progress)
    }

    suspend fun clearAllDownloads() {
        songDao.clearAllDownloads()
    }

    suspend fun mergeRemoteCatalog(remoteSongs: List<Song>) {
        if (remoteSongs.isEmpty()) return
        ensureSeeded()
        val existingMap = songDao.getAllSongsOnce().associateBy { it.id }
        val merged = remoteSongs.map { song ->
            val prev = existingMap[song.id]
            SongEntity.fromDomainSong(
                song = song,
                isFavorite = prev?.isFavorite ?: false,
                isDownloaded = prev?.isDownloaded ?: false,
                localAudioPath = prev?.localAudioPath,
                lastPlayedAt = prev?.lastPlayedAt ?: 0L,
            )
        }
        songDao.upsertSongs(merged)
    }

    suspend fun createSetlist(name: String, songIds: List<String> = emptyList()) {
        val entity = SetlistEntity(
            id = "setlist_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            subtitle = "Setlist · ${songIds.size} songs",
            songIds = songIds,
        )
        setlistDao.upsertSetlists(listOf(entity))
    }

    suspend fun deleteSetlist(id: String) {
        setlistDao.deleteSetlist(id)
    }

    suspend fun saveSubmission(
        songName: String,
        artistCommunity: String,
        album: String,
        languageCommunity: String,
        lyricsText: String,
        photoUris: List<String>,
        status: String = "PENDING",
    ): SubmissionEntity {
        val entity = SubmissionEntity(
            id = "sub_${UUID.randomUUID().toString().take(8)}",
            songName = songName.trim(),
            artistCommunity = artistCommunity.trim(),
            album = album.trim(),
            languageCommunity = languageCommunity,
            lyricsText = lyricsText.trim(),
            photoUris = photoUris,
            status = status,
        )
        submissionDao.insertSubmission(entity)
        return entity
    }

    suspend fun markSubmissionSynced(id: String) {
        submissionDao.updateStatus(id, "SYNCED")
    }

    fun warmup() {
        scope.launch { ensureSeeded() }
    }
}
