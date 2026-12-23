package app.lyirichord

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Vibrator
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class MainActivity : Activity() {

    private var palette: ThemePalette = ThemePalette.Dark
    private var isDarkMode: Boolean = true

    private lateinit var store: AppDataStore
    private lateinit var chakmaFont: Typeface
    private lateinit var tunerController: YinTunerController
    private lateinit var autoChordDetector: AutoChordDetector
    private var vibrator: Vibrator? = null

    private var currentTab = 0 // 0=Home, 1=Browse, 2=Tuner&Tools, 3=Library
    private var screenOverlay = 0 // 0=Tabs, 1=Player, 2=Submit
    private var lastBackPressMs = 0L

    private var homeSearch = ""
    private var homeCommunity = "All"
    private var bannerDismissed = false
    private var isBulkDownloading = false
    private var bulkDone = 0
    private var bulkTotal = 0

    private var browseTab = 0
    private var browseSearch = ""
    private var browseCommunity: String? = null
    private var libraryFilter = 0

    private var currentSongIndex = 0
    private var playerViewMode = 0
    private var transposeSemi = 0
    private var capoEnabled = true
    private var capoFret = 0
    private var playbackSpeed = 1.0f
    private var isLooping = false
    private var abLoopEnabled = false
    private var abStartMs = 9_000
    private var abEndMs = 27_000
    private var clickOverlayOn = false
    private var autoScrollEnabled = true
    private var autoChordDetectOn = true
    private var followDetectedChord = false
    private var syncOffsetMs = 0
    private var detectedChordName = "—"
    private var detectedChordConf = 0f
    private var mediaPlayer: MediaPlayer? = null
    private var isMpPrepared = false
    private var lastLyricLineIdx = -1
    private var lastChordIdx = -1

    private var toolsSubTab = 0 // 0=Tuner, 1=Live Guitar, 2=Chords, 3=Metronome
    private var liveGuitarChord = "Am"
    private var chordRoot = "G"
    private var chordQuality = "Major"
    private var chordVoicingIdx = 0
    private var metroRunning = false
    private var metroBpm = 108
    private var metroBeat = 1
    private var metroSigIdx = 0
    private var metroProfileIdx = 0
    private var metroSubIdx = 0
    private var metroVolume = 0.85f
    private var metroAccent = true
    private val tapTimes = ArrayDeque<Long>()

    private val pickedPhotoUris = mutableListOf<String>()
    private var subSongName = ""
    private var subArtist = ""
    private var subAlbum = ""
    private var subLanguage = "Chakma (চাকমা)"
    private var subLyrics = ""

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var rootContainer: FrameLayout
    private lateinit var tabContentHost: FrameLayout
    private lateinit var bottomTabViews: Array<LinearLayout>
    private lateinit var bottomTabIcons: Array<ImageView>
    private lateinit var bottomTabLabels: Array<TextView>

    private var playerScrubber: WaveformScrubberView? = null
    private var playerTimeTv: TextView? = null
    private var playerPlayIcon: ImageView? = null
    private var playerStrumView: StrummingPatternView? = null
    private var playerTimelineHost: LinearLayout? = null
    private var playerTimelineScroll: HorizontalScrollView? = null
    private var playerChordStripScroll: HorizontalScrollView? = null
    private var playerChordStripRow: LinearLayout? = null
    private var playerFretboard: WoodenFretboardView? = null
    private var playerKaraokeTv: TextView? = null
    private var playerLyricsScroll: ScrollView? = null
    private var playerLyricsContainer: LinearLayout? = null
    private var playerChordifyScroll: ScrollView? = null
    private var playerChordifyGrid: ChordifyGridView? = null
    private var playerDetectedPill: TextView? = null
    private var bulkProgressBar: ProgressBar? = null
    private var bulkStatusTv: TextView? = null

    private var tunerGauge: CentsGaugeView? = null
    private var tunerStatusPill: TextView? = null
    private var tunerFreqTv: TextView? = null
    private var tunerCentsTv: TextView? = null
    private var tunerHeadstock: WoodenHeadstockView? = null
    private var lastLockedTune = false

    private var metroRing: MetronomeRingView? = null
    private var metroBeatTv: TextView? = null

    private val playerTicker = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            if (screenOverlay == 1 && mp != null && isMpPrepared) {
                try {
                    val pos = mp.currentPosition
                    val dur = mp.duration.coerceAtLeast(1)
                    if (abLoopEnabled && abEndMs > abStartMs && pos >= abEndMs) mp.seekTo(abStartMs)
                    playerScrubber?.progress = pos.toFloat() / dur.toFloat()
                    playerTimeTv?.text = "${fmtMs(pos)} / ${fmtMs(dur)}"
                    val song = currentSong()
                    val effPos = (pos + syncOffsetMs).coerceIn(0, dur)
                    playerStrumView?.activeStep = (effPos / (60000L / song.bpm.coerceAtLeast(40))).toInt()

                    // Scale authored timeline proportionally across actual mp.duration so verses & chords cover the whole song
                    val tlMaxEnd = song.chordTimeline.lastOrNull()?.endMs?.coerceAtLeast(1L) ?: dur.toLong()
                    val tlScaledPos = if (tlMaxEnd > 0L) (effPos.toDouble() / dur.toDouble() * tlMaxEnd).toLong() else effPos.toLong()
                    val chordIdx = song.chordTimeline.indexOfFirst { tlScaledPos in it.startMs..it.endMs }
                        .takeIf { it >= 0 } ?: ((effPos.toLong() * song.chordTimeline.size) / dur.coerceAtLeast(1)).toInt().coerceIn(0, (song.chordTimeline.size - 1).coerceAtLeast(0))
                    if (chordIdx != lastChordIdx && song.chordTimeline.isNotEmpty()) {
                        lastChordIdx = chordIdx
                        val activeChordName = displayChord(song.chordTimeline[chordIdx].chord)
                        if (!followDetectedChord || detectedChordName == "—") {
                            ChordEngine.getVoicings(activeChordName).firstOrNull()?.let { playerFretboard?.voicing = it }
                        }
                        refreshTimelineBlocks(song, chordIdx)
                        if (autoScrollEnabled) {
                            playerTimelineScroll?.post {
                                val targetX = (chordIdx * dp(100) - (playerTimelineScroll?.width ?: 0) / 3).coerceAtLeast(0)
                                playerTimelineScroll?.smoothScrollTo(targetX, 0)
                            }
                            playerChordStripScroll?.post {
                                val uniqueChords = song.chordTimeline.map { displayChord(it.chord) }.distinct()
                                val uIdx = uniqueChords.indexOf(activeChordName).coerceAtLeast(0)
                                val targetX = (uIdx * dp(76) - (playerChordStripScroll?.width ?: 0) / 3).coerceAtLeast(0)
                                playerChordStripScroll?.smoothScrollTo(targetX, 0)
                            }
                        }
                    }

                    val lyMaxEnd = song.lyricLines.lastOrNull()?.endMs?.coerceAtLeast(1L) ?: dur.toLong()
                    val lyScaledPos = if (lyMaxEnd > 0L) (effPos.toDouble() / dur.toDouble() * lyMaxEnd).toLong() else effPos.toLong()
                    val lyricIdx = song.lyricLines.indexOfFirst { lyScaledPos in it.startMs..it.endMs }
                        .takeIf { it >= 0 } ?: ((effPos.toLong() * song.lyricLines.size) / dur.coerceAtLeast(1)).toInt().coerceIn(0, (song.lyricLines.size - 1).coerceAtLeast(0))
                    if (lyricIdx != lastLyricLineIdx && song.lyricLines.isNotEmpty()) {
                        lastLyricLineIdx = lyricIdx
                        playerKaraokeTv?.text = song.lyricLines[lyricIdx].text
                        refreshLyricsHighlight(song, lyricIdx)
                        if (autoScrollEnabled) scrollToActiveLyric(lyricIdx)
                    }

                    // Update Chordify Beat-Grid playhead beat-by-beat
                    playerChordifyGrid?.let { grid ->
                        val totalBeats = grid.beats.size
                        if (totalBeats > 0) {
                            val bIdx = ((effPos.toLong() * totalBeats) / dur.coerceAtLeast(1)).toInt().coerceIn(0, totalBeats - 1)
                            if (bIdx != grid.activeBeatIndex) {
                                grid.activeBeatIndex = bIdx
                                if (autoScrollEnabled) {
                                    playerChordifyScroll?.post {
                                        val rowTop = grid.getRowTopForBeat(bIdx)
                                        val scrollH = playerChordifyScroll?.height ?: 0
                                        playerChordifyScroll?.smoothScrollTo(0, (rowTop - scrollH / 3).coerceAtLeast(0))
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
            handler.postDelayed(this, 100L)
        }
    }

    private fun scrollToActiveLyric(lyricIdx: Int) {
        val scroll = playerLyricsScroll ?: return
        val box = playerLyricsContainer ?: return
        val childIndex = lyricIdx * 2 // card + spacer
        val targetView = box.getChildAt(childIndex) ?: return
        scroll.post {
            val offsetY = (targetView.top - scroll.height / 3).coerceAtLeast(0)
            scroll.smoothScrollTo(0, offsetY)
        }
    }

    private val metroTick = object : Runnable {
        override fun run() {
            if (!metroRunning && !clickOverlayOn) return
            val beats = intArrayOf(4, 3, 6, 2)[metroSigIdx]
            val subs = intArrayOf(1, 2, 3, 4)[metroSubIdx]
            val profiles = arrayOf("Woodblock", "Acoustic Click", "Rimshot", "Digital")
            val isDown = metroBeat == 1 && metroAccent
            AcousticSynth.playMetronomeClick(profiles[metroProfileIdx], isDown, metroVolume)
            if (isDown) hapticTick()
            metroRing?.beatsPerBar = beats
            metroRing?.currentBeat = metroBeat
            metroRing?.isPlaying = true
            metroBeatTv?.text = "Beat $metroBeat / $beats"
            metroBeat = (metroBeat % beats) + 1
            val bpm = if (clickOverlayOn && screenOverlay == 1) (currentSong().bpm * playbackSpeed).toInt().coerceIn(40, 240) else metroBpm
            handler.postDelayed(this, (60_000L / bpm / subs).coerceAtLeast(45L))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("lyirichord_prefs", Context.MODE_PRIVATE)
        isDarkMode = prefs.getBoolean("dark_mode", true)
        palette = if (isDarkMode) ThemePalette.Dark else ThemePalette.Light

        chakmaFont = runCatching { Typeface.createFromAsset(assets, "fonts/ChakmaTypo-Unicode.ttf") }.getOrDefault(Typeface.DEFAULT)
        @Suppress("DEPRECATION")
        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

        store = AppDataStore(this).apply { loadAll() }
        autoChordDetector = AutoChordDetector { chord, conf ->
            handler.post {
                detectedChordName = chord
                detectedChordConf = conf
                val pct = (conf * 100).toInt().coerceIn(0, 99)
                playerDetectedPill?.text = "♪ Live: $chord ($pct%)"
                if (followDetectedChord && screenOverlay == 1 && playerViewMode == 1) {
                    ChordEngine.getVoicings(displayChord(chord)).firstOrNull()?.let { playerFretboard?.voicing = it }
                }
            }
        }
        tunerController = YinTunerController { freq, note, cents, sIdx, hasSig ->
            handler.post {
                val inTune = hasSig && abs(cents) <= 3.5f
                tunerGauge?.hasSignal = hasSig
                tunerGauge?.cents = cents
                tunerGauge?.isInTune = inTune
                tunerHeadstock?.activeStringIdx = if (hasSig || !tunerController.autoMode) sIdx else -1
                tunerHeadstock?.isInTune = inTune
                tunerStatusPill?.apply {
                    text = when {
                        !hasSig -> "Play a string"
                        inTune -> "Perfect!"
                        cents < 0f -> "PULL UP"
                        else -> "TUNE DOWN"
                    }
                    background = roundBg(
                        when {
                            !hasSig -> palette.surface
                            inTune -> palette.accent
                            else -> palette.coralRed
                        },
                        18f,
                    )
                    setTextColor(if (hasSig) Color.WHITE else palette.textMuted)
                }
                val strings = tunerController.preset.strings
                val strLabel = if (strings.isNotEmpty()) "${strings[sIdx.coerceIn(0, strings.lastIndex)]} (String ${strings.size - sIdx})" else note
                tunerFreqTv?.text = if (hasSig) "%.2f Hz · %s".format(freq, strLabel) else "Listening · $strLabel"
                tunerCentsTv?.text = when {
                    !hasSig -> "Tap any string peg for reference tone"
                    inTune -> "In Tune (0 cents)"
                    cents > 0f -> "+${cents.toInt()} cents sharp"
                    else -> "${cents.toInt()} cents flat"
                }
                if (inTune && !lastLockedTune) hapticTick()
                lastLockedTune = inTune
            }
        }

        rootContainer = FrameLayout(this)
        applySystemBars()
        setContentView(rootContainer)
        renderRoot()
        handler.post(playerTicker)
    }

    private fun toggleDarkMode() {
        isDarkMode = !isDarkMode
        palette = if (isDarkMode) ThemePalette.Dark else ThemePalette.Light
        getSharedPreferences("lyirichord_prefs", Context.MODE_PRIVATE).edit().putBoolean("dark_mode", isDarkMode).apply()
        applySystemBars()
        renderRoot()
    }

    @Suppress("DEPRECATION")
    private fun applySystemBars() {
        rootContainer.setBackgroundColor(palette.bg)
        window.statusBarColor = palette.bg
        window.navigationBarColor = palette.card
        val decor = window.decorView
        decor.systemUiVisibility = if (isDarkMode) {
            decor.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        } else {
            decor.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
    }

    private fun renderRoot() {
        rootContainer.removeAllViews()
        rootContainer.setBackgroundColor(palette.bg)
        when (screenOverlay) {
            1 -> { tunerController.stop(); rootContainer.addView(buildPlayerScreen()) }
            2 -> { tunerController.stop(); autoChordDetector.stop(); rootContainer.addView(buildSubmitScreen()) }
            else -> { autoChordDetector.stop(); rootContainer.addView(buildMainTabsShell()) }
        }
    }

    private fun buildMainTabsShell(): View {
        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tabContentHost = FrameLayout(this)
        shell.addView(tabContentHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(palette.card)
            setPadding(dp(4), dp(8), dp(4), dp(10))
        }
        val labels = arrayOf("Home", "Browse", "Tuner & Tools", "Library")
        val icons = intArrayOf(R.drawable.ic_home, R.drawable.ic_search, R.drawable.ic_tuner, R.drawable.ic_library)
        val tabViews = mutableListOf<LinearLayout>()
        val iconViews = mutableListOf<ImageView>()
        val labelViews = mutableListOf<TextView>()

        for (i in 0..3) {
            val iv = vectorIcon(icons[i], 22, palette.textMuted)
            val tv = styledText(labels[i], 10.5f, palette.textMuted, true).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(2), dp(4), dp(2), dp(4))
                addView(iv)
                addView(space(3))
                addView(tv)
                setOnClickListener { selectTab(i) }
            }
            tabViews.add(item); iconViews.add(iv); labelViews.add(tv)
            bar.addView(item, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        bottomTabViews = tabViews.toTypedArray()
        bottomTabIcons = iconViews.toTypedArray()
        bottomTabLabels = labelViews.toTypedArray()
        shell.addView(bar)
        selectTab(currentTab)
        return shell
    }

    private fun selectTab(idx: Int) {
        currentTab = idx
        bottomTabViews.forEachIndexed { i, _ ->
            val act = i == idx
            bottomTabIcons[i].setColorFilter(if (act) palette.accent else palette.textMuted)
            bottomTabLabels[i].setTextColor(if (act) palette.accent else palette.textMuted)
        }
        if (idx != 2 || toolsSubTab != 0) tunerController.stop()
        tabContentHost.removeAllViews()
        when (idx) {
            0 -> tabContentHost.addView(buildHomeTab())
            1 -> tabContentHost.addView(buildBrowseTab())
            2 -> tabContentHost.addView(buildTunerToolsTab())
            else -> tabContentHost.addView(buildLibraryTab())
        }
    }

    // =========================================================================
    // 1. HOME SCREEN
    // =========================================================================
    private fun buildHomeTab(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(20)) }

        // Top App Bar: Custom Logo + LyiriChord + Quick Search + Light/Dark Vector Toggle
        val topBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        topBar.addView(ImageView(this).apply { setImageResource(R.drawable.ic_lyirichord_logo) }, LinearLayout.LayoutParams(dp(34), dp(34)))
        topBar.addView(spaceW(10))
        val brandCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brandCol.addView(styledText("LyiriChord", 19f, palette.textPrimary, true))
        brandCol.addView(styledText("Indigenous Guitar & Chords", 10.5f, palette.accent, false))
        topBar.addView(brandCol)
        topBar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        topBar.addView(iconBtn(R.drawable.ic_search, palette.surface, palette.textPrimary) { selectTab(1) })
        topBar.addView(spaceW(8))
        topBar.addView(iconBtn(if (isDarkMode) R.drawable.ic_theme_sun else R.drawable.ic_theme_moon, palette.surface, palette.accent) {
            toggleDarkMode()
        })
        col.addView(topBar)
        col.addView(space(12))

        // Global Search Bar with Vector Search Icon
        val searchWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(palette.surface, 24f)
            setPadding(dp(14), dp(6), dp(14), dp(6))
        }
        searchWrap.addView(vectorIcon(R.drawable.ic_search, 18, palette.textMuted))
        searchWrap.addView(spaceW(8))
        val searchBox = EditText(this).apply {
            hint = "Search songs, artists, communities..."
            textSize = 13.5f
            setText(homeSearch); setHintTextColor(palette.textMuted); setTextColor(palette.textPrimary)
            typeface = chakmaFont; background = null; isSingleLine = true
        }
        searchWrap.addView(searchBox, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(searchWrap)
        col.addView(space(12))

        // Offline Sync Banner
        val pendingMb = store.pendingDownloadMb()
        if (!bannerDismissed && (pendingMb > 0 || isBulkDownloading)) {
            val banner = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundBg(palette.deepAccent, 16f)
                setPadding(dp(16), dp(14), dp(16), dp(14))
            }
            val bTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            bTop.addView(vectorIcon(R.drawable.ic_download, 24, palette.accent))
            bTop.addView(spaceW(10))
            val bTitles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            bTitles.addView(styledText(if (isBulkDownloading) "Downloading offline songs..." else "Download all songs", 15f, palette.textPrimary, true))
            bulkStatusTv = styledText(
                if (isBulkDownloading) "$bulkDone / $bulkTotal songs cached" else "Download every song once and use offline ($pendingMb MB)",
                12f, palette.textMuted, false,
            )
            bTitles.addView(bulkStatusTv)
            bTop.addView(bTitles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            bTop.addView(vectorIcon(R.drawable.ic_close, 20, palette.textMuted).apply {
                setOnClickListener { bannerDismissed = true; selectTab(0) }
            })
            banner.addView(bTop)
            banner.addView(space(10))
            bulkProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100; progress = if (bulkTotal > 0) (bulkDone * 100 / bulkTotal) else 15
            }
            banner.addView(bulkProgressBar)
            banner.addView(space(10))
            val actRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
            actRow.addView(pillChip("Not now", Color.TRANSPARENT, palette.textMuted) { bannerDismissed = true; selectTab(0) })
            actRow.addView(pillIconChip(R.drawable.ic_download, if (isBulkDownloading) "Downloading..." else "Download All", palette.accent, if (isDarkMode) palette.bg else Color.WHITE) {
                if (!isBulkDownloading) startBulkDownload()
            })
            banner.addView(actRow)
            col.addView(banner)
            col.addView(space(14))
        }

        // 2x2 Category Grid with Vector Icons
        val artistsCount = store.songs.map { it.artist }.distinct().size
        val albumsCount = store.songs.map { it.album }.distinct().size
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(categoryCard(R.drawable.ic_artists, "Artists", "$artistsCount") { browseTab = 0; selectTab(1) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row1.addView(spaceW(10))
        row1.addView(categoryCard(R.drawable.ic_album, "Albums", "$albumsCount") { browseTab = 1; selectTab(1) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(categoryCard(R.drawable.ic_music_note, "Guitar Chords", "96+") { toolsSubTab = 2; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row2.addView(spaceW(10))
        row2.addView(categoryCard(R.drawable.ic_songbook, "Songbooks", "${store.setlists.size}") { browseTab = 3; selectTab(1) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(row1); col.addView(space(10)); col.addView(row2); col.addView(space(12))

        // Patriotic Album Spotlight Card (দেশাত্মবোধক গান)
        val patCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = roundBorderBg(palette.card, 16f, palette.amber)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { openSongInPlayer("piren_snal_madal") }
        }
        patCard.addView(iconBtn(R.drawable.ic_album, palette.amberBg, palette.amber, 40) {
            openSongInPlayer("piren_snal_madal")
        })
        patCard.addView(spaceW(12))
        val pCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pCol.addView(styledText("দেশাত্মবোধক গান · অ্যালবাম", 11f, palette.amber, true))
        pCol.addView(styledText("পীরেন স্নাল — মাদল (Madal Band)", 14.5f, palette.textPrimary, true))
        pCol.addView(styledText("নির্ভুল লিরিক্স ও কর্ড (C · F · G · Am) · Offline", 11f, palette.textMuted, false))
        patCard.addView(pCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        patCard.addView(iconBtn(R.drawable.ic_play, palette.accent, if (isDarkMode) palette.bg else Color.WHITE, 34) {
            openSongInPlayer("piren_snal_madal")
        })
        col.addView(patCard); col.addView(space(10))

        // Chakma Guitar Chords Collection (11 Extracted Songs) Spotlight
        val chordSetCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = roundBorderBg(palette.card, 16f, palette.accent)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener {
                val set = store.setlists.find { it.id == "set_extracted_chords" }
                val grp = set?.songIds?.mapNotNull { id -> store.songs.find { it.id == id } }.orEmpty()
                GuitarScreenHelper.showSongListDialog(this@MainActivity, "Chakma Guitar Chords (11)", grp, palette, chakmaFont) { openSongInPlayer(it.id) }
            }
        }
        chordSetCard.addView(iconBtn(R.drawable.ic_songbook, palette.deepAccent, palette.accent, 40) {
            val set = store.setlists.find { it.id == "set_extracted_chords" }
            val grp = set?.songIds?.mapNotNull { id -> store.songs.find { it.id == id } }.orEmpty()
            GuitarScreenHelper.showSongListDialog(this, "Chakma Guitar Chords (11)", grp, palette, chakmaFont) { openSongInPlayer(it.id) }
        })
        chordSetCard.addView(spaceW(12))
        val csCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        csCol.addView(styledText("NEW · গীটার কর্ড কালেকশন", 10.5f, palette.accent, true))
        csCol.addView(styledText("১১টি চাকমা গানের কর্ড ও পূর্ণাঙ্গ লিরিক্স", 14.5f, palette.textPrimary, true))
        csCol.addView(styledText("৫টি ফুল অডিও + ৬টি প্রিভিউ · Chordify গ্রিড ও অটো ডিটেক্ট", 11f, palette.textMuted, false))
        chordSetCard.addView(csCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        chordSetCard.addView(vectorIcon(R.drawable.ic_chevron_right, 20, palette.accent))
        col.addView(chordSetCard); col.addView(space(12))

        // Quick Play Live Guitar Banner
        val liveGuitarCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = roundBg(palette.deepAccent, 14f); setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { toolsSubTab = 1; selectTab(2) }
        }
        liveGuitarCard.addView(iconBtn(R.drawable.ic_music_note, palette.accent, if (isDarkMode) palette.bg else Color.WHITE, 36) {
            toolsSubTab = 1; selectTab(2)
        })
        liveGuitarCard.addView(spaceW(12))
        val lgCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        lgCol.addView(styledText("Play Live Acoustic Guitar", 14f, palette.textPrimary, true))
        lgCol.addView(styledText("Swipe soundhole to strum · Tap frets in real time", 11.5f, palette.textMuted, false))
        liveGuitarCard.addView(lgCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        liveGuitarCard.addView(vectorIcon(R.drawable.ic_chevron_right, 20, palette.accent))
        col.addView(liveGuitarCard); col.addView(space(14))

        // Indigenous Communities Filter Row
        col.addView(styledText("Indigenous Communities", 14f, palette.textPrimary, true))
        col.addView(space(8))
        val commScroll = HorizontalScrollView(this)
        val commRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("All", "Chakma (চাকমা)", "Marma (মারমা)", "Tripura (ত্রিপুরা)", "Santali", "Garo", "Tanchangya").forEach { c ->
            val act = c == homeCommunity
            commRow.addView(pillChip(c, if (act) palette.accent else palette.surface, if (act) (if (isDarkMode) palette.bg else Color.WHITE) else palette.textPrimary) {
                homeCommunity = c; selectTab(0)
            })
        }
        commScroll.addView(commRow)
        col.addView(commScroll)
        col.addView(space(16))

        val songsHeadingTv = styledText("Recently Played & Featured", 14f, palette.textPrimary, true)
        col.addView(songsHeadingTv)
        col.addView(space(8))

        val listHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun populateHomeSongs(query: String) {
            listHost.removeAllViews()
            val q = query.trim().lowercase()
            val matched = store.songs.filter { s ->
                (homeCommunity == "All" || homeCommunity.startsWith(s.community, true)) &&
                    (q.isEmpty() || s.title.lowercase().contains(q) || s.titleNative.lowercase().contains(q) || s.artist.lowercase().contains(q))
            }
            songsHeadingTv.text = "Recently Played & Featured (${matched.size} Songs)"
            matched.take(40).forEach { s ->
                listHost.addView(songRowCard(s) { openSongInPlayer(s.id) })
                listHost.addView(space(8))
            }
        }
        populateHomeSongs(homeSearch)
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { homeSearch = s?.toString().orEmpty(); populateHomeSongs(homeSearch) }
            override fun afterTextChanged(s: Editable?) {}
        })
        col.addView(listHost)
        col.addView(space(10))

        // Community Contribution Banner with Vector Icons
        val contrib = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = roundBg(palette.card, 14f); setPadding(dp(14), dp(14), dp(14), dp(14))
            setOnClickListener { screenOverlay = 2; renderRoot() }
        }
        contrib.addView(vectorIcon(R.drawable.ic_edit_note, 24, palette.accent))
        contrib.addView(spaceW(12))
        val cText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        cText.addView(styledText("Share lyrics & chords", 14f, palette.textPrimary, true))
        cText.addView(styledText("Send us lyrics for a future update", 12f, palette.textMuted, false))
        contrib.addView(cText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        contrib.addView(vectorIcon(R.drawable.ic_chevron_right, 22, palette.accent))
        col.addView(contrib)

        scroll.addView(col)
        return scroll
    }

    // =========================================================================
    // 2. BROWSE & DISCOVER CATALOG
    // =========================================================================
    private fun buildBrowseTab(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), 0) }
        root.addView(styledText("Browse & Discover Catalog", 18f, palette.textPrimary, true))
        root.addView(space(10))

        val tabsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        arrayOf("Artists", "Albums", "Chords", "Songbooks").forEachIndexed { idx, label ->
            val act = idx == browseTab
            tabsRow.addView(
                styledText(label, 12.5f, if (act) palette.accent else palette.textMuted, act).apply {
                    gravity = Gravity.CENTER; setPadding(dp(6), dp(8), dp(6), dp(8))
                    background = roundBg(if (act) palette.deepAccent else Color.TRANSPARENT, 10f)
                    setOnClickListener { browseTab = idx; selectTab(1) }
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
        }
        root.addView(tabsRow)
        root.addView(space(10))

        val search = EditText(this).apply {
            hint = "Search artists, languages..."
            setText(browseSearch); setHintTextColor(palette.textMuted); setTextColor(palette.textPrimary)
            typeface = chakmaFont; background = roundBg(palette.surface, 12f)
            setPadding(dp(12), dp(9), dp(12), dp(9)); isSingleLine = true
        }
        root.addView(search); root.addView(space(8))

        val chipScroll = HorizontalScrollView(this)
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Chakma", "Marma", "Tripura", "Santali", "Garo", "Tanchangya").forEach { comm ->
            val act = browseCommunity == comm
            chipRow.addView(pillChip(comm, if (act) palette.accent else palette.surface, if (act) (if (isDarkMode) palette.bg else Color.WHITE) else palette.textPrimary) {
                browseCommunity = if (act) null else comm; selectTab(1)
            })
        }
        chipScroll.addView(chipRow); root.addView(chipScroll); root.addView(space(10))

        val scroll = ScrollView(this)
        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun populate(q: String) {
            listCol.removeAllViews()
            val query = q.trim().lowercase()
            val filtered = store.songs.filter { s ->
                (browseCommunity == null || s.community.equals(browseCommunity, true)) &&
                    (query.isEmpty() || s.title.lowercase().contains(query) || s.titleNative.lowercase().contains(query) || s.artist.lowercase().contains(query))
            }
            when (browseTab) {
                0 -> filtered.groupBy { it.artist }.forEach { (artist, grp) ->
                    listCol.addView(simpleCatalogRow(artist, "${grp.size} songs · ${grp.first().community}") {
                        GuitarScreenHelper.showSongListDialog(this, artist, grp, palette, chakmaFont) { openSongInPlayer(it.id) }
                    })
                    listCol.addView(space(8))
                }
                1 -> filtered.groupBy { it.album }.forEach { (album, grp) ->
                    listCol.addView(simpleCatalogRow(album, "${grp.size} tracks · ${grp.first().artist}") {
                        GuitarScreenHelper.showSongListDialog(this, album, grp, palette, chakmaFont) { openSongInPlayer(it.id) }
                    })
                    listCol.addView(space(8))
                }
                2 -> filtered.take(50).forEach { s ->
                    listCol.addView(simpleCatalogRow("${s.title} (${s.key})", "Chords: ${s.chordTimeline.map { it.chord }.distinct().joinToString(" · ")}") { openSongInPlayer(s.id) })
                    listCol.addView(space(8))
                }
                else -> store.setlists.forEach { set ->
                    val setSongs = set.songIds.mapNotNull { id -> store.songs.find { it.id == id } }
                    listCol.addView(simpleCatalogRow(set.name, "${set.songIds.size} songs curated") {
                        GuitarScreenHelper.showSongListDialog(this, set.name, setSongs, palette, chakmaFont) { openSongInPlayer(it.id) }
                    })
                    listCol.addView(space(8))
                }
            }
        }
        populate(browseSearch)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { browseSearch = s?.toString().orEmpty(); populate(browseSearch) }
            override fun afterTextChanged(s: Editable?) {}
        })
        scroll.addView(listCol)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    // =========================================================================
    // 3. TUNER & TOOLS
    // =========================================================================
    private fun buildTunerToolsTab(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), 0) }
        root.addView(styledText("Tuner & Tools", 18f, palette.textPrimary, true)); root.addView(space(8))

        val subRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        arrayOf("Tuner", "Live Guitar", "Chords", "Metronome").forEachIndexed { idx, label ->
            val act = idx == toolsSubTab
            subRow.addView(
                styledText(label, 12f, if (act) palette.accent else palette.textMuted, act).apply {
                    gravity = Gravity.CENTER; maxLines = 1; setPadding(dp(4), dp(8), dp(4), dp(8))
                    background = roundBg(if (act) palette.deepAccent else Color.TRANSPARENT, 10f)
                    setOnClickListener { toolsSubTab = idx; selectTab(2) }
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
        }
        root.addView(subRow); root.addView(space(10))

        val body = FrameLayout(this)
        when (toolsSubTab) {
            0 -> body.addView(buildRealTunerSubTab())
            1 -> body.addView(GuitarScreenHelper.buildLiveGuitarView(this, palette, chakmaFont, liveGuitarChord) { liveGuitarChord = it })
            2 -> body.addView(buildChordLibrarySubTab())
            else -> body.addView(buildMetronomeSubTab())
        }
        root.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    private fun buildRealTunerSubTab(): View {
        val hasMic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasMic) tunerController.start()

        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(4), 0, dp(16)) }

        val ctrlRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        ctrlRow.addView(pillChip(tunerController.preset.label, palette.card, palette.textPrimary) {
            val opts = TunerPresetOption.values()
            AlertDialog.Builder(this).setTitle("Tuning Preset").setItems(opts.map { it.label }.toTypedArray()) { _, w ->
                tunerController.preset = opts[w]; selectTab(2)
            }.show()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        ctrlRow.addView(spaceW(8))
        ctrlRow.addView(pillChip(if (tunerController.autoMode) "AUTO" else "MANUAL", palette.deepAccent, palette.accent) {
            tunerController.autoMode = !tunerController.autoMode; selectTab(2)
        })
        col.addView(ctrlRow)

        if (!hasMic) {
            col.addView(space(10))
            col.addView(pillIconChip(R.drawable.ic_mic, "Enable Microphone for Live YIN Tuner", palette.accent, if (isDarkMode) palette.bg else Color.WHITE) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            })
        }

        tunerGauge = CentsGaugeView(this, palette)
        col.addView(tunerGauge, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(165)))

        tunerStatusPill = styledText("Play a string", 14f, palette.textMuted, true).apply {
            background = roundBg(palette.surface, 18f); setPadding(dp(20), dp(7), dp(20), dp(7))
        }
        tunerFreqTv = styledText("Listening · YIN DSP Engine", 16f, palette.textPrimary, true).apply { setPadding(0, dp(8), 0, dp(2)) }
        val dspTv = styledText("±0.1 Hz accuracy · YIN DSP Engine · Noise Gate: ${if (tunerController.noiseGateOn) "On" else "Off"}", 11f, palette.textMuted, false)
        col.addView(tunerStatusPill); col.addView(tunerFreqTv); col.addView(dspTv); col.addView(space(10))

        val strings = tunerController.preset.strings.ifEmpty { TunerPresetOption.GUITAR_STD.strings }
        val half = strings.size / 2
        val headRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val leftCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        strings.take(half).reversed().forEach { n ->
            val idx = strings.indexOf(n)
            leftCol.addView(pegBtn(n) { tunerController.selectedStringIdx = idx; AcousticSynth.pluck(ChordEngine.noteFreq(n)); tunerHeadstock?.activeStringIdx = idx })
            leftCol.addView(space(12))
        }
        tunerHeadstock = WoodenHeadstockView(this).apply { stringCount = strings.size }
        val rightCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        strings.drop(half).forEach { n ->
            val idx = strings.indexOf(n)
            rightCol.addView(pegBtn(n) { tunerController.selectedStringIdx = idx; AcousticSynth.pluck(ChordEngine.noteFreq(n)); tunerHeadstock?.activeStringIdx = idx })
            rightCol.addView(space(12))
        }
        headRow.addView(leftCol); headRow.addView(tunerHeadstock, LinearLayout.LayoutParams(0, dp(200), 1f)); headRow.addView(rightCol)
        col.addView(headRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(205)))

        tunerCentsTv = styledText("Tap any string button to hear reference tone", 12f, palette.accent, true)
        col.addView(tunerCentsTv)
        scroll.addView(col)
        return scroll
    }

    private fun buildChordLibrarySubTab(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        val rootScroll = HorizontalScrollView(this)
        val rootRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ChordEngine.rootNotes.forEach { r ->
            val act = r == chordRoot
            rootRow.addView(pillChip(r, if (act) palette.accent else palette.surface, if (act) (if (isDarkMode) palette.bg else Color.WHITE) else palette.textPrimary) {
                chordRoot = r; chordVoicingIdx = 0; selectTab(2)
            })
        }
        rootScroll.addView(rootRow); col.addView(rootScroll); col.addView(space(6))

        val qScroll = HorizontalScrollView(this)
        val qRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ChordEngine.qualities.forEach { q ->
            val act = q == chordQuality
            qRow.addView(pillChip(q, if (act) palette.accent else palette.surface, if (act) (if (isDarkMode) palette.bg else Color.WHITE) else palette.textPrimary) {
                chordQuality = q; chordVoicingIdx = 0; selectTab(2)
            })
        }
        qScroll.addView(qRow); col.addView(qScroll); col.addView(space(8))

        val voicings = ChordEngine.getVoicings(chordRoot, chordQuality)
        val safeIdx = chordVoicingIdx.coerceIn(0, voicings.lastIndex)
        val voicing = voicings[safeIdx]

        val carousel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = roundBg(palette.card, 10f); setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        carousel.addView(pillChip("<", palette.surface, palette.accent) { chordVoicingIdx = (safeIdx - 1 + voicings.size) % voicings.size; selectTab(2) })
        carousel.addView(styledText("$chordRoot $chordQuality — Voicing ${safeIdx + 1} of ${voicings.size}", 13f, palette.textPrimary, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        carousel.addView(pillChip(">", palette.surface, palette.accent) { chordVoicingIdx = (safeIdx + 1) % voicings.size; selectTab(2) })
        col.addView(carousel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val board = WoodenFretboardView(this, palette).apply {
            this.voicing = voicing
            onStringPluck = { strIdx ->
                val f = ChordEngine.frequenciesFor(voicing.frets)[strIdx]
                if (f > 0f) { hapticTick(); AcousticSynth.pluck(f); highlightedString = strIdx; handler.postDelayed({ highlightedString = -1 }, 420L) }
            }
        }
        col.addView(board, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        col.addView(
            pillIconChip(R.drawable.ic_volume, "Strum Chord (Audio Sample)", palette.accent, if (isDarkMode) palette.bg else Color.WHITE) {
                hapticTick(); AcousticSynth.strum(voicing)
            }.apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)),
        )
        col.addView(styledText("Tap individual strings to pluck · 1:Index(Blue) 2:Middle(Green) 3:Ring(Orange) 4:Pinky(Yellow)", 10.5f, palette.textMuted, false).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(6), 0, dp(8))
        })
        return col
    }

    private fun buildMetronomeSubTab(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(6), 0, dp(16)) }

        val ringHost = FrameLayout(this)
        metroRing = MetronomeRingView(this, palette).apply {
            beatsPerBar = intArrayOf(4, 3, 6, 2)[metroSigIdx]; currentBeat = metroBeat; isPlaying = metroRunning
        }
        ringHost.addView(metroRing, FrameLayout.LayoutParams(dp(195), dp(195), Gravity.CENTER))
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val bpmTv = styledText("$metroBpm", 34f, palette.textPrimary, true)
        val markingTv = styledText("BPM · ${tempoMarking(metroBpm)}", 12f, palette.accent, true)
        val tapBtn = pillChip("TAP TEMPO", palette.deepAccent, palette.accent) {
            val now = System.currentTimeMillis()
            if (tapTimes.isNotEmpty() && now - tapTimes.last() > 2200L) tapTimes.clear()
            tapTimes.addLast(now)
            while (tapTimes.size > 6) tapTimes.removeFirst()
            if (tapTimes.size >= 2) {
                val avg = tapTimes.zipWithNext { a, b -> b - a }.filter { it > 180L }.average()
                if (avg > 0) { metroBpm = (60_000.0 / avg).toInt().coerceIn(40, 240); bpmTv.text = "$metroBpm"; markingTv.text = "BPM · ${tempoMarking(metroBpm)}" }
            }
        }
        inner.addView(bpmTv); inner.addView(markingTv); inner.addView(space(6)); inner.addView(tapBtn)
        ringHost.addView(inner, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        col.addView(ringHost, LinearLayout.LayoutParams(dp(205), dp(205)))

        metroBeatTv = styledText("Beat $metroBeat / ${intArrayOf(4, 3, 6, 2)[metroSigIdx]}", 15f, palette.textPrimary, true)
        col.addView(metroBeatTv); col.addView(styledText(if (metroAccent) "Accent downbeat" else "Uniform beat", 11f, palette.textMuted, false)); col.addView(space(10))

        val sRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val slider = SeekBar(this).apply {
            max = 200; progress = (metroBpm - 40).coerceIn(0, 200)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { metroBpm = 40 + p; bpmTv.text = "$metroBpm"; markingTv.text = "BPM · ${tempoMarking(metroBpm)}" }
                override fun onStartTrackingTouch(s: SeekBar?) {}; override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        sRow.addView(pillChip("-", palette.card, palette.textPrimary) { metroBpm = (metroBpm - 1).coerceIn(40, 240); slider.progress = metroBpm - 40 })
        sRow.addView(slider, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        sRow.addView(pillChip("+", palette.card, palette.textPrimary) { metroBpm = (metroBpm + 1).coerceIn(40, 240); slider.progress = metroBpm - 40 })
        col.addView(sRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)); col.addView(space(10))

        val sigs = arrayOf("4/4", "3/4", "6/8", "2/4")
        val profs = arrayOf("Woodblock", "Acoustic Click", "Rimshot", "Digital")
        val subs = arrayOf("Quarter", "Eighth", "Triplet", "Sixteenth")
        val g1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        g1.addView(categoryCard(R.drawable.ic_tuner, "Time Signature", sigs[metroSigIdx]) { metroSigIdx = (metroSigIdx + 1) % 4; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        g1.addView(spaceW(10))
        g1.addView(categoryCard(R.drawable.ic_volume, "Sound Profile", profs[metroProfileIdx]) { metroProfileIdx = (metroProfileIdx + 1) % 4; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val g2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        g2.addView(categoryCard(R.drawable.ic_music_note, "Subdivision", subs[metroSubIdx]) { metroSubIdx = (metroSubIdx + 1) % 4; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        g2.addView(spaceW(10))
        g2.addView(categoryCard(R.drawable.ic_check, "Accent", if (metroAccent) "ON (Chime)" else "OFF") { metroAccent = !metroAccent; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(g1); col.addView(space(8)); col.addView(g2); col.addView(space(14))

        val playBtn = pillIconChip(if (metroRunning) R.drawable.ic_pause else R.drawable.ic_play, if (metroRunning) "Pause Metronome" else "Start Metronome", palette.accent, if (isDarkMode) palette.bg else Color.WHITE) {
            metroRunning = !metroRunning
            if (metroRunning) { metroBeat = 1; handler.post(metroTick) } else { handler.removeCallbacks(metroTick); metroRing?.isPlaying = false }
            selectTab(2)
        }
        col.addView(playBtn)
        scroll.addView(col)
        return scroll
    }

    // =========================================================================
    // 4. MY LIBRARY
    // =========================================================================
    private fun buildLibraryTab(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(20)) }
        col.addView(styledText("My Library", 18f, palette.textPrimary, true)); col.addView(space(12))

        val (dlCount, dlMb) = store.downloadedStats()
        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = roundBg(palette.card, 16f); setPadding(dp(16), dp(14), dp(16), dp(14)) }
        card.addView(styledText("Downloaded Songs", 15f, palette.textPrimary, true))
        card.addView(styledText("$dlCount songs · $dlMb MB offline", 12f, palette.textMuted, false)); card.addView(space(8))
        card.addView(pillChip("Manage Storage / Delete All", palette.surface, palette.coralRed) {
            AlertDialog.Builder(this).setTitle("Delete Downloaded Songs?").setMessage("Remove extra downloaded songs? Built-in offline songs remain ready.")
                .setPositiveButton("Delete") { _, _ -> store.deleteAllDownloads(); selectTab(3) }
                .setNegativeButton("Cancel", null).show()
        })
        col.addView(card); col.addView(space(12))

        col.addView(simpleCatalogRow("Favorites & Saved (${store.favoriteCount()})", if (libraryFilter == 1) "Showing Favorites" else "Tap to filter") {
            libraryFilter = if (libraryFilter == 1) 0 else 1; selectTab(3)
        }); col.addView(space(8))
        col.addView(simpleCatalogRow("Offline Downloaded ($dlCount)", if (libraryFilter == 2) "Showing Offline" else "Tap to filter") {
            libraryFilter = if (libraryFilter == 2) 0 else 2; selectTab(3)
        }); col.addView(space(14))

        val setHdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        setHdr.addView(styledText("Custom Setlists (${store.setlists.size})", 14f, palette.textPrimary, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        setHdr.addView(pillChip("+ New", palette.deepAccent, palette.accent) {
            val input = EditText(this).apply { hint = "Setlist name" }
            AlertDialog.Builder(this).setTitle("Create Setlist").setView(input)
                .setPositiveButton("Create") { _, _ -> if (input.text.isNotBlank()) { store.addSetlist(input.text.toString(), listOf("chiga_segen_01", "cxo_01")); selectTab(3) } }
                .setNegativeButton("Cancel", null).show()
        })
        col.addView(setHdr); col.addView(space(8))
        val setScroll = HorizontalScrollView(this)
        val setRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        store.setlists.forEach { set ->
            val setSongs = set.songIds.mapNotNull { id -> store.songs.find { it.id == id } }
            setRow.addView(categoryCard(R.drawable.ic_songbook, set.name, "${set.songIds.size} songs") {
                GuitarScreenHelper.showSongListDialog(this, set.name, setSongs, palette, chakmaFont) { openSongInPlayer(it.id) }
            }.apply { layoutParams = LinearLayout.LayoutParams(dp(160), ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, dp(8), 0) } })
        }
        setScroll.addView(setRow); col.addView(setScroll); col.addView(space(14))

        val listSongs = when (libraryFilter) {
            1 -> store.songs.filter { store.isFavorite(it.id) }
            2 -> store.songs.filter { store.isDownloaded(it) }
            else -> store.recentIds().mapNotNull { id -> store.songs.find { it.id == id } }.ifEmpty { store.songs.take(12) }
        }
        col.addView(styledText("Songs (${listSongs.size})", 14f, palette.textPrimary, true)); col.addView(space(8))
        listSongs.forEach { s -> col.addView(songRowCard(s) { openSongInPlayer(s.id) }); col.addView(space(8)) }
        scroll.addView(col)
        return scroll
    }

    // =========================================================================
    // 5. SYNCHRONIZED PLAY-ALONG PLAYER
    // =========================================================================
    private fun buildPlayerScreen(): View {
        val song = currentSong()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(palette.bg); setPadding(dp(14), dp(12), dp(14), dp(12)) }

        val hdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        hdr.addView(iconBtn(R.drawable.ic_back, palette.card, palette.textPrimary) { screenOverlay = 0; renderRoot() })
        val tCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, dp(6), 0) }
        tCol.addView(styledText("${song.title} (${song.titleNative})", 15f, palette.textPrimary, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        tCol.addView(styledText("${song.artist} · ${song.genre}", 11f, palette.textMuted, false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        hdr.addView(tCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val isFav = store.isFavorite(song.id)
        hdr.addView(iconBtn(if (isFav) R.drawable.ic_favorite else R.drawable.ic_favorite_border, palette.card, if (isFav) palette.accent else palette.textMuted) {
            store.toggleFavorite(song.id); renderRoot()
        })
        hdr.addView(spaceW(6))
        hdr.addView(iconBtn(R.drawable.ic_tuner, palette.deepAccent, palette.accent) { showPracticeToolkitDialog() })
        root.addView(hdr); root.addView(space(8))

        val sub = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val badgeLabel = when {
            song.sourceBadge == "Preview + Lyrics" -> "Preview · Full Lyrics"
            song.sourceBadge == "Full Audio + Chords" -> "Full Audio · Chords"
            store.isDownloaded(song) -> "Hi-Res · Offline"
            else -> "Hi-Res · Stream"
        }
        sub.addView(pillChip(badgeLabel, palette.amberBg, palette.amber) {
            if (song.remoteUrl.isNullOrBlank() && song.assetPath == null) {
                Toast.makeText(this, "অডিও ফাইল নেই — Chord Grid ও ফ্রেটবোর্ড ব্যবহার করুন", Toast.LENGTH_SHORT).show()
            } else if (!store.isDownloaded(song)) {
                Toast.makeText(this, "Downloading ${song.title}...", Toast.LENGTH_SHORT).show()
                Thread {
                    val ok = store.downloadSongBlocking(song)
                    handler.post { Toast.makeText(this, if (ok) "Saved Offline!" else "Download failed", Toast.LENGTH_SHORT).show(); renderRoot() }
                }.start()
            }
        })
        sub.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        if (song.hasRealLyrics && song.lyricLines.isNotEmpty()) {
            sub.addView(pillChip("Lyrics", if (playerViewMode == 0) palette.accent else palette.card, if (playerViewMode == 0) (if (isDarkMode) palette.bg else Color.WHITE) else palette.textMuted) {
                playerViewMode = 0; renderRoot()
            })
        }
        sub.addView(pillChip("Grid", if (playerViewMode == 2) palette.accent else palette.card, if (playerViewMode == 2) (if (isDarkMode) palette.bg else Color.WHITE) else palette.textMuted) {
            playerViewMode = 2; renderRoot()
        })
        sub.addView(pillChip("Board", if (playerViewMode == 1) palette.accent else palette.card, if (playerViewMode == 1) (if (isDarkMode) palette.bg else Color.WHITE) else palette.textMuted) {
            playerViewMode = 1; renderRoot()
        })
        root.addView(sub); root.addView(space(6))

        // Smart Musician Row: Live Audio Chord Detection + Auto-Scroll + Tuning badge
        val smartScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val smartRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val initialDetectTxt = if (detectedChordName != "—") "♪ Live: $detectedChordName (${(detectedChordConf * 100).toInt()}%)" else if (autoChordDetectOn) "♪ Live Detect: Listening" else "♪ Detect OFF"
        playerDetectedPill = pillChip(initialDetectTxt, if (autoChordDetectOn) palette.deepAccent else palette.card, if (autoChordDetectOn) palette.accent else palette.textMuted) {
            if (detectedChordName != "—") {
                showChordPopover(displayChord(detectedChordName))
            } else {
                autoChordDetectOn = !autoChordDetectOn
                if (autoChordDetectOn) startChordDetectorForCurrentPlayer() else autoChordDetector.stop()
                renderRoot()
            }
        }
        smartRow.addView(playerDetectedPill)
        smartRow.addView(pillChip(if (autoScrollEnabled) "Auto-Scroll ON" else "Auto-Scroll OFF", if (autoScrollEnabled) palette.deepAccent else palette.card, if (autoScrollEnabled) palette.accent else palette.textMuted) {
            autoScrollEnabled = !autoScrollEnabled; renderRoot()
        })
        if (playerViewMode == 1) {
            smartRow.addView(pillChip(if (followDetectedChord) "Follow Audio ON" else "Follow Sheet", if (followDetectedChord) palette.amberBg else palette.card, if (followDetectedChord) palette.amber else palette.textMuted) {
                followDetectedChord = !followDetectedChord; renderRoot()
            })
        }
        if (song.tuning != "E A D G B E") {
            smartRow.addView(pillChip("Tuning: ${song.tuning}", palette.amberBg, palette.amber) {
                Toast.makeText(this, "Recommended tuning: ${song.tuning}", Toast.LENGTH_SHORT).show()
            })
        }
        smartScroll.addView(smartRow)
        root.addView(smartScroll); root.addView(space(6))

        playerStrumView = StrummingPatternView(this, palette).apply {
            patternTokens = song.strummingPattern.split(" ").filter { it.isNotBlank() }.map { when (it) { "D" -> "↓"; "U" -> "↑"; else -> "·" } }
        }
        root.addView(playerStrumView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34))); root.addView(space(8))

        if (playerViewMode == 0 && song.hasRealLyrics && song.lyricLines.isNotEmpty()) {
            playerChordStripScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            playerChordStripRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            song.chordTimeline.map { displayChord(it.chord) }.distinct().forEach { ch ->
                ChordEngine.getVoicings(ch).firstOrNull()?.let { v ->
                    playerChordStripRow?.addView(
                        MiniChordView(this, v, ch == displayChord(song.key), palette).apply {
                            background = roundBg(palette.card, 10f); setOnClickListener { showChordPopover(ch) }
                        },
                        LinearLayout.LayoutParams(dp(68), dp(74)).apply { setMargins(0, 0, dp(8), 0) },
                    )
                }
            }
            playerChordStripScroll?.addView(playerChordStripRow); root.addView(playerChordStripScroll); root.addView(space(6))
            val effKey = ChordEngine.transpose(song.key, transposeSemi)
            val offSec = "%.1fs".format(syncOffsetMs / 1000f)
            root.addView(styledText("Key: $effKey · Capo: ${if (capoEnabled) "Fret $capoFret" else "Off"} · Speed: ${playbackSpeed}x · Sync: $offSec", 11f, palette.textMuted, false))
            root.addView(space(8))
            playerLyricsScroll = ScrollView(this)
            playerLyricsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            refreshLyricsHighlight(song, lastLyricLineIdx.coerceAtLeast(0))
            playerLyricsScroll?.addView(playerLyricsContainer)
            root.addView(playerLyricsScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        } else if (playerViewMode == 2 || !song.hasRealLyrics || song.lyricLines.isEmpty()) {
            // Interactive Chordify-style Beat-Grid (ideal for instrumental / music-only tracks)
            playerChordStripScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            playerChordStripRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            song.chordTimeline.map { displayChord(it.chord) }.distinct().forEach { ch ->
                ChordEngine.getVoicings(ch).firstOrNull()?.let { v ->
                    playerChordStripRow?.addView(
                        MiniChordView(this, v, ch == displayChord(song.key), palette).apply {
                            background = roundBg(palette.card, 10f); setOnClickListener { showChordPopover(ch) }
                        },
                        LinearLayout.LayoutParams(dp(68), dp(74)).apply { setMargins(0, 0, dp(8), 0) },
                    )
                }
            }
            playerChordStripScroll?.addView(playerChordStripRow); root.addView(playerChordStripScroll); root.addView(space(6))
            val effKey = ChordEngine.transpose(song.key, transposeSemi)
            root.addView(styledText("Chordify Beat Grid · 4/4 · ${song.bpm} BPM · Key: $effKey (Tap any beat to seek & strum)", 11f, palette.textMuted, false))
            root.addView(space(4))
            playerChordifyScroll = ScrollView(this)
            playerChordifyGrid = ChordifyGridView(this, palette).apply {
                beats = buildChordifyBeats(song)
                onBeatTap = { _, chordName, frac ->
                    if (isMpPrepared) {
                        val d = (mediaPlayer?.duration ?: song.durationMs.toInt()).coerceAtLeast(1)
                        mediaPlayer?.seekTo((frac * d).toInt())
                    }
                    ChordEngine.getVoicings(chordName).firstOrNull()?.let { v ->
                        hapticTick()
                        AcousticSynth.strum(v)
                    }
                }
            }
            playerChordifyScroll?.addView(playerChordifyGrid)
            root.addView(playerChordifyScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        } else {
            playerTimelineScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
            playerTimelineHost = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            refreshTimelineBlocks(song, lastChordIdx.coerceAtLeast(0))
            playerTimelineScroll?.addView(playerTimelineHost); root.addView(playerTimelineScroll); root.addView(space(6))

            val activeChord = displayChord(song.chordTimeline.getOrNull(lastChordIdx.coerceAtLeast(0))?.chord ?: song.key)
            val voicing = ChordEngine.getVoicings(activeChord).firstOrNull() ?: ChordEngine.getVoicings("Am").first()
            playerFretboard = WoodenFretboardView(this, palette).apply {
                this.voicing = voicing
                onStringPluck = { strIdx ->
                    val f = ChordEngine.frequenciesFor(this.voicing.frets)[strIdx]
                    if (f > 0f) { hapticTick(); AcousticSynth.pluck(f); highlightedString = strIdx; handler.postDelayed({ highlightedString = -1 }, 400L) }
                }
            }
            root.addView(playerFretboard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            playerKaraokeTv = styledText(song.lyricLines.getOrNull(lastLyricLineIdx.coerceAtLeast(0))?.text ?: song.titleNative, 15.5f, palette.accent, true).apply {
                gravity = Gravity.CENTER; setPadding(dp(8), dp(6), dp(8), dp(6))
            }
            root.addView(playerKaraokeTv)
        }

        val dur = (mediaPlayer?.duration?.takeIf { isMpPrepared } ?: song.durationMs.toInt()).coerceAtLeast(1)
        playerScrubber = WaveformScrubberView(this, palette).apply {
            peaks = song.peaks; abEnabled = abLoopEnabled; abStart = abStartMs.toFloat() / dur; abEnd = abEndMs.toFloat() / dur
            onSeek = { frac -> if (isMpPrepared) mediaPlayer?.seekTo((frac * dur).toInt()) }
        }
        root.addView(playerScrubber, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)))

        val timeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        timeRow.addView(styledText(if (abLoopEnabled) "[A] ${fmtMs(abStartMs)} - [B] ${fmtMs(abEndMs)} Loop" else "Tap chords for diagram", 11f, if (abLoopEnabled) palette.amber else palette.textMuted, false), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        playerTimeTv = styledText("00:00 / ${fmtMs(dur)}", 11f, palette.textMuted, false)
        timeRow.addView(playerTimeTv); root.addView(timeRow); root.addView(space(6))

        val quick = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        quick.addView(pillChip("Key -", palette.surface, palette.textPrimary) { transposeSemi = (transposeSemi - 1).coerceIn(-6, 6); renderRoot() })
        quick.addView(pillChip("Key +", palette.surface, palette.textPrimary) { transposeSemi = (transposeSemi + 1).coerceIn(-6, 6); renderRoot() })
        quick.addView(pillChip("Capo ${if (capoEnabled) capoFret else 0}", palette.surface, palette.textPrimary) { capoFret = (capoFret + 1) % 8; capoEnabled = capoFret > 0; renderRoot() })
        quick.addView(pillChip("${playbackSpeed}x", palette.deepAccent, palette.accent) {
            val next = when { playbackSpeed < 0.9f -> 1.0f; playbackSpeed < 1.15f -> 1.25f; else -> 0.85f }
            applySpeed(next); renderRoot()
        })
        root.addView(quick); root.addView(space(8))

        val trans = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        trans.addView(iconBtn(R.drawable.ic_prev, palette.card, palette.textPrimary) { openSongInPlayer(store.songs[(currentSongIndex - 1 + store.songs.size) % store.songs.size].id) })
        trans.addView(spaceW(8))
        trans.addView(pillChip("-5s", palette.card, palette.textPrimary) { if (isMpPrepared) mediaPlayer?.seekTo(((mediaPlayer?.currentPosition ?: 0) - 5000).coerceAtLeast(0)) })
        val playBg = iconBtn(if (mediaPlayer?.isPlaying == true) R.drawable.ic_pause else R.drawable.ic_play, palette.accent, if (isDarkMode) palette.bg else Color.WHITE, 48) { togglePlayback() }
        playerPlayIcon = playBg.getChildAt(0) as ImageView
        trans.addView(playBg)
        trans.addView(spaceW(6))
        trans.addView(pillChip("+5s", palette.card, palette.textPrimary) { if (isMpPrepared) mediaPlayer?.seekTo((mediaPlayer?.currentPosition ?: 0) + 5000) })
        trans.addView(iconBtn(R.drawable.ic_loop, palette.card, if (isLooping) palette.amber else palette.textMuted) {
            isLooping = !isLooping; mediaPlayer?.isLooping = isLooping; renderRoot()
        })
        root.addView(trans)
        return root
    }

    private fun refreshLyricsHighlight(song: SongTrack, activeIdx: Int) {
        val box = playerLyricsContainer ?: return
        box.removeAllViews()
        song.lyricLines.forEachIndexed { idx, line ->
            val isAct = idx == activeIdx
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = if (isAct) roundBorderBg(palette.deepAccent, 12f, palette.accent) else roundBg(palette.card, 12f)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener {
                    lastLyricLineIdx = idx
                    refreshLyricsHighlight(song, idx)
                    if (isMpPrepared) {
                        val dur = (mediaPlayer?.duration ?: song.durationMs.toInt()).coerceAtLeast(1)
                        val lyMax = song.lyricLines.lastOrNull()?.endMs?.coerceAtLeast(1L) ?: dur.toLong()
                        val seekMs = ((line.startMs.toDouble() / lyMax.toDouble()) * dur.toDouble()).toInt().coerceIn(0, dur)
                        mediaPlayer?.seekTo(seekMs)
                    }
                }
            }
            val chRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            line.chords.forEach { raw -> val shown = displayChord(raw); chRow.addView(pillChip(shown, palette.surface, palette.accent) { showChordPopover(shown) }) }
            card.addView(chRow); card.addView(space(4))
            card.addView(styledText(line.text, 15f, if (isAct) palette.accent else palette.textPrimary, isAct))
            box.addView(card); box.addView(space(8))
        }
    }

    private fun refreshTimelineBlocks(song: SongTrack, activeIdx: Int) {
        val host = playerTimelineHost ?: return
        host.removeAllViews()
        song.chordTimeline.forEachIndexed { idx, entry ->
            val act = idx == activeIdx
            val shown = displayChord(entry.chord)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = roundBg(if (act) palette.deepAccent else palette.card, 12f); setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { showChordPopover(shown) }
            }
            card.addView(styledText(shown, 16f, if (act) palette.accent else palette.textPrimary, true))
            card.addView(styledText(if (act) "Active · ${entry.beatCount}b" else "${entry.beatCount} beats", 10.5f, if (act) palette.accent else palette.textMuted, false))
            host.addView(card, LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, dp(8), 0) })
        }
    }

    private fun showChordPopover(chord: String) {
        val voicings = ChordEngine.getVoicings(chord)
        var vIdx = 0
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setBackgroundColor(palette.card); setPadding(dp(16), dp(16), dp(16), dp(16)) }
        val titleTv = styledText("$chord fingering — Voice #1", 15f, palette.textPrimary, true)
        val board = WoodenFretboardView(this, palette).apply { voicing = voicings[0] }
        val cycleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        if (voicings.size > 1) {
            cycleRow.addView(pillChip("< Prev Voice", palette.surface, palette.accent) { vIdx = (vIdx - 1 + voicings.size) % voicings.size; board.voicing = voicings[vIdx]; titleTv.text = "$chord fingering — Voice #${vIdx + 1}" })
            cycleRow.addView(pillChip("Next Voice >", palette.surface, palette.accent) { vIdx = (vIdx + 1) % voicings.size; board.voicing = voicings[vIdx]; titleTv.text = "$chord fingering — Voice #${vIdx + 1}" })
        }
        val strumBtn = pillIconChip(R.drawable.ic_volume, "Strum Chord", palette.accent, if (isDarkMode) palette.bg else Color.WHITE) {
            hapticTick(); AcousticSynth.strum(voicings[vIdx])
        }
        wrap.addView(titleTv); wrap.addView(space(6)); wrap.addView(cycleRow)
        wrap.addView(board, LinearLayout.LayoutParams(dp(260), dp(210))); wrap.addView(space(8)); wrap.addView(strumBtn)
        AlertDialog.Builder(this).setView(wrap).setPositiveButton("Close", null).show()
    }

    private fun showPracticeToolkitDialog() {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(palette.card); setPadding(dp(16), dp(16), dp(16), dp(16)) }
        col.addView(styledText("Musician Practice Toolkit", 17f, palette.accent, true)); col.addView(space(10))
        col.addView(styledText("Transpose (-6..+6) & Capo", 13f, palette.textPrimary, true))
        val trRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        trRow.addView(pillChip("Key -1", palette.surface, palette.textPrimary) { transposeSemi = (transposeSemi - 1).coerceIn(-6, 6); renderRoot() })
        trRow.addView(pillChip("Key +1", palette.surface, palette.textPrimary) { transposeSemi = (transposeSemi + 1).coerceIn(-6, 6); renderRoot() })
        trRow.addView(pillChip("Reset", palette.surface, palette.amber) { transposeSemi = 0; capoFret = 0; capoEnabled = false; renderRoot() })
        col.addView(trRow); col.addView(space(10))
        col.addView(styledText("A-B Loop Practice", 13f, palette.textPrimary, true))
        val abRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        abRow.addView(pillChip("Set A", palette.surface, palette.accent) { abStartMs = mediaPlayer?.currentPosition ?: 0; abLoopEnabled = true; renderRoot() })
        abRow.addView(pillChip("Set B", palette.surface, palette.accent) { abEndMs = (mediaPlayer?.currentPosition ?: (abStartMs + 15000)).coerceAtLeast(abStartMs + 2000); abLoopEnabled = true; renderRoot() })
        abRow.addView(pillChip(if (abLoopEnabled) "Loop OFF" else "Loop ON", palette.deepAccent, palette.amber) { abLoopEnabled = !abLoopEnabled; renderRoot() })
        col.addView(abRow); col.addView(space(10))
        col.addView(Switch(this).apply {
            text = "Metronome Click-Track Overlay"; setTextColor(palette.textPrimary); isChecked = clickOverlayOn
            setOnCheckedChangeListener { _, checked ->
                clickOverlayOn = checked
                if (checked) { metroBeat = 1; handler.post(metroTick) } else if (!metroRunning) handler.removeCallbacks(metroTick)
            }
        })
        col.addView(space(6))
        col.addView(Switch(this).apply {
            text = "Live Audio Auto Chord Detect"; setTextColor(palette.textPrimary); isChecked = autoChordDetectOn
            setOnCheckedChangeListener { _, checked ->
                autoChordDetectOn = checked
                if (checked) startChordDetectorForCurrentPlayer() else autoChordDetector.stop()
                renderRoot()
            }
        })
        col.addView(space(8))
        col.addView(styledText("Lyric & Chord Sync Offset (${"%.1fs".format(syncOffsetMs / 1000f)})", 13f, palette.textPrimary, true))
        val offRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        offRow.addView(pillChip("-1.0s", palette.surface, palette.textPrimary) { syncOffsetMs -= 1000; renderRoot() })
        offRow.addView(pillChip("-0.5s", palette.surface, palette.textPrimary) { syncOffsetMs -= 500; renderRoot() })
        offRow.addView(pillChip("0s", palette.surface, palette.amber) { syncOffsetMs = 0; renderRoot() })
        offRow.addView(pillChip("+0.5s", palette.surface, palette.textPrimary) { syncOffsetMs += 500; renderRoot() })
        offRow.addView(pillChip("+1.0s", palette.surface, palette.textPrimary) { syncOffsetMs += 1000; renderRoot() })
        col.addView(offRow)
        col.addView(space(10))
        col.addView(pillChip("Share Lyrics & Chords Sheet", palette.deepAccent, palette.accent) {
            val s = currentSong()
            val sheet = buildString {
                append("${s.titleNative} (${s.title})\n")
                append("${s.artist} · ${s.album} · Key: ${s.key}\n\n")
                s.lyricLines.forEach { l ->
                    if (l.chords.isNotEmpty()) append("[${l.chords.joinToString("] [")}]\n")
                    append("${l.text}\n")
                }
            }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, sheet)
            }
            startActivity(Intent.createChooser(send, "Share Chords & Lyrics"))
        })
        AlertDialog.Builder(this).setView(col).setPositiveButton("Done", null).show()
    }

    // =========================================================================
    // 6. SHARE LYRICS & CHORDS
    // =========================================================================
    private fun buildSubmitScreen(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(24)) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(iconBtn(R.drawable.ic_back, palette.card, palette.textPrimary) { screenOverlay = 0; renderRoot() })
        top.addView(styledText("  Share Lyrics & Chords", 17f, palette.textPrimary, true))
        col.addView(top); col.addView(space(10))
        col.addView(styledText("Submit Indigenous Songs", 19f, palette.textPrimary, true))
        col.addView(styledText("Help preserve Indigenous lyrics & chord sheets", 12f, palette.textMuted, false)); col.addView(space(12))

        col.addView(styledText("Lyrics pages · ${pickedPhotoUris.size}/10", 13f, palette.textPrimary, true)); col.addView(space(6))
        col.addView(pillIconChip(R.drawable.ic_camera, "Add Photo / Camera Sheet", palette.surface, palette.accent) {
            if (pickedPhotoUris.size < 10) {
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*"; putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true) }
                startActivityForResult(Intent.createChooser(intent, "Select Lyric Sheet Photo"), 202)
            }
        }); col.addView(space(12))

        val songEd = EditText(this).apply { hint = "Song name (e.g., Rangamati Mon)"; setText(subSongName); setHintTextColor(palette.textMuted); setTextColor(palette.textPrimary); typeface = chakmaFont; background = roundBg(palette.card, 10f); setPadding(dp(12), dp(10), dp(12), dp(10)) }
        val artEd = EditText(this).apply { hint = "Artist / Community"; setText(subArtist); setHintTextColor(palette.textMuted); setTextColor(palette.textPrimary); typeface = chakmaFont; background = roundBg(palette.card, 10f); setPadding(dp(12), dp(10), dp(12), dp(10)) }
        val albEd = EditText(this).apply { hint = "Album (Optional)"; setText(subAlbum); setHintTextColor(palette.textMuted); setTextColor(palette.textPrimary); typeface = chakmaFont; background = roundBg(palette.card, 10f); setPadding(dp(12), dp(10), dp(12), dp(10)) }
        val langBtn = pillChip("Language / Community: $subLanguage", palette.card, palette.accent) {
            val langs = arrayOf("Chakma (চাকমা)", "Marma (মারমা)", "Tripura (ত্রিপুরা)", "Santali", "Garo", "Tanchangya")
            AlertDialog.Builder(this).setTitle("Language / Community").setItems(langs) { _, w -> subLanguage = langs[w]; renderRoot() }.show()
        }
        val lyrEd = EditText(this).apply { hint = "Paste lyrics & chords here (Optional)"; setText(subLyrics); setHintTextColor(palette.textMuted); setTextColor(palette.textPrimary); typeface = chakmaFont; minLines = 4; gravity = Gravity.TOP; background = roundBg(palette.card, 10f); setPadding(dp(12), dp(10), dp(12), dp(10)) }

        col.addView(songEd); col.addView(space(8)); col.addView(artEd); col.addView(space(8)); col.addView(albEd); col.addView(space(8)); col.addView(langBtn); col.addView(space(10)); col.addView(lyrEd); col.addView(space(10))

        val privRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        privRow.addView(vectorIcon(R.drawable.ic_lock, 18, palette.textMuted))
        privRow.addView(spaceW(8))
        privRow.addView(styledText("Submissions are secure and reviewed by admins before being added to the catalog.", 11.5f, palette.textMuted, false))
        col.addView(privRow); col.addView(space(14))

        col.addView(
            pillIconChip(R.drawable.ic_check, "Submit to Admin Review", palette.accent, if (isDarkMode) palette.bg else Color.WHITE) {
                subSongName = songEd.text.toString().trim(); subArtist = artEd.text.toString().trim()
                subAlbum = albEd.text.toString().trim(); subLyrics = lyrEd.text.toString().trim()
                if (subSongName.isEmpty() || subArtist.isEmpty()) { Toast.makeText(this, "Enter Song name & Artist", Toast.LENGTH_SHORT).show(); return@pillIconChip }
                store.saveSubmission(SubmissionItem("sub_${System.currentTimeMillis()}", subSongName, subArtist, subAlbum, subLanguage, subLyrics, pickedPhotoUris.size))
                subSongName = ""; subArtist = ""; subAlbum = ""; subLyrics = ""; pickedPhotoUris.clear()
                Toast.makeText(this, "Submitted for Admin Review!", Toast.LENGTH_LONG).show()
                screenOverlay = 0; renderRoot()
            }.apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)),
        )
        scroll.addView(col)
        return scroll
    }

    // =========================================================================
    // AUDIO PLAYBACK & HELPERS
    // =========================================================================
    private fun openSongInPlayer(songId: String) {
        val idx = store.songs.indexOfFirst { it.id == songId }.coerceAtLeast(0)
        currentSongIndex = idx
        val song = store.songs[idx]
        store.markPlayed(song.id)
        capoFret = song.recommendedCapo; capoEnabled = capoFret > 0; transposeSemi = 0; syncOffsetMs = 0
        lastChordIdx = -1; lastLyricLineIdx = -1; detectedChordName = "—"; detectedChordConf = 0f
        // Instrumental / music-only tracks open directly into Chordify Beat-Grid mode
        playerViewMode = if (song.hasRealLyrics && song.lyricLines.isNotEmpty()) 0 else 2
        screenOverlay = 1; startAudioForSong(song); renderRoot()
    }

    private fun buildChordifyBeats(song: SongTrack): List<ChordifyGridView.BeatCell> {
        val cells = mutableListOf<ChordifyGridView.BeatCell>()
        val tl = song.chordTimeline.ifEmpty {
            listOf(ChordTimelineItem(0L, 4000L, song.key, 4))
        }
        tl.forEach { entry ->
            val chordShown = displayChord(entry.chord)
            val beatsCount = entry.beatCount.coerceIn(1, 8)
            for (b in 0 until beatsCount) {
                val idx = cells.size
                cells.add(ChordifyGridView.BeatCell(chordShown, b == 0, idx / 4, idx % 4))
            }
        }
        return cells
    }

    private fun startChordDetectorForCurrentPlayer() {
        val mp = mediaPlayer ?: return
        if (!autoChordDetectOn || !isMpPrepared) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        runCatching { autoChordDetector.start(mp.audioSessionId) }
    }

    private fun startAudioForSong(song: SongTrack) {
        isMpPrepared = false
        autoChordDetector.stop()
        runCatching { mediaPlayer?.release() }
        if (song.assetPath == null && song.remoteUrl.isNullOrBlank()) {
            mediaPlayer = null
            return
        }
        val mp = MediaPlayer().apply { isLooping = this@MainActivity.isLooping }
        mediaPlayer = mp
        mp.setOnPreparedListener {
            isMpPrepared = true
            applySpeed(playbackSpeed)
            it.start()
            playerPlayIcon?.setImageResource(R.drawable.ic_pause)
            startChordDetectorForCurrentPlayer()
        }
        mp.setOnCompletionListener { if (!isLooping) openSongInPlayer(store.songs[(currentSongIndex + 1) % store.songs.size].id) }
        runCatching {
            val offline = store.offlineFile(song.id)
            val ap = song.assetPath
            when {
                offline.exists() && offline.length() > 0L -> { mp.setDataSource(offline.absolutePath); mp.prepare() }
                ap != null -> { val afd = assets.openFd(ap); mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length); afd.close(); mp.prepare() }
                !song.remoteUrl.isNullOrBlank() -> { mp.setDataSource(song.remoteUrl); mp.prepareAsync() }
            }
        }
    }

    private fun togglePlayback() {
        val song = currentSong()
        if (song.assetPath == null && song.remoteUrl.isNullOrBlank()) {
            Toast.makeText(this, "সার্ভার অডিও নেই — লাইভ কর্ড বাজাতে যেকোনো কর্ডে ট্যাপ করুন", Toast.LENGTH_SHORT).show()
            return
        }
        val mp = mediaPlayer ?: run { startAudioForSong(song); return }
        if (!isMpPrepared) return
        if (mp.isPlaying) { mp.pause(); autoChordDetector.stop(); playerPlayIcon?.setImageResource(R.drawable.ic_play) }
        else { mp.start(); startChordDetectorForCurrentPlayer(); playerPlayIcon?.setImageResource(R.drawable.ic_pause) }
    }

    private fun applySpeed(spd: Float) {
        playbackSpeed = spd
        if (android.os.Build.VERSION.SDK_INT >= 23 && isMpPrepared) runCatching { mediaPlayer?.let { it.playbackParams = it.playbackParams.setSpeed(spd) } }
    }

    private fun startBulkDownload() {
        val pending = store.songs.filter { !store.isDownloaded(it) }
        if (pending.isEmpty()) return
        isBulkDownloading = true; bulkDone = 0; bulkTotal = pending.size; selectTab(0)
        Thread {
            pending.forEach { song ->
                store.downloadSongBlocking(song); bulkDone++
                handler.post { bulkProgressBar?.progress = (bulkDone * 100 / bulkTotal.coerceAtLeast(1)); bulkStatusTv?.text = "$bulkDone / $bulkTotal songs cached" }
            }
            isBulkDownloading = false; handler.post { selectTab(0) }
        }.start()
    }

    private fun currentSong(): SongTrack = store.songs.getOrElse(currentSongIndex) { store.songs.first() }
    private fun displayChord(raw: String): String { val tr = ChordEngine.transpose(raw, transposeSemi); return if (capoEnabled && capoFret > 0) ChordEngine.applyCapo(tr, capoFret) else tr }
    private fun tempoMarking(bpm: Int) = when (bpm) { in 0..59 -> "Largo"; in 60..75 -> "Adagio"; in 76..99 -> "Andante"; in 100..119 -> "Allegretto"; in 120..155 -> "Allegro"; else -> "Presto" }

    @Suppress("DEPRECATION")
    private fun hapticTick() { runCatching { vibrator?.vibrate(20L) } }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED && currentTab == 2 && toolsSubTab == 0) selectTab(2)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 202 && resultCode == RESULT_OK && data != null) {
            val clip = data.clipData
            if (clip != null) { for (i in 0 until clip.itemCount) if (pickedPhotoUris.size < 10) pickedPhotoUris.add(clip.getItemAt(i).uri.toString()) }
            else data.data?.let { if (pickedPhotoUris.size < 10) pickedPhotoUris.add(it.toString()) }
            if (screenOverlay == 2) renderRoot()
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        when {
            screenOverlay != 0 -> {
                screenOverlay = 0
                renderRoot()
            }
            currentTab != 0 -> {
                selectTab(0)
            }
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    super.onBackPressed()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(this, "অ্যাপ থেকে বের হতে আবার ব্যাক চাপুন", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy(); tunerController.stop(); autoChordDetector.stop(); LiveGuitarSynth.stopAll(); metroRunning = false; clickOverlayOn = false
        handler.removeCallbacksAndMessages(null); runCatching { mediaPlayer?.release() }
    }

    // =========================================================================
    // VECTOR-ICON UI BUILDERS
    // =========================================================================
    private fun vectorIcon(resId: Int, sizeDp: Int, tint: Int): ImageView =
        ImageView(this).apply {
            setImageResource(resId)
            setColorFilter(tint)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        }

    private fun iconBtn(resId: Int, bg: Int, tint: Int, sizeDp: Int = 38, onClick: () -> Unit): FrameLayout =
        FrameLayout(this).apply {
            background = roundBg(bg, sizeDp / 2f)
            layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
            addView(vectorIcon(resId, (sizeDp * 0.52f).toInt(), tint), FrameLayout.LayoutParams(dp((sizeDp * 0.52f).toInt()), dp((sizeDp * 0.52f).toInt()), Gravity.CENTER))
            setOnClickListener { onClick() }
        }

    private fun pillIconChip(resId: Int, label: String, bg: Int, fg: Int, onClick: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = roundBg(bg, 20f); setPadding(dp(12), dp(8), dp(14), dp(8))
            addView(vectorIcon(resId, 16, fg))
            addView(spaceW(6))
            addView(styledText(label, 12f, fg, true))
            setOnClickListener { onClick() }
        }

    private fun songRowCard(s: SongTrack, onClick: () -> Unit): View {
        val dl = store.isDownloaded(s)
        val isSheetOnly = s.assetPath == null && s.remoteUrl.isNullOrBlank()
        val hasMatchedChords = s.sourceBadge == "Full Audio + Chords"
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = if (hasMatchedChords) roundBorderBg(palette.card, 12f, palette.accent) else roundBg(palette.card, 12f)
            setPadding(dp(12), dp(10), dp(12), dp(10)); setOnClickListener { onClick() }
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(styledText(s.titleNative, 15f, if (dl || hasMatchedChords) palette.accent else palette.textPrimary, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val badgeBg = when {
            dl -> palette.accent
            hasMatchedChords -> palette.deepAccent
            isSheetOnly -> palette.surface
            else -> palette.amberBg
        }
        val badgeFg = when {
            dl -> if (isDarkMode) palette.bg else Color.WHITE
            hasMatchedChords -> palette.accent
            isSheetOnly -> palette.textMuted
            else -> palette.amber
        }
        val badgeTxt = when {
            s.sourceBadge == "Preview + Lyrics" -> "Preview + Lyrics"
            dl -> "Offline"
            hasMatchedChords -> "Audio + Chords"
            isSheetOnly -> "Chord Sheet"
            else -> "Stream"
        }
        val tagBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = roundBg(badgeBg, 8f); setPadding(dp(6), dp(2), dp(6), dp(2))
        }
        if (dl) { tagBox.addView(vectorIcon(R.drawable.ic_check, 12, badgeFg)); tagBox.addView(spaceW(3)) }
        tagBox.addView(styledText(badgeTxt, 10f, badgeFg, true))
        top.addView(tagBox)
        row.addView(top)
        row.addView(styledText("${s.title} · ${s.artist} · Key: ${s.key}", 11.5f, palette.textMuted, false))
        return row
    }

    private fun simpleCatalogRow(title: String, sub: String, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = roundBg(palette.card, 12f); setPadding(dp(14), dp(12), dp(14), dp(12)); setOnClickListener { onClick() }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(styledText(title, 14f, palette.textPrimary, true))
        col.addView(styledText(sub, 11.5f, palette.textMuted, false))
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(vectorIcon(R.drawable.ic_chevron_right, 20, palette.accent))
        return row
    }

    private fun categoryCard(iconRes: Int, title: String, count: String, onClick: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = roundBg(palette.card, 14f); setPadding(dp(12), dp(12), dp(12), dp(12)); setOnClickListener { onClick() }
            addView(iconBtn(iconRes, palette.deepAccent, palette.accent, 34) { onClick() })
            addView(spaceW(10))
            val txt = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            txt.addView(styledText(title, 13f, palette.textPrimary, true))
            txt.addView(styledText(count, 12f, palette.accent, true))
            addView(txt)
        }

    private fun pegBtn(label: String, onClick: () -> Unit): TextView =
        styledText(label, 12f, palette.textPrimary, true).apply {
            gravity = Gravity.CENTER; background = roundBg(palette.card, 24f); setPadding(dp(12), dp(12), dp(12), dp(12)); setOnClickListener { onClick() }
        }

    private fun pillChip(label: String, bg: Int, fg: Int, onClick: () -> Unit): TextView =
        styledText(label, 12f, fg, true).apply {
            background = roundBg(bg, 16f); setPadding(dp(12), dp(7), dp(12), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, dp(6), 0) }
            setOnClickListener { onClick() }
        }

    private fun styledText(text: String, sizeSp: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            this.text = text; textSize = sizeSp; setTextColor(color)
            typeface = Typeface.create(chakmaFont, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

    private fun roundBg(color: Int, radiusDp: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radiusDp.toInt()).toFloat() }

    private fun roundBorderBg(color: Int, radiusDp: Float, strokeColor: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp.toInt()).toFloat()
            setStroke(dp(1), strokeColor)
        }

    private fun space(hDp: Int): View = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(hDp)) }
    private fun spaceW(wDp: Int): View = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(wDp), 1) }
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun fmtMs(ms: Int): String { val s = (ms / 1000).coerceAtLeast(0); return "%02d:%02d".format(s / 60, s % 60) }
}
