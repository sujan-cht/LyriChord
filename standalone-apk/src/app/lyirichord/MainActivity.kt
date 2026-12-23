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
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class MainActivity : Activity() {

    private val bgObsidian = Color.parseColor("#0D1211")
    private val cardSlate = Color.parseColor("#161E1D")
    private val surfaceTeal = Color.parseColor("#1E2927")
    private val emerald = Color.parseColor("#34D399")
    private val deepTeal = Color.parseColor("#0F4C4C")
    private val amber = Color.parseColor("#F59E0B")
    private val coralRed = Color.parseColor("#EF4444")
    private val textPrimary = Color.parseColor("#F1F5F9")
    private val textMuted = Color.parseColor("#94A3B8")

    private lateinit var store: AppDataStore
    private lateinit var chakmaFont: Typeface
    private lateinit var tunerController: YinTunerController
    private var vibrator: Vibrator? = null

    private var currentTab = 0 // 0=Home, 1=Browse, 2=Tuner&Tools, 3=Library
    private var screenOverlay = 0 // 0=Tabs, 1=Player, 2=Submit

    // Home/Browse/Library state
    private var homeSearch = ""
    private var homeCommunity = "All"
    private var bannerDismissed = false
    private var isBulkDownloading = false
    private var bulkDone = 0
    private var bulkTotal = 0

    private var browseTab = 0 // 0=Artists, 1=Albums, 2=Guitar Chords, 3=Songbooks
    private var browseSearch = ""
    private var browseCommunity: String? = null
    private var libraryFilter = 0 // 0=All, 1=Favorites, 2=Offline

    // Player state
    private var currentSongIndex = 0
    private var playerViewMode = 0 // 0=Chords over Lyrics, 1=Diagram Timeline
    private var transposeSemi = 0
    private var capoEnabled = true
    private var capoFret = 0
    private var playbackSpeed = 1.0f
    private var isLooping = false
    private var abLoopEnabled = false
    private var abStartMs = 9_000
    private var abEndMs = 27_000
    private var clickOverlayOn = false
    private var mediaPlayer: MediaPlayer? = null
    private var isMpPrepared = false
    private var lastLyricLineIdx = -1
    private var lastChordIdx = -1

    // Tuner & Tools state
    private var toolsSubTab = 0 // 0=Tuner, 1=Chords, 2=Metronome
    private var chordRoot = "G"
    private var chordQuality = "Major"
    private var chordVoicingIdx = 0
    private var metroRunning = false
    private var metroBpm = 108
    private var metroBeat = 1
    private var metroSigIdx = 0 // 4/4, 3/4, 6/8, 2/4
    private var metroProfileIdx = 0 // Woodblock, Acoustic Click, Rimshot, Digital
    private var metroSubIdx = 0 // Quarter, Eighth, Triplet, 16th
    private var metroVolume = 0.85f
    private var metroAccent = true
    private val tapTimes = ArrayDeque<Long>()

    // Submit screen state
    private val pickedPhotoUris = mutableListOf<String>()
    private var subSongName = ""
    private var subArtist = ""
    private var subAlbum = ""
    private var subLanguage = "Chakma (চাকমা)"
    private var subLyrics = ""

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var rootContainer: FrameLayout
    private lateinit var tabContentHost: FrameLayout
    private lateinit var bottomTabs: Array<TextView>

    // Live UI handles
    private var playerScrubber: WaveformScrubberView? = null
    private var playerTimeTv: TextView? = null
    private var playerPlayBtn: Button? = null
    private var playerStrumView: StrummingPatternView? = null
    private var playerTimelineHost: LinearLayout? = null
    private var playerFretboard: WoodenFretboardView? = null
    private var playerKaraokeTv: TextView? = null
    private var playerLyricsContainer: LinearLayout? = null
    private var playerLyricsScroll: ScrollView? = null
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
                    if (abLoopEnabled && abEndMs > abStartMs && pos >= abEndMs) {
                        mp.seekTo(abStartMs)
                    }
                    playerScrubber?.progress = pos.toFloat() / dur.toFloat()
                    playerTimeTv?.text = "${fmtMs(pos)} / ${fmtMs(dur)}"
                    val song = currentSong()
                    val beatStep = ((pos / (60000L / song.bpm.coerceAtLeast(40))).toInt())
                    playerStrumView?.activeStep = beatStep

                    val chordIdx = song.chordTimeline.indexOfFirst { pos.toLong() in it.startMs..it.endMs }
                    if (chordIdx >= 0 && chordIdx != lastChordIdx) {
                        lastChordIdx = chordIdx
                        val rawChord = song.chordTimeline[chordIdx].chord
                        val disp = displayChord(rawChord)
                        val v = ChordEngine.getVoicings(disp).firstOrNull()
                        if (v != null) playerFretboard?.voicing = v
                        refreshTimelineBlocks(song, chordIdx)
                    }
                    val lyricIdx = song.lyricLines.indexOfFirst { pos.toLong() in it.startMs..it.endMs }
                    if (lyricIdx >= 0 && lyricIdx != lastLyricLineIdx) {
                        lastLyricLineIdx = lyricIdx
                        playerKaraokeTv?.text = song.lyricLines[lyricIdx].text
                        refreshLyricsHighlight(song, lyricIdx)
                    }
                } catch (_: Exception) {}
            }
            handler.postDelayed(this, 100L)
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
            val delay = (60_000L / bpm / subs).coerceAtLeast(45L)
            handler.postDelayed(this, delay)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        chakmaFont = runCatching {
            Typeface.createFromAsset(assets, "fonts/ChakmaTypo-Unicode.ttf")
        }.getOrDefault(Typeface.DEFAULT)
        @Suppress("DEPRECATION")
        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

        store = AppDataStore(this).apply { loadAll() }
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
                        inTune -> "Perfect! ✓"
                        cents < 0f -> "PULL UP"
                        else -> "TUNE DOWN"
                    }
                    background = roundBg(
                        when {
                            !hasSig -> surfaceTeal
                            inTune -> emerald
                            else -> coralRed
                        },
                        18f,
                    )
                    setTextColor(if (hasSig) bgObsidian else textMuted)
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

        rootContainer = FrameLayout(this).apply { setBackgroundColor(bgObsidian) }
        setContentView(rootContainer)
        renderRoot()
        handler.post(playerTicker)
    }

    private fun renderRoot() {
        rootContainer.removeAllViews()
        when (screenOverlay) {
            1 -> {
                tunerController.stop()
                rootContainer.addView(buildPlayerScreen())
            }
            2 -> {
                tunerController.stop()
                rootContainer.addView(buildSubmitScreen())
            }
            else -> rootContainer.addView(buildMainTabsShell())
        }
    }

    private fun buildMainTabsShell(): View {
        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        tabContentHost = FrameLayout(this)
        shell.addView(tabContentHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(cardSlate)
            setPadding(dp(6), dp(8), dp(6), dp(10))
        }
        val labels = arrayOf("Home", "Browse", "Tuner & Tools", "Library")
        bottomTabs = Array(4) { i ->
            styledText(labels[i], 11.5f, textMuted, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(8), dp(4), dp(8))
                setOnClickListener { selectTab(i) }
            }
        }
        bottomTabs.forEach { bar.addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)) }
        shell.addView(bar)
        selectTab(currentTab)
        return shell
    }

    private fun selectTab(idx: Int) {
        currentTab = idx
        bottomTabs.forEachIndexed { i, tv ->
            tv.setTextColor(if (i == idx) emerald else textMuted)
            tv.background = roundBg(if (i == idx) deepTeal else Color.TRANSPARENT, 12f)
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
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(20))
        }

        // Top App Bar
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(EmblemView(this), LinearLayout.LayoutParams(dp(26), dp(26)))
        topBar.addView(styledText("  LyiriChord", 20f, textPrimary, true))
        topBar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        topBar.addView(pillChip("Search", surfaceTeal, textPrimary) { selectTab(1) })
        col.addView(topBar)
        col.addView(space(14))

        // Global Search Bar
        val searchBox = EditText(this).apply {
            hint = "Search songs, artists, community, languages..."
            setText(homeSearch)
            setHintTextColor(textMuted)
            setTextColor(textPrimary)
            typeface = chakmaFont
            background = roundBg(surfaceTeal, 24f)
            setPadding(dp(16), dp(11), dp(16), dp(11))
            isSingleLine = true
        }
        col.addView(searchBox)
        col.addView(space(14))

        // Offline Sync Banner
        val pendingMb = store.pendingDownloadMb()
        if (!bannerDismissed && (pendingMb > 0 || isBulkDownloading)) {
            val banner = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundBg(deepTeal, 16f)
                setPadding(dp(16), dp(14), dp(16), dp(14))
            }
            val bTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val bTitles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            bTitles.addView(styledText(if (isBulkDownloading) "Downloading offline songs..." else "Download all songs", 15f, textPrimary, true))
            bulkStatusTv = styledText(
                if (isBulkDownloading) "$bulkDone / $bulkTotal songs cached" else "Download every song once and use offline ($pendingMb MB)",
                12f, textMuted, false,
            )
            bTitles.addView(bulkStatusTv)
            val closeBtn = styledText("✕", 16f, textMuted, true).apply {
                setPadding(dp(10), 0, 0, 0)
                setOnClickListener { bannerDismissed = true; selectTab(0) }
            }
            bTop.addView(bTitles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            bTop.addView(closeBtn)
            banner.addView(bTop)
            banner.addView(space(10))

            bulkProgressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = if (bulkTotal > 0) (bulkDone * 100 / bulkTotal) else 15
            }
            banner.addView(bulkProgressBar)
            banner.addView(space(10))

            val actRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
            actRow.addView(pillChip("Not now", Color.TRANSPARENT, textMuted) { bannerDismissed = true; selectTab(0) })
            actRow.addView(pillChip(if (isBulkDownloading) "Downloading..." else "Download All", emerald, bgObsidian) {
                if (!isBulkDownloading) startBulkDownload()
            })
            banner.addView(actRow)
            col.addView(banner)
            col.addView(space(14))
        }

        // 2x2 Category Grid
        val artistsCount = store.songs.map { it.artist }.distinct().size
        val albumsCount = store.songs.map { it.album }.distinct().size
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(categoryCard("Artists", "$artistsCount") { browseTab = 0; selectTab(1) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row1.addView(spaceW(10))
        row1.addView(categoryCard("Albums", "$albumsCount") { browseTab = 1; selectTab(1) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(categoryCard("Guitar Chords", "96+") { toolsSubTab = 1; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row2.addView(spaceW(10))
        row2.addView(categoryCard("Songbooks", "${store.setlists.size}") { browseTab = 3; selectTab(1) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(row1)
        col.addView(space(10))
        col.addView(row2)
        col.addView(space(16))

        // Indigenous Communities Filter Row
        col.addView(styledText("Indigenous Communities", 14f, textPrimary, true))
        col.addView(space(8))
        val commScroll = HorizontalScrollView(this)
        val commRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val communities = listOf("All", "Chakma (চাকমা)", "Marma (মারমা)", "Tripura (ত্রিপুরা)", "Santali", "Garo", "Tanchangya")
        communities.forEach { c ->
            val active = c == homeCommunity
            commRow.addView(
                pillChip(c, if (active) emerald else surfaceTeal, if (active) bgObsidian else textPrimary) {
                    homeCommunity = c
                    selectTab(0)
                }.apply {
                    (layoutParams as? LinearLayout.LayoutParams)?.setMargins(0, 0, dp(8), 0)
                },
            )
        }
        commScroll.addView(commRow)
        col.addView(commScroll)
        col.addView(space(16))

        // Recently Played & Featured Songs Container
        val songsHeading = styledText("Recently Played & Featured (${store.songs.size} Songs)", 14f, textPrimary, true)
        col.addView(songsHeading)
        col.addView(space(8))

        val listHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun populateHomeSongs(query: String) {
            listHost.removeAllViews()
            val q = query.trim().lowercase()
            val items = store.songs.filter { s ->
                val commOk = homeCommunity == "All" || homeCommunity.startsWith(s.community, ignoreCase = true)
                val qOk = q.isEmpty() || s.title.lowercase().contains(q) || s.titleNative.lowercase().contains(q) || s.artist.lowercase().contains(q)
                commOk && qOk
            }.take(40)
            items.forEach { s ->
                listHost.addView(songRowCard(s) {
                    openSongInPlayer(s.id)
                })
                listHost.addView(space(8))
            }
        }
        populateHomeSongs(homeSearch)
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                homeSearch = s?.toString().orEmpty()
                populateHomeSongs(homeSearch)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        col.addView(listHost)
        col.addView(space(10))

        // Community Contribution Banner
        val contrib = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(cardSlate, 14f)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            setOnClickListener { screenOverlay = 2; renderRoot() }
        }
        val cText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        cText.addView(styledText("Share lyrics & chords", 14f, textPrimary, true))
        cText.addView(styledText("Send us lyrics for a future update", 12f, textMuted, false))
        contrib.addView(cText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        contrib.addView(styledText("›", 22f, emerald, true))
        col.addView(contrib)

        scroll.addView(col)
        return scroll
    }

    // =========================================================================
    // 2. BROWSE & DISCOVER CATALOG SCREEN
    // =========================================================================
    private fun buildBrowseTab(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), 0) }
        root.addView(styledText("Browse & Discover Catalog", 18f, textPrimary, true))
        root.addView(space(10))

        val tabsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        arrayOf("Artists", "Albums", "Chords", "Songbooks").forEachIndexed { idx, label ->
            val active = idx == browseTab
            tabsRow.addView(
                styledText(label, 12.5f, if (active) emerald else textMuted, active).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(6), dp(8), dp(6), dp(8))
                    background = roundBg(if (active) deepTeal else Color.TRANSPARENT, 10f)
                    setOnClickListener { browseTab = idx; selectTab(1) }
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
        }
        root.addView(tabsRow)
        root.addView(space(10))

        val search = EditText(this).apply {
            hint = "Search artists, languages..."
            setText(browseSearch)
            setHintTextColor(textMuted)
            setTextColor(textPrimary)
            typeface = chakmaFont
            background = roundBg(surfaceTeal, 12f)
            setPadding(dp(12), dp(9), dp(12), dp(9))
            isSingleLine = true
        }
        root.addView(search)
        root.addView(space(8))

        val chipScroll = HorizontalScrollView(this)
        val chipRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Chakma", "Marma", "Tripura", "Santali", "Garo", "Tanchangya").forEach { comm ->
            val active = browseCommunity == comm
            chipRow.addView(
                pillChip(comm, if (active) emerald else surfaceTeal, if (active) bgObsidian else textPrimary) {
                    browseCommunity = if (active) null else comm
                    selectTab(1)
                },
            )
        }
        chipScroll.addView(chipRow)
        root.addView(chipScroll)
        root.addView(space(10))

        val scroll = ScrollView(this)
        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun populate(q: String) {
            listCol.removeAllViews()
            val query = q.trim().lowercase()
            val filtered = store.songs.filter { s ->
                (browseCommunity == null || s.community.equals(browseCommunity, true)) &&
                    (query.isEmpty() || s.title.lowercase().contains(query) || s.titleNative.lowercase().contains(query) || s.artist.lowercase().contains(query) || s.community.lowercase().contains(query))
            }
            when (browseTab) {
                0 -> filtered.groupBy { it.artist }.forEach { (artist, grp) ->
                    listCol.addView(simpleCatalogRow(artist, "${grp.size} songs · ${grp.first().community}") { openSongInPlayer(grp.first().id) })
                    listCol.addView(space(8))
                }
                1 -> filtered.groupBy { it.album }.forEach { (album, grp) ->
                    listCol.addView(simpleCatalogRow(album, "${grp.size} tracks · ${grp.first().artist}") { openSongInPlayer(grp.first().id) })
                    listCol.addView(space(8))
                }
                2 -> filtered.take(50).forEach { s ->
                    listCol.addView(simpleCatalogRow("${s.title} (${s.key})", "Chords: ${s.chordTimeline.map { it.chord }.distinct().joinToString(" · ")}") { openSongInPlayer(s.id) })
                    listCol.addView(space(8))
                }
                else -> store.setlists.forEach { set ->
                    listCol.addView(simpleCatalogRow(set.name, "${set.songIds.size} songs curated") {
                        set.songIds.firstOrNull()?.let { openSongInPlayer(it) }
                    })
                    listCol.addView(space(8))
                }
            }
        }
        populate(browseSearch)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                browseSearch = s?.toString().orEmpty()
                populate(browseSearch)
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        scroll.addView(listCol)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    // =========================================================================
    // 3. TUNER & TOOLS (TUNER | CHORDS | METRONOME)
    // =========================================================================
    private fun buildTunerToolsTab(): View {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), 0) }
        root.addView(styledText("Tuner & Tools", 18f, textPrimary, true))
        root.addView(space(8))

        val subRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        arrayOf("Tuner", "Chords", "Metronome").forEachIndexed { idx, label ->
            val active = idx == toolsSubTab
            subRow.addView(
                styledText(label, 13f, if (active) emerald else textMuted, active).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(8), dp(8), dp(8), dp(8))
                    background = roundBg(if (active) deepTeal else Color.TRANSPARENT, 10f)
                    setOnClickListener { toolsSubTab = idx; selectTab(2) }
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
        }
        root.addView(subRow)
        root.addView(space(10))

        val body = FrameLayout(this)
        when (toolsSubTab) {
            0 -> body.addView(buildRealTunerSubTab())
            1 -> body.addView(buildChordLibrarySubTab())
            else -> body.addView(buildMetronomeSubTab())
        }
        root.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        return root
    }

    private fun buildRealTunerSubTab(): View {
        val hasMic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasMic) tunerController.start()

        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(4), 0, dp(16))
        }

        // Preset + Auto/Manual row
        val ctrlRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val presetBtn = pillChip(tunerController.preset.label, cardSlate, textPrimary) {
            val opts = TunerPresetOption.values()
            AlertDialog.Builder(this)
                .setTitle("Tuning Preset")
                .setItems(opts.map { it.label }.toTypedArray()) { _, which ->
                    tunerController.preset = opts[which]
                    selectTab(2)
                }.show()
        }
        val modeBtn = pillChip(if (tunerController.autoMode) "AUTO" else "MANUAL", deepTeal, emerald) {
            tunerController.autoMode = !tunerController.autoMode
            selectTab(2)
        }
        ctrlRow.addView(presetBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        ctrlRow.addView(spaceW(8))
        ctrlRow.addView(modeBtn)
        col.addView(ctrlRow)

        if (!hasMic) {
            col.addView(space(10))
            col.addView(pillChip("Enable Microphone for Live YIN Tuner", emerald, bgObsidian) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            })
        }

        tunerGauge = CentsGaugeView(this)
        col.addView(tunerGauge, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(165)))

        tunerStatusPill = styledText("Play a string", 14f, textMuted, true).apply {
            background = roundBg(surfaceTeal, 18f)
            setPadding(dp(20), dp(7), dp(20), dp(7))
        }
        tunerFreqTv = styledText("Listening · YIN DSP Engine", 16f, textPrimary, true).apply { setPadding(0, dp(8), 0, dp(2)) }
        val dspTv = styledText("±0.1 Hz accuracy · YIN DSP Engine · Noise Gate: ${if (tunerController.noiseGateOn) "On" else "Off"}", 11f, textMuted, false)
        col.addView(tunerStatusPill)
        col.addView(tunerFreqTv)
        col.addView(dspTv)
        col.addView(space(10))

        val strings = tunerController.preset.strings.ifEmpty { TunerPresetOption.GUITAR_STD.strings }
        val half = strings.size / 2
        val leftList = strings.take(half).reversed()
        val rightList = strings.drop(half)

        val headRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val leftCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        leftList.forEach { n ->
            val idx = strings.indexOf(n)
            leftCol.addView(pegBtn(n) {
                tunerController.selectedStringIdx = idx
                AcousticSynth.pluck(ChordEngine.noteFreq(n))
                tunerHeadstock?.activeStringIdx = idx
            })
            leftCol.addView(space(12))
        }
        tunerHeadstock = WoodenHeadstockView(this).apply { stringCount = strings.size }
        val rightCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        rightList.forEach { n ->
            val idx = strings.indexOf(n)
            rightCol.addView(pegBtn(n) {
                tunerController.selectedStringIdx = idx
                AcousticSynth.pluck(ChordEngine.noteFreq(n))
                tunerHeadstock?.activeStringIdx = idx
            })
            rightCol.addView(space(12))
        }
        headRow.addView(leftCol)
        headRow.addView(tunerHeadstock, LinearLayout.LayoutParams(0, dp(200), 1f))
        headRow.addView(rightCol)
        col.addView(headRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(205)))

        tunerCentsTv = styledText("Tap any string button to hear reference tone", 12f, emerald, true)
        col.addView(tunerCentsTv)
        scroll.addView(col)
        return scroll
    }

    private fun buildChordLibrarySubTab(): View {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }

        val rootScroll = HorizontalScrollView(this)
        val rootRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ChordEngine.rootNotes.forEach { r ->
            val active = r == chordRoot
            rootRow.addView(pillChip(r, if (active) emerald else surfaceTeal, if (active) bgObsidian else textPrimary) {
                chordRoot = r; chordVoicingIdx = 0; selectTab(2)
            })
        }
        rootScroll.addView(rootRow)
        col.addView(rootScroll)
        col.addView(space(6))

        val qScroll = HorizontalScrollView(this)
        val qRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ChordEngine.qualities.forEach { q ->
            val active = q == chordQuality
            qRow.addView(pillChip(q, if (active) emerald else surfaceTeal, if (active) bgObsidian else textPrimary) {
                chordQuality = q; chordVoicingIdx = 0; selectTab(2)
            })
        }
        qScroll.addView(qRow)
        col.addView(qScroll)
        col.addView(space(8))

        val voicings = ChordEngine.getVoicings(chordRoot, chordQuality)
        val safeIdx = chordVoicingIdx.coerceIn(0, voicings.lastIndex)
        val voicing = voicings[safeIdx]

        val carousel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(cardSlate, 10f)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        carousel.addView(pillChip("◀", surfaceTeal, emerald) {
            chordVoicingIdx = (safeIdx - 1 + voicings.size) % voicings.size; selectTab(2)
        })
        carousel.addView(
            styledText("$chordRoot $chordQuality — Voicing ${safeIdx + 1} of ${voicings.size}", 13f, textPrimary, true).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        carousel.addView(pillChip("▶", surfaceTeal, emerald) {
            chordVoicingIdx = (safeIdx + 1) % voicings.size; selectTab(2)
        })
        col.addView(carousel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val board = WoodenFretboardView(this).apply {
            this.voicing = voicing
            onStringPluck = { strIdx ->
                val freqs = ChordEngine.frequenciesFor(voicing.frets)
                if (freqs[strIdx] > 0f) {
                    hapticTick()
                    AcousticSynth.pluck(freqs[strIdx])
                    highlightedString = strIdx
                    handler.postDelayed({ highlightedString = -1 }, 420L)
                }
            }
        }
        col.addView(board, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        col.addView(
            Button(this).apply {
                text = "Strum Chord (Audio Sample)"
                setTextColor(bgObsidian)
                typeface = Typeface.create(chakmaFont, Typeface.BOLD)
                background = roundBg(emerald, 24f)
                setOnClickListener {
                    hapticTick()
                    AcousticSynth.strum(voicing)
                }
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)),
        )
        col.addView(styledText("Tap individual strings to pluck · 1:Index(Blue) 2:Middle(Green) 3:Ring(Orange) 4:Pinky(Yellow)", 10.5f, textMuted, false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(8))
        })
        return col
    }

    private fun buildMetronomeSubTab(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(6), 0, dp(16))
        }

        val ringHost = FrameLayout(this)
        metroRing = MetronomeRingView(this).apply {
            beatsPerBar = intArrayOf(4, 3, 6, 2)[metroSigIdx]
            currentBeat = metroBeat
            isPlaying = metroRunning
        }
        ringHost.addView(metroRing, FrameLayout.LayoutParams(dp(195), dp(195), Gravity.CENTER))
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val bpmTv = styledText("$metroBpm", 34f, textPrimary, true)
        val markingTv = styledText("BPM · ${tempoMarking(metroBpm)}", 12f, emerald, true)
        val tapBtn = pillChip("TAP TEMPO", deepTeal, emerald) {
            val now = System.currentTimeMillis()
            if (tapTimes.isNotEmpty() && now - tapTimes.last() > 2200L) tapTimes.clear()
            tapTimes.addLast(now)
            while (tapTimes.size > 6) tapTimes.removeFirst()
            if (tapTimes.size >= 2) {
                val avg = tapTimes.zipWithNext { a, b -> b - a }.filter { it > 180L }.average()
                if (avg > 0) {
                    metroBpm = (60_000.0 / avg).toInt().coerceIn(40, 240)
                    bpmTv.text = "$metroBpm"
                    markingTv.text = "BPM · ${tempoMarking(metroBpm)}"
                }
            }
        }
        inner.addView(bpmTv)
        inner.addView(markingTv)
        inner.addView(space(6))
        inner.addView(tapBtn)
        ringHost.addView(inner, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        col.addView(ringHost, LinearLayout.LayoutParams(dp(205), dp(205)))

        metroBeatTv = styledText("Beat $metroBeat / ${intArrayOf(4, 3, 6, 2)[metroSigIdx]}", 15f, textPrimary, true)
        col.addView(metroBeatTv)
        col.addView(styledText(if (metroAccent) "Accent downbeat" else "Uniform beat", 11f, textMuted, false))
        col.addView(space(10))

        // Slider with - / +
        val sRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val slider = SeekBar(this).apply {
            max = 200
            progress = (metroBpm - 40).coerceIn(0, 200)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    metroBpm = 40 + p
                    bpmTv.text = "$metroBpm"
                    markingTv.text = "BPM · ${tempoMarking(metroBpm)}"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        sRow.addView(pillChip("-", cardSlate, textPrimary) { metroBpm = (metroBpm - 1).coerceIn(40, 240); slider.progress = metroBpm - 40 })
        sRow.addView(slider, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        sRow.addView(pillChip("+", cardSlate, textPrimary) { metroBpm = (metroBpm + 1).coerceIn(40, 240); slider.progress = metroBpm - 40 })
        col.addView(sRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        col.addView(space(10))

        // 2x2 Control Grid
        val sigs = arrayOf("4/4", "3/4", "6/8", "2/4")
        val profs = arrayOf("Woodblock", "Acoustic Click", "Rimshot", "Digital")
        val subs = arrayOf("Quarter (♩)", "Eighth (♪)", "Triplet (3)", "Sixteenth (♬)")
        val g1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        g1.addView(categoryCard("Time Signature", sigs[metroSigIdx]) { metroSigIdx = (metroSigIdx + 1) % 4; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        g1.addView(spaceW(10))
        g1.addView(categoryCard("Sound Profile", profs[metroProfileIdx]) { metroProfileIdx = (metroProfileIdx + 1) % 4; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val g2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        g2.addView(categoryCard("Subdivision", subs[metroSubIdx]) { metroSubIdx = (metroSubIdx + 1) % 4; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        g2.addView(spaceW(10))
        g2.addView(categoryCard("Downbeat Accent", if (metroAccent) "ON (Chime)" else "OFF") { metroAccent = !metroAccent; selectTab(2) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(g1); col.addView(space(8)); col.addView(g2)
        col.addView(space(14))

        val playBtn = Button(this).apply {
            text = if (metroRunning) "Pause Metronome" else "Start Metronome"
            setTextColor(bgObsidian)
            typeface = Typeface.create(chakmaFont, Typeface.BOLD)
            background = roundBg(emerald, 26f)
            setPadding(dp(28), dp(12), dp(28), dp(12))
            setOnClickListener {
                metroRunning = !metroRunning
                text = if (metroRunning) "Pause Metronome" else "Start Metronome"
                if (metroRunning) {
                    metroBeat = 1
                    handler.post(metroTick)
                } else {
                    handler.removeCallbacks(metroTick)
                    metroRing?.isPlaying = false
                }
            }
        }
        col.addView(playBtn)
        scroll.addView(col)
        return scroll
    }

    // =========================================================================
    // 4. MY LIBRARY SCREEN
    // =========================================================================
    private fun buildLibraryTab(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(20)) }
        col.addView(styledText("My Library", 18f, textPrimary, true))
        col.addView(space(12))

        val (dlCount, dlMb) = store.downloadedStats()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(cardSlate, 16f)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        card.addView(styledText("Downloaded Songs", 15f, textPrimary, true))
        card.addView(styledText("$dlCount songs · $dlMb MB offline", 12f, textMuted, false))
        card.addView(space(8))
        card.addView(pillChip("Manage Storage / Delete All", surfaceTeal, coralRed) {
            AlertDialog.Builder(this)
                .setTitle("Delete Downloaded Songs?")
                .setMessage("Remove extra downloaded songs from app storage? Built-in offline songs remain ready.")
                .setPositiveButton("Delete") { _, _ ->
                    store.deleteAllDownloads()
                    selectTab(3)
                }
                .setNegativeButton("Cancel", null)
                .show()
        })
        col.addView(card)
        col.addView(space(12))

        col.addView(simpleCatalogRow("Favorites & Saved (${store.favoriteCount()})", if (libraryFilter == 1) "Showing Favorites ✓" else "Tap to filter") {
            libraryFilter = if (libraryFilter == 1) 0 else 1; selectTab(3)
        })
        col.addView(space(8))
        col.addView(simpleCatalogRow("Offline Downloaded ($dlCount)", if (libraryFilter == 2) "Showing Offline ✓" else "Tap to filter") {
            libraryFilter = if (libraryFilter == 2) 0 else 2; selectTab(3)
        })
        col.addView(space(14))

        val setHdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        setHdr.addView(styledText("Custom Setlists (${store.setlists.size})", 14f, textPrimary, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        setHdr.addView(pillChip("+ New", deepTeal, emerald) {
            val input = EditText(this).apply { hint = "Setlist name" }
            AlertDialog.Builder(this).setTitle("Create Setlist").setView(input)
                .setPositiveButton("Create") { _, _ ->
                    if (input.text.isNotBlank()) {
                        store.addSetlist(input.text.toString(), listOf("chiga_segen_01", "cxo_01"))
                        selectTab(3)
                    }
                }.setNegativeButton("Cancel", null).show()
        })
        col.addView(setHdr)
        col.addView(space(8))
        val setScroll = HorizontalScrollView(this)
        val setRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        store.setlists.forEach { set ->
            setRow.addView(categoryCard(set.name, "${set.songIds.size} songs") {
                set.songIds.firstOrNull()?.let { openSongInPlayer(it) }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(dp(150), ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, dp(8), 0) }
            })
        }
        setScroll.addView(setRow)
        col.addView(setScroll)
        col.addView(space(14))

        val listSongs = when (libraryFilter) {
            1 -> store.songs.filter { store.isFavorite(it.id) }
            2 -> store.songs.filter { store.isDownloaded(it) }
            else -> store.recentIds().mapNotNull { id -> store.songs.find { it.id == id } }.ifEmpty { store.songs.take(12) }
        }
        col.addView(styledText("Songs (${listSongs.size})", 14f, textPrimary, true))
        col.addView(space(8))
        listSongs.forEach { s ->
            col.addView(songRowCard(s) { openSongInPlayer(s.id) })
            col.addView(space(8))
        }

        scroll.addView(col)
        return scroll
    }

    // =========================================================================
    // 5. SYNCHRONIZED PLAY-ALONG PLAYER (DUAL VIEW + TOOLKIT + CHORD POPOVER)
    // =========================================================================
    private fun buildPlayerScreen(): View {
        val song = currentSong()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bgObsidian); setPadding(dp(14), dp(12), dp(14), dp(12)) }

        // Header
        val hdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        hdr.addView(pillChip("←", cardSlate, textPrimary) { screenOverlay = 0; renderRoot() })
        val tCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, dp(6), 0) }
        tCol.addView(styledText("${song.title} (${song.titleNative})", 15f, textPrimary, true).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        tCol.addView(styledText("${song.artist} · ${song.genre}", 11f, textMuted, false).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        hdr.addView(tCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val isFav = store.isFavorite(song.id)
        hdr.addView(pillChip(if (isFav) "♥" else "♡", cardSlate, if (isFav) emerald else textMuted) {
            store.toggleFavorite(song.id); renderRoot()
        })
        hdr.addView(pillChip("⋮ Toolkit", deepTeal, emerald) { showPracticeToolkitDialog() })
        root.addView(hdr)
        root.addView(space(8))

        // Subheader: Hi-Res badge + Dual View Mode Toggle
        val sub = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        sub.addView(pillChip(if (store.isDownloaded(song)) "Hi-Res · Offline ✓" else "Hi-Res · Ogg Stream", Color.parseColor("#3B2B0A"), amber) {
            if (!store.isDownloaded(song)) {
                Toast.makeText(this, "Downloading ${song.title}...", Toast.LENGTH_SHORT).show()
                Thread {
                    val ok = store.downloadSongBlocking(song)
                    handler.post {
                        Toast.makeText(this, if (ok) "Saved Offline!" else "Download failed", Toast.LENGTH_SHORT).show()
                        renderRoot()
                    }
                }.start()
            }
        })
        sub.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        sub.addView(pillChip("Lyrics", if (playerViewMode == 0) emerald else cardSlate, if (playerViewMode == 0) bgObsidian else textMuted) {
            playerViewMode = 0; renderRoot()
        })
        sub.addView(pillChip("Fretboard", if (playerViewMode == 1) emerald else cardSlate, if (playerViewMode == 1) bgObsidian else textMuted) {
            playerViewMode = 1; renderRoot()
        })
        root.addView(sub)
        root.addView(space(8))

        // Animated Strumming Pattern Guide
        playerStrumView = StrummingPatternView(this).apply {
            patternTokens = song.strummingPattern.split(" ").filter { it.isNotBlank() }.map {
                when (it) { "D" -> "↓"; "U" -> "↑"; else -> "·" }
            }
        }
        root.addView(playerStrumView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)))
        root.addView(space(8))

        if (playerViewMode == 0) {
            // VIEW 1: Chords over Lyrics
            val stripScroll = HorizontalScrollView(this)
            val stripRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val uniqueChords = song.chordTimeline.map { displayChord(it.chord) }.distinct()
            uniqueChords.forEach { ch ->
                val v = ChordEngine.getVoicings(ch).firstOrNull()
                if (v != null) {
                    val mc = MiniChordView(this, v, ch == displayChord(song.key)).apply {
                        background = roundBg(cardSlate, 10f)
                        setOnClickListener { showChordPopover(ch) }
                    }
                    stripRow.addView(mc, LinearLayout.LayoutParams(dp(68), dp(74)).apply { setMargins(0, 0, dp(8), 0) })
                }
            }
            stripScroll.addView(stripRow)
            root.addView(stripScroll)
            root.addView(space(6))

            val effKey = ChordEngine.transpose(song.key, transposeSemi)
            root.addView(styledText("Key: $effKey · Capo: ${if (capoEnabled) "Fret $capoFret" else "Off"} · Speed: ${playbackSpeed}x · Transpose: $transposeSemi", 11f, textMuted, false))
            root.addView(space(8))

            playerLyricsScroll = ScrollView(this)
            playerLyricsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            refreshLyricsHighlight(song, lastLyricLineIdx.coerceAtLeast(0))
            playerLyricsScroll?.addView(playerLyricsContainer)
            root.addView(playerLyricsScroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        } else {
            // VIEW 2: Diagram Timeline View
            val tlScroll = HorizontalScrollView(this)
            playerTimelineHost = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            refreshTimelineBlocks(song, lastChordIdx.coerceAtLeast(0))
            tlScroll.addView(playerTimelineHost)
            root.addView(tlScroll)
            root.addView(space(6))

            val activeChord = displayChord(song.chordTimeline.getOrNull(lastChordIdx.coerceAtLeast(0))?.chord ?: song.key)
            val voicing = ChordEngine.getVoicings(activeChord).firstOrNull() ?: ChordEngine.getVoicings("Am").first()
            playerFretboard = WoodenFretboardView(this).apply {
                this.voicing = voicing
                onStringPluck = { strIdx ->
                    val f = ChordEngine.frequenciesFor(this.voicing.frets)[strIdx]
                    if (f > 0f) {
                        hapticTick()
                        AcousticSynth.pluck(f)
                        highlightedString = strIdx
                        handler.postDelayed({ highlightedString = -1 }, 400L)
                    }
                }
            }
            root.addView(playerFretboard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            playerKaraokeTv = styledText(song.lyricLines.firstOrNull()?.text ?: song.titleNative, 16f, emerald, true).apply {
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(6), dp(8), dp(6))
            }
            root.addView(playerKaraokeTv)
        }

        // Thumb-zone Waveform Scrubber + Controls
        val dur = (mediaPlayer?.duration?.takeIf { isMpPrepared } ?: song.durationMs.toInt()).coerceAtLeast(1)
        playerScrubber = WaveformScrubberView(this).apply {
            peaks = song.peaks
            abEnabled = abLoopEnabled
            abStart = abStartMs.toFloat() / dur
            abEnd = abEndMs.toFloat() / dur
            onSeek = { frac ->
                if (isMpPrepared) mediaPlayer?.seekTo((frac * dur).toInt())
            }
        }
        root.addView(playerScrubber, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)))

        val timeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val abStatus = styledText(if (abLoopEnabled) "[A] ${fmtMs(abStartMs)} - [B] ${fmtMs(abEndMs)} Loop" else "Tap chords for diagram", 11f, if (abLoopEnabled) amber else textMuted, false)
        playerTimeTv = styledText("00:00 / ${fmtMs(dur)}", 11f, textMuted, false)
        timeRow.addView(abStatus, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        timeRow.addView(playerTimeTv)
        root.addView(timeRow)
        root.addView(space(6))

        // Quick Transpose / Capo / Speed row
        val quick = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        quick.addView(pillChip("Key -", surfaceTeal, textPrimary) { transposeSemi = (transposeSemi - 1).coerceIn(-6, 6); renderRoot() })
        quick.addView(pillChip("Key +", surfaceTeal, textPrimary) { transposeSemi = (transposeSemi + 1).coerceIn(-6, 6); renderRoot() })
        quick.addView(pillChip("Capo ${if (capoEnabled) capoFret else 0}", surfaceTeal, textPrimary) {
            capoFret = (capoFret + 1) % 8; capoEnabled = capoFret > 0; renderRoot()
        })
        quick.addView(pillChip("${playbackSpeed}x", deepTeal, emerald) {
            val next = when {
                playbackSpeed < 0.9f -> 1.0f
                playbackSpeed < 1.15f -> 1.25f
                else -> 0.85f
            }
            applySpeed(next)
            renderRoot()
        })
        root.addView(quick)
        root.addView(space(8))

        // Transport bar
        val trans = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        trans.addView(pillChip("⏮", cardSlate, textPrimary) { openSongInPlayer(store.songs[(currentSongIndex - 1 + store.songs.size) % store.songs.size].id) })
        trans.addView(pillChip("-5s", cardSlate, textPrimary) { if (isMpPrepared) mediaPlayer?.seekTo(((mediaPlayer?.currentPosition ?: 0) - 5000).coerceAtLeast(0)) })
        playerPlayBtn = Button(this).apply {
            text = if (mediaPlayer?.isPlaying == true) "Pause" else "Play"
            setTextColor(bgObsidian)
            typeface = Typeface.create(chakmaFont, Typeface.BOLD)
            background = roundBg(emerald, 24f)
            setPadding(dp(24), dp(10), dp(24), dp(10))
            setOnClickListener { togglePlayback() }
        }
        trans.addView(playerPlayBtn)
        trans.addView(pillChip("+5s", cardSlate, textPrimary) { if (isMpPrepared) mediaPlayer?.seekTo((mediaPlayer?.currentPosition ?: 0) + 5000) })
        trans.addView(pillChip(if (isLooping) "Loop ON" else "Loop", cardSlate, if (isLooping) amber else textMuted) {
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
                background = roundBg(if (isAct) deepTeal else cardSlate, 12f)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                setOnClickListener { if (isMpPrepared) mediaPlayer?.seekTo(line.startMs.toInt()) }
            }
            val chRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            line.chords.forEach { raw ->
                val shown = displayChord(raw)
                chRow.addView(pillChip(shown, surfaceTeal, emerald) { showChordPopover(shown) })
            }
            card.addView(chRow)
            card.addView(space(4))
            card.addView(styledText(line.text, 15f, if (isAct) emerald else textPrimary, isAct))
            box.addView(card)
            box.addView(space(8))
        }
    }

    private fun refreshTimelineBlocks(song: SongTrack, activeIdx: Int) {
        val host = playerTimelineHost ?: return
        host.removeAllViews()
        song.chordTimeline.forEachIndexed { idx, entry ->
            val act = idx == activeIdx
            val shown = displayChord(entry.chord)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = roundBg(if (act) deepTeal else cardSlate, 12f)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { showChordPopover(shown) }
            }
            card.addView(styledText(shown, 16f, if (act) emerald else textPrimary, true))
            card.addView(styledText(if (act) "Active · ${entry.beatCount}b" else "${entry.beatCount} beats", 10.5f, if (act) emerald else textMuted, false))
            host.addView(card, LinearLayout.LayoutParams(dp(92), ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, dp(8), 0) })
        }
    }

    private fun showChordPopover(chord: String) {
        val voicings = ChordEngine.getVoicings(chord)
        var vIdx = 0
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(cardSlate)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        val titleTv = styledText("$chord fingering — Voice #1", 15f, textPrimary, true)
        val board = WoodenFretboardView(this).apply { voicing = voicings[0] }
        val cycleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        if (voicings.size > 1) {
            cycleRow.addView(pillChip("◀ Prev Voice", surfaceTeal, emerald) {
                vIdx = (vIdx - 1 + voicings.size) % voicings.size
                board.voicing = voicings[vIdx]
                titleTv.text = "$chord fingering — Voice #${vIdx + 1}"
            })
            cycleRow.addView(pillChip("Next Voice ▶", surfaceTeal, emerald) {
                vIdx = (vIdx + 1) % voicings.size
                board.voicing = voicings[vIdx]
                titleTv.text = "$chord fingering — Voice #${vIdx + 1}"
            })
        }
        val strumBtn = pillChip("🔊 Strum Chord", emerald, bgObsidian) {
            hapticTick()
            AcousticSynth.strum(voicings[vIdx])
        }
        wrap.addView(titleTv)
        wrap.addView(space(6))
        wrap.addView(cycleRow)
        wrap.addView(board, LinearLayout.LayoutParams(dp(260), dp(210)))
        wrap.addView(space(8))
        wrap.addView(strumBtn)
        AlertDialog.Builder(this).setView(wrap).setPositiveButton("Close", null).show()
    }

    private fun showPracticeToolkitDialog() {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cardSlate)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        col.addView(styledText("Musician Practice Toolkit", 17f, emerald, true))
        col.addView(space(10))
        col.addView(styledText("Transpose (-6..+6) & Capo", 13f, textPrimary, true))
        val trRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        trRow.addView(pillChip("Key -1", surfaceTeal, textPrimary) { transposeSemi = (transposeSemi - 1).coerceIn(-6, 6); renderRoot() })
        trRow.addView(pillChip("Key +1", surfaceTeal, textPrimary) { transposeSemi = (transposeSemi + 1).coerceIn(-6, 6); renderRoot() })
        trRow.addView(pillChip("Reset", surfaceTeal, amber) { transposeSemi = 0; capoFret = 0; capoEnabled = false; renderRoot() })
        col.addView(trRow)
        col.addView(space(10))

        col.addView(styledText("A-B Loop Practice", 13f, textPrimary, true))
        val abRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        abRow.addView(pillChip("Set A", surfaceTeal, emerald) {
            abStartMs = mediaPlayer?.currentPosition ?: 0
            abLoopEnabled = true
            renderRoot()
        })
        abRow.addView(pillChip("Set B", surfaceTeal, emerald) {
            abEndMs = (mediaPlayer?.currentPosition ?: (abStartMs + 15000)).coerceAtLeast(abStartMs + 2000)
            abLoopEnabled = true
            renderRoot()
        })
        abRow.addView(pillChip(if (abLoopEnabled) "Loop OFF" else "Loop ON", deepTeal, amber) {
            abLoopEnabled = !abLoopEnabled
            renderRoot()
        })
        col.addView(abRow)
        col.addView(space(10))

        val clickSwitch = Switch(this).apply {
            text = "Metronome Click-Track Overlay"
            setTextColor(textPrimary)
            isChecked = clickOverlayOn
            setOnCheckedChangeListener { _, checked ->
                clickOverlayOn = checked
                if (checked) {
                    metroBeat = 1
                    handler.post(metroTick)
                } else if (!metroRunning) {
                    handler.removeCallbacks(metroTick)
                }
            }
        }
        col.addView(clickSwitch)
        AlertDialog.Builder(this).setView(col).setPositiveButton("Done", null).show()
    }

    // =========================================================================
    // 6. SHARE LYRICS & CHORDS SUBMISSION SCREEN
    // =========================================================================
    private fun buildSubmitScreen(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(14), dp(16), dp(24)) }

        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(pillChip("← Back", cardSlate, textPrimary) { screenOverlay = 0; renderRoot() })
        top.addView(styledText("  Share Lyrics & Chords", 17f, textPrimary, true))
        col.addView(top)
        col.addView(space(10))
        col.addView(styledText("Submit Indigenous Songs", 19f, textPrimary, true))
        col.addView(styledText("Help preserve Indigenous lyrics & chord sheets", 12f, textMuted, false))
        col.addView(space(12))

        val photoLabel = styledText("Lyrics pages · ${pickedPhotoUris.size}/10", 13f, textPrimary, true)
        col.addView(photoLabel)
        col.addView(space(6))
        col.addView(pillChip("+ Add Photo / Camera Sheet", surfaceTeal, emerald) {
            if (pickedPhotoUris.size < 10) {
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "image/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
                startActivityForResult(Intent.createChooser(intent, "Select Lyric Sheet Photo"), 202)
            }
        })
        col.addView(space(12))

        val songEd = EditText(this).apply {
            hint = "Song name (e.g., Rangamati Mon)"
            setText(subSongName); setHintTextColor(textMuted); setTextColor(textPrimary); typeface = chakmaFont
            background = roundBg(cardSlate, 10f); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val artEd = EditText(this).apply {
            hint = "Artist / Community"
            setText(subArtist); setHintTextColor(textMuted); setTextColor(textPrimary); typeface = chakmaFont
            background = roundBg(cardSlate, 10f); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val albEd = EditText(this).apply {
            hint = "Album (Optional)"
            setText(subAlbum); setHintTextColor(textMuted); setTextColor(textPrimary); typeface = chakmaFont
            background = roundBg(cardSlate, 10f); setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val langBtn = pillChip("Language / Community: $subLanguage ▾", cardSlate, emerald) {
            val langs = arrayOf("Chakma (চাকমা)", "Marma (মারমা)", "Tripura (ত্রিপুরা)", "Santali", "Garo", "Tanchangya")
            AlertDialog.Builder(this).setTitle("Language / Community").setItems(langs) { _, w ->
                subLanguage = langs[w]; renderRoot()
            }.show()
        }
        val lyrEd = EditText(this).apply {
            hint = "Paste lyrics & chords here (Optional)"
            setText(subLyrics); setHintTextColor(textMuted); setTextColor(textPrimary); typeface = chakmaFont
            minLines = 4; gravity = Gravity.TOP
            background = roundBg(cardSlate, 10f); setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        col.addView(songEd); col.addView(space(8))
        col.addView(artEd); col.addView(space(8))
        col.addView(albEd); col.addView(space(8))
        col.addView(langBtn); col.addView(space(10))
        col.addView(lyrEd); col.addView(space(10))
        col.addView(styledText("🔒 Submissions are secure and reviewed by admins for verification before being added to the catalog.", 11.5f, textMuted, false))
        col.addView(space(14))

        col.addView(
            Button(this).apply {
                text = "✓ Submit to Admin Review"
                setTextColor(bgObsidian)
                typeface = Typeface.create(chakmaFont, Typeface.BOLD)
                background = roundBg(emerald, 24f)
                setOnClickListener {
                    subSongName = songEd.text.toString().trim()
                    subArtist = artEd.text.toString().trim()
                    subAlbum = albEd.text.toString().trim()
                    subLyrics = lyrEd.text.toString().trim()
                    if (subSongName.isEmpty() || subArtist.isEmpty()) {
                        Toast.makeText(this@MainActivity, "Enter Song name & Artist", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                    store.saveSubmission(
                        SubmissionItem(
                            id = "sub_${System.currentTimeMillis()}",
                            songName = subSongName,
                            artistCommunity = subArtist,
                            album = subAlbum,
                            language = subLanguage,
                            lyricsText = subLyrics,
                            photoCount = pickedPhotoUris.size,
                        ),
                    )
                    subSongName = ""; subArtist = ""; subAlbum = ""; subLyrics = ""; pickedPhotoUris.clear()
                    Toast.makeText(this@MainActivity, "Submitted for Admin Review!", Toast.LENGTH_LONG).show()
                    screenOverlay = 0
                    renderRoot()
                }
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)),
        )
        scroll.addView(col)
        return scroll
    }

    // =========================================================================
    // AUDIO PLAYBACK & BULK DOWNLOAD HELPERS
    // =========================================================================
    private fun openSongInPlayer(songId: String) {
        val idx = store.songs.indexOfFirst { it.id == songId }.coerceAtLeast(0)
        currentSongIndex = idx
        val song = store.songs[idx]
        store.markPlayed(song.id)
        capoFret = song.recommendedCapo
        capoEnabled = capoFret > 0
        transposeSemi = 0
        lastChordIdx = -1
        lastLyricLineIdx = -1
        screenOverlay = 1
        startAudioForSong(song)
        renderRoot()
    }

    private fun startAudioForSong(song: SongTrack) {
        isMpPrepared = false
        runCatching { mediaPlayer?.release() }
        val mp = MediaPlayer()
        mediaPlayer = mp
        mp.isLooping = isLooping
        mp.setOnPreparedListener {
            isMpPrepared = true
            applySpeed(playbackSpeed)
            it.start()
            playerPlayBtn?.text = "Pause"
        }
        mp.setOnCompletionListener {
            if (!isLooping) {
                val nextId = store.songs[(currentSongIndex + 1) % store.songs.size].id
                openSongInPlayer(nextId)
            }
        }
        runCatching {
            val offline = store.offlineFile(song.id)
            when {
                offline.exists() && offline.length() > 0L -> {
                    mp.setDataSource(offline.absolutePath)
                    mp.prepare()
                }
                song.assetPath != null -> {
                    val afd = assets.openFd(song.assetPath)
                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    mp.prepare()
                }
                !song.remoteUrl.isNullOrBlank() -> {
                    mp.setDataSource(song.remoteUrl)
                    mp.prepareAsync()
                }
            }
        }
    }

    private fun togglePlayback() {
        val mp = mediaPlayer ?: run {
            startAudioForSong(currentSong())
            return
        }
        if (!isMpPrepared) return
        if (mp.isPlaying) {
            mp.pause()
            playerPlayBtn?.text = "Play"
        } else {
            mp.start()
            playerPlayBtn?.text = "Pause"
        }
    }

    private fun applySpeed(spd: Float) {
        playbackSpeed = spd
        if (android.os.Build.VERSION.SDK_INT >= 23 && isMpPrepared) {
            runCatching {
                val mp = mediaPlayer ?: return
                mp.playbackParams = mp.playbackParams.setSpeed(spd)
            }
        }
    }

    private fun startBulkDownload() {
        val pending = store.songs.filter { !store.isDownloaded(it) }
        if (pending.isEmpty()) return
        isBulkDownloading = true
        bulkDone = 0
        bulkTotal = pending.size
        selectTab(0)
        Thread {
            pending.forEach { song ->
                store.downloadSongBlocking(song)
                bulkDone++
                handler.post {
                    bulkProgressBar?.progress = (bulkDone * 100 / bulkTotal.coerceAtLeast(1))
                    bulkStatusTv?.text = "$bulkDone / $bulkTotal songs cached"
                }
            }
            isBulkDownloading = false
            handler.post { selectTab(0) }
        }.start()
    }

    private fun currentSong(): SongTrack = store.songs.getOrElse(currentSongIndex) { store.songs.first() }

    private fun displayChord(raw: String): String {
        val tr = ChordEngine.transpose(raw, transposeSemi)
        return if (capoEnabled && capoFret > 0) ChordEngine.applyCapo(tr, capoFret) else tr
    }

    private fun tempoMarking(bpm: Int): String = when (bpm) {
        in 0..59 -> "Largo"
        in 60..75 -> "Adagio"
        in 76..99 -> "Andante"
        in 100..119 -> "Allegretto"
        in 120..155 -> "Allegro"
        else -> "Presto"
    }

    @Suppress("DEPRECATION")
    private fun hapticTick() {
        runCatching { vibrator?.vibrate(20L) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            if (currentTab == 2 && toolsSubTab == 0) selectTab(2)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 202 && resultCode == RESULT_OK && data != null) {
            val clip = data.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) {
                    if (pickedPhotoUris.size < 10) pickedPhotoUris.add(clip.getItemAt(i).uri.toString())
                }
            } else {
                val u: Uri? = data.data
                if (u != null && pickedPhotoUris.size < 10) pickedPhotoUris.add(u.toString())
            }
            if (screenOverlay == 2) renderRoot()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        tunerController.stop()
        metroRunning = false
        clickOverlayOn = false
        handler.removeCallbacksAndMessages(null)
        runCatching { mediaPlayer?.release() }
    }

    // =========================================================================
    // UI FACTORY HELPERS
    // =========================================================================
    private fun songRowCard(s: SongTrack, onClick: () -> Unit): View {
        val dl = store.isDownloaded(s)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(cardSlate, 12f)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener { onClick() }
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(
            styledText(s.titleNative, 15f, if (dl) emerald else textPrimary, true).apply {
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        top.addView(styledText(if (dl) " ✓ Offline " else " Stream ", 10f, if (dl) bgObsidian else amber, true).apply {
            background = roundBg(if (dl) emerald else Color.parseColor("#3B2B0A"), 8f)
            setPadding(dp(6), dp(2), dp(6), dp(2))
        })
        row.addView(top)
        row.addView(styledText("${s.title} · ${s.artist} · Key: ${s.key}", 11.5f, textMuted, false))
        return row
    }

    private fun simpleCatalogRow(title: String, sub: String, onClick: () -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(cardSlate, 12f)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { onClick() }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(styledText(title, 14f, textPrimary, true))
        col.addView(styledText(sub, 11.5f, textMuted, false))
        row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(styledText("›", 20f, emerald, true))
        return row
    }

    private fun categoryCard(title: String, count: String, onClick: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(cardSlate, 14f)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { onClick() }
            addView(styledText(title, 13.5f, textPrimary, true))
            addView(styledText(count, 12f, emerald, true))
        }

    private fun pegBtn(label: String, onClick: () -> Unit): TextView =
        styledText(label, 12f, textPrimary, true).apply {
            gravity = Gravity.CENTER
            background = roundBg(cardSlate, 24f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setOnClickListener { onClick() }
        }

    private fun pillChip(label: String, bg: Int, fg: Int, onClick: () -> Unit): TextView =
        styledText(label, 12f, fg, true).apply {
            background = roundBg(bg, 16f)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(0, 0, dp(6), 0)
            }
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

    private fun space(hDp: Int): View = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(hDp)) }
    private fun spaceW(wDp: Int): View = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(wDp), 1) }
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun fmtMs(ms: Int): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%02d:%02d".format(s / 60, s % 60)
    }
}
