package app.lyirichord.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.lyirichord.core.designsystem.R

/**
 * Primary LyiriChord font family using ChakmaTypo-Unicode for crisp Chakma,
 * Bengali, and Latin rendering across the app.
 */
val ChakmaTypoFontFamily = FontFamily(
    Font(resId = R.font.chakma_typo_unicode, weight = FontWeight.Normal),
    Font(resId = R.font.chakma_typo_unicode, weight = FontWeight.Medium),
    Font(resId = R.font.chakma_typo_unicode, weight = FontWeight.SemiBold),
    Font(resId = R.font.chakma_typo_unicode, weight = FontWeight.Bold),
)

private val BaseTypography = Typography()

val Typography = Typography(
    displayLarge = BaseTypography.displayLarge.copy(fontFamily = ChakmaTypoFontFamily),
    displayMedium = BaseTypography.displayMedium.copy(fontFamily = ChakmaTypoFontFamily),
    displaySmall = BaseTypography.displaySmall.copy(fontFamily = ChakmaTypoFontFamily),
    headlineLarge = BaseTypography.headlineLarge.copy(fontFamily = ChakmaTypoFontFamily),
    headlineMedium = BaseTypography.headlineMedium.copy(fontFamily = ChakmaTypoFontFamily),
    headlineSmall = BaseTypography.headlineSmall.copy(fontFamily = ChakmaTypoFontFamily),
    titleLarge = BaseTypography.titleLarge.copy(fontFamily = ChakmaTypoFontFamily),
    titleMedium = BaseTypography.titleMedium.copy(fontFamily = ChakmaTypoFontFamily),
    titleSmall = BaseTypography.titleSmall.copy(fontFamily = ChakmaTypoFontFamily),
    bodyLarge = BaseTypography.bodyLarge.copy(fontFamily = ChakmaTypoFontFamily),
    bodyMedium = BaseTypography.bodyMedium.copy(fontFamily = ChakmaTypoFontFamily),
    bodySmall = BaseTypography.bodySmall.copy(fontFamily = ChakmaTypoFontFamily),
    labelLarge = BaseTypography.labelLarge.copy(fontFamily = ChakmaTypoFontFamily),
    labelMedium = BaseTypography.labelMedium.copy(fontFamily = ChakmaTypoFontFamily),
    labelSmall = BaseTypography.labelSmall.copy(fontFamily = ChakmaTypoFontFamily),
)
