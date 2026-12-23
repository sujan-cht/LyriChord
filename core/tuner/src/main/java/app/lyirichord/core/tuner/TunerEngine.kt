package app.lyirichord.core.tuner

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.log2

data class TunerState(
    val isListening: Boolean = false,
    val hasPermission: Boolean = false,
    val preset: TunerPreset = TunerPreset.GUITAR_STANDARD,
    val mode: TunerMode = TunerMode.AUTO,
    val selectedStringIndex: Int = 5, // defaults to E4 (String 1)
    val detectedFrequencyHz: Float = 0f,
    val detectedNote: String = "—",
    val centsOffset: Float = 0f,
    val isInTune: Boolean = false,
    val hasSignal: Boolean = false,
    val noiseGateEnabled: Boolean = true,
) {
    val statusText: String
        get() = when {
            !hasSignal -> "Play a string"
            isInTune -> "Perfect! ✓"
            centsOffset < 0f -> "PULL UP"
            else -> "TUNE DOWN"
        }

    val targetStringLabel: String
        get() {
            val strings = preset.openStrings
            if (strings.isEmpty()) return detectedNote
            val idx = selectedStringIndex.coerceIn(0, strings.lastIndex)
            val stringNumber = strings.size - idx
            return "${strings[idx]} (String $stringNumber)"
        }
}

/**
 * Real-time microphone tuner engine backed by [AudioRecord] + [YinPitchDetector].
 */
class TunerEngine {
    private val sampleRate = 44100
    private val windowSize = 2048

    private val _state = MutableStateFlow(TunerState())
    val state: StateFlow<TunerState> = _state.asStateFlow()

    private var captureJob: Job? = null
    private var smoothedFreq = 0f

    fun setPermissionGranted(granted: Boolean) {
        _state.value = _state.value.copy(hasPermission = granted)
    }

    fun setPreset(preset: TunerPreset) {
        _state.value = _state.value.copy(
            preset = preset,
            selectedStringIndex = (preset.openStrings.size - 1).coerceAtLeast(0),
        )
    }

    fun setMode(mode: TunerMode) {
        _state.value = _state.value.copy(mode = mode)
    }

    fun selectString(index: Int) {
        _state.value = _state.value.copy(selectedStringIndex = index)
    }

    fun toggleNoiseGate() {
        _state.value = _state.value.copy(noiseGateEnabled = !_state.value.noiseGateEnabled)
    }

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope) {
        if (captureJob?.isActive == true || !_state.value.hasPermission) return
        _state.value = _state.value.copy(isListening = true)

        captureJob = scope.launch(Dispatchers.Default) {
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(windowSize * 2)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf,
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                _state.value = _state.value.copy(isListening = false)
                return@launch
            }

            val shortBuf = ShortArray(windowSize)
            val floatBuf = FloatArray(windowSize)
            val detector = YinPitchDetector(
                sampleRate = sampleRate,
                noiseGateRms = if (_state.value.noiseGateEnabled) 0.008f else 0.001f,
            )

            try {
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(shortBuf, 0, windowSize)
                    if (read <= 0) continue
                    for (i in 0 until read) {
                        floatBuf[i] = shortBuf[i] / 32768f
                    }
                    val result = detector.detect(floatBuf)
                    if (result == null) {
                        if (_state.value.hasSignal) {
                            _state.value = _state.value.copy(hasSignal = false, isInTune = false)
                        }
                        continue
                    }

                    // Light exponential smoothing for stable needle glide
                    smoothedFreq = if (smoothedFreq == 0f || abs(result.frequencyHz - smoothedFreq) > 15f) {
                        result.frequencyHz
                    } else {
                        smoothedFreq * 0.65f + result.frequencyHz * 0.35f
                    }

                    val current = _state.value
                    val (matchedIdx, cents) = computeTargetCents(smoothedFreq, current)
                    val inTune = abs(cents) <= 3.5f

                    _state.value = current.copy(
                        hasSignal = true,
                        detectedFrequencyHz = smoothedFreq,
                        detectedNote = result.noteName,
                        selectedStringIndex = matchedIdx,
                        centsOffset = cents,
                        isInTune = inTune,
                    )
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                _state.value = _state.value.copy(isListening = false)
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        smoothedFreq = 0f
        _state.value = _state.value.copy(isListening = false, hasSignal = false, isInTune = false)
    }

    private fun computeTargetCents(freq: Float, state: TunerState): Pair<Int, Float> {
        val strings = state.preset.openStrings
        if (strings.isEmpty()) {
            // Chromatic mode: cents against nearest semitone
            val midi = 69.0 + 12.0 * log2(freq / 440.0)
            val nearest = kotlin.math.round(midi)
            return 0 to ((midi - nearest) * 100.0).toFloat()
        }

        val targetIdx = if (state.mode == TunerMode.MANUAL) {
            state.selectedStringIndex.coerceIn(0, strings.lastIndex)
        } else {
            // AUTO: pick the open string with minimal absolute cents distance
            strings.indices.minByOrNull { idx ->
                val targetHz = ChordDictionary.noteNameToFrequencyHz(strings[idx])
                abs(1200.0 * log2(freq / targetHz))
            } ?: 0
        }

        val targetHz = ChordDictionary.noteNameToFrequencyHz(strings[targetIdx])
        val cents = (1200.0 * log2(freq / targetHz)).toFloat().coerceIn(-50f, 50f)
        return targetIdx to cents
    }
}
