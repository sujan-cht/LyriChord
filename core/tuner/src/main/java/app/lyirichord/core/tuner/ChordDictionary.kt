package app.lyirichord.core.tuner

import kotlin.math.pow

/**
 * Single chord fingering voicing.
 *
 * @param name Display name (e.g., "Am", "Fmaj7", "G Major").
 * @param frets 6 fret values low-to-high (`-1` muted, `0` open, `1..15` fret).
 * @param fingers 6 finger numbers (`0` open/muted, `1..4` index..pinky).
 * @param baseFret Starting fret shown on the diagram (`1` for open-position chords).
 */
data class ChordVoicing(
    val name: String,
    val frets: List<Int>,
    val fingers: List<Int>,
    val baseFret: Int = 1,
    val label: String = "Standard",
)

/**
 * Comprehensive Guitar & Ukulele Chord Dictionary with transposition and capo math.
 */
object ChordDictionary {

    val rootNotes: List<String> = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    val chordQualities: List<String> = listOf("Major", "minor", "5", "7", "maj7", "sus2", "sus4", "dim")

    private val flatToSharp = mapOf(
        "Db" to "C#",
        "Eb" to "D#",
        "Gb" to "F#",
        "Ab" to "G#",
        "Bb" to "A#",
    )

    // Standard E2..E4 open-string MIDI notes: E2=40, A2=45, D3=50, G3=55, B3=59, E4=64
    private val standardOpenMidi = listOf(40, 45, 50, 55, 59, 64)

    // Open-position & movable templates per root/quality
    private val openVoicings: Map<String, List<ChordVoicing>> = mapOf(
        "C" to listOf(
            ChordVoicing("C", listOf(-1, 3, 2, 0, 1, 0), listOf(0, 3, 2, 0, 1, 0), 1, "Open"),
            ChordVoicing("C", listOf(3, 3, 5, 5, 5, 3), listOf(1, 1, 2, 3, 4, 1), 3, "A-Shape Barre"),
            ChordVoicing("C", listOf(8, 10, 10, 9, 8, 8), listOf(1, 3, 4, 2, 1, 1), 8, "E-Shape Barre"),
        ),
        "Am" to listOf(
            ChordVoicing("Am", listOf(-1, 0, 2, 2, 1, 0), listOf(0, 0, 2, 3, 1, 0), 1, "Open"),
            ChordVoicing("Am", listOf(5, 7, 7, 5, 5, 5), listOf(1, 3, 4, 1, 1, 1), 5, "Em-Shape Barre"),
            ChordVoicing("Am", listOf(-1, 0, 7, 5, 5, 8), listOf(0, 0, 3, 1, 1, 4), 5, "High Voicing"),
        ),
        "G" to listOf(
            ChordVoicing("G", listOf(3, 2, 0, 0, 0, 3), listOf(2, 1, 0, 0, 0, 3), 1, "Open"),
            ChordVoicing("G", listOf(3, 2, 0, 0, 3, 3), listOf(2, 1, 0, 0, 3, 4), 1, "Folk 4-Finger"),
            ChordVoicing("G", listOf(3, 5, 5, 4, 3, 3), listOf(1, 3, 4, 2, 1, 1), 3, "Barre"),
        ),
        "F" to listOf(
            ChordVoicing("F", listOf(1, 3, 3, 2, 1, 1), listOf(1, 3, 4, 2, 1, 1), 1, "Full Barre"),
            ChordVoicing("F", listOf(-1, -1, 3, 2, 1, 1), listOf(0, 0, 3, 2, 1, 1), 1, "Easy Compact"),
            ChordVoicing("F", listOf(-1, 8, 10, 10, 10, 8), listOf(0, 1, 2, 3, 4, 1), 8, "High Barre"),
        ),
        "Fmaj7" to listOf(
            ChordVoicing("Fmaj7", listOf(-1, -1, 3, 2, 1, 0), listOf(0, 0, 3, 2, 1, 0), 1, "Open"),
            ChordVoicing("Fmaj7", listOf(1, 3, 3, 2, 1, 0), listOf(1, 3, 4, 2, 1, 0), 1, "Thumb Bass"),
            ChordVoicing("Fmaj7", listOf(-1, 8, 10, 9, 10, 8), listOf(0, 1, 3, 2, 4, 1), 8, "Jazz Voicing"),
        ),
        "D" to listOf(
            ChordVoicing("D", listOf(-1, -1, 0, 2, 3, 2), listOf(0, 0, 0, 1, 3, 2), 1, "Open"),
            ChordVoicing("D", listOf(-1, 5, 7, 7, 7, 5), listOf(0, 1, 2, 3, 4, 1), 5, "A-Shape Barre"),
        ),
        "Dm" to listOf(
            ChordVoicing("Dm", listOf(-1, -1, 0, 2, 3, 1), listOf(0, 0, 0, 2, 3, 1), 1, "Open"),
            ChordVoicing("Dm", listOf(-1, 5, 7, 7, 6, 5), listOf(0, 1, 3, 4, 2, 1), 5, "Barre"),
        ),
        "E" to listOf(
            ChordVoicing("E", listOf(0, 2, 2, 1, 0, 0), listOf(0, 2, 3, 1, 0, 0), 1, "Open"),
            ChordVoicing("E", listOf(-1, 7, 9, 9, 9, 7), listOf(0, 1, 2, 3, 4, 1), 7, "A-Shape Barre"),
        ),
        "Em" to listOf(
            ChordVoicing("Em", listOf(0, 2, 2, 0, 0, 0), listOf(0, 2, 3, 0, 0, 0), 1, "Open"),
            ChordVoicing("Em", listOf(-1, 7, 9, 9, 8, 7), listOf(0, 1, 3, 4, 2, 1), 7, "Barre"),
        ),
        "A" to listOf(
            ChordVoicing("A", listOf(-1, 0, 2, 2, 2, 0), listOf(0, 0, 1, 2, 3, 0), 1, "Open"),
            ChordVoicing("A", listOf(5, 7, 7, 6, 5, 5), listOf(1, 3, 4, 2, 1, 1), 5, "Barre"),
        ),
        "Bm" to listOf(
            ChordVoicing("Bm", listOf(-1, 2, 4, 4, 3, 2), listOf(0, 1, 3, 4, 2, 1), 2, "Barre"),
            ChordVoicing("Bm", listOf(-1, -1, 4, 4, 3, 2), listOf(0, 0, 3, 4, 2, 1), 2, "Compact"),
        ),
    )

    fun formatChordName(root: String, quality: String): String = when (quality) {
        "Major" -> root
        "minor" -> "${root}m"
        else -> "$root$quality"
    }

    fun parseChord(chord: String): Pair<String, String> {
        val trimmed = chord.trim()
        if (trimmed.isEmpty()) return "C" to "Major"
        val rawRoot = if (trimmed.length >= 2 && (trimmed[1] == '#' || trimmed[1] == 'b')) {
            trimmed.substring(0, 2)
        } else {
            trimmed.substring(0, 1)
        }
        val normalizedRoot = flatToSharp[rawRoot] ?: rawRoot
        val suffix = trimmed.removePrefix(rawRoot)
        val quality = when (suffix) {
            "", "maj" -> "Major"
            "m", "min" -> "minor"
            else -> suffix
        }
        return normalizedRoot to quality
    }

    fun transposeChord(chord: String, semitones: Int): String {
        if (semitones == 0) return chord
        val (root, quality) = parseChord(chord)
        val idx = rootNotes.indexOf(root)
        if (idx < 0) return chord
        val nextIdx = ((idx + semitones) % 12 + 12) % 12
        return formatChordName(rootNotes[nextIdx], quality)
    }

    fun applyCapo(chord: String, capoFret: Int): String =
        if (capoFret <= 0) chord else transposeChord(chord, -capoFret)

    fun getVoicings(chordName: String): List<ChordVoicing> {
        openVoicings[chordName]?.let { return it }
        val (root, quality) = parseChord(chordName)
        return getVoicings(root, quality)
    }

    fun getVoicings(root: String, quality: String): List<ChordVoicing> {
        val display = formatChordName(root, quality)
        openVoicings[display]?.let { return it }

        val rootIdx = rootNotes.indexOf(flatToSharp[root] ?: root).coerceAtLeast(0)
        // E-shape barre offset from E (index 4)
        val eShift = ((rootIdx - 4) % 12 + 12) % 12
        val aShift = ((rootIdx - 9) % 12 + 12) % 12

        val eShape = buildMovableEShape(display, quality, eShift)
        val aShape = buildMovableAShape(display, quality, aShift)
        return listOf(eShape, aShape)
    }

    private fun buildMovableEShape(name: String, quality: String, shift: Int): ChordVoicing {
        val base = if (shift == 0) 1 else shift
        val template = when (quality) {
            "Major" -> listOf(0, 2, 2, 1, 0, 0) to listOf(1, 3, 4, 2, 1, 1)
            "minor" -> listOf(0, 2, 2, 0, 0, 0) to listOf(1, 3, 4, 1, 1, 1)
            "5" -> listOf(0, 2, 2, -1, -1, -1) to listOf(1, 3, 4, 0, 0, 0)
            "7" -> listOf(0, 2, 0, 1, 0, 0) to listOf(1, 3, 1, 2, 1, 1)
            "maj7" -> listOf(0, -1, 1, 1, 0, -1) to listOf(1, 0, 3, 4, 2, 0)
            "sus2" -> listOf(0, 2, 4, 4, 0, 0) to listOf(1, 2, 3, 4, 1, 1)
            "sus4" -> listOf(0, 2, 2, 2, 0, 0) to listOf(1, 2, 3, 4, 1, 1)
            "dim" -> listOf(-1, -1, 0, 1, 0, 1) to listOf(0, 0, 1, 2, 1, 3)
            else -> listOf(0, 2, 2, 1, 0, 0) to listOf(1, 3, 4, 2, 1, 1)
        }
        val frets = template.first.map { if (it < 0) -1 else it + shift }
        return ChordVoicing(name, frets, template.second, baseFret = base.coerceAtLeast(1), label = "E-Shape")
    }

    private fun buildMovableAShape(name: String, quality: String, shift: Int): ChordVoicing {
        val base = if (shift == 0) 1 else shift
        val template = when (quality) {
            "Major" -> listOf(-1, 0, 2, 2, 2, 0) to listOf(0, 1, 2, 3, 4, 1)
            "minor" -> listOf(-1, 0, 2, 2, 1, 0) to listOf(0, 1, 3, 4, 2, 1)
            "5" -> listOf(-1, 0, 2, 2, -1, -1) to listOf(0, 1, 3, 4, 0, 0)
            "7" -> listOf(-1, 0, 2, 0, 2, 0) to listOf(0, 1, 3, 1, 4, 1)
            "maj7" -> listOf(-1, 0, 2, 1, 2, 0) to listOf(0, 1, 3, 2, 4, 1)
            "sus2" -> listOf(-1, 0, 2, 2, 0, 0) to listOf(0, 1, 3, 4, 1, 1)
            "sus4" -> listOf(-1, 0, 2, 2, 3, 0) to listOf(0, 1, 2, 3, 4, 1)
            "dim" -> listOf(-1, 0, 1, 2, 1, -1) to listOf(0, 1, 2, 4, 3, 0)
            else -> listOf(-1, 0, 2, 2, 2, 0) to listOf(0, 1, 2, 3, 4, 1)
        }
        val frets = template.first.map { if (it < 0) -1 else it + shift }
        return ChordVoicing(name, frets, template.second, baseFret = base.coerceAtLeast(1), label = "A-Shape")
    }

    /**
     * Converts a 6-string fret list into exact sounding frequencies in Hz (0f for muted strings).
     */
    fun voicingToFrequenciesHz(frets: List<Int>): List<Float> =
        frets.mapIndexed { index, fret ->
            if (fret < 0) 0f
            else {
                val midi = standardOpenMidi.getOrElse(index) { 64 } + fret
                (440.0 * 2.0.pow((midi - 69) / 12.0)).toFloat()
            }
        }

    fun noteNameToFrequencyHz(noteLabel: String): Float {
        val cleaned = noteLabel.trim()
        val noteOrder = mapOf(
            "C" to 0, "C#" to 1, "Db" to 1,
            "D" to 2, "D#" to 3, "Eb" to 3,
            "E" to 4, "F" to 5, "F#" to 6, "Gb" to 6,
            "G" to 7, "G#" to 8, "Ab" to 8,
            "A" to 9, "A#" to 10, "Bb" to 10,
            "B" to 11, "B#" to 0,
        )
        val octaveDigit = cleaned.lastOrNull()?.digitToIntOrNull() ?: 4
        val namePart = cleaned.dropLastWhile { it.isDigit() }
        val semitone = noteOrder[namePart] ?: 9
        val midi = (octaveDigit + 1) * 12 + semitone
        return (440.0 * 2.0.pow((midi - 69) / 12.0)).toFloat()
    }
}
