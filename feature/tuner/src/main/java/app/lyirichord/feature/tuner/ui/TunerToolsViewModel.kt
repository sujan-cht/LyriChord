package app.lyirichord.feature.tuner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.lyirichord.core.audio.MetronomeEngine
import app.lyirichord.core.audio.MetronomeSoundProfile
import app.lyirichord.core.audio.MetronomeState
import app.lyirichord.core.audio.MetronomeSubdivision
import app.lyirichord.core.audio.MetronomeTimeSignature
import app.lyirichord.core.tuner.ChordDictionary
import app.lyirichord.core.tuner.ChordVoicing
import app.lyirichord.core.tuner.ReferenceTonePlayer
import app.lyirichord.core.tuner.TunerEngine
import app.lyirichord.core.tuner.TunerMode
import app.lyirichord.core.tuner.TunerPreset
import app.lyirichord.core.tuner.TunerState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChordLibraryState(
    val selectedRoot: String = "G",
    val selectedQuality: String = "Major",
    val voicingIndex: Int = 0,
    val highlightedStringIndex: Int? = null,
) {
    val voicings: List<ChordVoicing>
        get() = ChordDictionary.getVoicings(selectedRoot, selectedQuality)

    val currentVoicing: ChordVoicing
        get() {
            val list = voicings
            val idx = voicingIndex.coerceIn(0, (list.size - 1).coerceAtLeast(0))
            return list.getOrElse(idx) {
                ChordVoicing("G", listOf(3, 2, 0, 0, 0, 3), listOf(2, 1, 0, 0, 0, 3))
            }
        }
}

@HiltViewModel
class TunerToolsViewModel @Inject constructor(
    private val metronomeEngine: MetronomeEngine,
) : ViewModel() {

    private val tunerEngine = TunerEngine()
    private val tonePlayer = ReferenceTonePlayer()

    val tunerState: StateFlow<TunerState> = tunerEngine.state
    val metronomeState: StateFlow<MetronomeState> = metronomeEngine.state

    private val _chordState = MutableStateFlow(ChordLibraryState())
    val chordState: StateFlow<ChordLibraryState> = _chordState.asStateFlow()

    // --- Tuner actions ---
    fun onAudioPermissionResult(granted: Boolean) {
        tunerEngine.setPermissionGranted(granted)
        if (granted) {
            tunerEngine.start(viewModelScope)
        }
    }

    fun startTunerIfPermitted() {
        if (tunerState.value.hasPermission && !tunerState.value.isListening) {
            tunerEngine.start(viewModelScope)
        }
    }

    fun stopTuner() {
        tunerEngine.stop()
    }

    fun selectPreset(preset: TunerPreset) {
        tunerEngine.setPreset(preset)
    }

    fun setTunerMode(mode: TunerMode) {
        tunerEngine.setMode(mode)
    }

    fun toggleNoiseGate() {
        tunerEngine.toggleNoiseGate()
        if (tunerState.value.isListening) {
            tunerEngine.stop()
            tunerEngine.start(viewModelScope)
        }
    }

    fun onStringButtonTap(stringIndex: Int, noteLabel: String) {
        tunerEngine.selectString(stringIndex)
        val freq = ChordDictionary.noteNameToFrequencyHz(noteLabel)
        tonePlayer.pluckFrequency(viewModelScope, freq)
    }

    // --- Chord library actions ---
    fun selectRoot(root: String) {
        _chordState.value = _chordState.value.copy(selectedRoot = root, voicingIndex = 0)
    }

    fun selectQuality(quality: String) {
        _chordState.value = _chordState.value.copy(selectedQuality = quality, voicingIndex = 0)
    }

    fun cycleVoicing(delta: Int) {
        val count = _chordState.value.voicings.size.coerceAtLeast(1)
        val next = ((_chordState.value.voicingIndex + delta) % count + count) % count
        _chordState.value = _chordState.value.copy(voicingIndex = next)
    }

    fun strumCurrentChord() {
        tonePlayer.strumChord(viewModelScope, _chordState.value.currentVoicing)
    }

    fun pluckChordString(stringIndex: Int) {
        val voicing = _chordState.value.currentVoicing
        val freqs = ChordDictionary.voicingToFrequenciesHz(voicing.frets)
        val freq = freqs.getOrElse(stringIndex) { 0f }
        if (freq > 0f) {
            tonePlayer.pluckFrequency(viewModelScope, freq)
            viewModelScope.launch {
                _chordState.value = _chordState.value.copy(highlightedStringIndex = stringIndex)
                delay(420L)
                _chordState.value = _chordState.value.copy(highlightedStringIndex = null)
            }
        }
    }

    // --- Metronome actions ---
    fun setBpm(bpm: Int) = metronomeEngine.setBpm(bpm)
    fun adjustBpm(delta: Int) = metronomeEngine.adjustBpm(delta)
    fun tapTempo() = metronomeEngine.tapTempo()
    fun toggleMetronome() = metronomeEngine.toggle(viewModelScope)
    fun setTimeSignature(sig: MetronomeTimeSignature) = metronomeEngine.setTimeSignature(sig)
    fun setSoundProfile(profile: MetronomeSoundProfile) = metronomeEngine.setSoundProfile(profile)
    fun setSubdivision(sub: MetronomeSubdivision) = metronomeEngine.setSubdivision(sub)
    fun setMetronomeVolume(vol: Float) = metronomeEngine.setVolume(vol)
    fun setAccentDownbeat(accent: Boolean) = metronomeEngine.setAccentDownbeat(accent)

    override fun onCleared() {
        super.onCleared()
        tunerEngine.stop()
        metronomeEngine.stop()
    }
}
