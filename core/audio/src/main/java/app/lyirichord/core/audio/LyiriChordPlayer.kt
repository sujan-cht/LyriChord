package app.lyirichord.core.audio

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class PlayerPlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isLooping: Boolean = false,
    val abLoopEnabled: Boolean = false,
    val abLoopStartMs: Long = 70_000L,
    val abLoopEndMs: Long = 115_000L,
    val isPlayingOfflineFile: Boolean = false,
)

/**
 * Media3 / ExoPlayer audio engine with [SimpleCache], pitch-preserved tempo control,
 * A-B loop monitoring, and transparent local-vs-CDN playback resolution.
 */
@OptIn(UnstableApi::class)
@Singleton
class LyiriChordPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val cacheDir = File(context.cacheDir, "media3_opus_cache")
    private val databaseProvider = StandaloneDatabaseProvider(context)
    private val simpleCache: SimpleCache by lazy {
        SimpleCache(cacheDir, LeastRecentlyUsedCacheEvictor(128L * 1024L * 1024L), databaseProvider)
    }

    private val cacheDataSourceFactory by lazy {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
        val upstreamFactory = DefaultDataSource.Factory(context, httpFactory)
        CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private val exoPlayer: ExoPlayer by lazy {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheDataSourceFactory))
            .build()
            .apply {
                addListener(playerListener)
            }
    }

    private val _playbackState = MutableStateFlow(PlayerPlaybackState())
    val playbackState: StateFlow<PlayerPlaybackState> = _playbackState.asStateFlow()

    private var tickerJob: Job? = null
    private var currentSourceKey: String? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.value = _playbackState.value.copy(isPlaying = isPlaying)
            if (isPlaying) startPositionTicker() else stopPositionTicker()
        }

        override fun onPlaybackStateChanged(state: Int) {
            val dur = exoPlayer.duration.takeIf { it > 0L } ?: _playbackState.value.durationMs
            _playbackState.value = _playbackState.value.copy(
                isBuffering = state == Player.STATE_BUFFERING,
                durationMs = dur,
            )
        }
    }

    /**
     * Transparent Playback Resolver: uses [localFileOrNull] when present on disk,
     * otherwise streams from [audioUri] via Media3 [SimpleCache].
     */
    fun loadSong(
        songId: String,
        audioUri: String,
        localFileOrNull: File?,
        expectedDurationMs: Long,
    ) {
        val resolvedUri = if (localFileOrNull != null && localFileOrNull.exists() && localFileOrNull.length() > 0L) {
            Uri.fromFile(localFileOrNull)
        } else {
            Uri.parse(audioUri)
        }
        val key = "$songId::$resolvedUri"
        if (currentSourceKey == key) return
        currentSourceKey = key

        val offline = resolvedUri.scheme == "file" || resolvedUri.scheme == "asset"
        _playbackState.value = _playbackState.value.copy(
            positionMs = 0L,
            durationMs = expectedDurationMs,
            isPlayingOfflineFile = offline,
        )

        if (offline) {
            val directFactory = DefaultMediaSourceFactory(DefaultDataSource.Factory(context))
            exoPlayer.setMediaSource(directFactory.createMediaSource(MediaItem.fromUri(resolvedUri)))
        } else {
            exoPlayer.setMediaItem(MediaItem.fromUri(resolvedUri))
        }
        exoPlayer.prepare()
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_IDLE) {
                exoPlayer.prepare()
            }
            exoPlayer.play()
        }
    }

    fun play() {
        if (exoPlayer.playbackState == Player.STATE_IDLE) exoPlayer.prepare()
        exoPlayer.play()
    }

    fun pause() {
        exoPlayer.pause()
    }

    fun seekTo(positionMs: Long) {
        val dur = _playbackState.value.durationMs.coerceAtLeast(1L)
        val clamped = positionMs.coerceIn(0L, dur)
        exoPlayer.seekTo(clamped)
        _playbackState.value = _playbackState.value.copy(positionMs = clamped)
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_playbackState.value.positionMs + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 1.5f)
        exoPlayer.playbackParameters = PlaybackParameters(clamped, 1.0f) // pitch = 1.0f preserved
        _playbackState.value = _playbackState.value.copy(playbackSpeed = clamped)
    }

    fun toggleLoop() {
        val next = !_playbackState.value.isLooping
        exoPlayer.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        _playbackState.value = _playbackState.value.copy(isLooping = next)
    }

    fun setAbLoop(enabled: Boolean, startMs: Long? = null, endMs: Long? = null) {
        val cur = _playbackState.value
        _playbackState.value = cur.copy(
            abLoopEnabled = enabled,
            abLoopStartMs = startMs ?: cur.abLoopStartMs,
            abLoopEndMs = endMs ?: cur.abLoopEndMs,
        )
    }

    private fun startPositionTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.takeIf { it > 0L } ?: _playbackState.value.durationMs
                val st = _playbackState.value
                if (st.abLoopEnabled && st.abLoopEndMs > st.abLoopStartMs && pos >= st.abLoopEndMs) {
                    exoPlayer.seekTo(st.abLoopStartMs)
                    _playbackState.value = st.copy(positionMs = st.abLoopStartMs, durationMs = dur)
                } else {
                    _playbackState.value = st.copy(positionMs = pos, durationMs = dur)
                }
                delay(50L)
            }
        }
    }

    private fun stopPositionTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun release() {
        stopPositionTicker()
        exoPlayer.release()
    }
}
