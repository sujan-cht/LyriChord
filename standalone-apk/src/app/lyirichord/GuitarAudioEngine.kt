package app.lyirichord

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.Visualizer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class ChordVoicing(
    val name: String,
    val frets: IntArray,
    val fingers: IntArray,
    val baseFret: Int = 1,
)

object ChordEngine {
    val rootNotes = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val qualities = listOf("Major", "minor", "5", "7", "maj7", "sus2", "sus4", "dim")
    private val openMidi = intArrayOf(40, 45, 50, 55, 59, 64)
    private val flats = mapOf("Db" to "C#", "Eb" to "D#", "Gb" to "F#", "Ab" to "G#", "Bb" to "A#")

    private val openMap = mapOf(
        "C" to listOf(
            ChordVoicing("C", intArrayOf(-1, 3, 2, 0, 1, 0), intArrayOf(0, 3, 2, 0, 1, 0), 1),
            ChordVoicing("C", intArrayOf(3, 3, 5, 5, 5, 3), intArrayOf(1, 1, 2, 3, 4, 1), 3),
        ),
        "Am" to listOf(
            ChordVoicing("Am", intArrayOf(-1, 0, 2, 2, 1, 0), intArrayOf(0, 0, 2, 3, 1, 0), 1),
            ChordVoicing("Am", intArrayOf(5, 7, 7, 5, 5, 5), intArrayOf(1, 3, 4, 1, 1, 1), 5),
        ),
        "G" to listOf(
            ChordVoicing("G", intArrayOf(3, 2, 0, 0, 0, 3), intArrayOf(2, 1, 0, 0, 0, 3), 1),
            ChordVoicing("G", intArrayOf(3, 2, 0, 0, 3, 3), intArrayOf(2, 1, 0, 0, 3, 4), 1),
            ChordVoicing("G", intArrayOf(3, 5, 5, 4, 3, 3), intArrayOf(1, 3, 4, 2, 1, 1), 3),
        ),
        "F" to listOf(
            ChordVoicing("F", intArrayOf(1, 3, 3, 2, 1, 1), intArrayOf(1, 3, 4, 2, 1, 1), 1),
            ChordVoicing("F", intArrayOf(-1, -1, 3, 2, 1, 1), intArrayOf(0, 0, 3, 2, 1, 1), 1),
        ),
        "Fmaj7" to listOf(
            ChordVoicing("Fmaj7", intArrayOf(-1, -1, 3, 2, 1, 0), intArrayOf(0, 0, 3, 2, 1, 0), 1),
            ChordVoicing("Fmaj7", intArrayOf(1, 3, 3, 2, 1, 0), intArrayOf(1, 3, 4, 2, 1, 0), 1),
        ),
        "D" to listOf(
            ChordVoicing("D", intArrayOf(-1, -1, 0, 2, 3, 2), intArrayOf(0, 0, 0, 1, 3, 2), 1),
            ChordVoicing("D", intArrayOf(-1, 5, 7, 7, 7, 5), intArrayOf(0, 1, 2, 3, 4, 1), 5),
        ),
        "Dm" to listOf(
            ChordVoicing("Dm", intArrayOf(-1, -1, 0, 2, 3, 1), intArrayOf(0, 0, 0, 2, 3, 1), 1),
        ),
        "Em" to listOf(
            ChordVoicing("Em", intArrayOf(0, 2, 2, 0, 0, 0), intArrayOf(0, 2, 3, 0, 0, 0), 1),
        ),
        "E" to listOf(
            ChordVoicing("E", intArrayOf(0, 2, 2, 1, 0, 0), intArrayOf(0, 2, 3, 1, 0, 0), 1),
        ),
        "A" to listOf(
            ChordVoicing("A", intArrayOf(-1, 0, 2, 2, 2, 0), intArrayOf(0, 0, 1, 2, 3, 0), 1),
        ),
        "Bm" to listOf(
            ChordVoicing("Bm", intArrayOf(-1, 2, 4, 4, 3, 2), intArrayOf(0, 1, 3, 4, 2, 1), 2),
        ),
    )

    fun formatName(root: String, quality: String): String = when (quality) {
        "Major" -> root
        "minor" -> "${root}m"
        else -> "$root$quality"
    }

    fun parse(chord: String): Pair<String, String> {
        val t = chord.trim()
        if (t.isEmpty()) return "C" to "Major"
        val rawRoot = if (t.length >= 2 && (t[1] == '#' || t[1] == 'b')) t.substring(0, 2) else t.substring(0, 1)
        val norm = flats[rawRoot] ?: rawRoot
        val suffix = t.removePrefix(rawRoot)
        val q = when (suffix) {
            "", "maj" -> "Major"
            "m", "min" -> "minor"
            else -> suffix
        }
        return norm to q
    }

    fun transpose(chord: String, semi: Int): String {
        if (semi == 0) return chord
        val (r, q) = parse(chord)
        val idx = rootNotes.indexOf(r)
        if (idx < 0) return chord
        return formatName(rootNotes[((idx + semi) % 12 + 12) % 12], q)
    }

    fun applyCapo(chord: String, capo: Int): String = if (capo <= 0) chord else transpose(chord, -capo)

    fun getVoicings(chordName: String): List<ChordVoicing> {
        openMap[chordName]?.let { return it }
        val (r, q) = parse(chordName)
        return getVoicings(r, q)
    }

    fun getVoicings(root: String, quality: String): List<ChordVoicing> {
        val name = formatName(root, quality)
        openMap[name]?.let { return it }
        val rIdx = rootNotes.indexOf(flats[root] ?: root).coerceAtLeast(0)
        val shift = ((rIdx - 4) % 12 + 12) % 12
        val template = when (quality) {
            "Major" -> intArrayOf(0, 2, 2, 1, 0, 0) to intArrayOf(1, 3, 4, 2, 1, 1)
            "minor" -> intArrayOf(0, 2, 2, 0, 0, 0) to intArrayOf(1, 3, 4, 1, 1, 1)
            "5" -> intArrayOf(0, 2, 2, -1, -1, -1) to intArrayOf(1, 3, 4, 0, 0, 0)
            "7" -> intArrayOf(0, 2, 0, 1, 0, 0) to intArrayOf(1, 3, 1, 2, 1, 1)
            "maj7" -> intArrayOf(0, -1, 1, 1, 0, -1) to intArrayOf(1, 0, 3, 4, 2, 0)
            "sus2" -> intArrayOf(0, 2, 4, 4, 0, 0) to intArrayOf(1, 2, 3, 4, 1, 1)
            "sus4" -> intArrayOf(0, 2, 2, 2, 0, 0) to intArrayOf(1, 2, 3, 4, 1, 1)
            else -> intArrayOf(-1, -1, 0, 1, 0, 1) to intArrayOf(0, 0, 1, 2, 1, 3)
        }
        val frets = IntArray(6) { i -> if (template.first[i] < 0) -1 else template.first[i] + shift }
        return listOf(ChordVoicing(name, frets, template.second, baseFret = shift.coerceAtLeast(1)))
    }

    fun frequenciesFor(frets: IntArray): FloatArray =
        FloatArray(frets.size) { i ->
            if (frets[i] < 0) 0f
            else (440.0 * 2.0.pow((openMidi[i] + frets[i] - 69) / 12.0)).toFloat()
        }

    fun noteFreq(label: String): Float {
        val map = mapOf(
            "C" to 0, "C#" to 1, "Db" to 1, "D" to 2, "D#" to 3, "Eb" to 3, "E" to 4,
            "F" to 5, "F#" to 6, "Gb" to 6, "G" to 7, "G#" to 8, "Ab" to 8, "A" to 9,
            "A#" to 10, "Bb" to 10, "B" to 11,
        )
        val oct = label.lastOrNull()?.digitToIntOrNull() ?: 4
        val note = label.dropLastWhile { it.isDigit() }
        val midi = (oct + 1) * 12 + (map[note] ?: 9)
        return (440.0 * 2.0.pow((midi - 69) / 12.0)).toFloat()
    }
}

/**
 * Continuous real-time 6-string polyphonic Karplus-Strong acoustic guitar synthesizer.
 * Runs a low-latency MODE_STREAM AudioTrack mixer so strumming across strings
 * or tapping frets produces instant, natural, overlapping acoustic guitar resonance.
 */
object LiveGuitarSynth {
    private const val SAMPLE_RATE = 44100
    private val voices = Array(6) { StringVoice() }
    @Volatile private var started = false
    private var audioThread: Thread? = null

    private class StringVoice {
        @Volatile var ring: FloatArray = FloatArray(512)
        @Volatile var ptr: Int = 0
        @Volatile var energy: Float = 0f
        @Volatile var decay: Float = 0.9965f
    }

    @Synchronized
    fun ensureStarted() {
        if (started) return
        started = true
        audioThread = Thread {
            val chunkSamples = 512
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(chunkSamples * 4)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()

            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                started = false
                return@Thread
            }

            val pcm = ShortArray(chunkSamples)
            try {
                track.play()
                while (started) {
                    var anyActive = false
                    for (i in 0 until chunkSamples) {
                        var sum = 0f
                        for (vIdx in 0 until 6) {
                            val v = voices[vIdx]
                            if (v.energy > 0.0004f && v.ring.isNotEmpty()) {
                                anyActive = true
                                val len = v.ring.size
                                val p = v.ptr % len
                                val next = (p + 1) % len
                                val sample = v.decay * 0.5f * (v.ring[p] + v.ring[next])
                                v.ring[p] = sample
                                v.ptr = next
                                sum += sample * v.energy
                                v.energy *= 0.99993f
                            }
                        }
                        pcm[i] = (sum.coerceIn(-0.95f, 0.95f) * Short.MAX_VALUE).toInt().toShort()
                    }
                    if (!anyActive) {
                        pcm.fill(0)
                    }
                    track.write(pcm, 0, chunkSamples)
                }
            } catch (_: Exception) {
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                started = false
            }
        }.apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun pluckVoice(stringIndex: Int, freqHz: Float, velocity: Float = 0.72f) {
        if (freqHz <= 20f) return
        ensureStarted()
        val idx = stringIndex.coerceIn(0, 5)
        val period = (SAMPLE_RATE / freqHz).toInt().coerceIn(16, 2048)
        val buf = FloatArray(period)
        // Blended noise + mellow warm pulse for realistic acoustic guitar pluck
        for (i in 0 until period) {
            val sineWarm = sin(2.0 * Math.PI * i / period).toFloat() * 0.45f
            val noise = (Random.nextFloat() * 2f - 1f) * 0.55f
            buf[i] = sineWarm + noise
        }
        voices[idx].apply {
            ring = buf
            ptr = 0
            decay = if (idx < 2) 0.9975f else 0.9958f
            energy = velocity.coerceIn(0.2f, 0.95f)
        }
    }

    fun strumChord(voicing: ChordVoicing) {
        ensureStarted()
        val freqs = ChordEngine.frequenciesFor(voicing.frets)
        Thread {
            for (s in freqs.indices) {
                if (freqs[s] > 0f) {
                    pluckVoice(s, freqs[s], 0.65f)
                    Thread.sleep(22L)
                }
            }
        }.start()
    }

    fun stopAll() {
        started = false
    }
}

object AcousticSynth {
    private const val SAMPLE_RATE = 44100

    fun pluck(freqHz: Float) {
        LiveGuitarSynth.pluckVoice(3, freqHz, 0.78f)
    }

    fun strum(voicing: ChordVoicing) {
        LiveGuitarSynth.strumChord(voicing)
    }

    fun playMetronomeClick(profile: String, downbeat: Boolean, volume: Float) {
        Thread {
            val len = (SAMPLE_RATE * 0.042f).toInt()
            val pcm = ShortArray(len) { i ->
                val t = i / SAMPLE_RATE.toFloat()
                val env = exp(-t * 90f)
                val raw = when (profile) {
                    "Acoustic Click" -> sin(2.0 * Math.PI * (if (downbeat) 1600.0 else 1100.0) * t).toFloat() * 0.65f +
                        (Random.nextFloat() * 2f - 1f) * 0.35f * exp(-t * 200f)
                    "Rimshot" -> sin(2.0 * Math.PI * (if (downbeat) 480.0 else 360.0) * t).toFloat() * 0.45f +
                        (Random.nextFloat() * 2f - 1f) * 0.55f * exp(-t * 140f)
                    "Digital" -> sin(2.0 * Math.PI * (if (downbeat) 1760.0 else 880.0) * t).toFloat()
                    else -> sin(2.0 * Math.PI * (if (downbeat) 1380.0 else 1020.0) * t).toFloat()
                }
                val gain = volume * if (downbeat) 0.95f else 0.7f
                (raw * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            playStatic(pcm, 55L)
        }.start()
    }

    private fun playMix(notes: List<Pair<Float, Int>>, durationMs: Int) {
        val total = (SAMPLE_RATE * (durationMs / 1000.0)).toInt()
        val mix = FloatArray(total)
        for ((freq, ms) in notes) {
            val start = (SAMPLE_RATE * (ms / 1000.0)).toInt().coerceAtLeast(0)
            val period = (SAMPLE_RATE / freq).toInt().coerceIn(8, 2048)
            val ring = FloatArray(period) { Random.nextFloat() * 2f - 1f }
            var ptr = 0
            for (i in start until total) {
                val t = (i - start) / SAMPLE_RATE.toFloat()
                val next = (ptr + 1) % period
                val s = 0.996f * 0.5f * (ring[ptr] + ring[next])
                ring[ptr] = s
                ptr = next
                val warm = s * 0.78f + sin(2.0 * Math.PI * freq * t).toFloat() * 0.22f * exp(-t * 3.5f)
                mix[i] += warm * 0.36f
            }
        }
        val pcm = ShortArray(total) { i ->
            (mix[i].coerceIn(-0.98f, 0.98f) * Short.MAX_VALUE).toInt().toShort()
        }
        playStatic(pcm, durationMs.toLong())
    }

    private fun playStatic(pcm: ShortArray, waitMs: Long) {
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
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
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(waitMs)
        } catch (_: Exception) {
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}

enum class TunerPresetOption(val label: String, val strings: List<String>) {
    GUITAR_STD("Guitar 6-String Standard (E A D G B E)", listOf("E2", "A2", "D3", "G3", "B3", "E4")),
    DROP_D("Drop D (D A D G B E)", listOf("D2", "A2", "D3", "G3", "B3", "E4")),
    HALF_DOWN("Half-Step Down", listOf("Eb2", "Ab2", "Db3", "Gb3", "Bb3", "Eb4")),
    OPEN_G("Open G (D G D G B D)", listOf("D2", "G2", "D3", "G3", "B3", "D4")),
    UKULELE("Ukulele (G C E A)", listOf("G4", "C5", "E5", "A5")),
    BASS("Bass 4-String (E A D G)", listOf("E1", "A1", "D2", "G2")),
    CHROMATIC("Chromatic", emptyList()),
}

class YinTunerController(private val onReading: (freq: Float, note: String, cents: Float, stringIdx: Int, hasSignal: Boolean) -> Unit) {
    private val sampleRate = 44100
    private val window = 2048
    private val notes = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    @Volatile var running = false
    @Volatile var preset = TunerPresetOption.GUITAR_STD
    @Volatile var autoMode = true
    @Volatile var selectedStringIdx = 5
    @Volatile var noiseGateOn = true

    private var worker: Thread? = null
    private var smoothed = 0f

    @SuppressLint("MissingPermission")
    fun start() {
        if (running) return
        running = true
        worker = Thread {
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(window * 2)
            val rec = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf,
                )
            }.getOrNull()
            if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
                running = false
                return@Thread
            }
            val sBuf = ShortArray(window)
            val fBuf = FloatArray(window)
            try {
                rec.startRecording()
                while (running) {
                    val read = rec.read(sBuf, 0, window)
                    if (read <= 0) continue
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val v = sBuf[i] / 32768f
                        fBuf[i] = v
                        sumSq += v * v
                    }
                    val rms = sqrt(sumSq / read).toFloat()
                    val gate = if (noiseGateOn) 0.008f else 0.001f
                    if (rms < gate) {
                        onReading(0f, "—", 0f, selectedStringIdx, false)
                        continue
                    }
                    val freq = yinDetect(fBuf)
                    if (freq == null) {
                        onReading(0f, "—", 0f, selectedStringIdx, false)
                        continue
                    }
                    smoothed = if (smoothed == 0f || abs(freq - smoothed) > 15f) freq else smoothed * 0.65f + freq * 0.35f
                    val midi = 69.0 + 12.0 * log2(smoothed / 440.0)
                    val nearest = midi.roundToInt()
                    val noteName = "${notes[((nearest % 12) + 12) % 12]}${(nearest / 12) - 1}"

                    val strings = preset.strings
                    if (strings.isEmpty()) {
                        val cents = ((midi - nearest) * 100.0).toFloat().coerceIn(-50f, 50f)
                        onReading(smoothed, noteName, cents, 0, true)
                    } else {
                        val idx = if (!autoMode) {
                            selectedStringIdx.coerceIn(0, strings.lastIndex)
                        } else {
                            strings.indices.minByOrNull { i ->
                                val tHz = ChordEngine.noteFreq(strings[i])
                                abs(1200.0 * log2(smoothed / tHz))
                            } ?: 0
                        }
                        selectedStringIdx = idx
                        val tHz = ChordEngine.noteFreq(strings[idx])
                        val cents = (1200.0 * log2(smoothed / tHz)).toFloat().coerceIn(-50f, 50f)
                        onReading(smoothed, noteName, cents, idx, true)
                    }
                }
            } finally {
                runCatching { rec.stop() }
                runCatching { rec.release() }
            }
        }.apply { start() }
    }

    fun stop() {
        running = false
        worker = null
        smoothed = 0f
    }

    private fun yinDetect(samples: FloatArray): Float? {
        val half = samples.size / 2
        val yin = FloatArray(half)
        for (tau in 1 until half) {
            var d = 0f
            for (i in 0 until half) {
                val delta = samples[i] - samples[i + tau]
                d += delta * delta
            }
            yin[tau] = d
        }
        yin[0] = 1f
        var sum = 0f
        for (tau in 1 until half) {
            sum += yin[tau]
            yin[tau] = if (sum == 0f) 1f else yin[tau] * tau / sum
        }
        val minTau = (sampleRate / 1200f).toInt().coerceAtLeast(2)
        val maxTau = (sampleRate / 35f).toInt().coerceAtMost(half - 2)
        var est = -1
        var t = minTau
        while (t < maxTau) {
            if (yin[t] < 0.15f) {
                while (t + 1 < maxTau && yin[t + 1] < yin[t]) t++
                est = t
                break
            }
            t++
        }
        if (est < 0) return null
        val x0 = (est - 1).coerceAtLeast(1)
        val x2 = (est + 1).coerceAtMost(half - 1)
        val denom = 2f * (2f * yin[est] - yin[x2] - yin[x0])
        val better = if (abs(denom) < 1e-6f) est.toFloat() else est + (yin[x2] - yin[x0]) / denom
        val freq = sampleRate / better
        return if (freq in 35f..1200f) freq else null
    }
}

/**
 * Real-time DSP chord detector that extracts a 12-bin chromagram from the playing
 * MediaPlayer's audio session via Android Visualizer FFT and matches against
 * Major/Minor triad templates with temporal smoothing to prevent flicker.
 */
class AutoChordDetector(
    private val onChordDetected: (chord: String, confidence: Float) -> Unit,
) {
    private val noteNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val templates: List<Pair<String, FloatArray>> = buildTemplates()
    private val smoothChroma = FloatArray(12)
    private var visualizer: Visualizer? = null
    private var lastReported = ""
    private var candidateChord = ""
    private var candidateFrames = 0
    @Volatile var isRunning = false
        private set

    private fun buildTemplates(): List<Pair<String, FloatArray>> {
        val list = mutableListOf<Pair<String, FloatArray>>()
        for (root in 0 until 12) {
            val maj = FloatArray(12)
            maj[root] = 1.0f
            maj[(root + 4) % 12] = 0.85f
            maj[(root + 7) % 12] = 0.78f
            normalizeInPlace(maj)
            list.add(noteNames[root] to maj)

            val min = FloatArray(12)
            min[root] = 1.0f
            min[(root + 3) % 12] = 0.85f
            min[(root + 7) % 12] = 0.78f
            normalizeInPlace(min)
            list.add("${noteNames[root]}m" to min)
        }
        return list
    }

    private fun normalizeInPlace(arr: FloatArray) {
        var sq = 0f
        for (v in arr) sq += v * v
        val norm = sqrt(sq)
        if (norm > 1e-6f) {
            for (i in arr.indices) arr[i] /= norm
        }
    }

    fun start(audioSessionId: Int): Boolean {
        stop()
        if (audioSessionId <= 0) return false
        return runCatching {
            val viz = Visualizer(audioSessionId)
            val range = Visualizer.getCaptureSizeRange()
            viz.captureSize = range[1].coerceAtMost(1024).coerceAtLeast(range[0])
            viz.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                        if (fft != null && fft.size >= 16) {
                            processFft(fft, samplingRate)
                        }
                    }
                },
                Visualizer.getMaxCaptureRate() / 2,
                false,
                true,
            )
            viz.enabled = true
            visualizer = viz
            isRunning = true
            true
        }.getOrDefault(false)
    }

    fun stop() {
        isRunning = false
        lastReported = ""
        candidateChord = ""
        candidateFrames = 0
        smoothChroma.fill(0f)
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
    }

    private fun processFft(fft: ByteArray, samplingRateMilliHz: Int) {
        val sampleRate = (samplingRateMilliHz / 1000f).coerceAtLeast(8000f)
        val n = fft.size
        val bins = n / 2
        val rawChroma = FloatArray(12)
        var totalEnergy = 0f

        for (k in 1 until bins) {
            val re = fft[2 * k].toFloat()
            val im = fft[2 * k + 1].toFloat()
            val mag = hypot(re.toDouble(), im.toDouble()).toFloat()
            val freq = k * sampleRate / n.toFloat()
            if (freq in 65f..1100f && mag > 1.5f) {
                val midi = 69.0 + 12.0 * log2((freq / 440f).toDouble())
                val pitchClass = ((midi.roundToInt() % 12) + 12) % 12
                // Weight mid-low guitar harmony slightly higher
                val weight = if (freq in 110f..550f) 1.25f else 0.85f
                val e = mag * weight
                rawChroma[pitchClass] += e
                totalEnergy += e
            }
        }

        if (totalEnergy < 22f) return

        for (i in 0 until 12) {
            smoothChroma[i] = smoothChroma[i] * 0.62f + rawChroma[i] * 0.38f
        }
        val normVec = smoothChroma.copyOf()
        normalizeInPlace(normVec)

        var bestName = ""
        var bestScore = -1f
        for ((name, tpl) in templates) {
            var dot = 0f
            for (i in 0 until 12) dot += normVec[i] * tpl[i]
            if (dot > bestScore) {
                bestScore = dot
                bestName = name
            }
        }

        if (bestName.isNotEmpty() && bestScore >= 0.48f) {
            if (bestName == candidateChord) {
                candidateFrames++
            } else {
                candidateChord = bestName
                candidateFrames = 1
            }
            if (candidateFrames >= 2 && (bestName != lastReported || bestScore > 0.72f)) {
                lastReported = bestName
                onChordDetected(bestName, bestScore.coerceIn(0f, 1f))
            }
        }
    }
}
