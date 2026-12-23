package app.lyirichord.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lyirichord.core.designsystem.theme.LyiriChordColors
import kotlin.math.sin

/**
 * Finger-to-color mapping matching the spec:
 * 1 = Index (Blue), 2 = Middle (Green), 3 = Ring (Orange), 4 = Pinky (Yellow).
 */
fun fingerColor(finger: Int): Color = when (finger) {
    1 -> LyiriChordColors.FingerIndex
    2 -> LyiriChordColors.FingerMiddle
    3 -> LyiriChordColors.FingerRing
    4 -> LyiriChordColors.FingerPinky
    else -> LyiriChordColors.Emerald
}

/**
 * Pure UI descriptor for rendering any guitar/ukulele chord diagram.
 *
 * @param frets Length 6 (or 4 for ukulele), low-to-high string. `-1` = muted (`X`), `0` = open (`O`), `>0` = fret number.
 * @param fingers Same length as [frets]; `0` = open/muted, `1..4` = finger index.
 */
data class ChordDiagramSpec(
    val name: String,
    val frets: List<Int>,
    val fingers: List<Int>,
    val baseFret: Int = 1,
    val tuningLabels: List<String> = listOf("E", "A", "D", "G", "B", "E"),
)

/**
 * Realistic vertical wooden guitar fretboard Canvas component.
 * Used in Player Diagram Timeline, Chord Tap Popover, and Chord Library.
 */
@Composable
fun GuitarFretboard(
    spec: ChordDiagramSpec,
    modifier: Modifier = Modifier,
    visibleFrets: Int = 5,
    highlightedStringIndex: Int? = null,
    isVibrating: Boolean = false,
    onStringPluck: ((Int) -> Unit)? = null,
) {
    val textMeasurer = rememberTextMeasurer()
    val stringCount = spec.frets.size.coerceAtLeast(4)

    val infiniteTransition = rememberInfiniteTransition(label = "fretboard_vib")
    val vibrationPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 110, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vib_phase",
    )

    Canvas(
        modifier = modifier.pointerInput(spec, onStringPluck) {
            if (onStringPluck != null) {
                detectTapGestures { offset ->
                    val boardLeft = size.width * 0.16f
                    val boardRight = size.width * 0.94f
                    val boardWidth = (boardRight - boardLeft).coerceAtLeast(1f)
                    val relX = ((offset.x - boardLeft) / boardWidth).coerceIn(0f, 1f)
                    val stringIdx = (relX * (stringCount - 1) + 0.5f).toInt()
                        .coerceIn(0, stringCount - 1)
                    onStringPluck(stringIdx)
                }
            }
        },
    ) {
        val w = size.width
        val h = size.height

        val headerHeight = h * 0.14f
        val boardLeft = w * 0.16f
        val boardRight = w * 0.94f
        val boardTop = headerHeight
        val boardBottom = h * 0.96f
        val boardW = boardRight - boardLeft
        val boardH = boardBottom - boardTop
        val fretStep = boardH / visibleFrets
        val stringStep = if (stringCount > 1) boardW / (stringCount - 1) else boardW

        // 1. Wooden fretboard body with rich rosewood gradient & grain lines
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    LyiriChordColors.FretboardWoodDark,
                    LyiriChordColors.FretboardWoodLight,
                    LyiriChordColors.FretboardWoodDark,
                ),
            ),
            topLeft = Offset(boardLeft - 8f, boardTop),
            size = Size(boardW + 16f, boardH),
            cornerRadius = CornerRadius(12f, 12f),
        )

        // Subtle vertical wood-grain streaks
        for (g in 1..7) {
            val gx = boardLeft + (boardW * g / 8f)
            drawLine(
                color = Color(0x22000000),
                start = Offset(gx, boardTop),
                end = Offset(gx, boardBottom),
                strokeWidth = 2f,
            )
        }

        // 2. Bone nut (if baseFret == 1) or fret indicator bar
        if (spec.baseFret == 1) {
            drawRoundRect(
                color = Color(0xFFE5DEC9),
                topLeft = Offset(boardLeft - 8f, boardTop - 4f),
                size = Size(boardW + 16f, 10f),
                cornerRadius = CornerRadius(3f, 3f),
            )
        }

        // 3. Metallic fret wires + inlay dots + left-side fret numbers
        for (f in 0..visibleFrets) {
            val fy = boardTop + f * fretStep
            if (f > 0) {
                drawLine(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF9CA3AF), Color(0xFFE5E7EB), Color(0xFF6B7280)),
                    ),
                    start = Offset(boardLeft - 8f, fy),
                    end = Offset(boardRight + 8f, fy),
                    strokeWidth = 4f,
                )
            }
            if (f < visibleFrets) {
                val fretNum = spec.baseFret + f
                val labelResult = textMeasurer.measure(
                    text = fretNum.toString(),
                    style = TextStyle(
                        color = LyiriChordColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                drawText(
                    textLayoutResult = labelResult,
                    topLeft = Offset(
                        x = boardLeft - labelResult.size.width - 18f,
                        y = fy + fretStep / 2f - labelResult.size.height / 2f,
                    ),
                )

                // Pearl fret inlay dots on 3, 5, 7, 9, 12
                if (fretNum in listOf(3, 5, 7, 9)) {
                    drawCircle(
                        color = Color(0x44E2E8F0),
                        radius = 7f,
                        center = Offset(boardLeft + boardW / 2f, fy + fretStep / 2f),
                    )
                }
            }
        }

        // 4. Strings (heavier wound low strings -> thin plain high strings) + O/X + tuning labels
        for (s in 0 until stringCount) {
            val sx = boardLeft + s * stringStep
            val fret = spec.frets.getOrElse(s) { -1 }
            val isMuted = fret < 0
            val isOpen = fret == 0
            val isGlowing = highlightedStringIndex == s || (!isMuted && isVibrating)
            val thickness = (4.5f - s * 0.45f).coerceAtLeast(1.8f)

            // Tuning header + O/X indicator above nut
            val tuningLabel = spec.tuningLabels.getOrElse(s) { "" }
            val markerText = when {
                isMuted -> "×"
                isOpen -> "○"
                else -> tuningLabel
            }
            val markerColor = when {
                isMuted -> LyiriChordColors.CoralRed
                isOpen -> LyiriChordColors.Emerald
                else -> LyiriChordColors.TextSecondary
            }
            val markerResult = textMeasurer.measure(
                text = markerText,
                style = TextStyle(
                    color = markerColor,
                    fontSize = if (isMuted || isOpen) 14.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            drawText(
                textLayoutResult = markerResult,
                topLeft = Offset(
                    x = sx - markerResult.size.width / 2f,
                    y = (headerHeight - markerResult.size.height) / 2f - 4f,
                ),
            )

            // String path (with vibration sine wave if active)
            if (isGlowing && !isMuted) {
                val amp = if (highlightedStringIndex == s) 4.5f else 2.2f
                val path = Path().apply {
                    moveTo(sx, boardTop)
                    val segments = 24
                    for (seg in 1..segments) {
                        val t = seg / segments.toFloat()
                        val y = boardTop + t * boardH
                        val env = sin(t * Math.PI).toFloat()
                        val dx = sin(vibrationPhase + s * 0.7f) * amp * env
                        lineTo(sx + dx, y)
                    }
                }
                drawPath(
                    path = path,
                    color = LyiriChordColors.Emerald.copy(alpha = 0.35f),
                    style = Stroke(width = thickness + 6f),
                )
                drawPath(
                    path = path,
                    color = LyiriChordColors.Emerald,
                    style = Stroke(width = thickness),
                )
            } else {
                drawLine(
                    color = if (isMuted) Color(0x6694A3B8) else Color(0xFFD6CFC2),
                    start = Offset(sx, boardTop),
                    end = Offset(sx, boardBottom),
                    strokeWidth = thickness,
                )
            }
        }

        // 5. Finger position dots
        for (s in 0 until stringCount) {
            val fret = spec.frets.getOrElse(s) { -1 }
            if (fret <= 0) continue
            val relativeFret = fret - spec.baseFret + 1
            if (relativeFret !in 1..visibleFrets) continue

            val finger = spec.fingers.getOrElse(s) { 1 }.coerceIn(1, 4)
            val cx = boardLeft + s * stringStep
            val cy = boardTop + (relativeFret - 0.5f) * fretStep
            val dotRadius = (fretStep * 0.28f).coerceIn(14f, 24f)
            val color = fingerColor(finger)

            // Outer glow
            drawCircle(
                color = color.copy(alpha = 0.32f),
                radius = dotRadius + 5f,
                center = Offset(cx, cy),
            )
            // Main finger dot
            drawCircle(
                color = color,
                radius = dotRadius,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = dotRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 1.8f),
            )

            val fingerText = textMeasurer.measure(
                text = finger.toString(),
                style = TextStyle(
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            drawText(
                textLayoutResult = fingerText,
                topLeft = Offset(
                    x = cx - fingerText.size.width / 2f,
                    y = cy - fingerText.size.height / 2f,
                ),
            )
        }
    }
}

/**
 * Compact chord diagram chip for the pinned mini strip in Player Chords-over-Lyrics mode.
 */
@Composable
fun MiniChordDiagram(
    spec: ChordDiagramSpec,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(68.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isActive) LyiriChordColors.DeepTeal.copy(alpha = 0.7f)
                else LyiriChordColors.DarkSlatePine,
            )
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) LyiriChordColors.Emerald else LyiriChordColors.BorderSubtle,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = spec.name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (isActive) LyiriChordColors.Emerald else LyiriChordColors.TextPrimary,
            maxLines = 1,
        )
        Canvas(modifier = Modifier.size(width = 48.dp, height = 46.dp)) {
            val w = size.width
            val h = size.height
            val strings = spec.frets.size.coerceAtLeast(4)
            val fretsCount = 4
            val padTop = 9f
            val padX = 5f
            val gridW = w - padX * 2
            val gridH = h - padTop - 3f
            val sStep = gridW / (strings - 1)
            val fStep = gridH / fretsCount

            // Nut
            drawLine(
                color = if (spec.baseFret == 1) Color(0xFFE2E8F0) else Color(0xFF64748B),
                start = Offset(padX, padTop),
                end = Offset(w - padX, padTop),
                strokeWidth = if (spec.baseFret == 1) 3f else 1.5f,
            )

            for (f in 1..fretsCount) {
                val fy = padTop + f * fStep
                drawLine(
                    color = Color(0xFF475569),
                    start = Offset(padX, fy),
                    end = Offset(w - padX, fy),
                    strokeWidth = 1f,
                )
            }
            for (s in 0 until strings) {
                val sx = padX + s * sStep
                drawLine(
                    color = Color(0xFF94A3B8),
                    start = Offset(sx, padTop),
                    end = Offset(sx, padTop + gridH),
                    strokeWidth = 1.2f,
                )
                val fret = spec.frets.getOrElse(s) { -1 }
                if (fret < 0) {
                    drawLine(
                        color = LyiriChordColors.CoralRed,
                        start = Offset(sx - 2.5f, 2f),
                        end = Offset(sx + 2.5f, 7f),
                        strokeWidth = 1.3f,
                    )
                    drawLine(
                        color = LyiriChordColors.CoralRed,
                        start = Offset(sx + 2.5f, 2f),
                        end = Offset(sx - 2.5f, 7f),
                        strokeWidth = 1.3f,
                    )
                } else if (fret == 0) {
                    drawCircle(
                        color = LyiriChordColors.Emerald,
                        radius = 2.6f,
                        center = Offset(sx, 4.5f),
                        style = Stroke(width = 1.2f),
                    )
                } else {
                    val rel = fret - spec.baseFret + 1
                    if (rel in 1..fretsCount) {
                        val cy = padTop + (rel - 0.5f) * fStep
                        val finger = spec.fingers.getOrElse(s) { 1 }
                        drawCircle(
                            color = fingerColor(finger),
                            radius = 3.8f,
                            center = Offset(sx, cy),
                        )
                    }
                }
            }
        }
    }
}
