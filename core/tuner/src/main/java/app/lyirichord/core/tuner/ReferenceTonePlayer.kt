package app.lyirichord.core.tuner

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Acoustic guitar Karplus-Strong / harmonic string synthesizer using [AudioTrack].
 * Used for Tuner Manual mode reference tones, individual string plucks, and full chord strums.
 */
class ReferenceTonePlayer {
    private val sampleRate = 44100
    private var playJob: Job? = null

    fun pluckFrequency(scope: CoroutineScope, freqHz: Float, durationMs: Int = 1100) {
        if (freqHz <= 20f) return
        playMixedSamples(scope, listOf(freqHz to 0), durationMs)
    }

    fun strumChord(scope: CoroutineScope, voicing: ChordVoicing, strumDelayMs: Int = 26) {
        val freqs = ChordDictionary.voicingToFrequenciesHz(voicing.frets)
        val events = mutableListOf<Pair<Float, Int>>()
        var delay = 0
        freqs.forEach { freq ->
            if (freq > 0f) {
                events += freq to delay
                delay += strumDelayMs
            }
        }
        if (events.isNotEmpty()) {
            playMixedSamples(scope, events, durationMs = 1500)
        }
    }

    private fun playMixedSamples(
        scope: CoroutineScope,
        notes: List<Pair<Float, Int>>,
        durationMs: Int,
    ) {
        playJob?.cancel()
        playJob = scope.launch(Dispatchers.Default) {
            val totalSamples = (sampleRate * (durationMs / 1000.0)).toInt()
            val mix = FloatArray(totalSamples)

            for ((freq, startMs) in notes) {
                val startSample = (sampleRate * (startMs / 1000.0)).toInt().coerceAtLeast(0)
                val period = (sampleRate / freq).toInt().coerceIn(8, 2048)
                val ring = FloatArray(period) { Random.nextFloat() * 2f - 1f }
                var ptr = 0
                for (i in startSample until totalSamples) {
                    val elapsed = (i - startSample) / sampleRate.toFloat()
                    // Karplus-Strong low-pass average + subtle fundamental warmth
                    val nextPtr = (ptr + 1) % period
                    val sample = 0.996f * 0.5f * (ring[ptr] + ring[nextPtr])
                    ring[ptr] = sample
                    ptr = nextPtr
                    val warm = sample * 0.78f + sin(2.0 * Math.PI * freq * elapsed).toFloat() * 0.22f * exp(-elapsed * 3.5f)
                    mix[i] += warm * 0.36f
                }
            }

            val pcm = ShortArray(totalSamples) { i ->
                (mix[i].coerceIn(-0.98f, 0.98f) * Short.MAX_VALUE).toInt().toShort()
            }

            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(pcm.size * 2)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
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
                kotlinx.coroutines.delay(durationMs.toLong())
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }
}
