package app.lyirichord

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.SeekBar
import android.widget.TextView
import org.json.JSONObject

data class Track(
    val id: String,
    val title: String,
    val titleNative: String,
    val artist: String,
    val assetPath: String?,
    val remoteUrl: String?,
    val durationLabel: String,
    val key: String,
    val bpm: Int,
    val isOffline: Boolean,
)

class MainActivity : Activity() {

    private val bgObsidian = Color.parseColor("#0D1211")
    private val cardSlate = Color.parseColor("#161E1D")
    private val surfaceTeal = Color.parseColor("#1E2927")
    private val emerald = Color.parseColor("#34D399")
    private val deepTeal = Color.parseColor("#0F4C4C")
    private val amber = Color.parseColor("#F59E0B")
    private val textPrimary = Color.parseColor("#F1F5F9")
    private val textMuted = Color.parseColor("#94A3B8")

    private lateinit var chakmaFont: Typeface
    private val allTracks = mutableListOf<Track>()
    private val filteredTracks = mutableListOf<Track>()

    private var currentTab = 0 // 0=Songs, 1=Player, 2=Chords & Metronome
    private var currentIndex = 0
    private var transpose = 0
    private var capo = 0

    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var isPrepared = false

    private var metroRunning = false
    private var metroBpm = 108
    private var metroBeat = 1
    private var toneGen: ToneGenerator? = null

    private lateinit var contentHost: FrameLayout
    private lateinit var tabSongs: TextView
    private lateinit var tabPlayer: TextView
    private lateinit var tabTools: TextView

    // Player view refs
    private var playerTitleView: TextView? = null
    private var playerNativeView: TextView? = null
    private var playerMetaView: TextView? = null
    private var playerSeek: SeekBar? = null
    private var playerTimeView: TextView? = null
    private var playPauseBtn: Button? = null
    private var chordStripView: TextView? = null

    private val ticker = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            if (mp != null && isPrepared) {
                try {
                    val pos = mp.currentPosition
                    val dur = mp.duration.coerceAtLeast(1)
                    playerSeek?.max = dur
                    playerSeek?.progress = pos
                    playerTimeView?.text = "${fmtMs(pos)} / ${fmtMs(dur)}"
                } catch (_: Exception) {}
            }
            handler.postDelayed(this, 350L)
        }
    }

    private val metroRunnable = object : Runnable {
        override fun run() {
            if (!metroRunning) return
            val tone = if (metroBeat == 1) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_BEEP
            toneGen?.startTone(tone, 45)
            metroBeat = (metroBeat % 4) + 1
            handler.postDelayed(this, (60000L / metroBpm.coerceIn(40, 240)))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        chakmaFont = try {
            Typeface.createFromAsset(assets, "fonts/ChakmaTypo-Unicode.ttf")
        } catch (_: Exception) {
            Typeface.DEFAULT
        }
        toneGen = try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 80)
        } catch (_: Exception) {
            null
        }

        loadTracks()
        filteredTracks.addAll(allTracks)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgObsidian)
        }

        // Top Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(cardSlate)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        topBar.addView(styledText("LyiriChord", 20f, emerald, true))
        topBar.addView(styledText("  ·  ChakmaTypo", 12f, textMuted, false))
        val badge = styledText("  202 Songs  ", 11f, amber, true).apply {
            background = roundBg(Color.parseColor("#3B2B0A"), 12f)
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        val spacer = View(this)
        topBar.addView(spacer, LinearLayout.LayoutParams(0, 1, 1f))
        topBar.addView(badge)
        root.addView(topBar)

        // Content host
        contentHost = FrameLayout(this)
        root.addView(contentHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Bottom Tabs
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(cardSlate)
            setPadding(dp(8), dp(8), dp(8), dp(10))
        }
        tabSongs = makeTab("Songs") { showTab(0) }
        tabPlayer = makeTab("Player") { showTab(1) }
        tabTools = makeTab("Chords & Tools") { showTab(2) }
        nav.addView(tabSongs, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        nav.addView(tabPlayer, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        nav.addView(tabTools, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(nav)

        setContentView(root)
        showTab(0)
        handler.post(ticker)
    }

    private fun loadTracks() {
        val builtins = listOf(
            Track("cxo_01", "Ma Koch Pana", "𑄟 𑄇𑄬𑅅𑄌𑄴𑄛𑄚𑄳𑄦 𑄥𑄚𑄴 𑄥𑄧𑄁𑄥𑄢𑄧𑄖𑄴 𑄇𑄨𑄌𑄴𑄍𑄪 𑄚𑄬𑄭", "ChakmaXo Built-in", "music/track_01.ogg", null, "3:22", "Am", 98, true),
            Track("cxo_02", "Champak Nogorottun Ekkan Sambat", "𑄌𑄧𑄟𑄴𑄛𑄧𑄇𑄴 𑄚𑄧𑄉𑄧𑄢𑄧𑄖𑄴𑄗𑄪𑄚𑄴 𑄃𑄬𑄇𑄴𑅅𑄚𑄴 𑄥𑄟𑄴𑄝𑄖𑄴", "ChakmaXo Built-in", "music/track_02.ogg", null, "4:43", "G", 104, true),
            Track("cxo_03", "Monot Mor Leha Ahe Khil Chadigang", "𑄟𑄧𑄚𑅅𑄚𑄧𑄖𑄴 𑄟𑄧𑄢𑄴 𑄣𑄬𑄊 𑄃𑄊𑄬 𑄈𑄨𑄣𑄴 𑄌𑄘𑄨𑄉𑄋𑄴", "ChakmaXo Built-in", "music/track_03.ogg", null, "3:51", "C", 96, true),
            Track("cxo_04", "Jimit Jimit Junhi Jole", "𑄏𑄨𑄟𑄨𑄖𑄴 𑄏𑄨𑄟𑄨𑄖𑄴 𑄎𑄪𑄚𑄳𑄦𑄨 𑄎𑄧𑄣𑄬", "ChakmaXo Built-in", "music/track_04.ogg", null, "4:11", "Am", 108, true),
            Track("cxo_05", "Atte Elo Ek Raja", "𑄃𑄬𑄖𑄴𑄗𑄬 𑄃𑄬𑄣𑄧 𑄃𑄬𑄇𑄴 𑄢𑄎", "ChakmaXo Built-in", "music/track_05.ogg", null, "4:36", "Em", 102, true),
            Track("cxo_06", "Yei Bheilok Ek Somore Yei", "𑄡𑄬𑄬𑄭 𑄞𑄬𑄬𑄭𑄣𑄧𑄇𑄴 𑄃𑄬𑄇𑄴 𑄥𑄧𑄟𑄢𑄬 𑄡𑄬𑄬𑄭", "ChakmaXo Built-in", "music/track_06.ogg", null, "4:14", "G", 94, true),
            Track("cxo_07", "Kelle Adikke Sobonot Dekhyong", "𑄇𑄬𑄬𑄣𑄳𑄠𑄬 𑄃𑄘𑄨𑄇𑄳𑄠𑄬𑄬 𑄥𑄧𑄝𑄧𑄚𑄧𑄖𑄴 𑄘𑄬𑄈𑄳𑄠𑄧𑄁", "ChakmaXo Built-in", "music/track_07.ogg", null, "5:54", "D", 92, true),
            Track("cxo_08", "Goi Goi Mui Yanghor Ee Potonodi", "𑄉𑄭 𑄉𑄭 𑄟𑄪𑄭 𑄡𑄋𑄳𑄦𑄧𑄢𑄴 𑄃𑄬𑄬 𑄛𑄧𑄖𑄴𑅅𑄚𑄧𑄘𑄨", "ChakmaXo Built-in", "music/track_08.ogg", null, "4:56", "Am", 100, true),
            Track("cxo_09", "Gengkhuli Belabo Lo Lo Lo Tuli", "𑄉𑄬𑄬𑄁𑄈𑄪𑄣𑄨 𑄝𑄬𑄣𑄝𑄮 𑄣𑄧 𑄣𑄧 𑄣𑄧 𑄖𑄪𑄣𑄩", "ChakmaXo Built-in", "music/track_09.ogg", null, "4:07", "C", 110, true),
            Track("cxo_10", "Ee Jagar Madi Chigen Danghor Chhorachhori", "𑄃𑄬𑄬 𑄎𑄉𑄢𑄴 𑄟𑄘𑄨 𑄌𑄨𑄉𑄬𑅅𑄚𑄴 𑄘𑄋𑄳𑄦𑄧𑄢𑄴 𑄍𑄧𑄢𑄍𑄧𑄢𑄨", "ChakmaXo Built-in", "music/track_10.ogg", null, "4:37", "G", 106, true),
            Track("cxo_11", "Purono Dinor Purono Kodha", "𑄛𑄪𑄢𑄬𑅅𑄚𑄬𑅅 𑄘𑄨𑄚𑄮𑄢𑄴 𑄛𑄪𑄢𑄬𑅅𑄚𑄧 𑄇𑄧𑄙", "ChakmaXo Built-in", "music/track_11.ogg", null, "5:07", "Em", 96, true),
            Track("cxo_12", "Amha Dechan Murhemurhi", "𑄃𑄟𑄳𑄦 𑄘𑄬𑄌𑄴𑅅𑄚𑄴 𑄟𑄪𑄢𑄳𑄦𑄬𑅅𑄟𑄪𑄢𑄳𑄦𑄨", "ChakmaXo Built-in", "music/track_12.ogg", null, "6:02", "Am", 104, true),
        )
        allTracks.addAll(builtins)

        try {
            val raw = assets.open("chakma_music_manifest.json").bufferedReader().use { it.readText() }
            val json = JSONObject(raw)
            val arr = json.getJSONArray("tracks")
            val keys = arrayOf("Am", "G", "C", "Em", "D")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val title = obj.optString("title", "Track ${i + 1}")
                val url = obj.optString("url", "")
                val sizeMb = obj.optLong("size", 0L) / (1024.0 * 1024.0)
                allTracks.add(
                    Track(
                        id = "pack_$i",
                        title = title,
                        titleNative = title,
                        artist = "ChakmaXo Song Pack · %.2f MB".format(sizeMb),
                        assetPath = null,
                        remoteUrl = url,
                        durationLabel = "Stream",
                        key = keys[i % keys.size],
                        bpm = 96 + (i % 4) * 6,
                        isOffline = false,
                    ),
                )
            }
        } catch (_: Exception) {}
    }

    private fun showTab(idx: Int) {
        currentTab = idx
        updateTabStyle(tabSongs, idx == 0)
        updateTabStyle(tabPlayer, idx == 1)
        updateTabStyle(tabTools, idx == 2)
        contentHost.removeAllViews()
        when (idx) {
            0 -> contentHost.addView(buildSongsView())
            1 -> contentHost.addView(buildPlayerView())
            else -> contentHost.addView(buildToolsView())
        }
    }

    private fun buildSongsView(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(4))
        }
        val search = EditText(this).apply {
            hint = "Search 202 ChakmaXo songs..."
            setHintTextColor(textMuted)
            setTextColor(textPrimary)
            typeface = chakmaFont
            background = roundBg(surfaceTeal, 20f)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            isSingleLine = true
        }
        box.addView(search)

        val list = ListView(this).apply {
            dividerHeight = dp(6)
            setPadding(0, dp(10), 0, 0)
        }
        val adapter = SongAdapter(this)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, pos, _ ->
            val t = filteredTracks[pos]
            val idx = allTracks.indexOfFirst { it.id == t.id }.coerceAtLeast(0)
            playTrack(idx)
            showTab(1)
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                val q = s?.toString()?.trim()?.lowercase().orEmpty()
                filteredTracks.clear()
                if (q.isEmpty()) {
                    filteredTracks.addAll(allTracks)
                } else {
                    filteredTracks.addAll(allTracks.filter {
                        it.title.lowercase().contains(q) ||
                            it.titleNative.lowercase().contains(q) ||
                            it.artist.lowercase().contains(q)
                    })
                }
                adapter.notifyDataSetChanged()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        box.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return box
    }

    private fun buildPlayerView(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(20), dp(16), dp(16))
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = roundBg(cardSlate, 18f)
            setPadding(dp(18), dp(22), dp(18), dp(22))
        }
        playerNativeView = styledText("", 22f, emerald, true).apply { gravity = Gravity.CENTER }
        playerTitleView = styledText("", 16f, textPrimary, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(4))
        }
        playerMetaView = styledText("", 12f, amber, false).apply { gravity = Gravity.CENTER }
        chordStripView = styledText("", 18f, emerald, true).apply {
            gravity = Gravity.CENTER
            background = roundBg(deepTeal, 12f)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }

        card.addView(playerNativeView)
        card.addView(playerTitleView)
        card.addView(playerMetaView)
        card.addView(SpaceView(this, 16))
        card.addView(chordStripView)
        box.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Transpose & Capo row
        val modRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(8))
        }
        modRow.addView(smallBtn("Key -") { transpose = (transpose - 1).coerceIn(-6, 6); refreshPlayerLabels() })
        modRow.addView(smallBtn("Key +") { transpose = (transpose + 1).coerceIn(-6, 6); refreshPlayerLabels() })
        modRow.addView(smallBtn("Capo -") { capo = (capo - 1).coerceIn(0, 10); refreshPlayerLabels() })
        modRow.addView(smallBtn("Capo +") { capo = (capo + 1).coerceIn(0, 10); refreshPlayerLabels() })
        box.addView(modRow)

        playerSeek = SeekBar(this).apply {
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser && isPrepared) mediaPlayer?.seekTo(p)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        box.addView(playerSeek, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        playerTimeView = styledText("00:00 / 00:00", 12f, textMuted, false).apply {
            gravity = Gravity.END
            setPadding(0, dp(2), 0, dp(14))
        }
        box.addView(playerTimeView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val transport = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        transport.addView(smallBtn("⏮ Prev") {
            val next = (currentIndex - 1 + allTracks.size) % allTracks.size
            playTrack(next)
        })
        playPauseBtn = Button(this).apply {
            text = if (mediaPlayer?.isPlaying == true) "Pause" else "Play"
            setTextColor(bgObsidian)
            typeface = chakmaFont
            background = roundBg(emerald, 24f)
            setPadding(dp(26), dp(12), dp(26), dp(12))
            setOnClickListener { togglePlayPause() }
        }
        transport.addView(playPauseBtn)
        transport.addView(smallBtn("Next ⏭") {
            val next = (currentIndex + 1) % allTracks.size
            playTrack(next)
        })
        box.addView(transport)

        refreshPlayerLabels()
        return box
    }

    private fun buildToolsView(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val chordList = listOf("Am", "C", "G", "F", "Em", "D")
        val fretMap = mapOf(
            "Am" to intArrayOf(-1, 0, 2, 2, 1, 0),
            "C" to intArrayOf(-1, 3, 2, 0, 1, 0),
            "G" to intArrayOf(3, 2, 0, 0, 0, 3),
            "F" to intArrayOf(1, 3, 3, 2, 1, 1),
            "Em" to intArrayOf(0, 2, 2, 0, 0, 0),
            "D" to intArrayOf(-1, -1, 0, 2, 3, 2),
        )
        val board = FretboardView(this, "Am", fretMap["Am"]!!)
        val chordRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(10))
        }
        chordList.forEach { c ->
            chordRow.addView(smallBtn(c) { board.setChord(c, fretMap[c]!!) })
        }
        box.addView(styledText("Interactive Guitar Fretboard", 15f, textPrimary, true))
        box.addView(chordRow)
        box.addView(board, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240)))

        // Metronome card
        val metroCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = roundBg(cardSlate, 16f)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val bpmLabel = styledText("$metroBpm BPM", 24f, emerald, true)
        val slider = SeekBar(this).apply {
            max = 180
            progress = (metroBpm - 40).coerceAtLeast(0)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    metroBpm = 40 + p
                    bpmLabel.text = "$metroBpm BPM"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        val metroBtn = Button(this).apply {
            text = if (metroRunning) "Stop Metronome" else "Start Metronome"
            setTextColor(bgObsidian)
            typeface = chakmaFont
            background = roundBg(emerald, 20f)
            setOnClickListener {
                metroRunning = !metroRunning
                text = if (metroRunning) "Stop Metronome" else "Start Metronome"
                if (metroRunning) {
                    metroBeat = 1
                    handler.post(metroRunnable)
                } else {
                    handler.removeCallbacks(metroRunnable)
                }
            }
        }
        metroCard.addView(styledText("Pro Metronome", 14f, textMuted, false))
        metroCard.addView(bpmLabel)
        metroCard.addView(slider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        metroCard.addView(SpaceView(this, 8))
        metroCard.addView(metroBtn)

        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.topMargin = dp(16)
        box.addView(metroCard, lp)
        return box
    }

    private fun playTrack(index: Int) {
        currentIndex = index.coerceIn(0, (allTracks.size - 1).coerceAtLeast(0))
        val track = allTracks[currentIndex]
        isPrepared = false
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        val mp = MediaPlayer()
        mediaPlayer = mp
        mp.setOnPreparedListener {
            isPrepared = true
            it.start()
            playPauseBtn?.text = "Pause"
        }
        mp.setOnCompletionListener {
            playTrack((currentIndex + 1) % allTracks.size)
        }
        try {
            if (track.assetPath != null) {
                val afd = assets.openFd(track.assetPath)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                mp.prepare()
            } else if (!track.remoteUrl.isNullOrBlank()) {
                mp.setDataSource(track.remoteUrl)
                mp.prepareAsync()
            }
        } catch (_: Exception) {}
        refreshPlayerLabels()
    }

    private fun togglePlayPause() {
        val mp = mediaPlayer
        if (mp == null) {
            playTrack(currentIndex)
            return
        }
        if (mp.isPlaying) {
            mp.pause()
            playPauseBtn?.text = "Play"
        } else {
            mp.start()
            playPauseBtn?.text = "Pause"
        }
    }

    private fun refreshPlayerLabels() {
        val t = allTracks.getOrNull(currentIndex) ?: return
        val shownKey = transposeChord(t.key, transpose - capo)
        playerNativeView?.text = t.titleNative
        playerTitleView?.text = t.title
        playerMetaView?.text = "${t.artist}  ·  ${t.bpm} BPM  ·  Key: $shownKey  ·  Capo: $capo"
        val prog = listOf(shownKey, transposeChord("C", transpose - capo), transposeChord("G", transpose - capo), transposeChord("F", transpose - capo))
        chordStripView?.text = prog.joinToString("    |    ")
        playPauseBtn?.text = if (mediaPlayer?.isPlaying == true) "Pause" else "Play"
    }

    private fun transposeChord(chord: String, semi: Int): String {
        val roots = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
        val isMinor = chord.endsWith("m")
        val base = if (isMinor) chord.dropLast(1) else chord
        val idx = roots.indexOf(base)
        if (idx < 0) return chord
        val next = roots[((idx + semi) % 12 + 12) % 12]
        return if (isMinor) "${next}m" else next
    }

    private fun makeTab(label: String, onClick: () -> Unit): TextView =
        styledText(label, 13f, textMuted, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(10), dp(8), dp(10))
            setOnClickListener { onClick() }
        }

    private fun updateTabStyle(view: TextView, active: Boolean) {
        view.setTextColor(if (active) bgObsidian else textMuted)
        view.background = roundBg(if (active) emerald else Color.TRANSPARENT, 14f)
    }

    private fun smallBtn(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 11f
            setTextColor(textPrimary)
            typeface = chakmaFont
            background = roundBg(surfaceTeal, 12f)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            minWidth = 0
            minimumWidth = 0
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.setMargins(dp(4), 0, dp(4), 0)
            layoutParams = lp
            setOnClickListener { onClick() }
        }

    private fun styledText(text: String, sizeSp: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(color)
            typeface = Typeface.create(chakmaFont, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

    private fun roundBg(color: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp.toInt()).toFloat()
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun fmtMs(ms: Int): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%02d:%02d".format(s / 60, s % 60)
    }

    override fun onDestroy() {
        super.onDestroy()
        metroRunning = false
        handler.removeCallbacksAndMessages(null)
        try { mediaPlayer?.release() } catch (_: Exception) {}
        try { toneGen?.release() } catch (_: Exception) {}
    }

    private inner class SongAdapter(private val ctx: Context) : BaseAdapter() {
        override fun getCount(): Int = filteredTracks.size
        override fun getItem(position: Int): Any = filteredTracks[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val t = filteredTracks[position]
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                background = roundBg(cardSlate, 12f)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            val top = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val titleTv = styledText(t.titleNative, 15f, if (t.isOffline) emerald else textPrimary, true).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            val tag = styledText(if (t.isOffline) "OFFLINE" else "STREAM", 10f, if (t.isOffline) bgObsidian else amber, true).apply {
                background = roundBg(if (t.isOffline) emerald else Color.parseColor("#3B2B0A"), 8f)
                setPadding(dp(6), dp(2), dp(6), dp(2))
            }
            top.addView(titleTv, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            top.addView(tag)
            row.addView(top)
            row.addView(styledText("${t.title}  ·  ${t.artist}  ·  ${t.durationLabel}", 11f, textMuted, false))
            return row
        }
    }

    private class SpaceView(ctx: Context, private val hDp: Int) : View(ctx) {
        override fun onMeasure(wSpec: Int, hSpec: Int) {
            setMeasuredDimension(1, (hDp * resources.displayMetrics.density).toInt())
        }
    }

    private class FretboardView(
        ctx: Context,
        private var chordName: String,
        private var frets: IntArray,
    ) : View(ctx) {
        private val woodPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#3B2418") }
        private val fretPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 3f }
        private val stringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D6CFC2"); strokeWidth = 2.5f }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#34D399") }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0D1211"); textSize = 26f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#34D399"); textSize = 34f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }

        fun setChord(name: String, newFrets: IntArray) {
            chordName = name
            frets = newFrets
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val left = w * 0.14f
            val right = w * 0.86f
            val top = h * 0.22f
            val bottom = h * 0.92f
            val bw = right - left
            val bh = bottom - top

            canvas.drawText(chordName, w / 2f, h * 0.14f, labelPaint)
            canvas.drawRoundRect(RectF(left - 8f, top, right + 8f, bottom), 12f, 12f, woodPaint)

            val fretStep = bh / 5f
            for (f in 0..5) {
                val y = top + f * fretStep
                fretPaint.strokeWidth = if (f == 0) 8f else 3f
                canvas.drawLine(left - 6f, y, right + 6f, y, fretPaint)
            }
            val stringStep = bw / 5f
            for (s in 0..5) {
                val x = left + s * stringStep
                canvas.drawLine(x, top, x, bottom, stringPaint)
                val fret = frets.getOrElse(s) { -1 }
                if (fret > 0 && fret <= 5) {
                    val y = top + (fret - 0.5f) * fretStep
                    canvas.drawCircle(x, y, 22f, dotPaint)
                    canvas.drawText(fret.toString(), x, y + 9f, textPaint)
                }
            }
        }
    }
}
