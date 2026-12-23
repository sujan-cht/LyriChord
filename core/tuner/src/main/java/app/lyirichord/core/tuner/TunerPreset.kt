package app.lyirichord.core.tuner

/**
 * Preset instrument tunings selectable from the tuner's top control strip
 * (spec §3, Screen Group C, item 1).
 *
 * `labels` is the human-readable string shown in the dropdown; `openStrings`
 * is the ordered string-name sequence low→high, used to render the 6
 * interactive string buttons flanking the headstock and to compute which
 * button maps to which detected pitch.
 */
enum class TunerPreset(val label: String, val openStrings: List<String>) {
    GUITAR_STANDARD("Guitar 6-String Standard (E A D G B E)", listOf("E2", "A2", "D3", "G3", "B3", "E4")),
    DROP_D("Drop D", listOf("D2", "A2", "D3", "G3", "B3", "E4")),
    HALF_STEP_DOWN("Half-Step Down", listOf("Eb2", "Ab2", "Db3", "G#3", "B#3", "Eb4")),
    OPEN_G("Open G", listOf("D2", "G2", "D3", "G3", "B3", "D4")),
    UKULELE("Ukulele", listOf("G4", "C5", "E5", "A5")),
    BASS("Bass", listOf("E1", "A1", "D2", "G2")),
    CHROMATIC("Chromatic", emptyList()),
}

/**
 * Tuner detection mode. [AUTO] lets the DSP engine track whichever string
 * is closest to in-tune; [MANUAL] locks onto the specific string the user
 * last tapped, playing its reference tone on demand.
 */
enum class TunerMode {
    AUTO,
    MANUAL,
}
