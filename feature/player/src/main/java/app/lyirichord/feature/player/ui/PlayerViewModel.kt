package app.lyirichord.feature.player.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lyirichord.core.audio.LyiriChordPlayer
import app.lyirichord.core.audio.MetronomeEngine
import app.lyirichord.core.audio.OfflineDownloadManager
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.database.model.ChordTimelineEntry
import app.lyirichord.core.database.model.LyricLine
import app.lyirichord.core.database.repository.CatalogRepository
import app.lyirichord.core.tuner.ChordDictionary
import app.lyirichord.core.tuner.ChordVoicing
import app.lyirichord.core.tuner.ReferenceTonePlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerUiState(
    val song: SongEntity? = null,
    val viewMode: PlayerViewMode = PlayerViewMode.CHORDS_OVER_LYRICS,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 225_000L,
    val playbackSpeed: Float = 1.0f,
    val isLooping: Boolean = false,
    val abLoopEnabled: Boolean = false,
    val abLoopStartMs: Long = 9_000L,
    val abLoopEndMs: Long = 27_000L,
    val transposeSemitones: Int = 0,
    val capoEnabled: Boolean = true,
    val capoFret: Int = 2,
    val clickTrackEnabled: Boolean = false,
    val popoverChord: String? = null,
    val popoverVoicingIndex: Int = 0,
    val toolkitOpen: Boolean = false,
    val highlightedStringIndex: Int? = null,
) {
    val effectiveKey: String
        get() {
            val baseKey = song?.defaultKey ?: "Am"
            return ChordDictionary.transposeChord(baseKey, transposeSemitones)
        }

    fun displayChord(rawChord: String): String {
        val transposed = ChordDictionary.transposeChord(rawChord, transposeSemitones)
        return if (capoEnabled && capoFret > 0) {
            ChordDictionary.applyCapo(transposed, capoFret)
        } else {
            transposed
        }
    }

    val uniqueDisplayChords: List<String>
        get() = (song?.chordTimeline?.map { displayChord(it.chord) } ?: listOf("Am", "C", "G", "F"))
            .distinct()

    val activeTimelineIndex: Int
        get() {
            val timeline = song?.chordTimeline ?: return 0
            val idx = timeline.indexOfFirst { positionMs in it.startMs..it.endMs }
            return if (idx >= 0) idx else 0
        }

    val activeChordEntry: ChordTimelineEntry?
        get() = song?.chordTimeline?.getOrNull(activeTimelineIndex)

    val activeChordName: String
        get() = activeChordEntry?.let { displayChord(it.chord) }
            ?: uniqueDisplayChords.firstOrNull()
            ?: "Am"

    val currentBeatInChord: Int
        get() {
            val entry = activeChordEntry ?: return 1
            val bpm = (song?.bpm ?: 108).coerceAtLeast(40)
            val msPerBeat = 60_000L / bpm
            val elapsed = (positionMs - entry.startMs).coerceAtLeast(0L)
            return ((elapsed / msPerBeat).toInt() % entry.beatCount.coerceAtLeast(1)) + 1
        }

    val activeLyricIndex: Int
        get() {
            val lines = song?.lyricLines ?: return 0
            val idx = lines.indexOfFirst { positionMs in it.startMs..it.endMs }
            return if (idx >= 0) idx else 0
        }

    val activeLyricLine: LyricLine?
        get() = song?.lyricLines?.getOrNull(activeLyricIndex)
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val repository: CatalogRepository,
    private val player: LyiriChordPlayer,
    private val metronome: MetronomeEngine,
    private val downloadManager: OfflineDownloadManager,
) : ViewModel() {

    private val tonePlayer = ReferenceTonePlayer()

    private val songFlow = MutableStateFlow<SongEntity?>(null)
    private val localControls = MutableStateFlow(LocalControls())
    private val simPositionMs = MutableStateFlow(0L)
    private val simPlaying = MutableStateFlow(false)
    private var simJob: Job? = null

    private data class LocalControls(
        val viewMode: PlayerViewMode = PlayerViewMode.CHORDS_OVER_LYRICS,
        val transposeSemitones: Int = 0,
        val capoEnabled: Boolean = true,
        val capoFret: Int = 2,
        val clickTrackEnabled: Boolean = false,
        val popoverChord: String? = null,
        val popoverVoicingIndex: Int = 0,
        val toolkitOpen: Boolean = false,
        val highlightedStringIndex: Int? = null,
    )

    val uiState: StateFlow<PlayerUiState> = combine(
        songFlow,
        player.playbackState,
        localControls,
        simPositionMs,
        simPlaying,
    ) { song, playback, controls, simPos, simIsPlaying ->
        val duration = (song?.durationMs ?: playback.durationMs).coerceAtLeast(1L)
        val effectivePlaying = playback.isPlaying || simIsPlaying
        val effectivePos = if (playback.isPlaying || playback.positionMs > 0L) playback.positionMs else simPos

        PlayerUiState(
            song = song,
            viewMode = controls.viewMode,
            isPlaying = effectivePlaying,
            positionMs = effectivePos.coerceIn(0L, duration),
            durationMs = duration,
            playbackSpeed = playback.playbackSpeed,
            isLooping = playback.isLooping,
            abLoopEnabled = playback.abLoopEnabled,
            abLoopStartMs = playback.abLoopStartMs,
            abLoopEndMs = playback.abLoopEndMs,
            transposeSemitones = controls.transposeSemitones,
            capoEnabled = controls.capoEnabled,
            capoFret = controls.capoFret,
            clickTrackEnabled = controls.clickTrackEnabled,
            popoverChord = controls.popoverChord,
            popoverVoicingIndex = controls.popoverVoicingIndex,
            toolkitOpen = controls.toolkitOpen,
            highlightedStringIndex = controls.highlightedStringIndex,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PlayerUiState(),
    )

    fun loadSong(songId: String) {
        viewModelScope.launch {
            repository.observeSong(songId).collect { loaded ->
                val target = loaded ?: repository.getAllSongsOnce().firstOrNull() ?: return@collect
                val firstLoad = songFlow.value?.id != target.id
                songFlow.value = target
                if (firstLoad) {
                    repository.markPlayed(target.id)
                    localControls.value = localControls.value.copy(
                        capoEnabled = target.recommendedCapo > 0,
                        capoFret = target.recommendedCapo,
                    )
                    val localFile = target.localAudioPath?.let { java.io.File(it) }
                        ?: downloadManager.offlineAudioFile(target.id).takeIf { it.exists() }
                    player.loadSong(
                        songId = target.id,
                        audioUri = target.audioUrl,
                        localFileOrNull = localFile,
                        expectedDurationMs = target.durationMs,
                    )
                }
            }
        }
    }

    fun toggleViewMode() {
        val cur = localControls.value
        localControls.value = cur.copy(viewMode = cur.viewMode.toggle())
    }

    fun togglePlayPause() {
        val currentlyPlaying = uiState.value.isPlaying
        if (currentlyPlaying) {
            player.pause()
            stopSimTicker()
            if (localControls.value.clickTrackEnabled) metronome.stop()
        } else {
            player.play()
            startSimTickerIfNeeded()
            if (localControls.value.clickTrackEnabled) {
                val bpm = songFlow.value?.bpm ?: 108
                metronome.setBpm((bpm * uiState.value.playbackSpeed).toInt().coerceIn(40, 240))
                metronome.start(viewModelScope)
            }
        }
    }

    fun restart() {
        seekTo(0L)
    }

    fun seekTo(ms: Long) {
        val dur = uiState.value.durationMs
        val clamped = ms.coerceIn(0L, dur)
        player.seekTo(clamped)
        simPositionMs.value = clamped
    }

    fun seekBy(deltaMs: Long) {
        seekTo(uiState.value.positionMs + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        if (localControls.value.clickTrackEnabled) {
            val baseBpm = songFlow.value?.bpm ?: 108
            metronome.setBpm((baseBpm * speed).toInt().coerceIn(40, 240))
        }
    }

    fun toggleLoop() {
        player.toggleLoop()
    }

    fun setAbLoopEnabled(enabled: Boolean) {
        player.setAbLoop(enabled)
    }

    fun adjustTranspose(delta: Int) {
        val next = (localControls.value.transposeSemitones + delta).coerceIn(-6, 6)
        localControls.value = localControls.value.copy(transposeSemitones = next)
    }

    fun setTranspose(semitones: Int) {
        localControls.value = localControls.value.copy(transposeSemitones = semitones.coerceIn(-6, 6))
    }

    fun toggleCapoEnabled(enabled: Boolean) {
        localControls.value = localControls.value.copy(capoEnabled = enabled)
    }

    fun adjustCapo(delta: Int) {
        val next = (localControls.value.capoFret + delta).coerceIn(0, 10)
        localControls.value = localControls.value.copy(
            capoFret = next,
            capoEnabled = next > 0,
        )
    }

    fun setCapoFret(fret: Int) {
        localControls.value = localControls.value.copy(
            capoFret = fret.coerceIn(0, 10),
            capoEnabled = fret > 0,
        )
    }

    fun toggleClickTrack(enabled: Boolean) {
        localControls.value = localControls.value.copy(clickTrackEnabled = enabled)
        if (enabled && uiState.value.isPlaying) {
            val baseBpm = songFlow.value?.bpm ?: 108
            metronome.setBpm((baseBpm * uiState.value.playbackSpeed).toInt().coerceIn(40, 240))
            metronome.start(viewModelScope)
        } else {
            metronome.stop()
        }
    }

    fun openToolkit(open: Boolean) {
        localControls.value = localControls.value.copy(toolkitOpen = open)
    }

    fun openChordPopover(chordName: String) {
        localControls.value = localControls.value.copy(popoverChord = chordName, popoverVoicingIndex = 0)
    }

    fun dismissChordPopover() {
        localControls.value = localControls.value.copy(popoverChord = null)
    }

    fun cyclePopoverVoicing(delta: Int) {
        val chord = localControls.value.popoverChord ?: return
        val count = ChordDictionary.getVoicings(chord).size.coerceAtLeast(1)
        val next = ((localControls.value.popoverVoicingIndex + delta) % count + count) % count
        localControls.value = localControls.value.copy(popoverVoicingIndex = next)
    }

    fun strumVoicing(voicing: ChordVoicing) {
        tonePlayer.strumChord(viewModelScope, voicing)
    }

    fun pluckString(voicing: ChordVoicing, stringIndex: Int) {
        val freqs = ChordDictionary.voicingToFrequenciesHz(voicing.frets)
        val freq = freqs.getOrElse(stringIndex) { 0f }
        if (freq > 0f) {
            tonePlayer.pluckFrequency(viewModelScope, freq)
            viewModelScope.launch {
                localControls.value = localControls.value.copy(highlightedStringIndex = stringIndex)
                delay(420L)
                localControls.value = localControls.value.copy(highlightedStringIndex = null)
            }
        }
    }

    fun toggleFavorite() {
        val id = songFlow.value?.id ?: return
        viewModelScope.launch {
            repository.toggleFavorite(id)
        }
    }

    fun downloadCurrentSong() {
        val id = songFlow.value?.id ?: return
        downloadManager.enqueueSingleSong(id)
    }

    private fun startSimTickerIfNeeded() {
        if (simJob?.isActive == true) return
        simPlaying.value = true
        simJob = viewModelScope.launch {
            while (isActive) {
                delay(80L)
                // If ExoPlayer is actively advancing, let it drive positionMs
                if (player.playbackState.value.isPlaying && player.playbackState.value.positionMs > 0L) {
                    simPositionMs.value = player.playbackState.value.positionMs
                    continue
                }
                val st = uiState.value
                val step = (80L * st.playbackSpeed).toLong().coerceAtLeast(20L)
                var next = simPositionMs.value + step
                if (st.abLoopEnabled && st.abLoopEndMs > st.abLoopStartMs && next >= st.abLoopEndMs) {
                    next = st.abLoopStartMs
                } else if (next >= st.durationMs) {
                    next = if (st.isLooping) 0L else {
                        stopSimTicker()
                        st.durationMs
                    }
                }
                simPositionMs.value = next
            }
        }
    }

    private fun stopSimTicker() {
        simJob?.cancel()
        simJob = null
        simPlaying.value = false
    }

    override fun onCleared() {
        super.onCleared()
        stopSimTicker()
        metronome.stop()
        player.pause()
    }
}
