package app.lyirichord

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

object GuitarScreenHelper {

    fun buildLiveGuitarView(
        ctx: Context,
        palette: ThemePalette,
        font: Typeface,
        initialChord: String,
        onChordChanged: (String) -> Unit,
    ): View {
        LiveGuitarSynth.ensureStarted()
        val dp = { v: Int -> (v * ctx.resources.displayMetrics.density).toInt() }
        val roundBg = { color: Int, r: Float ->
            GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(r.toInt()).toFloat()
            }
        }
        val styled = { txt: String, sz: Float, col: Int, bold: Boolean ->
            TextView(ctx).apply {
                text = txt
                textSize = sz
                setTextColor(col)
                typeface = Typeface.create(font, if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
        }

        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        var selectedChord = initialChord
        val guitarView = LiveGuitarView(ctx, palette).apply {
            activeVoicing = ChordEngine.getVoicings(selectedChord).first()
        }

        val statusTv = styled("Chord: $selectedChord · Swipe soundhole to strum", 13f, palette.accent, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(6))
        }
        guitarView.onStringStruck = { sIdx, freq ->
            val names = arrayOf("E2", "A2", "D3", "G3", "B3", "E4")
            statusTv.text = "Chord: $selectedChord · String ${names.getOrElse(sIdx) { "" }} (%.1f Hz)".format(freq)
        }

        // Chord Preset Strip
        val presets = listOf("Am", "C", "G", "F", "Em", "D", "Dm", "E", "A", "Bm", "G7", "Fmaj7")
        val scroll = HorizontalScrollView(ctx)
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val chipViews = mutableListOf<TextView>()

        fun refreshChips() {
            chipViews.forEachIndexed { idx, tv ->
                val act = presets[idx] == selectedChord
                tv.background = roundBg(if (act) palette.accent else palette.surface, 16f)
                tv.setTextColor(if (act) (if (palette.isDark) palette.bg else Color.WHITE) else palette.textPrimary)
            }
        }

        presets.forEach { ch ->
            val chip = styled(ch, 12.5f, palette.textPrimary, true).apply {
                setPadding(dp(14), dp(7), dp(14), dp(7))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, 0, dp(6), 0)
                }
                setOnClickListener {
                    selectedChord = ch
                    onChordChanged(ch)
                    guitarView.activeVoicing = ChordEngine.getVoicings(ch).first()
                    statusTv.text = "Chord: $ch · Swipe soundhole to strum"
                    refreshChips()
                }
            }
            chipViews.add(chip)
            row.addView(chip)
        }
        refreshChips()
        scroll.addView(row)
        root.addView(scroll)
        root.addView(statusTv)
        root.addView(guitarView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Strum Down / Strum Up buttons
        val btnRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(6))
        }
        val downBtn = styled("↓  Strum Down", 13f, if (palette.isDark) palette.bg else Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = roundBg(palette.accent, 20f)
            setPadding(dp(18), dp(10), dp(18), dp(10))
            setOnClickListener { guitarView.triggerAllStrum(down = true) }
        }
        val upBtn = styled("↑  Strum Up", 13f, palette.accent, true).apply {
            gravity = Gravity.CENTER
            background = roundBg(palette.deepAccent, 20f)
            setPadding(dp(18), dp(10), dp(18), dp(10))
            setOnClickListener { guitarView.triggerAllStrum(down = false) }
        }
        btnRow.addView(downBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(0, 0, dp(6), 0) })
        btnRow.addView(upBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(6), 0, 0, 0) })
        root.addView(btnRow)
        return root
    }

    fun showSongListDialog(
        ctx: Context,
        title: String,
        songs: List<SongTrack>,
        palette: ThemePalette,
        font: Typeface,
        onSongSelected: (SongTrack) -> Unit,
    ) {
        val dp = { v: Int -> (v * ctx.resources.displayMetrics.density).toInt() }
        val scroll = ScrollView(ctx)
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.card)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        var dialog: AlertDialog? = null
        songs.forEach { s ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply { setColor(palette.surface); cornerRadius = dp(10).toFloat() }
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    setMargins(0, 0, 0, dp(8))
                }
                setOnClickListener {
                    dialog?.dismiss()
                    onSongSelected(s)
                }
            }
            row.addView(TextView(ctx).apply {
                text = s.titleNative
                textSize = 14.5f
                setTextColor(palette.accent)
                typeface = Typeface.create(font, Typeface.BOLD)
            })
            row.addView(TextView(ctx).apply {
                text = "${s.title} · ${s.artist} · Key: ${s.key}"
                textSize = 11.5f
                setTextColor(palette.textMuted)
                typeface = font
            })
            col.addView(row)
        }
        scroll.addView(col)
        dialog = AlertDialog.Builder(ctx)
            .setTitle(title)
            .setView(scroll)
            .setNegativeButton("Close", null)
            .create()
        dialog.show()
    }
}
