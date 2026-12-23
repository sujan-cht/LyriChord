package app.lyirichord.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * LyiriChord "Obsidian Dark" color system (Material 3 dark mode only — the app
 * is spec'd as dark-mode exclusive, so there is intentionally no light theme).
 */
object LyiriChordColors {
    // Surfaces
    val ObsidianCharcoal = Color(0xFF0D1211)      // app background
    val DarkSlatePine = Color(0xFF161E1D)          // elevated cards / sheets
    val MutedCharcoalTeal = Color(0xFF1E2927)     // interactive surfaces, chips, inputs

    // Brand accents
    val Emerald = Color(0xFF34D399)                // primary CTA, active states, in-tune, synced lyric highlight
    val DeepTeal = Color(0xFF0F4C4C)              // offline banners, progress tracks, secondary badges
    val TealAccent = Color(0xFF2DD4BF)

    // Semantic accents
    val WarmAmber = Color(0xFFF59E0B)              // Hi-Res · Opus badges, active A-B loop tags
    val CoralRed = Color(0xFFEF4444)              // sharp/flat tuner cues, destructive actions

    // Text & borders
    val TextPrimary = Color(0xFFF1F5F9)            // crisp readable off-white
    val TextSecondary = Color(0xFF94A3B8)          // muted slate grey
    val BorderSubtle = Color(0xFF263533)           // subtle hairline dividers & card borders
    val FretboardWoodDark = Color(0xFF2C1B12)
    val FretboardWoodLight = Color(0xFF4A2E1E)

    // Fretboard finger color coding
    val FingerIndex = Color(0xFF3B82F6)            // 1 — blue
    val FingerMiddle = Color(0xFF22C55E)           // 2 — green
    val FingerRing = Color(0xFFF97316)             // 3 — orange
    val FingerPinky = Color(0xFFEAB308)            // 4 — yellow
}

/** Convenience top-level aliases used across feature modules. */
val emerald: Color get() = LyiriChordColors.Emerald
val warmAmber: Color get() = LyiriChordColors.WarmAmber
val coralRed: Color get() = LyiriChordColors.CoralRed
val fingerIndex: Color get() = LyiriChordColors.FingerIndex
val fingerMiddle: Color get() = LyiriChordColors.FingerMiddle
val fingerRing: Color get() = LyiriChordColors.FingerRing
val fingerPinky: Color get() = LyiriChordColors.FingerPinky
val deepTeal: Color get() = LyiriChordColors.DeepTeal
