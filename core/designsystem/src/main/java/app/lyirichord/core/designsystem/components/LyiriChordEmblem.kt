package app.lyirichord.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lyirichord.core.designsystem.theme.LyiriChordColors

/**
 * Minimalist emerald waveform/chord-grid brand emblem for the LyiriChord wordmark.
 */
@Composable
fun LyiriChordEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = LyiriChordColors.Emerald,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barHeights = listOf(0.38f, 0.72f, 0.96f, 0.62f, 0.44f)
        val barCount = barHeights.size
        val barWidth = w * 0.11f
        val gap = (w - barCount * barWidth) / (barCount + 1)

        // Subtle fretboard grid lines behind the waveform bars
        val lineColor = tint.copy(alpha = 0.28f)
        for (i in 1..2) {
            val y = h * (i / 3f)
            drawLine(
                color = lineColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.5f,
            )
        }

        barHeights.forEachIndexed { index, ratio ->
            val x = gap + index * (barWidth + gap)
            val barH = h * ratio
            val top = (h - barH) / 2f
            drawRoundRect(
                color = if (index == 2) tint else tint.copy(alpha = 0.85f),
                topLeft = Offset(x, top),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
