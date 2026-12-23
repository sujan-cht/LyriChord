package app.lyirichord.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import app.lyirichord.core.designsystem.theme.LyiriChordColors

/**
 * Interactive audio waveform scrubber supporting tap/drag seeking and optional
 * amber A-B loop range visualization.
 */
@Composable
fun WaveformScrubber(
    peaks: List<Float>,
    progressFraction: Float,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
    abLoopStartFraction: Float? = null,
    abLoopEndFraction: Float? = null,
) {
    val safePeaks = if (peaks.isEmpty()) {
        List(48) { idx -> 0.25f + 0.6f * kotlin.math.abs(kotlin.math.sin(idx * 0.45f)) }
    } else {
        peaks
    }
    val clampedProgress = progressFraction.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .pointerInput(onSeekFraction) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekFraction(frac)
                }
            }
            .pointerInput(onSeekFraction) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekFraction(frac)
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val count = safePeaks.size
        val step = w / count.toFloat()
        val barW = (step * 0.58f).coerceAtLeast(2.5f)

        // Optional A-B loop highlight window
        if (abLoopStartFraction != null && abLoopEndFraction != null && abLoopEndFraction > abLoopStartFraction) {
            val startX = abLoopStartFraction.coerceIn(0f, 1f) * w
            val endX = abLoopEndFraction.coerceIn(0f, 1f) * w
            drawRoundRect(
                color = LyiriChordColors.WarmAmber.copy(alpha = 0.14f),
                topLeft = Offset(startX, 0f),
                size = Size(endX - startX, h),
                cornerRadius = CornerRadius(6f, 6f),
            )
            drawLine(
                color = LyiriChordColors.WarmAmber,
                start = Offset(startX, 0f),
                end = Offset(startX, h),
                strokeWidth = 2.5f,
            )
            drawLine(
                color = LyiriChordColors.WarmAmber,
                start = Offset(endX, 0f),
                end = Offset(endX, h),
                strokeWidth = 2.5f,
            )
        }

        safePeaks.forEachIndexed { idx, amp ->
            val frac = idx / count.toFloat()
            val x = idx * step + (step - barW) / 2f
            val barH = (h * amp.coerceIn(0.12f, 1f)).coerceAtLeast(6f)
            val top = (h - barH) / 2f
            val inLoop = abLoopStartFraction != null && abLoopEndFraction != null &&
                frac in abLoopStartFraction..abLoopEndFraction
            val barColor = when {
                frac <= clampedProgress -> LyiriChordColors.Emerald
                inLoop -> LyiriChordColors.WarmAmber.copy(alpha = 0.65f)
                else -> LyiriChordColors.MutedCharcoalTeal
            }
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, top),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }

        // Playhead indicator
        val playheadX = clampedProgress * w
        drawCircle(
            color = LyiriChordColors.Emerald,
            radius = 7f,
            center = Offset(playheadX, h / 2f),
        )
    }
}
