package app.lyirichord.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class MetronomeTimeSignature(val label: String, val beatsPerBar: Int) {
    FOUR_FOUR("4/4", 4),
    THREE_FOUR("3/4", 3),
    SIX_EIGHT("6/8", 6),
    TWO_FOUR("2/4", 2),
}

enum class MetronomeSoundProfile(val label: String) {
    WOODBLOCK("Woodblock"),
    ACOUSTIC_CLICK("Acoustic Click"),
    RIMSHOT("Rimshot"),
    DIGITAL("Digital"),
}

enum class MetronomeSubdivision(val label: String, val ticksPerBeat: Int) {
    QUARTER("Quarter (♩)", 1),
    EIGHTH("Eighth (♪)", 2),
    TRIPLET("Triplet (3)", 3),
    SIXTEENTH("Sixteenth (♬)", 4),
}

data class MetronomeState(
    val bpm: Int = 108,
    val isPlaying: Boolean = false,
    val currentBeat: Int = 1,
    val currentSubBeat: Int = 1,
    val timeSignature: MetronomeTimeSignature = MetronomeTimeSignature.FOUR_FOUR,
    val soundProfile: MetronomeSoundProfile = MetronomeSoundProfile.WOODBLOCK,
    val subdivision: MetronomeSubdivision = MetronomeSubdivision.QUARTER,
    val volume: Float = 0.85f,
    val accentDownbeat: Boolean = true,
) {
    val tempoMarking: String
        get() = when (bpm) {
            in 0..59 -> "Largo"
            in 60..75 -> "Adagio"
            in 76..99 -> "Andante"
            in 100..119 -> "Allegretto"
            in 120..155 -> "Allegro"
            else -> "Presto"
        }
}

/**
 * Sample-accurate PCM click-track & pro metronome engine backed by [AudioTrack].
 */
@Singleton
class MetronomeEngine @Inject constructor() {

    private val sampleRate = 44100
    private val _state = MutableStateFlow(MetronomeState())
    val state: StateFlow<MetronomeState> = _state.asStateFlow()

    private var loopJob: Job? = null
    private val tapTimestamps = ArrayDeque<Long>()

    fun setBpm(bpm: Int) {
        _state.value = _state.value.copy(bpm = bpm.coerceIn(40, 240))
    }

    fun adjustBpm(delta: Int) = setBpm(_state.value.bpm + delta)

    fun setTimeSignature(sig: MetronomeTimeSignature) {
        _state.value = _state.value.copy(timeSignature = sig, currentBeat = 1)
    }

    fun setSoundProfile(profile: MetronomeSoundProfile) {
        _state.value = _state.value.copy(soundProfile = profile)
    }

    fun setSubdivision(subdivision: MetronomeSubdivision) {
        _state.value = _state.value.copy(subdivision = subdivision, currentSubBeat = 1)
    }

    fun setVolume(volume: Float) {
        _state.value = _state.value.copy(volume = volume.coerceIn(0f, 1f))
    }

    fun setAccentDownbeat(enabled: Boolean) {
        _state.value = _state.value.copy(accentDownbeat = enabled)
    }

    fun tapTempo(nowMs: Long = System.currentTimeMillis()) {
        if (tapTimestamps.isNotEmpty() && nowMs - tapTimestamps.last() > 2200L) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(nowMs)
        while (tapTimestamps.size > 6) tapTimestamps.removeFirst()

        if (tapTimestamps.size >= 2) {
            val intervals = tapTimestamps.zipWithNext { a, b -> b - a }.filter { it > 180L }
            if (intervals.isNotEmpty()) {
                val avgMs = intervals.average()
                val computedBpm = (60_000.0 / avgMs).toInt().coerceIn(40, 240)
                setBpm(computedBpm)
            }
        }
    }

    fun toggle(scope: CoroutineScope) {
        if (_state.value.isPlaying) stop() else start(scope)
    }

    fun start(scope: CoroutineScope) {
        if (loopJob?.isActive == true) return
        _state.value = _state.value.copy(isPlaying = true, currentBeat = 1, currentSubBeat = 1)

        loopJob = scope.launch(Dispatchers.Default) {
            var tickIndex = 0
            while (isActive) {
                val st = _state.value
                val ticksPerBeat = st.subdivision.ticksPerBeat
                val beatsPerBar = st.timeSignature.beatsPerBar
                val beatIdx = (tickIndex / ticksPerBeat) % beatsPerBar
                val subIdx = tickIndex % ticksPerBeat
                val isDownbeat = beatIdx == 0 && subIdx == 0 && st.accentDownbeat
                val isSubTick = subIdx != 0

                _state.value = st.copy(
                    currentBeat = beatIdx + 1,
                    currentSubBeat = subIdx + 1,
                )

                val clickSamples = synthesizeClick(
                    profile = st.soundProfile,
                    isDownbeat = isDownbeat,
                    isSubdivision = isSubTick,
                    volume = st.volume,
                )
                playClickBuffer(clickSamples)

                val tickDurationMs = (60_000.0 / st.bpm / ticksPerBeat).toLong().coerceAtLeast(40L)
                tickIndex++
                delay(tickDurationMs)
            }
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
        _state.value = _state.value.copy(isPlaying = false, currentBeat = 1, currentSubBeat = 1)
    }

    private fun synthesizeClick(
        profile: MetronomeSoundProfile,
        isDownbeat: Boolean,
        isSubdivision: Boolean,
        volume: Float,
    ): ShortArray {
        val len = (sampleRate * 0.045f).toInt()
        val gain = volume * when {
            isDownbeat -> 0.95f
            isSubdivision -> 0.42f
            else -> 0.72f
        }
        return ShortArray(len) { i ->
            val t = i / sampleRate.toFloat()
            val env = exp(-t * when (profile) {
                MetronomeSoundProfile.WOODBLOCK -> 85f
                MetronomeSoundProfile.ACOUSTIC_CLICK -> 120f
                MetronomeSoundProfile.RIMSHOT -> 70f
                MetronomeSoundProfile.DIGITAL -> 95f
            })
            val raw = when (profile) {
                MetronomeSoundProfile.WOODBLOCK -> {
                    val f = if (isDownbeat) 1380.0 else if (isSubdivision) 860.0 else 1040.0
                    sin(2.0 * Math.PI * f * t).toFloat() * 0.8f +
                        sin(2.0 * Math.PI * (f * 1.48) * t).toFloat() * 0.2f
                }
                MetronomeSoundProfile.ACOUSTIC_CLICK -> {
                    val f = if (isDownbeat) 1600.0 else 1100.0
                    sin(2.0 * Math.PI * f * t).toFloat() * 0.65f +
                        (Random.nextFloat() * 2f - 1f) * 0.35f * exp(-t * 220f)
                }
                MetronomeSoundProfile.RIMSHOT -> {
                    val f = if (isDownbeat) 480.0 else 360.0
                    sin(2.0 * Math.PI * f * t).toFloat() * 0.45f +
                        (Random.nextFloat() * 2f - 1f) * 0.55f * exp(-t * 140f)
                }
                MetronomeSoundProfile.DIGITAL -> {
                    val f = if (isDownbeat) 1760.0 else if (isSubdivision) 660.0 else 880.0
                    sin(2.0 * Math.PI * f * t).toFloat()
                }
            }
            (raw * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun playClickBuffer(pcm: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(pcm.size * 2)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
        } finally {
            // Static short burst (45ms): release after short drain
            Thread.sleep(50L)
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}
