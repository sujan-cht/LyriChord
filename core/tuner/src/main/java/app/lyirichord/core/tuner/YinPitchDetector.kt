package app.lyirichord.core.tuner

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Result of one YIN pitch-detection frame.
 */
data class PitchDetectionResult(
    val frequencyHz: Float,
    val noteName: String,
    val centsOffset: Float,
    val confidence: Float,
    val rmsLevel: Float,
)

/**
 * Pure Kotlin implementation of the YIN pitch detection algorithm (de Cheveigné & Kawahara, 2002)
 * with parabolic interpolation for sub-cent precision and an RMS noise gate.
 */
class YinPitchDetector(
    private val sampleRate: Int = 44100,
    private val threshold: Float = 0.15f,
    private val noiseGateRms: Float = 0.008f,
) {
    private val noteNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun detect(samples: FloatArray): PitchDetectionResult? {
        if (samples.size < 512) return null

        // 1. RMS noise gate
        var sumSq = 0.0
        for (s in samples) sumSq += s * s
        val rms = sqrt(sumSq / samples.size).toFloat()
        if (rms < noiseGateRms) return null

        val halfSize = samples.size / 2
        val yinBuffer = FloatArray(halfSize)

        // 2. Difference function
        for (tau in 1 until halfSize) {
            var diff = 0f
            for (i in 0 until halfSize) {
                val delta = samples[i] - samples[i + tau]
                diff += delta * delta
            }
            yinBuffer[tau] = diff
        }

        // 3. Cumulative mean normalized difference function
        yinBuffer[0] = 1f
        var runningSum = 0f
        for (tau in 1 until halfSize) {
            runningSum += yinBuffer[tau]
            yinBuffer[tau] = if (runningSum == 0f) 1f else yinBuffer[tau] * tau / runningSum
        }

        // 4. Absolute threshold search (guitar/bass range ~35 Hz .. 1200 Hz)
        val minTau = (sampleRate / 1200f).toInt().coerceAtLeast(2)
        val maxTau = (sampleRate / 35f).toInt().coerceAtMost(halfSize - 2)
        var tauEstimate = -1
        var tau = minTau
        while (tau < maxTau) {
            if (yinBuffer[tau] < threshold) {
                while (tau + 1 < maxTau && yinBuffer[tau + 1] < yinBuffer[tau]) {
                    tau++
                }
                tauEstimate = tau
                break
            }
            tau++
        }

        if (tauEstimate == -1) return null

        // 5. Parabolic interpolation around tauEstimate
        val x0 = if (tauEstimate < 1) tauEstimate else tauEstimate - 1
        val x2 = if (tauEstimate + 1 < halfSize) tauEstimate + 1 else tauEstimate
        val betterTau = when {
            x0 == tauEstimate -> if (yinBuffer[tauEstimate] <= yinBuffer[x2]) tauEstimate.toFloat() else x2.toFloat()
            x2 == tauEstimate -> if (yinBuffer[tauEstimate] <= yinBuffer[x0]) tauEstimate.toFloat() else x0.toFloat()
            else -> {
                val s0 = yinBuffer[x0]
                val s1 = yinBuffer[tauEstimate]
                val s2 = yinBuffer[x2]
                val denom = 2f * (2f * s1 - s2 - s0)
                if (abs(denom) < 1e-6f) tauEstimate.toFloat() else tauEstimate + (s2 - s0) / denom
            }
        }

        val freq = sampleRate / betterTau
        if (freq !in 35f..1200f) return null

        val midiFloat = 69.0 + 12.0 * log2(freq / 440.0)
        val nearestMidi = midiFloat.roundToInt()
        val cents = ((midiFloat - nearestMidi) * 100.0).toFloat()
        val noteName = noteNames[((nearestMidi % 12) + 12) % 12]
        val octave = (nearestMidi / 12) - 1
        val confidence = (1f - yinBuffer[tauEstimate]).coerceIn(0f, 1f)

        return PitchDetectionResult(
            frequencyHz = freq,
            noteName = "$noteName$octave",
            centsOffset = cents,
            confidence = confidence,
            rmsLevel = rms,
        )
    }
}
