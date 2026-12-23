package app.lyirichord.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LyiriChordDarkColorScheme = darkColorScheme(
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

private val LyiriChordLightColorScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6F4EE),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    background = Color(0xFFF4FBF8),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE6F4EE),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = LyiriChordColors.CoralRed,
    onError = Color.White,
)

/**
 * Applies the LyiriChord theme supporting both Obsidian Dark and Mint Ivory Light modes.
 */
@Composable
fun LyiriChordTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) LyiriChordDarkColorScheme else LyiriChordLightColorScheme,
        typography = Typography,
        content = content,
    )
}
