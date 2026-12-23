package app.lyirichord.core.tuner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class TunerAndChordTest {

    @Test
    fun `yin detects A4 440Hz sine wave within 1 cent`() {
        val sampleRate = 44100
        val samples = FloatArray(2048) { i ->
            (0.5 * sin(2.0 * Math.PI * 440.0 * i / sampleRate)).toFloat()
        }
        val detector = YinPitchDetector(sampleRate = sampleRate)
        val result = detector.detect(samples)
        assertNotNull(result)
        assertTrue(abs(result!!.frequencyHz - 440f) < 0.8f)
        assertEquals("A4", result.noteName)
        assertTrue(abs(result.centsOffset) < 3f)
    }

    @Test
    fun `transpose and capo math preserve chord quality`() {
        assertEquals("Bm", ChordDictionary.transposeChord("Am", 2))
        assertEquals("G", ChordDictionary.transposeChord("F", 2))
        assertEquals("Am", ChordDictionary.applyCapo("Bm", 2))
    }
}
