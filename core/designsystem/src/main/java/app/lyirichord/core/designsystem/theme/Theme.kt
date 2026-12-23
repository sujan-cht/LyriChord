package app.lyirichord.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val LyiriChordColorScheme = darkColorScheme(
    primary = LyiriChordColors.Emerald,
    onPrimary = LyiriChordColors.ObsidianCharcoal,
    primaryContainer = LyiriChordColors.DeepTeal,
    onPrimaryContainer = LyiriChordColors.Emerald,
    secondary = LyiriChordColors.TealAccent,
    onSecondary = LyiriChordColors.ObsidianCharcoal,
    secondaryContainer = LyiriChordColors.MutedCharcoalTeal,
    onSecondaryContainer = LyiriChordColors.Emerald,
    tertiary = LyiriChordColors.WarmAmber,
    onTertiary = LyiriChordColors.ObsidianCharcoal,
    background = LyiriChordColors.ObsidianCharcoal,
    onBackground = LyiriChordColors.TextPrimary,
    surface = LyiriChordColors.ObsidianCharcoal,
    onSurface = LyiriChordColors.TextPrimary,
    surfaceVariant = LyiriChordColors.DarkSlatePine,
    onSurfaceVariant = LyiriChordColors.TextSecondary,
    surfaceContainer = LyiriChordColors.DarkSlatePine,
    surfaceContainerHigh = LyiriChordColors.MutedCharcoalTeal,
    outline = LyiriChordColors.BorderSubtle,
    error = LyiriChordColors.CoralRed,
    onError = LyiriChordColors.ObsidianCharcoal,
)

/**
 * Applies the LyiriChord Obsidian Dark theme.
 *
 * Call once at the root of the composable hierarchy.
 */
@Composable
fun LyiriChordTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LyiriChordColorScheme,
        typography = Typography,
        content = content,
    )
}
