package app.lyirichord.core.database.seed

import android.content.Context
import app.lyirichord.core.database.entity.SetlistEntity
import app.lyirichord.core.database.entity.SongEntity
import app.lyirichord.core.database.model.ChordTimelineEntry
import app.lyirichord.core.database.model.LyricChord
import app.lyirichord.core.database.model.LyricLine
import app.lyirichord.core.database.model.Song
import app.lyirichord.core.database.model.SongMedia
import app.lyirichord.core.database.model.SongMetadata
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class ChakmaXoManifest(
    val pack_name: String = "",
    val total_size: Long = 0L,
    val track_count: Int = 0,
    val tracks: List<ChakmaXoTrack> = emptyList(),
)

@Serializable
private data class ChakmaXoTrack(
    val filename: String,
    val title: String,
    val size: Long,
    val sha256: String = "",
    val url: String,
)

/**
 * Rich offline-first Indigenous catalog seed data including:
 * - Featured multi-community tracks (Chakma, Marma, Tripura, Santali, Garo, Tanchangya)
 * - All 12 built-in offline ChakmaXo Keyboard tracks (`asset:///music/track_01..12.ogg`)
 * - All 190 ChakmaXo Audio Song Pack tracks from `assets/chakma_music_manifest.json`
 */
object SeedCatalog {

    private val json = Json { ignoreUnknownKeys = true }

    private fun samplePeaks(seed: Int): List<Float> =
        List(56) { idx ->
            val v = kotlin.math.abs(kotlin.math.sin((idx + seed * 3) * 0.42f)) * 0.72f + 0.18f
            v.coerceIn(0.15f, 0.96f)
        }

    private fun defaultChordProgression(key: String, durationMs: Long): List<ChordTimelineEntry> {
        val chords = when (key) {
            "G" -> listOf("G", "Em", "C", "D")
            "Em" -> listOf("Em", "C", "G", "D")
            "C" -> listOf("C", "Am", "F", "G")
            "D" -> listOf("D", "Bm", "G", "A")
            else -> listOf("Am", "C", "G", "F")
        }
        val step = 4_500L
        val count = ((durationMs.coerceAtMost(36_000L)) / step).toInt().coerceAtLeast(4)
        return List(count) { idx ->
            ChordTimelineEntry(
                startMs = idx * step,
                endMs = (idx + 1) * step,
                chord = chords[idx % chords.size],
                beatCount = 4,
            )
        }
    }

    private data class BuiltinChakmaTrack(
        val id: String,
        val assetPath: String,
        val title: String,
        val titleNative: String,
        val durationMs: Long,
        val sizeBytes: Long,
        val key: String,
        val bpm: Int,
    )

    private val builtinChakmaXoTracks = listOf(
        BuiltinChakmaTrack("cxo_builtin_01", "asset:///music/track_01.ogg", "Ma Koch Pana", "𑄟 𑄇𑄬𑅅𑄌𑄴𑄛𑄚𑄳𑄦 𑄥𑄚𑄴 𑄥𑄧𑄁𑄥𑄢𑄧𑄖𑄴 𑄇𑄨𑄌𑄴𑄍𑄪 𑄚𑄬𑄭", 202_298L, 387_282L, "Am", 98),
        BuiltinChakmaTrack("cxo_builtin_02", "asset:///music/track_02.ogg", "Champak Nogorottun Ekkan Sambat", "𑄌𑄧𑄟𑄴𑄛𑄧𑄇𑄴 𑄚𑄧𑄉𑄧𑄢𑄧𑄖𑄴𑄗𑄪𑄚𑄴 𑄃𑄬𑄇𑄴𑅅𑄚𑄴 𑄥𑄟𑄴𑄝𑄖𑄴", 283_226L, 596_783L, "G", 104),
        BuiltinChakmaTrack("cxo_builtin_03", "asset:///music/track_03.ogg", "Monot Mor Leha Ahe Khil Chadigang", "𑄟𑄧𑄚𑅅𑄚𑄧𑄖𑄴 𑄟𑄧𑄢𑄴 𑄣𑄬𑄊 𑄃𑄊𑄬 𑄈𑄨𑄣𑄴 𑄌𑄘𑄨𑄉𑄋𑄴", 231_843L, 466_056L, "C", 96),
        BuiltinChakmaTrack("cxo_builtin_04", "asset:///music/track_04.ogg", "Jimit Jimit Junhi Jole", "𑄏𑄨𑄟𑄨𑄖𑄴 𑄏𑄨𑄟𑄨𑄖𑄴 𑄎𑄪𑄚𑄳𑄦𑄨 𑄎𑄧𑄣𑄬", 251_408L, 503_752L, "Am", 108),
        BuiltinChakmaTrack("cxo_builtin_05", "asset:///music/track_05.ogg", "Atte Elo Ek Raja", "𑄃𑄬𑄖𑄴𑄗𑄬 𑄃𑄬𑄣𑄧 𑄃𑄬𑄇𑄴 𑄢𑄎", 276_382L, 545_651L, "Em", 102),
        BuiltinChakmaTrack("cxo_builtin_06", "asset:///music/track_06.ogg", "Yei Bheilok Ek Somore Yei", "𑄡𑄬𑄬𑄭 𑄞𑄬𑄬𑄭𑄣𑄧𑄇𑄴 𑄃𑄬𑄇𑄴 𑄥𑄧𑄟𑄢𑄬 𑄡𑄬𑄬𑄭", 254_282L, 474_642L, "G", 94),
        BuiltinChakmaTrack("cxo_builtin_07", "asset:///music/track_07.ogg", "Kelle Adikke Sobonot Dekhyong", "𑄇𑄬𑄬𑄣𑄳𑄠𑄬 𑄃𑄘𑄨𑄇𑄳𑄠𑄬𑄬 𑄥𑄧𑄝𑄧𑄚𑄧𑄖𑄴 𑄘𑄬𑄈𑄳𑄠𑄧𑄁", 354_618L, 766_280L, "D", 92),
        BuiltinChakmaTrack("cxo_builtin_08", "asset:///music/track_08.ogg", "Goi Goi Mui Yanghor Ee Potonodi", "𑄉𑄭 𑄉𑄭 𑄟𑄪𑄭 𑄡𑄋𑄳𑄦𑄧𑄢𑄴 𑄃𑄬𑄬 𑄛𑄧𑄖𑄴𑅅𑄚𑄧𑄘𑄨", 296_739L, 612_003L, "Am", 100),
        BuiltinChakmaTrack("cxo_builtin_09", "asset:///music/track_09.ogg", "Gengkhuli Belabo Lo Lo Lo Tuli", "𑄉𑄬𑄬𑄁𑄈𑄪𑄣𑄨 𑄝𑄬𑄣𑄝𑄮 𑄣𑄧 𑄣𑄧 𑄣𑄧 𑄖𑄪𑄣𑄩", 247_766L, 502_191L, "C", 110),
        BuiltinChakmaTrack("cxo_builtin_10", "asset:///music/track_10.ogg", "Ee Jagar Madi Chigen Danghor Chhorachhori", "𑄃𑄬𑄬 𑄎𑄉𑄢𑄴 𑄟𑄘𑄨 𑄌𑄨𑄉𑄬𑅅𑄚𑄴 𑄘𑄋𑄳𑄦𑄧𑄢𑄴 𑄍𑄧𑄢𑄍𑄧𑄢𑄨", 277_766L, 569_710L, "G", 106),
        BuiltinChakmaTrack("cxo_builtin_11", "asset:///music/track_11.ogg", "Purono Dinor Purono Kodha", "𑄛𑄪𑄢𑄬𑅅𑄚𑄬𑅅 𑄘𑄨𑄚𑄮𑄢𑄴 𑄛𑄪𑄢𑄬𑅅𑄚𑄧 𑄇𑄧𑄙", 307_519L, 591_976L, "Em", 96),
        BuiltinChakmaTrack("cxo_builtin_12", "asset:///music/track_12.ogg", "Amha Dechan Murhemurhi", "𑄃𑄟𑄳𑄦 𑄘𑄬𑄌𑄴𑅅𑄚𑄴 𑄟𑄪𑄢𑄳𑄦𑄬𑅅𑄟𑄪𑄢𑄳𑄦𑄨", 362_324L, 742_345L, "Am", 104),
    )

    fun initialSongs(context: Context? = null): List<SongEntity> {
        val baseSongs = featuredSongs() + chakmaXoBuiltinEntities()
        val manifestSongs = context?.let { loadChakmaXoManifestSongs(it) }.orEmpty()
        return (baseSongs + manifestSongs).distinctBy { it.id }
    }

    private fun chakmaXoBuiltinEntities(): List<SongEntity> =
        builtinChakmaXoTracks.mapIndexed { idx, track ->
            val timeline = defaultChordProgression(track.key, track.durationMs)
            SongEntity.fromDomainSong(
                Song(
                    id = track.id,
                    metadata = SongMetadata(
                        title = track.title,
                        titleNative = track.titleNative,
                        artist = "ChakmaXo Classic",
                        artistNative = "𑄌𑄋𑄧𑄟𑄇𑄴𑄥𑄮",
                        album = "ChakmaXo Keyboard Offline Pack",
                        community = "Chakma",
                        languageCode = "ccp",
                        genre = "Chakma Traditional",
                        bpm = track.bpm,
                        timeSignature = "4/4",
                        defaultKey = track.key,
                        recommendedCapo = 0,
                        durationMs = track.durationMs,
                    ),
                    media = SongMedia(
                        audioUrl = track.assetPath,
                        fallbackAudioUrl = track.assetPath,
                        codec = "Ogg Vorbis · Built-in",
                        compressedSizeBytes = track.sizeBytes,
                        coverArtUrl = "",
                        waveformPeaks = samplePeaks(10 + idx),
                    ),
                    chordTimeline = timeline,
                    lyricLines = listOf(
                        LyricLine(
                            startMs = 0L,
                            endMs = 9_000L,
                            text = track.titleNative,
                            chords = listOf(LyricChord(0, track.key)),
                        ),
                        LyricLine(
                            startMs = 9_000L,
                            endMs = 18_000L,
                            text = "${track.title} · Built-in ChakmaXo Track",
                            chords = listOf(LyricChord(0, timeline.getOrNull(1)?.chord ?: track.key)),
                        ),
                        LyricLine(
                            startMs = 18_000L,
                            endMs = 27_000L,
                            text = "Play along with chord timeline & fretboard",
                            chords = listOf(LyricChord(0, timeline.getOrNull(2)?.chord ?: track.key)),
                        ),
                    ),
                ),
                isFavorite = idx < 3,
                isDownloaded = true,
                lastPlayedAt = if (idx == 0) System.currentTimeMillis() - 30_000L else 0L,
            )
        }

    private fun loadChakmaXoManifestSongs(context: Context): List<SongEntity> = runCatching {
        val raw = context.assets.open("chakma_music_manifest.json").bufferedReader().use { it.readText() }
        val parsed = json.decodeFromString<ChakmaXoManifest>(raw)
        val keys = listOf("Am", "G", "C", "Em", "D")
        parsed.tracks.mapIndexed { idx, track ->
            val key = keys[idx % keys.size]
            val estimatedDurationMs = 210_000L + (idx % 5) * 18_000L
            val timeline = defaultChordProgression(key, estimatedDurationMs)
            val slug = track.filename.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
            SongEntity.fromDomainSong(
                Song(
                    id = "cxo_pack_${idx + 1}_$slug",
                    metadata = SongMetadata(
                        title = track.title.ifBlank { track.filename.removeSuffix(".ogg") },
                        titleNative = track.title.ifBlank { track.filename.removeSuffix(".ogg") },
                        artist = inferArtistFromFilename(track.filename),
                        artistNative = "চাকমা সংগীত",
                        album = parsed.pack_name.ifBlank { "Chakma Audio Song Pack" },
                        community = "Chakma",
                        languageCode = "ccp",
                        genre = "Chakma Folk & Modern",
                        bpm = 96 + (idx % 4) * 6,
                        timeSignature = "4/4",
                        defaultKey = key,
                        recommendedCapo = 0,
                        durationMs = estimatedDurationMs,
                    ),
                    media = SongMedia(
                        audioUrl = track.url,
                        fallbackAudioUrl = track.url,
                        codec = "Ogg Vorbis · ChakmaXo Pack",
                        compressedSizeBytes = track.size,
                        coverArtUrl = "",
                        waveformPeaks = samplePeaks(30 + idx),
                    ),
                    chordTimeline = timeline,
                    lyricLines = listOf(
                        LyricLine(
                            startMs = 0L,
                            endMs = 9_000L,
                            text = track.title,
                            chords = listOf(LyricChord(0, key)),
                        ),
                        LyricLine(
                            startMs = 9_000L,
                            endMs = 18_000L,
                            text = "${inferArtistFromFilename(track.filename)} · ChakmaXo Audio Song Pack",
                            chords = listOf(LyricChord(0, timeline.getOrNull(1)?.chord ?: key)),
                        ),
                    ),
                ),
                isFavorite = false,
                isDownloaded = false,
            )
        }
    }.getOrDefault(emptyList())

    private fun inferArtistFromFilename(filename: String): String {
        val lower = filename.lowercase()
        return when {
            "kalayan" in lower || "kalayon" in lower -> "Kalayan Chakma"
            "banashri" in lower -> "Banashri Chakma"
            "ranjit" in lower -> "Ranjit Dewan"
            "pancham" in lower -> "Pancham Chakma"
            "cunchu" in lower -> "Cunchu Chakma"
            else -> "ChakmaXo Artist"
        }
    }

    private fun featuredSongs(): List<SongEntity> = listOf(
        SongEntity.fromDomainSong(
            Song(
                id = "chiga_segen_01",
                metadata = SongMetadata(
                    title = "Chiga Segen",
                    titleNative = "চিগা সেগেন",
                    artist = "Pancham Chakma",
                    artistNative = "পঞ্চম চাকমা",
                    album = "Rangamati Acoustic",
                    community = "Chakma",
                    languageCode = "ccp",
                    genre = "Chakma Folk Rock",
                    bpm = 108,
                    timeSignature = "4/4",
                    defaultKey = "Am",
                    recommendedCapo = 2,
                    durationMs = 225_000L,
                ),
                media = SongMedia(
                    audioUrl = "asset:///music/track_10.ogg",
                    fallbackAudioUrl = "asset:///music/track_10.ogg",
                    codec = "Ogg Vorbis · Offline",
                    compressedSizeBytes = 569_710L,
                    coverArtUrl = "",
                    waveformPeaks = samplePeaks(1),
                ),
                chordTimeline = listOf(
                    ChordTimelineEntry(0L, 4500L, "Am", 4),
                    ChordTimelineEntry(4500L, 9000L, "C", 4),
                    ChordTimelineEntry(9000L, 13500L, "G", 4),
                    ChordTimelineEntry(13500L, 18000L, "F", 4),
                    ChordTimelineEntry(18000L, 22500L, "Am", 4),
                    ChordTimelineEntry(22500L, 27000L, "C", 4),
                    ChordTimelineEntry(27000L, 31500L, "G", 4),
                    ChordTimelineEntry(31500L, 36000L, "Fmaj7", 4),
                ),
                lyricLines = listOf(
                    LyricLine(
                        startMs = 0L,
                        endMs = 9000L,
                        text = "Mor chokhe dhorile meghe...",
                        chords = listOf(LyricChord(0, "Am"), LyricChord(11, "C")),
                    ),
                    LyricLine(
                        startMs = 9000L,
                        endMs = 18000L,
                        text = "Moner bhitorke chiga segen ronge rangiye...",
                        chords = listOf(
                            LyricChord(0, "Am"),
                            LyricChord(15, "C"),
                            LyricChord(27, "G"),
                            LyricChord(33, "F"),
                        ),
                    ),
                    LyricLine(
                        startMs = 18000L,
                        endMs = 27000L,
                        text = "Jajabor ponkhi ure chole gane gane...",
                        chords = listOf(
                            LyricChord(0, "C"),
                            LyricChord(15, "G"),
                            LyricChord(25, "Am"),
                        ),
                    ),
                    LyricLine(
                        startMs = 27000L,
                        endMs = 36000L,
                        text = "Pahari hawaay bheshe jay mor mon...",
                        chords = listOf(
                            LyricChord(0, "G"),
                            LyricChord(18, "Fmaj7"),
                            LyricChord(29, "Am"),
                        ),
                    ),
                ),
            ),
            isFavorite = true,
            isDownloaded = true,
            lastPlayedAt = System.currentTimeMillis() - 60_000L,
        ),
        SongEntity.fromDomainSong(
            Song(
                id = "amae_maching",
                metadata = SongMetadata(
                    title = "Amae",
                    titleNative = "আমায়ে",
                    artist = "Maching Marma",
                    artistNative = "মাচিং মার্মা",
                    album = "Bandarban Echoes",
                    community = "Marma",
                    languageCode = "mrh",
                    genre = "Marma Acoustic",
                    bpm = 96,
                    timeSignature = "4/4",
                    defaultKey = "G",
                    recommendedCapo = 0,
                    durationMs = 198_000L,
                ),
                media = SongMedia(
                    audioUrl = "asset:///music/track_02.ogg",
                    fallbackAudioUrl = "asset:///music/track_02.ogg",
                    codec = "Ogg Vorbis · Offline",
                    compressedSizeBytes = 596_783L,
                    coverArtUrl = "",
                    waveformPeaks = samplePeaks(2),
                ),
                chordTimeline = listOf(
                    ChordTimelineEntry(0L, 5000L, "G", 4),
                    ChordTimelineEntry(5000L, 10000L, "Em", 4),
                    ChordTimelineEntry(10000L, 15000L, "C", 4),
                    ChordTimelineEntry(15000L, 20000L, "D", 4),
                ),
                lyricLines = listOf(
                    LyricLine(0L, 10000L, "Amae rong dhali de paharer buke...", listOf(LyricChord(0, "G"), LyricChord(18, "Em"))),
                    LyricLine(10000L, 20000L, "Sangu nodir jole bheshe ashe gaan...", listOf(LyricChord(0, "C"), LyricChord(21, "D"))),
                ),
            ),
            isFavorite = true,
            isDownloaded = true,
            lastPlayedAt = System.currentTimeMillis() - 120_000L,
        ),
        SongEntity.fromDomainSong(
            Song(
                id = "phool_gadhon",
                metadata = SongMetadata(
                    title = "Phool Gadhon",
                    titleNative = "ফুল গাথন",
                    artist = "Tushar Tripura",
                    artistNative = "তুষার ত্রিপুরা",
                    album = "Khagrachari Strings",
                    community = "Tripura",
                    languageCode = "trp",
                    genre = "Tripura Folk",
                    bpm = 112,
                    timeSignature = "3/4",
                    defaultKey = "Em",
                    recommendedCapo = 3,
                    durationMs = 210_000L,
                ),
                media = SongMedia(
                    audioUrl = "asset:///music/track_03.ogg",
                    fallbackAudioUrl = "asset:///music/track_03.ogg",
                    codec = "Ogg Vorbis · Offline",
                    compressedSizeBytes = 466_056L,
                    coverArtUrl = "",
                    waveformPeaks = samplePeaks(3),
                ),
                chordTimeline = listOf(
                    ChordTimelineEntry(0L, 4200L, "Em", 3),
                    ChordTimelineEntry(4200L, 8400L, "C", 3),
                    ChordTimelineEntry(8400L, 12600L, "G", 3),
                    ChordTimelineEntry(12600L, 16800L, "D", 3),
                ),
                lyricLines = listOf(
                    LyricLine(0L, 8400L, "Baisabi sokale phool gadhon...", listOf(LyricChord(0, "Em"), LyricChord(15, "C"))),
                    LyricLine(8400L, 16800L, "Surjer aloy bhorer batash...", listOf(LyricChord(0, "G"), LyricChord(14, "D"))),
                ),
            ),
            isFavorite = false,
            isDownloaded = true,
            lastPlayedAt = System.currentTimeMillis() - 180_000L,
        ),
        SongEntity.fromDomainSong(
            Song(
                id = "santali_bihu_01",
                metadata = SongMetadata(
                    title = "Baha Sereng",
                    titleNative = "বাহা সেরেং",
                    artist = "Soren Murmu",
                    artistNative = "সোরেন মুর্মু",
                    album = "Varendra Roots",
                    community = "Santali",
                    languageCode = "sat",
                    genre = "Santali Folk",
                    bpm = 104,
                    timeSignature = "4/4",
                    defaultKey = "D",
                    recommendedCapo = 2,
                    durationMs = 192_000L,
                ),
                media = SongMedia(
                    audioUrl = "asset:///music/track_04.ogg",
                    fallbackAudioUrl = "asset:///music/track_04.ogg",
                    codec = "Ogg Vorbis · Offline",
                    compressedSizeBytes = 503_752L,
                    coverArtUrl = "",
                    waveformPeaks = samplePeaks(5),
                ),
                chordTimeline = defaultChordProgression("D", 192_000L),
                lyricLines = listOf(
                    LyricLine(0L, 9200L, "Baha porob elo re, madol baje dure...", listOf(LyricChord(0, "D"), LyricChord(20, "G"))),
                    LyricLine(9200L, 18400L, "Sal boner chhayay nachi gaai...", listOf(LyricChord(0, "A"), LyricChord(18, "D"))),
                ),
            ),
            isFavorite = false,
            isDownloaded = true,
        ),
        SongEntity.fromDomainSong(
            Song(
                id = "garo_wangala_01",
                metadata = SongMetadata(
                    title = "Wangala Rhythm",
                    titleNative = "ওয়াংগালা সুর",
                    artist = "Sangsma Marak",
                    artistNative = "সাংসমা মারাক",
                    album = "Mymensingh Hills",
                    community = "Garo",
                    languageCode = "grt",
                    genre = "Garo Acoustic",
                    bpm = 116,
                    timeSignature = "4/4",
                    defaultKey = "Am",
                    recommendedCapo = 0,
                    durationMs = 205_000L,
                ),
                media = SongMedia(
                    audioUrl = "asset:///music/track_05.ogg",
                    fallbackAudioUrl = "asset:///music/track_05.ogg",
                    codec = "Ogg Vorbis · Offline",
                    compressedSizeBytes = 545_651L,
                    coverArtUrl = "",
                    waveformPeaks = samplePeaks(6),
                ),
                chordTimeline = defaultChordProgression("Am", 205_000L),
                lyricLines = listOf(
                    LyricLine(0L, 8200L, "Dama dhol baje Wangala utshobe...", listOf(LyricChord(0, "Am"), LyricChord(16, "Dm"))),
                    LyricLine(8200L, 16400L, "Garo paharer notun dhaner gaan...", listOf(LyricChord(0, "G"), LyricChord(21, "Am"))),
                ),
            ),
            isFavorite = false,
            isDownloaded = true,
        ),
        SongEntity.fromDomainSong(
            Song(
                id = "tanchangya_01",
                metadata = SongMetadata(
                    title = "Biju Sur",
                    titleNative = "বিজু সুর",
                    artist = "Riju Tanchangya",
                    artistNative = "রিজু তঞ্চঙ্গ্যা",
                    album = "Alikadam Hills",
                    community = "Tanchangya",
                    languageCode = "tnv",
                    genre = "Tanchangya Folk",
                    bpm = 100,
                    timeSignature = "4/4",
                    defaultKey = "G",
                    recommendedCapo = 2,
                    durationMs = 216_000L,
                ),
                media = SongMedia(
                    audioUrl = "asset:///music/track_06.ogg",
                    fallbackAudioUrl = "asset:///music/track_06.ogg",
                    codec = "Ogg Vorbis · Offline",
                    compressedSizeBytes = 474_642L,
                    coverArtUrl = "",
                    waveformPeaks = samplePeaks(7),
                ),
                chordTimeline = defaultChordProgression("G", 216_000L),
                lyricLines = listOf(
                    LyricLine(0L, 9600L, "Biju boishuk phool bheshe jay...", listOf(LyricChord(0, "G"), LyricChord(18, "C"))),
                    LyricLine(9600L, 19200L, "Notun bochorer praner ahoban...", listOf(LyricChord(0, "D"), LyricChord(19, "G"))),
                ),
            ),
            isFavorite = false,
            isDownloaded = true,
        ),
    )

    fun initialSetlists(): List<SetlistEntity> = listOf(
        SetlistEntity(
            id = "setlist_chakmaxo_offline",
            name = "ChakmaXo Built-in Classics",
            subtitle = "Setlist · 12 offline songs",
            songIds = builtinChakmaXoTracks.map { it.id },
        ),
        SetlistEntity(
            id = "setlist_acoustic_jam",
            name = "Acoustic Jam",
            subtitle = "Setlist · 3 songs",
            songIds = listOf("chiga_segen_01", "amae_maching", "cxo_builtin_04"),
        ),
        SetlistEntity(
            id = "setlist_tripura_folk",
            name = "Tripura & Hill Folk",
            subtitle = "Setlist · 2 songs",
            songIds = listOf("phool_gadhon", "tanchangya_01"),
        ),
    )
}
