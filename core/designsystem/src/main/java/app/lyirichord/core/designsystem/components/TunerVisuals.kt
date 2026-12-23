package app.lyirichord.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lyirichord.core.designsystem.theme.LyiriChordColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Curved semicircular `-50` to `+50` cents tuner gauge with spring-animated needle.
 */
@Composable
fun TunerCentsGauge(
    centsOffset: Float,
    isInTune: Boolean,
    hasSignal: Boolean,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val clampedCents = centsOffset.coerceIn(-50f, 50f)
    val animatedCents by animateFloatAsState(
        targetValue = if (hasSignal) clampedCents else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "tuner_needle_cents",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.88f
        val radius = (minOf(w * 0.43f, h * 0.78f)).coerceAtLeast(60f)

        // Outer subtle track arc (-150 deg to -30 deg, i.e., 120-deg sweep centered at -90 deg)
        val startAngle = 200f
        val sweepAngle = 140f

        drawArc(
            color = LyiriChordColors.MutedCharcoalTeal,
            startAngle = startAngle,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 10f, cap = StrokeCap.Round),
        )

        // Center green sweet-spot zone (-5..+5 cents)
        drawArc(
            color = LyiriChordColors.Emerald.copy(alpha = 0.55f),
            startAngle = 263f,
            sweepAngle = 14f,
            useCenter = false,
            topLeft = Offset(cx - radius, cy - radius),
            size = Size(radius * 2f, radius * 2f),
            style = Stroke(width = 12f, cap = StrokeCap.Round),
        )

        // Tick gradations for -50..+50
        for (tick in -50..50 step 5) {
            val angleDeg = 270f + (tick / 50f) * 70f
            val angleRad = angleDeg * (PI / 180.0)
            val isMajor = tick % 10 == 0
            val innerR = radius - if (isMajor) 22f else 13f
            val outerR = radius + 2f
            val tickColor = when {
                abs(tick) <= 5 -> LyiriChordColors.Emerald
                abs(tick) <= 20 -> LyiriChordColors.WarmAmber
                else -> LyiriChordColors.CoralRed.copy(alpha = 0.85f)
            }
            drawLine(
                color = tickColor,
                start = Offset(
                    x = cx + (cos(angleRad) * innerR).toFloat(),
                    y = cy + (sin(angleRad) * innerR).toFloat(),
                ),
                end = Offset(
                    x = cx + (cos(angleRad) * outerR).toFloat(),
                    y = cy + (sin(angleRad) * outerR).toFloat(),
                ),
                strokeWidth = if (isMajor) 3f else 1.5f,
                cap = StrokeCap.Round,
            )

            if (tick % 20 == 0 || tick == -50 || tick == 50) {
                val label = if (tick > 0) "+$tick" else tick.toString()
                val labelR = radius + 24f
                val measured = textMeasurer.measure(
                    text = label,
                    style = TextStyle(
                        color = LyiriChordColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        x = cx + (cos(angleRad) * labelR).toFloat() - measured.size.width / 2f,
                        y = cy + (sin(angleRad) * labelR).toFloat() - measured.size.height / 2f,
                    ),
                )
            }
        }

        // Flat (b) and Sharp (#) corner markers
        val flatText = textMeasurer.measure(
            text = "♭",
            style = TextStyle(color = LyiriChordColors.TextSecondary, fontSize = 18.sp, fontWeight = FontWeight.Bold),
        )
        drawText(flatText, topLeft = Offset(cx - radius - 8f, cy - 28f))

        val sharpText = textMeasurer.measure(
            text = "#",
            style = TextStyle(color = LyiriChordColors.TextSecondary, fontSize = 16.sp, fontWeight = FontWeight.Bold),
        )
        drawText(sharpText, topLeft = Offset(cx + radius - 6f, cy - 28f))

        // Needle
        val needleAngleDeg = 270f + (animatedCents / 50f) * 70f
        val needleRad = needleAngleDeg * (PI / 180.0)
        val needleColor = when {
            !hasSignal -> LyiriChordColors.TextSecondary.copy(alpha = 0.5f)
            isInTune -> LyiriChordColors.Emerald
            abs(animatedCents) <= 15f -> LyiriChordColors.WarmAmber
            else -> LyiriChordColors.CoralRed
        }
        val tip = Offset(
            x = cx + (cos(needleRad) * (radius - 10f)).toFloat(),
            y = cy + (sin(needleRad) * (radius - 10f)).toFloat(),
        )
        // Glow behind needle
        drawLine(
            color = needleColor.copy(alpha = 0.3f),
            start = Offset(cx, cy),
            end = tip,
            strokeWidth = 10f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = needleColor,
            start = Offset(cx, cy),
            end = tip,
            strokeWidth = 4f,
            cap = StrokeCap.Round,
        )
        drawCircle(color = needleColor, radius = 8f, center = Offset(cx, cy))
    }
}

/**
 * Lifelike 3D-textured wooden guitar headstock with metallic tuning pegs and
 * vibrating glowing strings.
 */
@Composable
fun GuitarHeadstock(
    activeStringIndex: Int?,
    isInTune: Boolean,
    stringCount: Int = 6,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "headstock_vib")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(95, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "headstock_phase",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f

        val headW = w * 0.58f
        val neckW = w * 0.38f
        val headLeft = cx - headW / 2f
        val headRight = cx + headW / 2f
        val neckLeft = cx - neckW / 2f
        val neckRight = cx + neckW / 2f
        val headBottom = h * 0.78f

        // Wooden headstock silhouette
        val path = Path().apply {
            moveTo(headLeft + 14f, h * 0.06f)
            quadraticTo(cx, 0f, headRight - 14f, h * 0.06f)
            lineTo(headRight, headBottom * 0.85f)
            lineTo(neckRight, headBottom)
            lineTo(neckRight, h)
            lineTo(neckLeft, h)
            lineTo(neckLeft, headBottom)
            lineTo(headLeft, headBottom * 0.85f)
            close()
        }

        drawPath(
            path = path,
            brush = Brush.horizontalGradient(
                listOf(
                    LyiriChordColors.FretboardWoodDark,
                    LyiriChordColors.FretboardWoodLight,
                    LyiriChordColors.FretboardWoodDark,
                ),
            ),
        )
        drawPath(
            path = path,
            color = Color(0x55C8A97E),
            style = Stroke(width = 2.5f),
        )

        // Bone nut at neck transition
        drawRoundRect(
            color = Color(0xFFE5DEC9),
            topLeft = Offset(neckLeft, headBottom),
            size = Size(neckW, 9f),
            cornerRadius = CornerRadius(3f, 3f),
        )

        // Tuning pegs + strings
        val half = stringCount / 2
        val leftCount = half
        val rightCount = stringCount - leftCount

        for (i in 0 until stringCount) {
            val isLeft = i < leftCount
            val rowIdx = if (isLeft) (leftCount - 1 - i) else (i - leftCount)
            val pegY = h * (0.20f + rowIdx * 0.21f)
            val pegX = if (isLeft) headLeft - 14f else headRight + 14f
            val postX = if (isLeft) headLeft + headW * 0.22f else headRight - headW * 0.22f

            val nutX = neckLeft + ((i + 0.5f) / stringCount.toFloat()) * neckW
            val isActive = activeStringIndex == i
            val stringColor = when {
                isActive && isInTune -> LyiriChordColors.Emerald
                isActive -> LyiriChordColors.WarmAmber
                else -> Color(0xFFD6CFC2)
            }

            // Metallic peg shaft & knob
            drawLine(
                color = Color(0xFF9CA3AF),
                start = Offset(pegX, pegY),
                end = Offset(postX, pegY),
                strokeWidth = 6f,
            )
            drawRoundRect(
                color = if (isActive) stringColor else Color(0xFFE5E7EB),
                topLeft = Offset(pegX - 10f, pegY - 12f),
                size = Size(20f, 24f),
                cornerRadius = CornerRadius(6f, 6f),
            )
            // Tuning post on headstock face
            drawCircle(
                color = if (isActive) stringColor else Color(0xFFCBD5E1),
                radius = 9f,
                center = Offset(postX, pegY),
            )

            // String from post to nut and down the neck
            val vibOffset = if (isActive) sin(phase) * 3.5f else 0f
            if (isActive) {
                drawLine(
                    color = stringColor.copy(alpha = 0.35f),
                    start = Offset(postX, pegY),
                    end = Offset(nutX + vibOffset, headBottom),
                    strokeWidth = 8f,
                )
            }
            drawLine(
                color = stringColor,
                start = Offset(postX, pegY),
                end = Offset(nutX + vibOffset, headBottom),
                strokeWidth = (3.4f - i * 0.3f).coerceAtLeast(1.8f),
            )
            drawLine(
                color = stringColor,
                start = Offset(nutX + vibOffset, headBottom),
                end = Offset(nutX, h),
                strokeWidth = (3.4f - i * 0.3f).coerceAtLeast(1.8f),
            )
        }
    }
}

/**
 * Animated circular beat-progress ring for the Pro Metronome with centered TAP TEMPO.
 */
@Composable
fun MetronomeProgressRing(
    bpm: Int,
    tempoLabel: String,
    currentBeat: Int,
    beatsPerBar: Int,
    isPlaying: Boolean,
    onTapTempo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeBeat = (currentBeat - 1).coerceAtLeast(0)
    Box(
        modifier = modifier.size(210.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 12f
            val inset = stroke / 2f + 4f
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val gapDeg = 8f
            val segmentSweep = (360f / beatsPerBar.coerceAtLeast(1)) - gapDeg

            for (b in 0 until beatsPerBar) {
                val startDeg = -90f + b * (segmentSweep + gapDeg) + gapDeg / 2f
                val isCurrent = isPlaying && b == activeBeat
                val color = when {
                    isCurrent && b == 0 -> LyiriChordColors.Emerald
                    isCurrent -> LyiriChordColors.TealAccent
                    else -> LyiriChordColors.MutedCharcoalTeal
                }
                if (isCurrent) {
                    drawArc(
                        color = color.copy(alpha = 0.28f),
                        startAngle = startDeg,
                        sweepAngle = segmentSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke + 10f, cap = StrokeCap.Round),
                    )
                }
                drawArc(
                    color = color,
                    startAngle = startDeg,
                    sweepAngle = segmentSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$bpm",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold,
                color = LyiriChordColors.TextPrimary,
            )
            Text(
                text = "BPM · $tempoLabel",
                style = MaterialTheme.typography.labelMedium,
                color = LyiriChordColors.Emerald,
            )
            Box(
                modifier = Modifier
                    .size(width = 96.dp, height = 36.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(LyiriChordColors.DeepTeal, LyiriChordColors.MutedCharcoalTeal),
                        ),
                    )
                    .clickable(onClick = onTapTempo),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "TAP TEMPO",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = LyiriChordColors.Emerald,
                )
            }
        }
    }
}
