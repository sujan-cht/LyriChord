package app.lyirichord.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.lyirichord.core.database.entity.SetlistEntity
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.database.entity.SubmissionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY lastPlayedAt DESC, title ASC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    fun observeSong(songId: String): Flow<SongEntity?>

    @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
    suspend fun getSongOnce(songId: String): SongEntity?

    @Query("SELECT * FROM songs")
    suspend fun getAllSongsOnce(): List<SongEntity>

    @Query("SELECT COUNT(*) FROM songs")
    suspend fun countSongs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSongs(songs: List<SongEntity>)

    @Query("UPDATE songs SET isFavorite = :favorite WHERE id = :songId")
    suspend fun setFavorite(songId: String, favorite: Boolean)

    @Query("UPDATE songs SET lastPlayedAt = :timestamp WHERE id = :songId")
    suspend fun updateLastPlayed(songId: String, timestamp: Long)

    @Query(
        "UPDATE songs SET isDownloaded = :downloaded, localAudioPath = :localPath, downloadProgress = :progress WHERE id = :songId",
    )
    suspend fun updateDownloadState(
        songId: String,
        downloaded: Boolean,
        localPath: String?,
        progress: Float,
    )

    @Query("UPDATE songs SET isDownloaded = 0, localAudioPath = NULL, downloadProgress = 0")
    suspend fun clearAllDownloads()
}

@Dao
interface SetlistDao {
    @Query("SELECT * FROM setlists ORDER BY createdAt DESC")
    fun observeAllSetlists(): Flow<List<SetlistEntity>>

    @Query("SELECT COUNT(*) FROM setlists")
    suspend fun countSetlists(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetlists(setlists: List<SetlistEntity>)

    @Query("DELETE FROM setlists WHERE id = :id")
    suspend fun deleteSetlist(id: String)
}

@Dao
interface SubmissionDao {
    @Query("SELECT * FROM submissions ORDER BY createdAt DESC")
    fun observeSubmissions(): Flow<List<SubmissionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubmission(submission: SubmissionEntity)

    @Query("UPDATE submissions SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)
}
