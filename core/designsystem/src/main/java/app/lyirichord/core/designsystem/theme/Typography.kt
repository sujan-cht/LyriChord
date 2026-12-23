package app.lyirichord.core.designsystem.theme

import androidx.compose.material3.Typography

/**
 * LyiriChord typography.
 *
 * Modern sans-serif stack with room for custom font fallback for Indigenous
 * scripts (Bengali, Chakma, Marma, etc.) — those fallbacks are wired up via
 * the `fontFamily` resolver in a future pass; system font handles UTF-8
 * rendering of the sample data until then.
 */
val Typography = Typography()
