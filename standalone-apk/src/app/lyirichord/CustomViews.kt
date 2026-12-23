package app.lyirichord

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class ThemePalette(
    val isDark: Boolean,
    val bg: Int,
    val card: Int,
    val surface: Int,
    val accent: Int,
    val deepAccent: Int,
    val amber: Int,
    val amberBg: Int,
    val coralRed: Int,
    val textPrimary: Int,
    val textMuted: Int,
    val border: Int,
) {
    companion object {
        val Dark = ThemePalette(
            isDark = true,
            bg = Color.parseColor("#0D1211"),
            card = Color.parseColor("#161E1D"),
            surface = Color.parseColor("#1E2927"),
            accent = Color.parseColor("#34D399"),
            deepAccent = Color.parseColor("#0F4C4C"),
            amber = Color.parseColor("#F59E0B"),
            amberBg = Color.parseColor("#3B2B0A"),
            coralRed = Color.parseColor("#EF4444"),
            textPrimary = Color.parseColor("#F1F5F9"),
            textMuted = Color.parseColor("#94A3B8"),
            border = Color.parseColor("#263533"),
        )

        val Light = ThemePalette(
            isDark = false,
            bg = Color.parseColor("#F4FBF8"),
            card = Color.parseColor("#FFFFFF"),
            surface = Color.parseColor("#E6F4EE"),
            accent = Color.parseColor("#059669"),
            deepAccent = Color.parseColor("#D1FAE5"),
            amber = Color.parseColor("#D97706"),
            amberBg = Color.parseColor("#FEF3C7"),
            coralRed = Color.parseColor("#DC2626"),
            textPrimary = Color.parseColor("#0F172A"),
            textMuted = Color.parseColor("#475569"),
            border = Color.parseColor("#CBD5E1"),
        )
    }
}

private fun fingerColorInt(finger: Int): Int = when (finger) {
    1 -> Color.parseColor("#3B82F6")
    2 -> Color.parseColor("#22C55E")
    3 -> Color.parseColor("#F97316")
    4 -> Color.parseColor("#EAB308")
    else -> Color.parseColor("#34D399")
}

class WaveformScrubberView(ctx: Context, private val palette: ThemePalette) : View(ctx) {
    var peaks: FloatArray = FloatArray(48) { 0.3f + 0.5f * abs(sin(it * 0.45f)) }
        set(value) { field = value; invalidate() }
    var progress: Float = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    var abEnabled: Boolean = false
        set(value) { field = value; invalidate() }
    var abStart: Float = 0.15f
        set(value) { field = value; invalidate() }
    var abEnd: Float = 0.45f
        set(value) { field = value; invalidate() }
    var onSeek: ((Float) -> Unit)? = null

    private val playedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.accent }
    private val unplayedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.surface }
    private val amberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.amber }
    private val loopBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#26F59E0B") }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
            val frac = (event.x / width.coerceAtLeast(1)).coerceIn(0f, 1f)
            progress = frac
            onSeek?.invoke(frac)
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val arr = if (peaks.isEmpty()) FloatArray(40) { 0.4f } else peaks
        if (abEnabled && abEnd > abStart) {
            val sx = abStart * w
            val ex = abEnd * w
            canvas.drawRoundRect(RectF(sx, 0f, ex, h), 8f, 8f, loopBgPaint)
            amberPaint.strokeWidth = 3f
            canvas.drawLine(sx, 0f, sx, h, amberPaint)
            canvas.drawLine(ex, 0f, ex, h, amberPaint)
        }
        val step = w / arr.size
        val barW = (step * 0.58f).coerceAtLeast(3f)
        arr.forEachIndexed { i, amp ->
            val frac = i / arr.size.toFloat()
            val x = i * step + (step - barW) / 2f
            val bh = (h * amp.coerceIn(0.14f, 1f)).coerceAtLeast(6f)
            val top = (h - bh) / 2f
            val p = when {
                frac <= progress -> playedPaint
                abEnabled && frac in abStart..abEnd -> amberPaint
                else -> unplayedPaint
            }
            canvas.drawRoundRect(RectF(x, top, x + barW, top + bh), barW / 2f, barW / 2f, p)
        }
        canvas.drawCircle(progress * w, h / 2f, 8f, playedPaint)
    }
}

class WoodenFretboardView(ctx: Context, private val palette: ThemePalette) : View(ctx) {
    var voicing: ChordVoicing = ChordVoicing("Am", intArrayOf(-1, 0, 2, 2, 1, 0), intArrayOf(0, 0, 2, 3, 1, 0))
        set(value) { field = value; invalidate() }
    var highlightedString: Int = -1
        set(value) { field = value; invalidate() }
    var onStringPluck: ((Int) -> Unit)? = null

    private val woodPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#22000000"); strokeWidth = 2f }
    private val nutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E5DEC9") }
    private val fretPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 4f }
    private val inlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#44E2E8F0") }
    private val stringPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5534D399"); strokeWidth = 10f }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dotStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = Color.WHITE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; isFakeBoldText = true }
    private val tuning = arrayOf("E", "A", "D", "G", "B", "E")

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            val left = width * 0.16f
            val right = width * 0.92f
            val bw = (right - left).coerceAtLeast(1f)
            val rel = ((event.x - left) / bw).coerceIn(0f, 1f)
            val idx = (rel * 5f + 0.5f).toInt().coerceIn(0, 5)
            onStringPluck?.invoke(idx)
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val left = w * 0.16f
        val right = w * 0.92f
        val top = h * 0.15f
        val bottom = h * 0.95f
        val bw = right - left
        val bh = bottom - top
        val fretStep = bh / 5f
        val strStep = bw / 5f

        woodPaint.shader = LinearGradient(
            left, 0f, right, 0f,
            intArrayOf(Color.parseColor("#2C1B12"), Color.parseColor("#4A2E1E"), Color.parseColor("#2C1B12")),
            null, Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(RectF(left - 10f, top, right + 10f, bottom), 14f, 14f, woodPaint)
        for (g in 1..6) {
            val gx = left + bw * (g / 7f)
            canvas.drawLine(gx, top, gx, bottom, grainPaint)
        }
        if (voicing.baseFret == 1) {
            canvas.drawRoundRect(RectF(left - 10f, top - 4f, right + 10f, top + 7f), 4f, 4f, nutPaint)
        }

        for (f in 0..5) {
            val y = top + f * fretStep
            if (f > 0) canvas.drawLine(left - 8f, y, right + 8f, y, fretPaint)
            if (f < 5) {
                val fretNum = voicing.baseFret + f
                textPaint.color = palette.textMuted
                textPaint.textSize = 26f
                canvas.drawText(fretNum.toString(), left - 28f, y + fretStep * 0.56f, textPaint)
                if (fretNum == 3 || fretNum == 5 || fretNum == 7 || fretNum == 9) {
                    canvas.drawCircle(left + bw / 2f, y + fretStep * 0.5f, 8f, inlayPaint)
                }
            }
        }

        for (s in 0..5) {
            val sx = left + s * strStep
            val fret = voicing.frets.getOrElse(s) { -1 }
            val muted = fret < 0
            val open = fret == 0
            textPaint.textSize = 28f
            textPaint.color = when {
                muted -> palette.coralRed
                open -> palette.accent
                else -> palette.textMuted
            }
            val hdr = when {
                muted -> "×"
                open -> "○"
                else -> tuning[s]
            }
            canvas.drawText(hdr, sx, top - 16f, textPaint)

            stringPaint.strokeWidth = (4.5f - s * 0.45f).coerceAtLeast(2f)
            stringPaint.color = when {
                highlightedString == s -> palette.accent
                muted -> Color.parseColor("#6694A3B8")
                else -> Color.parseColor("#D6CFC2")
            }
            if (highlightedString == s) {
                canvas.drawLine(sx, top, sx, bottom, glowPaint)
            }
            canvas.drawLine(sx, top, sx, bottom, stringPaint)
        }

        for (s in 0..5) {
            val fret = voicing.frets.getOrElse(s) { -1 }
            if (fret <= 0) continue
            val rel = fret - voicing.baseFret + 1
            if (rel !in 1..5) continue
            val finger = voicing.fingers.getOrElse(s) { 1 }.coerceIn(1, 4)
            val cx = left + s * strStep
            val cy = top + (rel - 0.5f) * fretStep
            val r = (fretStep * 0.28f).coerceIn(16f, 26f)
            dotPaint.color = fingerColorInt(finger)
            canvas.drawCircle(cx, cy, r, dotPaint)
            canvas.drawCircle(cx, cy, r, dotStroke)
            textPaint.color = Color.WHITE
            textPaint.textSize = 24f
            canvas.drawText(finger.toString(), cx, cy + 8f, textPaint)
        }
    }
}

class MiniChordView(
    ctx: Context,
    private val voicing: ChordVoicing,
    private val active: Boolean,
    private val palette: ThemePalette,
) : View(ctx) {
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.textMuted; strokeWidth = 2f }
    private val nutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.textPrimary; strokeWidth = 4f }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        textSize = 28f
        color = if (active) palette.accent else palette.textPrimary
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawText(voicing.name, w / 2f, h * 0.24f, titlePaint)
        val padX = w * 0.16f
        val top = h * 0.36f
        val bottom = h * 0.92f
        val gw = w - padX * 2
        val gh = bottom - top
        val sStep = gw / 5f
        val fStep = gh / 4f
        canvas.drawLine(padX, top, w - padX, top, nutPaint)
        for (f in 1..4) {
            val y = top + f * fStep
            canvas.drawLine(padX, y, w - padX, y, linePaint)
        }
        for (s in 0..5) {
            val x = padX + s * sStep
            canvas.drawLine(x, top, x, bottom, linePaint)
            val fret = voicing.frets.getOrElse(s) { -1 }
            if (fret > 0) {
                val rel = fret - voicing.baseFret + 1
                if (rel in 1..4) {
                    dotPaint.color = fingerColorInt(voicing.fingers.getOrElse(s) { 1 })
                    canvas.drawCircle(x, top + (rel - 0.5f) * fStep, 5.5f, dotPaint)
                }
            }
        }
    }
}

class CentsGaugeView(ctx: Context, private val palette: ThemePalette) : View(ctx) {
    var cents: Float = 0f
        set(value) { field = value.coerceIn(-50f, 50f); invalidate() }
    var hasSignal: Boolean = false
        set(value) { field = value; invalidate() }
    var isInTune: Boolean = false
        set(value) { field = value; invalidate() }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 12f; strokeCap = Paint.Cap.ROUND; color = palette.surface }
    private val sweetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 14f; strokeCap = Paint.Cap.ROUND; color = Color.parseColor("#8834D399") }
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 24f; color = palette.textMuted }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h * 0.88f
        val r = minOf(w * 0.42f, h * 0.76f).coerceAtLeast(60f)
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        canvas.drawArc(oval, 200f, 140f, false, trackPaint)
        canvas.drawArc(oval, 263f, 14f, false, sweetPaint)

        for (t in -50..50 step 5) {
            val rad = (270f + (t / 50f) * 70f) * (PI / 180.0)
            val inner = r - if (t % 10 == 0) 22f else 12f
            tickPaint.strokeWidth = if (t % 10 == 0) 3.5f else 1.8f
            tickPaint.color = when {
                abs(t) <= 5 -> palette.accent
                abs(t) <= 20 -> palette.amber
                else -> palette.coralRed
            }
            canvas.drawLine(
                cx + (cos(rad) * inner).toFloat(),
                cy + (sin(rad) * inner).toFloat(),
                cx + (cos(rad) * (r + 2f)).toFloat(),
                cy + (sin(rad) * (r + 2f)).toFloat(),
                tickPaint,
            )
        }

        canvas.drawText("♭", cx - r - 12f, cy - 16f, labelPaint)
        canvas.drawText("#", cx + r + 12f, cy - 16f, labelPaint)

        val deg = 270f + ((if (hasSignal) cents else 0f) / 50f) * 70f
        val nRad = deg * (PI / 180.0)
        val nColor = when {
            !hasSignal -> palette.textMuted
            isInTune -> palette.accent
            abs(cents) <= 15f -> palette.amber
            else -> palette.coralRed
        }
        val tx = cx + (cos(nRad) * (r - 10f)).toFloat()
        val ty = cy + (sin(nRad) * (r - 10f)).toFloat()
        needlePaint.color = nColor
        needlePaint.strokeWidth = 5f
        canvas.drawLine(cx, cy, tx, ty, needlePaint)
        canvas.drawCircle(cx, cy, 9f, needlePaint)
    }
}

class WoodenHeadstockView(ctx: Context) : View(ctx) {
    var activeStringIdx: Int = -1
        set(value) { field = value; invalidate() }
    var isInTune: Boolean = false
        set(value) { field = value; invalidate() }
    var stringCount: Int = 6
        set(value) { field = value; invalidate() }

    private val woodPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pegPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val nutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E5DEC9") }
    private val strPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val headW = w * 0.58f
        val neckW = w * 0.38f
        val hL = cx - headW / 2f
        val hR = cx + headW / 2f
        val nL = cx - neckW / 2f
        val nR = cx + neckW / 2f
        val hBot = h * 0.78f

        woodPaint.shader = LinearGradient(
            hL, 0f, hR, 0f,
            intArrayOf(Color.parseColor("#2C1B12"), Color.parseColor("#4A2E1E"), Color.parseColor("#2C1B12")),
            null, Shader.TileMode.CLAMP,
        )
        val path = Path().apply {
            moveTo(hL + 14f, h * 0.06f)
            quadTo(cx, 0f, hR - 14f, h * 0.06f)
            lineTo(hR, hBot * 0.85f)
            lineTo(nR, hBot)
            lineTo(nR, h)
            lineTo(nL, h)
            lineTo(nL, hBot)
            lineTo(hL, hBot * 0.85f)
            close()
        }
        canvas.drawPath(path, woodPaint)
        canvas.drawRoundRect(RectF(nL, hBot, nR, hBot + 10f), 3f, 3f, nutPaint)

        val half = stringCount / 2
        for (i in 0 until stringCount) {
            val isLeft = i < half
            val row = if (isLeft) (half - 1 - i) else (i - half)
            val pegY = h * (0.20f + row * 0.21f)
            val pegX = if (isLeft) hL - 14f else hR + 14f
            val postX = if (isLeft) hL + headW * 0.22f else hR - headW * 0.22f
            val nutX = nL + ((i + 0.5f) / stringCount) * neckW
            val active = activeStringIdx == i
            val col = when {
                active && isInTune -> Color.parseColor("#34D399")
                active -> Color.parseColor("#F59E0B")
                else -> Color.parseColor("#D6CFC2")
            }
            pegPaint.color = Color.parseColor("#9CA3AF")
            pegPaint.strokeWidth = 6f
            canvas.drawLine(pegX, pegY, postX, pegY, pegPaint)
            pegPaint.color = if (active) col else Color.parseColor("#E5E7EB")
            canvas.drawRoundRect(RectF(pegX - 10f, pegY - 12f, pegX + 10f, pegY + 12f), 6f, 6f, pegPaint)
            canvas.drawCircle(postX, pegY, 9f, pegPaint)
            strPaint.color = col
            strPaint.strokeWidth = (3.4f - i * 0.3f).coerceAtLeast(2f)
            val vib = if (active) sin(System.currentTimeMillis() * 0.06).toFloat() * 4.2f else 0f
            canvas.drawLine(postX, pegY, nutX + vib, hBot, strPaint)
            canvas.drawLine(nutX + vib, hBot, nutX, h, strPaint)
        }
        if (activeStringIdx in 0 until stringCount) {
            postInvalidateOnAnimation()
        }
    }
}

/**
 * Real-time playable acoustic guitar instrument with interactive soundhole strumming,
 * individual string plucking, live vibrating strings, and fretted chord dots.
 */
class LiveGuitarView(ctx: Context, private val palette: ThemePalette) : View(ctx) {
    var activeVoicing: ChordVoicing = ChordEngine.getVoicings("Am").first()
        set(value) {
            field = value
            frets = value.frets.copyOf()
            invalidate()
        }
    var frets: IntArray = intArrayOf(-1, 0, 2, 2, 1, 0)
        private set
    var onStringStruck: ((stringIndex: Int, freqHz: Float) -> Unit)? = null

    private val stringVibration = FloatArray(6)
    private val lastCrossedByPointer = HashMap<Int, Int>()

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val neckPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val soundholePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#080B0A") }
    private val rosetteOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 6f; color = Color.parseColor("#B48356") }
    private val rosetteInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.5f; color = Color.parseColor("#34D399") }
    private val bridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A1810") }
    private val saddlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EDE7D6") }
    private val fretWirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 3.5f }
    private val nutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EDE7D6") }
    private val strPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5534D399"); strokeWidth = 10f }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 24f; isFakeBoldText = true; color = Color.WHITE }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 24f; color = Color.parseColor("#94A3B8") }

    fun triggerAllStrum(down: Boolean = true) {
        val freqs = ChordEngine.frequenciesFor(frets)
        val order = if (down) (0..5) else (5 downTo 0)
        Thread {
            for (s in order) {
                if (freqs[s] > 0f) {
                    post { strikeString(s, freqs[s]) }
                    Thread.sleep(20L)
                }
            }
        }.start()
    }

    private fun strikeString(s: Int, freq: Float) {
        if (s !in 0..5 || freq <= 0f) return
        stringVibration[s] = 1.0f
        LiveGuitarSynth.pluckVoice(s, freq, 0.78f)
        onStringStruck?.invoke(s, freq)
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val w = width.toFloat()
        val h = height.toFloat()
        val neckTop = h * 0.04f
        val neckBottom = h * 0.50f
        val left = w * 0.14f
        val right = w * 0.86f
        val strStep = (right - left) / 5f
        val fretStep = (neckBottom - neckTop) / 5f

        val action = event.actionMasked
        val pIdx = event.actionIndex
        val pointerId = event.getPointerId(pIdx)
        val x = event.getX(pIdx)
        val y = event.getY(pIdx)

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val s = ((x - left) / strStep + 0.5f).toInt().coerceIn(0, 5)
                if (y in neckTop..neckBottom) {
                    // Tap on fretboard fret -> change fret on this string & pluck
                    val fretNum = (((y - neckTop) / fretStep).toInt() + activeVoicing.baseFret).coerceIn(1, 12)
                    frets[s] = if (frets[s] == fretNum) 0 else fretNum
                    val freqs = ChordEngine.frequenciesFor(frets)
                    strikeString(s, freqs[s])
                    invalidate()
                } else {
                    // Pluck string in soundhole/strum zone
                    lastCrossedByPointer[pointerId] = s
                    val freqs = ChordEngine.frequenciesFor(frets)
                    val f = if (freqs[s] > 0f) freqs[s] else ChordEngine.frequenciesFor(intArrayOf(0, 0, 0, 0, 0, 0))[s]
                    strikeString(s, f)
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val pid = event.getPointerId(i)
                    val mx = event.getX(i)
                    val my = event.getY(i)
                    if (my > neckBottom * 0.85f) {
                        val s = ((mx - left) / strStep + 0.5f).toInt().coerceIn(0, 5)
                        val prev = lastCrossedByPointer[pid]
                        if (prev != null && prev != s) {
                            val stepDir = if (s > prev) 1 else -1
                            var cur = prev + stepDir
                            val freqs = ChordEngine.frequenciesFor(frets)
                            val openFreqs = ChordEngine.frequenciesFor(intArrayOf(0, 0, 0, 0, 0, 0))
                            while (true) {
                                val f = if (freqs[cur] > 0f) freqs[cur] else openFreqs[cur]
                                strikeString(cur, f)
                                if (cur == s) break
                                cur += stepDir
                            }
                        }
                        lastCrossedByPointer[pid] = s
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                lastCrossedByPointer.remove(pointerId)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val left = w * 0.14f
        val right = w * 0.86f
        val bw = right - left
        val strStep = bw / 5f

        val neckTop = h * 0.04f
        val neckBottom = h * 0.50f
        val fretStep = (neckBottom - neckTop) / 5f

        // 1. Acoustic Spruce Body (lower half)
        bodyPaint.shader = LinearGradient(
            0f, neckBottom * 0.85f, w, h,
            intArrayOf(Color.parseColor("#8C552B"), Color.parseColor("#B87642"), Color.parseColor("#73421E")),
            null, Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(RectF(w * 0.04f, neckBottom * 0.86f, w * 0.96f, h * 0.98f), 42f, 42f, bodyPaint)

        // 2. Soundhole & Rosette
        val holeCx = w / 2f
        val holeCy = h * 0.69f
        val holeR = minOf(w * 0.23f, h * 0.15f)
        canvas.drawCircle(holeCx, holeCy, holeR + 10f, rosetteOuterPaint)
        canvas.drawCircle(holeCx, holeCy, holeR + 4f, rosetteInnerPaint)
        canvas.drawCircle(holeCx, holeCy, holeR, soundholePaint)

        // 3. Wooden Bridge & Ivory Saddle
        val bridgeY = h * 0.90f
        canvas.drawRoundRect(RectF(left - 24f, bridgeY - 12f, right + 24f, bridgeY + 14f), 8f, 8f, bridgePaint)
        canvas.drawRoundRect(RectF(left - 8f, bridgeY - 5f, right + 8f, bridgeY + 3f), 3f, 3f, saddlePaint)

        // 4. Rosewood Fretboard Neck (upper half)
        neckPaint.shader = LinearGradient(
            left, 0f, right, 0f,
            intArrayOf(Color.parseColor("#2A1910"), Color.parseColor("#472C1D"), Color.parseColor("#2A1910")),
            null, Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(RectF(left - 10f, neckTop, right + 10f, neckBottom), 10f, 10f, neckPaint)
        canvas.drawRoundRect(RectF(left - 10f, neckTop - 4f, right + 10f, neckTop + 7f), 3f, 3f, nutPaint)
        for (f in 1..5) {
            val fy = neckTop + f * fretStep
            canvas.drawLine(left - 8f, fy, right + 8f, fy, fretWirePaint)
        }

        // 5. 6 Vibrating Steel/Bronze Strings
        var anyVibrating = false
        val tNow = System.currentTimeMillis()
        for (s in 0..5) {
            val sx = left + s * strStep
            val amp = stringVibration[s]
            val muted = frets[s] < 0
            strPaint.strokeWidth = (4.8f - s * 0.45f).coerceAtLeast(2f)
            if (amp > 0.02f) {
                anyVibrating = true
                val dx = sin(tNow * 0.075 + s) * 8f * amp
                strPaint.color = palette.accent
                canvas.drawLine(sx, neckTop, sx + dx.toFloat(), holeCy, glowPaint)
                canvas.drawLine(sx, neckTop, sx + dx.toFloat(), holeCy, strPaint)
                canvas.drawLine(sx + dx.toFloat(), holeCy, sx, bridgeY, glowPaint)
                canvas.drawLine(sx + dx.toFloat(), holeCy, sx, bridgeY, strPaint)
                stringVibration[s] = (amp * 0.90f)
            } else {
                stringVibration[s] = 0f
                strPaint.color = when {
                    muted -> Color.parseColor("#5594A3B8")
                    s < 3 -> Color.parseColor("#D4A373") // warm bronze wound bass
                    else -> Color.parseColor("#E2E8F0")  // steel plain treble
                }
                canvas.drawLine(sx, neckTop, sx, bridgeY, strPaint)
            }
        }

        // 6. Finger Dots on Fretboard
        for (s in 0..5) {
            val f = frets[s]
            if (f > 0) {
                val rel = f - activeVoicing.baseFret + 1
                if (rel in 1..5) {
                    val cx = left + s * strStep
                    val cy = neckTop + (rel - 0.5f) * fretStep
                    val finger = activeVoicing.fingers.getOrElse(s) { 1 }.coerceIn(1, 4)
                    dotPaint.color = fingerColorInt(finger)
                    canvas.drawCircle(cx, cy, 18f, dotPaint)
                    canvas.drawText(f.toString(), cx, cy + 8f, txtPaint)
                }
            }
        }

        canvas.drawText("Swipe across soundhole to strum · Tap frets to play", holeCx, h * 0.56f, hintPaint)

        if (anyVibrating) {
            postInvalidateOnAnimation()
        }
    }
}

class MetronomeRingView(ctx: Context, private val palette: ThemePalette) : View(ctx) {
    var currentBeat: Int = 1
        set(value) { field = value; invalidate() }
    var beatsPerBar: Int = 4
        set(value) { field = value; invalidate() }
    var isPlaying: Boolean = false
        set(value) { field = value; invalidate() }

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 14f
        strokeCap = Paint.Cap.ROUND
    }

    override fun onDraw(canvas: Canvas) {
        val inset = 16f
        val oval = RectF(inset, inset, width - inset, height - inset)
        val count = beatsPerBar.coerceAtLeast(1)
        val gap = 8f
        val sweep = (360f / count) - gap
        val active = (currentBeat - 1).coerceAtLeast(0)
        for (b in 0 until count) {
            val start = -90f + b * (sweep + gap) + gap / 2f
            val cur = isPlaying && b == active
            arcPaint.color = when {
                cur && b == 0 -> palette.accent
                cur -> Color.parseColor("#2DD4BF")
                else -> palette.surface
            }
            canvas.drawArc(oval, start, sweep, false, arcPaint)
        }
    }
}

class StrummingPatternView(ctx: Context, private val palette: ThemePalette) : View(ctx) {
    var patternTokens: List<String> = listOf("↓", "-", "↓", "↑", "-", "↑", "↓", "↑")
        set(value) { field = value; invalidate() }
    var activeStep: Int = 0
        set(value) { field = value; invalidate() }

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = 30f; isFakeBoldText = true }

    override fun onDraw(canvas: Canvas) {
        val count = patternTokens.size.coerceAtLeast(1)
        val cellW = width / count.toFloat()
        val h = height.toFloat()
        patternTokens.forEachIndexed { idx, tok ->
            val left = idx * cellW + 4f
            val right = (idx + 1) * cellW - 4f
            val isCur = idx == (activeStep % count)
            boxPaint.color = if (isCur) palette.deepAccent else palette.card
            canvas.drawRoundRect(RectF(left, 4f, right, h - 4f), 10f, 10f, boxPaint)
            txtPaint.color = if (isCur) palette.accent else palette.textMuted
            canvas.drawText(tok, (left + right) / 2f, h * 0.65f, txtPaint)
        }
    }
}

/**
 * Interactive Chordify-style Beat-Grid view.
 * Groups beats into 4-beat bars with color-coded chord tiles, sustain dots,
 * a live moving playhead highlight, and tap-to-seek + chord callback.
 */
class ChordifyGridView(ctx: Context, private val palette: ThemePalette) : View(ctx) {
    data class BeatCell(val chord: String, val isChange: Boolean, val barIndex: Int, val beatInBar: Int)

    var beats: List<BeatCell> = emptyList()
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }
    var activeBeatIndex: Int = 0
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }
    var onBeatTap: ((beatIdx: Int, chord: String, frac: Float) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val rowH = 56f * density
    private val gap = 6f * density
    private val padH = 6f * density
    private val barLabelW = 28f * density

    private val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
    }
    private val chordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 16.5f * density
        isFakeBoldText = true
    }
    private val barTxtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 11f * density
        isFakeBoldText = true
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 18f * density
        isFakeBoldText = true
    }

    private fun chordTint(chord: String): Int {
        val c = chord.trim()
        return when {
            c.startsWith("Am") || c.startsWith("Bm") || c.startsWith("Em") -> Color.parseColor("#3B82F6") // blue
            c.startsWith("Dm") || c.startsWith("Gm") || c.startsWith("C#m") -> Color.parseColor("#A855F7") // purple
            c.startsWith("F") || c.startsWith("E") -> Color.parseColor("#F59E0B") // amber
            c.startsWith("G") || c.startsWith("B") -> Color.parseColor("#22C55E") // green
            c.startsWith("D") || c.startsWith("A") -> Color.parseColor("#EC4899") // pink
            else -> palette.accent // emerald for C
        }
    }

    fun getRowTopForBeat(beatIdx: Int): Int {
        val row = (beatIdx.coerceAtLeast(0)) / 4
        return (row * (rowH + gap)).toInt()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val rows = ((beats.size + 3) / 4).coerceAtLeast(1)
        val h = (rows * (rowH + gap) + gap * 2).toInt()
        setMeasuredDimension(w, h)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && beats.isNotEmpty()) {
            val row = ((event.y - gap) / (rowH + gap)).toInt().coerceAtLeast(0)
            val usableW = (width - padH * 2 - barLabelW).coerceAtLeast(1f)
            val cellW = usableW / 4f
            val col = ((event.x - padH - barLabelW) / cellW).toInt().coerceIn(0, 3)
            val idx = (row * 4 + col).coerceIn(0, beats.lastIndex)
            val frac = idx.toFloat() / beats.size.coerceAtLeast(1).toFloat()
            activeBeatIndex = idx
            onBeatTap?.invoke(idx, beats[idx].chord, frac)
            return true
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        if (beats.isEmpty()) return
        val usableW = (width - padH * 2 - barLabelW).coerceAtLeast(1f)
        val cellW = usableW / 4f
        val rows = (beats.size + 3) / 4
        val activeBar = (activeBeatIndex / 4)

        for (r in 0 until rows) {
            val top = gap + r * (rowH + gap)
            val bottom = top + rowH
            val isActiveRow = r == activeBar

            // Bar number label on left
            barTxtPaint.color = if (isActiveRow) palette.accent else palette.textMuted
            canvas.drawText("${r + 1}", padH + barLabelW * 0.42f, (top + bottom) / 2f + 4f * density, barTxtPaint)

            for (c in 0..3) {
                val idx = r * 4 + c
                if (idx >= beats.size) break
                val cell = beats[idx]
                val left = padH + barLabelW + c * cellW + 2.5f * density
                val right = padH + barLabelW + (c + 1) * cellW - 2.5f * density
                val rect = RectF(left, top, right, bottom)
                val isActiveBeat = idx == activeBeatIndex
                val tint = chordTint(cell.chord)

                tilePaint.color = when {
                    isActiveBeat -> palette.accent
                    isActiveRow -> palette.deepAccent
                    else -> palette.card
                }
                canvas.drawRoundRect(rect, 9f * density, 9f * density, tilePaint)

                // Subtle top accent bar on chord-change beats
                if (cell.isChange && !isActiveBeat) {
                    tilePaint.color = tint
                    canvas.drawRoundRect(RectF(left + 4f * density, top + 2f * density, right - 4f * density, top + 5.5f * density), 3f * density, 3f * density, tilePaint)
                }

                borderPaint.color = when {
                    isActiveBeat -> Color.WHITE
                    isActiveRow -> palette.accent
                    else -> Color.TRANSPARENT
                }
                if (isActiveBeat || isActiveRow) {
                    canvas.drawRoundRect(rect, 9f * density, 9f * density, borderPaint)
                }

                val cx = (left + right) / 2f
                val cy = (top + bottom) / 2f + 5.5f * density
                if (cell.isChange || isActiveBeat) {
                    chordPaint.color = when {
                        isActiveBeat -> Color.parseColor("#0D1211")
                        else -> palette.textPrimary
                    }
                    canvas.drawText(cell.chord, cx, cy, chordPaint)
                } else {
                    dotPaint.color = if (isActiveRow) palette.accent else palette.textMuted
                    canvas.drawText("·", cx, cy, dotPaint)
                }
            }
        }
    }
}
