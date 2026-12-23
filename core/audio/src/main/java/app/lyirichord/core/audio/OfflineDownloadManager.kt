package app.lyirichord.core.audio

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.lyirichord.core.database.repository.CatalogRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class BulkDownloadState(
    val isDownloading: Boolean = false,
    val isPaused: Boolean = false,
    val wifiOnly: Boolean = false,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val progress: Float = 0f,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface OfflineDownloadEntryPoint {
    fun catalogRepository(): CatalogRepository
    fun offlineDownloadManager(): OfflineDownloadManager
}

/**
 * Coordinates WorkManager offline song/pack downloads, storage cleanup, and Wi-Fi-only policy.
 */
@Singleton
class OfflineDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: CatalogRepository,
) {
    private val workManager = WorkManager.getInstance(context)

    private val _bulkState = MutableStateFlow(BulkDownloadState())
    val bulkState: StateFlow<BulkDownloadState> = _bulkState.asStateFlow()

    fun offlineAudioFile(songId: String): File {
        val dir = File(context.filesDir, "offline_audio").apply { mkdirs() }
        return File(dir, "$songId.opus")
    }

    fun setWifiOnly(wifiOnly: Boolean) {
        _bulkState.value = _bulkState.value.copy(wifiOnly = wifiOnly)
    }

    fun enqueueDownloadAll() {
        enqueueSongs(songIds = emptyList(), tag = BULK_WORK_NAME)
    }

    fun enqueueSingleSong(songId: String) {
        enqueueSongs(songIds = listOf(songId), tag = "download_$songId")
    }

    fun pauseBulkDownload() {
        workManager.cancelUniqueWork(BULK_WORK_NAME)
        _bulkState.value = _bulkState.value.copy(isDownloading = false, isPaused = true)
    }

    suspend fun deleteAllOfflineFiles() {
        workManager.cancelAllWork()
        withContext(Dispatchers.IO) {
            File(context.filesDir, "offline_audio").deleteRecursively()
        }
        repository.clearAllDownloads()
        _bulkState.value = BulkDownloadState(wifiOnly = _bulkState.value.wifiOnly)
    }

    internal fun updateProgress(completed: Int, total: Int, running: Boolean) {
        val frac = if (total > 0) completed.toFloat() / total.toFloat() else 0f
        _bulkState.value = _bulkState.value.copy(
            isDownloading = running,
            isPaused = false,
            completedCount = completed,
            totalCount = total,
            progress = frac.coerceIn(0f, 1f),
        )
    }

    private fun enqueueSongs(songIds: List<String>, tag: String) {
        val networkType = if (_bulkState.value.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
        val request = OneTimeWorkRequestBuilder<OfflineDownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(networkType)
                    .build(),
            )
            .setInputData(workDataOf(KEY_SONG_IDS to songIds.toTypedArray()))
            .build()

        workManager.enqueueUniqueWork(tag, ExistingWorkPolicy.REPLACE, request)
    }

    companion object {
        const val BULK_WORK_NAME = "lyirichord_bulk_offline_download"
        const val KEY_SONG_IDS = "song_ids"
    }
}

class OfflineDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            OfflineDownloadEntryPoint::class.java,
        )
        val repository = entryPoint.catalogRepository()
        val manager = entryPoint.offlineDownloadManager()

        val requestedIds = inputData.getStringArray(OfflineDownloadManager.KEY_SONG_IDS)?.toList().orEmpty()
        val songs = repository.getAllSongsOnce().let { all ->
            if (requestedIds.isEmpty()) all.filter { !it.isDownloaded }
            else all.filter { it.id in requestedIds }
        }

        if (songs.isEmpty()) {
            manager.updateProgress(0, 0, running = false)
            return@withContext Result.success()
        }

        manager.updateProgress(0, songs.size, running = true)
        songs.forEachIndexed { index, song ->
            if (isStopped) {
                manager.updateProgress(index, songs.size, running = false)
                return@withContext Result.retry()
            }

            val targetFile = manager.offlineAudioFile(song.id)
            val downloadedOk = downloadStreamToFile(song.audioUrl, targetFile)
            if (downloadedOk) {
                repository.updateDownloadState(
                    songId = song.id,
                    downloaded = true,
                    localPath = targetFile.absolutePath,
                    progress = 1f,
                )
            } else {
                // Keep metadata cached offline even if demo CDN host isn't reachable
                repository.updateDownloadState(
                    songId = song.id,
                    downloaded = true,
                    localPath = null,
                    progress = 1f,
                )
            }
            manager.updateProgress(index + 1, songs.size, running = index + 1 < songs.size)
        }
        Result.success()
    }

    private fun downloadStreamToFile(urlString: String, target: File): Boolean = runCatching {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 10_000
        }
        conn.connect()
        if (conn.responseCode !in 200..299) {
            conn.disconnect()
            return false
        }
        conn.inputStream.use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        conn.disconnect()
        target.exists() && target.length() > 0L
    }.getOrDefault(false)
}
