package app.lyirichord

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.abs
import kotlin.math.sin

data class ChordTimelineItem(
    val startMs: Long,
    val endMs: Long,
    val chord: String,
    val beatCount: Int = 4,
)

data class LyricSyncLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val chords: List<String>,
)

data class SongTrack(
    val id: String,
    val title: String,
    val titleNative: String,
    val artist: String,
    val album: String,
    val community: String,
    val genre: String,
    val assetPath: String?,
    val remoteUrl: String?,
    val durationMs: Long,
    val sizeBytes: Long,
    val key: String,
    val bpm: Int,
    val timeSignature: String,
    val strummingPattern: String,
    val recommendedCapo: Int,
    val peaks: FloatArray,
    val chordTimeline: List<ChordTimelineItem>,
    val lyricLines: List<LyricSyncLine>,
)

data class SetlistItem(
    val id: String,
    val name: String,
    val songIds: List<String>,
)

data class SubmissionItem(
    val id: String,
    val songName: String,
    val artistCommunity: String,
    val album: String,
    val language: String,
    val lyricsText: String,
    val photoCount: Int,
)

class AppDataStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("lyirichord_prefs", Context.MODE_PRIVATE)
    val songs = mutableListOf<SongTrack>()
    val setlists = mutableListOf<SetlistItem>()

    fun loadAll() {
        songs.clear()
        setlists.clear()
        songs.addAll(buildFeaturedAndBuiltinSongs())
        songs.addAll(loadManifestSongs())

        // Restore or create default setlists
        val savedSetlists = prefs.getString("setlists_json", null)
        if (savedSetlists != null) {
            runCatching {
                val arr = JSONArray(savedSetlists)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val ids = mutableListOf<String>()
                    val sArr = o.getJSONArray("songIds")
                    for (j in 0 until sArr.length()) ids.add(sArr.getString(j))
                    setlists.add(SetlistItem(o.getString("id"), o.getString("name"), ids))
                }
            }
        }
        if (setlists.isEmpty()) {
            setlists.addAll(
                listOf(
                    SetlistItem("set_patriotic", "দেশাত্মবোধক গান (Patriotic)", listOf("piren_snal_madal")),
                    SetlistItem("set_1", "ChakmaXo Classics", listOf("cxo_01", "cxo_02", "cxo_04", "cxo_10")),
                    SetlistItem("set_2", "Acoustic Jam", listOf("chiga_segen_01", "amae_maching", "cxo_03")),
                    SetlistItem("set_3", "Tripura & Hill Folk", listOf("phool_gadhon", "tanchangya_01", "garo_01")),
                ),
            )
            saveSetlists()
        } else if (setlists.none { it.id == "set_patriotic" }) {
            setlists.add(0, SetlistItem("set_patriotic", "দেশাত্মবোধক গান (Patriotic)", listOf("piren_snal_madal")))
            saveSetlists()
        }
    }

    fun isFavorite(songId: String): Boolean =
        prefs.getStringSet("favorites", emptySet())?.contains(songId) == true

    fun toggleFavorite(songId: String): Boolean {
        val set = prefs.getStringSet("favorites", emptySet())?.toMutableSet() ?: mutableSetOf()
        val added = if (set.contains(songId)) {
            set.remove(songId)
            false
        } else {
            set.add(songId)
            true
        }
        prefs.edit().putStringSet("favorites", set).apply()
        return added
    }

    fun favoriteCount(): Int = prefs.getStringSet("favorites", emptySet())?.size ?: 0

    fun offlineFile(songId: String): File {
        val dir = File(context.filesDir, "offline_music").apply { mkdirs() }
        return File(dir, "$songId.ogg")
    }

    fun isDownloaded(song: SongTrack): Boolean =
        song.assetPath != null || (offlineFile(song.id).let { it.exists() && it.length() > 0L })

    fun downloadSongBlocking(song: SongTrack): Boolean {
        if (song.assetPath != null) return true
        val url = song.remoteUrl ?: return false
        val target = offlineFile(song.id)
        return runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 15_000
            }
            conn.connect()
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return false
            }
            conn.inputStream.use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            }
            conn.disconnect()
            target.exists() && target.length() > 0L
        }.getOrDefault(false)
    }

    fun deleteAllDownloads() {
        File(context.filesDir, "offline_music").deleteRecursively()
    }

    fun downloadedStats(): Pair<Int, Int> {
        var count = 0
        var bytes = 0L
        songs.forEach { s ->
            if (s.assetPath != null) {
                count++
                bytes += s.sizeBytes
            } else {
                val f = offlineFile(s.id)
                if (f.exists() && f.length() > 0L) {
                    count++
                    bytes += f.length()
                }
            }
        }
        val mb = (bytes / (1024L * 1024L)).toInt().coerceAtLeast(if (bytes > 0L) 1 else 0)
        return count to mb
    }

    fun pendingDownloadMb(): Int {
        val bytes = songs.filter { !isDownloaded(it) }.sumOf { it.sizeBytes }
        return (bytes / (1024L * 1024L)).toInt().coerceAtLeast(if (bytes > 0L) 1 else 0)
    }

    fun markPlayed(songId: String) {
        val list = recentIds().toMutableList()
        list.remove(songId)
        list.add(0, songId)
        prefs.edit().putString("recent_ids", list.take(20).joinToString(",")).apply()
    }

    fun recentIds(): List<String> =
        prefs.getString("recent_ids", "chiga_segen_01,cxo_01,cxo_04,amae_maching")
            ?.split(",")
            ?.filter { it.isNotBlank() }
            .orEmpty()

    fun addSetlist(name: String, songIds: List<String>) {
        setlists.add(0, SetlistItem("set_${System.currentTimeMillis()}", name.trim(), songIds))
        saveSetlists()
    }

    private fun saveSetlists() {
        val arr = JSONArray()
        setlists.forEach { s ->
            val o = JSONObject()
            o.put("id", s.id)
            o.put("name", s.name)
            o.put("songIds", JSONArray(s.songIds))
            arr.put(o)
        }
        prefs.edit().putString("setlists_json", arr.toString()).apply()
    }

    fun saveSubmission(item: SubmissionItem) {
        val existing = prefs.getString("submissions_json", "[]") ?: "[]"
        val arr = JSONArray(existing)
        val o = JSONObject().apply {
            put("id", item.id)
            put("songName", item.songName)
            put("artistCommunity", item.artistCommunity)
            put("album", item.album)
            put("language", item.language)
            put("lyricsText", item.lyricsText)
            put("photoCount", item.photoCount)
        }
        arr.put(o)
        prefs.edit().putString("submissions_json", arr.toString()).apply()
    }

    fun getSubmissionCount(): Int =
        runCatching { JSONArray(prefs.getString("submissions_json", "[]") ?: "[]").length() }.getOrDefault(0)

    private fun makePeaks(seed: Int): FloatArray =
        FloatArray(56) { i ->
            (abs(sin((i + seed * 3) * 0.42)) * 0.72 + 0.18).toFloat().coerceIn(0.15f, 0.96f)
        }

    private fun buildTimeline(key: String, durationMs: Long): List<ChordTimelineItem> {
        val prog = when (key) {
            "G" -> listOf("G", "Em", "C", "D")
            "Em" -> listOf("Em", "C", "G", "D")
            "C" -> listOf("C", "Am", "F", "G")
            "D" -> listOf("D", "Bm", "G", "A")
            else -> listOf("Am", "C", "G", "F")
        }
        val step = 4_500L
        val count = (durationMs.coerceAtMost(72_000L) / step).toInt().coerceAtLeast(8)
        return List(count) { i ->
            ChordTimelineItem(i * step, (i + 1) * step, prog[i % prog.size], 4)
        }
    }

    private fun buildFeaturedAndBuiltinSongs(): List<SongTrack> {
        val featured = listOf(
            SongTrack(
                id = "piren_snal_madal",
                title = "Piren Snal",
                titleNative = "পীরেন স্নাল",
                artist = "মাদল (Madal Band)",
                album = "দেশাত্মবোধক গান",
                community = "Chakma",
                genre = "দেশাত্মবোধক গান · Patriotic",
                assetPath = "music/piren_snal.ogg",
                remoteUrl = null,
                durationMs = 37_533L,
                sizeBytes = 327_680L,
                key = "C",
                bpm = 96,
                timeSignature = "4/4",
                strummingPattern = "D  -  D  U  -  U  D  U",
                recommendedCapo = 0,
                peaks = makePeaks(9),
                chordTimeline = listOf(
                    ChordTimelineItem(0L, 3_000L, "C", 4),
                    ChordTimelineItem(3_000L, 4_500L, "F", 2),
                    ChordTimelineItem(4_500L, 6_000L, "C", 2),
                    ChordTimelineItem(6_000L, 9_000L, "C", 4),
                    ChordTimelineItem(9_000L, 12_000L, "G", 4),
                    ChordTimelineItem(12_000L, 15_000L, "C", 4),
                    ChordTimelineItem(15_000L, 16_500L, "F", 2),
                    ChordTimelineItem(16_500L, 18_000L, "C", 2),
                    ChordTimelineItem(18_000L, 21_000L, "C", 4),
                    ChordTimelineItem(21_000L, 24_000L, "G", 4),
                    ChordTimelineItem(24_000L, 27_000L, "Am", 4),
                    ChordTimelineItem(27_000L, 30_000L, "G", 4),
                    ChordTimelineItem(30_000L, 32_500L, "F", 2),
                    ChordTimelineItem(32_500L, 35_000L, "G", 2),
                    ChordTimelineItem(35_000L, 37_533L, "C", 4),
                ),
                lyricLines = listOf(
                    // Stanza 1 (Chorus)
                    LyricSyncLine(0L, 6_000L, "পাখির স্বভাব পাখির মত উড়বে বলে,", listOf("C", "F", "C")),
                    LyricSyncLine(6_000L, 12_000L, "বন পাহাড়ে উড়ে ঘুরে গাইবে বলে,", listOf("C", "G")),
                    LyricSyncLine(12_000L, 18_000L, "লাল সে মাটির গন্ধ বুকে পুষবে বলে,", listOf("C", "F", "C")),
                    LyricSyncLine(18_000L, 24_000L, "সবুজ মায়ার বাঁধন অটুট রাখবে বলে,", listOf("C", "G")),
                    LyricSyncLine(24_000L, 30_000L, "শাল বৃক্ষের মতন শিনা টান করে সে,", listOf("Am", "G")),
                    LyricSyncLine(30_000L, 37_533L, "মানুষ হয়ে বাঁচতে পীরেন জান দিয়েছে।", listOf("F", "G", "C")),
                    // Stanza 2
                    LyricSyncLine(37_533L, 37_533L, "এই বন যে আমার মাগো আমি তারই ছেলে,", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "অবাধ চলন বলন আমার তারই কোলে,", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "এই বন যতদূর ঠিক তত দূর আমার বাড়ি,", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "এই মাটিতে পোতা আছে আমার নাড়ি,", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "সেই নাড়ি ধরে কারা যেন টান দিয়েছে,", listOf("Am", "G")),
                    LyricSyncLine(37_533L, 37_533L, "তাই রুখতে পীরেন স্নাল জান দিয়েছে।", listOf("F", "G", "C")),
                    // Stanza 3
                    LyricSyncLine(37_533L, 37_533L, "তারা উন্নয়নের নামে দেখ দেয়াল তোলে", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "তারকাটাতে ভিন্ন করে মা আর ছেলে", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "এত দিনের জীবনবোধে হানলো কারা", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "মায়ের ছেলে হোস যদি রে রুখে দাঁড়া", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "সেই প্রাণের ডাকে প্রাণ মেলাতে ছুটে গেছে", listOf("Am", "G")),
                    LyricSyncLine(37_533L, 37_533L, "দামাল ছেলের রক্তে মায়ের বুক ভেসেছে।", listOf("F", "G", "C")),
                    // Stanza 4 (Chorus Reprise)
                    LyricSyncLine(37_533L, 37_533L, "পাখির স্বভাব পাখির মত উড়বে বলে,", listOf("C", "F", "C")),
                    LyricSyncLine(37_533L, 37_533L, "বন পাহাড়ে উড়ে ঘুরে গাইবে বলে,", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "লাল সে মাটির গন্ধ বুকে পুষবে বলে,", listOf("C", "F", "C")),
                    LyricSyncLine(37_533L, 37_533L, "সবুজ মায়ার বাঁধন অটুট রাখবে বলে,", listOf("C", "G")),
                    LyricSyncLine(37_533L, 37_533L, "শাল বৃক্ষের মতন শিনা টান করে সে,", listOf("Am", "G")),
                    LyricSyncLine(37_533L, 37_533L, "মানুষ হয়ে বাঁচতে পীরেন জান দিয়েছে।", listOf("F", "G", "C")),
                ),
            ),
            SongTrack(
                id = "chiga_segen_01",
                title = "Chiga Segen",
                titleNative = "চিগা সেগেন",
                artist = "Pancham Chakma (পঞ্চম চাকমা)",
                album = "Rangamati Acoustic",
                community = "Chakma",
                genre = "Chakma Folk Rock",
                assetPath = "music/track_10.ogg",
                remoteUrl = null,
                durationMs = 277_766L,
                sizeBytes = 569_710L,
                key = "Am",
                bpm = 108,
                timeSignature = "4/4",
                strummingPattern = "D  -  D  U  -  U  D  U",
                recommendedCapo = 2,
                peaks = makePeaks(1),
                chordTimeline = listOf(
                    ChordTimelineItem(0L, 4500L, "Am", 4),
                    ChordTimelineItem(4500L, 9000L, "C", 4),
                    ChordTimelineItem(9000L, 13500L, "G", 4),
                    ChordTimelineItem(13500L, 18000L, "F", 4),
                    ChordTimelineItem(18000L, 22500L, "Am", 4),
                    ChordTimelineItem(22500L, 27000L, "C", 4),
                    ChordTimelineItem(27000L, 31500L, "G", 4),
                    ChordTimelineItem(31500L, 36000L, "Fmaj7", 4),
                ),
                lyricLines = listOf(
                    LyricSyncLine(0L, 9000L, "Mor chokhe dhorile meghe...", listOf("Am", "C")),
                    LyricSyncLine(9000L, 18000L, "Moner bhitorke chiga segen ronge rangiye...", listOf("Am", "C", "G", "F")),
                    LyricSyncLine(18000L, 27000L, "Jajabor ponkhi ure chole gane gane...", listOf("C", "G", "Am")),
                    LyricSyncLine(27000L, 36000L, "Pahari hawaay bheshe jay mor mon...", listOf("G", "Fmaj7", "Am")),
                ),
            ),
            SongTrack(
                id = "amae_maching",
                title = "Amae",
                titleNative = "আমায়ে",
                artist = "Maching Marma (মাচিং মার্মা)",
                album = "Bandarban Echoes",
                community = "Marma",
                genre = "Marma Acoustic",
                assetPath = "music/track_02.ogg",
                remoteUrl = null,
                durationMs = 283_226L,
                sizeBytes = 596_783L,
                key = "G",
                bpm = 96,
                timeSignature = "4/4",
                strummingPattern = "D  -  D  U  -  U  D  U",
                recommendedCapo = 0,
                peaks = makePeaks(2),
                chordTimeline = buildTimeline("G", 283_226L),
                lyricLines = listOf(
                    LyricSyncLine(0L, 9000L, "Amae rong dhali de paharer buke...", listOf("G", "Em")),
                    LyricSyncLine(9000L, 18000L, "Sangu nodir jole bheshe ashe gaan...", listOf("C", "D")),
                ),
            ),
            SongTrack(
                id = "phool_gadhon",
                title = "Phool Gadhon",
                titleNative = "ফুল গাথন",
                artist = "Tushar Tripura (তুষার ত্রিপুরা)",
                album = "Khagrachari Strings",
                community = "Tripura",
                genre = "Tripura Folk",
                assetPath = "music/track_03.ogg",
                remoteUrl = null,
                durationMs = 231_843L,
                sizeBytes = 466_056L,
                key = "Em",
                bpm = 112,
                timeSignature = "3/4",
                strummingPattern = "D  -  D  U  D  U",
                recommendedCapo = 3,
                peaks = makePeaks(3),
                chordTimeline = buildTimeline("Em", 231_843L),
                lyricLines = listOf(
                    LyricSyncLine(0L, 9000L, "Baisabi sokale phool gadhon...", listOf("Em", "C")),
                    LyricSyncLine(9000L, 18000L, "Surjer aloy bhorer batash...", listOf("G", "D")),
                ),
            ),
            SongTrack(
                id = "santali_01",
                title = "Baha Sereng",
                titleNative = "বাহা সেরেং",
                artist = "Soren Murmu",
                album = "Varendra Roots",
                community = "Santali",
                genre = "Santali Folk",
                assetPath = "music/track_04.ogg",
                remoteUrl = null,
                durationMs = 251_408L,
                sizeBytes = 503_752L,
                key = "D",
                bpm = 104,
                timeSignature = "4/4",
                strummingPattern = "D  -  D  U  -  U  D  U",
                recommendedCapo = 2,
                peaks = makePeaks(4),
                chordTimeline = buildTimeline("D", 251_408L),
                lyricLines = listOf(
                    LyricSyncLine(0L, 9000L, "Baha porob elo re, madol baje dure...", listOf("D", "G")),
                    LyricSyncLine(9000L, 18000L, "Sal boner chhayay nachi gaai...", listOf("A", "D")),
                ),
            ),
            SongTrack(
                id = "garo_01",
                title = "Wangala Rhythm",
                titleNative = "ওয়াংগালা সুর",
                artist = "Sangsma Marak",
                album = "Mymensingh Hills",
                community = "Garo",
                genre = "Garo Acoustic",
                assetPath = "music/track_05.ogg",
                remoteUrl = null,
                durationMs = 276_382L,
                sizeBytes = 545_651L,
                key = "Am",
                bpm = 116,
                timeSignature = "4/4",
                strummingPattern = "D  U  D  U  D  -  D  U",
                recommendedCapo = 0,
                peaks = makePeaks(5),
                chordTimeline = buildTimeline("Am", 276_382L),
                lyricLines = listOf(
                    LyricSyncLine(0L, 9000L, "Dama dhol baje Wangala utshobe...", listOf("Am", "Dm")),
                    LyricSyncLine(9000L, 18000L, "Garo paharer notun dhaner gaan...", listOf("G", "Am")),
                ),
            ),
            SongTrack(
                id = "tanchangya_01",
                title = "Biju Sur",
                titleNative = "বিজু সুর",
                artist = "Riju Tanchangya",
                album = "Alikadam Hills",
                community = "Tanchangya",
                genre = "Tanchangya Folk",
                assetPath = "music/track_06.ogg",
                remoteUrl = null,
                durationMs = 254_282L,
                sizeBytes = 474_642L,
                key = "G",
                bpm = 100,
                timeSignature = "4/4",
                strummingPattern = "D  -  D  U  -  U  D  U",
                recommendedCapo = 2,
                peaks = makePeaks(6),
                chordTimeline = buildTimeline("G", 254_282L),
                lyricLines = listOf(
                    LyricSyncLine(0L, 9000L, "Biju boishuk phool bheshe jay...", listOf("G", "C")),
                    LyricSyncLine(9000L, 18000L, "Notun bochorer praner ahoban...", listOf("D", "G")),
                ),
            ),
        )

        data class BuiltinSpec(
            val id: String,
            val file: String,
            val title: String,
            val native: String,
            val dur: Long,
            val size: Long,
            val key: String,
            val bpm: Int,
        )

        val cxoBuiltins = listOf(
            BuiltinSpec("cxo_01", "music/track_01.ogg", "Ma Koch Pana", "𑄟 𑄇𑄬𑅅𑄌𑄴𑄛𑄚𑄳𑄦 𑄥𑄚𑄴 𑄥𑄧𑄁𑄥𑄢𑄧𑄖𑄴 𑄇𑄨𑄌𑄴𑄍𑄪 𑄚𑄬𑄭", 202_298L, 387_282L, "Am", 98),
            BuiltinSpec("cxo_02", "music/track_02.ogg", "Champak Nogorottun Ekkan Sambat", "𑄌𑄧𑄟𑄴𑄛𑄧𑄇𑄴 𑄚𑄧𑄉𑄧𑄢𑄧𑄖𑄴𑄗𑄪𑄚𑄴 𑄃𑄬𑄇𑄴𑅅𑄚𑄴 𑄥𑄟𑄴𑄝𑄖𑄴", 283_226L, 596_783L, "G", 104),
            BuiltinSpec("cxo_03", "music/track_03.ogg", "Monot Mor Leha Ahe Khil Chadigang", "𑄟𑄧𑄚𑅅𑄚𑄧𑄖𑄴 𑄟𑄧𑄢𑄴 𑄣𑄬𑄊 𑄃𑄊𑄬 𑄈𑄨𑄣𑄴 𑄌𑄘𑄨𑄉𑄋𑄴", 231_843L, 466_056L, "C", 96),
            BuiltinSpec("cxo_04", "music/track_04.ogg", "Jimit Jimit Junhi Jole", "𑄏𑄨𑄟𑄨𑄖𑄴 𑄏𑄨𑄟𑄨𑄖𑄴 𑄎𑄪𑄚𑄳𑄦𑄨 𑄎𑄧𑄣𑄬", 251_408L, 503_752L, "Am", 108),
            BuiltinSpec("cxo_05", "music/track_05.ogg", "Atte Elo Ek Raja", "𑄃𑄬𑄖𑄴𑄗𑄬 𑄃𑄬𑄣𑄧 𑄃𑄬𑄇𑄴 𑄢𑄎", 276_382L, 545_651L, "Em", 102),
            BuiltinSpec("cxo_06", "music/track_06.ogg", "Yei Bheilok Ek Somore Yei", "𑄡𑄬𑄬𑄭 𑄞𑄬𑄬𑄭𑄣𑄧𑄇𑄴 𑄃𑄬𑄇𑄴 𑄥𑄧𑄟𑄢𑄬 𑄡𑄬𑄬𑄭", 254_282L, 474_642L, "G", 94),
            BuiltinSpec("cxo_07", "music/track_07.ogg", "Kelle Adikke Sobonot Dekhyong", "𑄇𑄬𑄬𑄣𑄳𑄠𑄬 𑄃𑄘𑄨𑄇𑄳𑄠𑄬𑄬 𑄥𑄧𑄝𑄧𑄚𑄧𑄖𑄴 𑄘𑄬𑄈𑄳𑄠𑄧𑄁", 354_618L, 766_280L, "D", 92),
            BuiltinSpec("cxo_08", "music/track_08.ogg", "Goi Goi Mui Yanghor Ee Potonodi", "𑄉𑄭 𑄉𑄭 𑄟𑄪𑄭 𑄡𑄋𑄳𑄦𑄧𑄢𑄴 𑄃𑄬𑄬 𑄛𑄧𑄖𑄴𑅅𑄚𑄧𑄘𑄨", 296_739L, 612_003L, "Am", 100),
            BuiltinSpec("cxo_09", "music/track_09.ogg", "Gengkhuli Belabo Lo Lo Lo Tuli", "𑄉𑄬𑄬𑄁𑄈𑄪𑄣𑄨 𑄝𑄬𑄣𑄝𑄮 𑄣𑄧 𑄣𑄧 𑄣𑄧 𑄖𑄪𑄣𑄩", 247_766L, 502_191L, "C", 110),
            BuiltinSpec("cxo_10", "music/track_10.ogg", "Ee Jagar Madi Chigen Danghor Chhorachhori", "𑄃𑄬𑄬 𑄎𑄉𑄢𑄴 𑄟𑄘𑄨 𑄌𑄨𑄉𑄬𑅅𑄚𑄴 𑄘𑄋𑄳𑄦𑄧𑄢𑄴 𑄍𑄧𑄢𑄍𑄧𑄢𑄨", 277_766L, 569_710L, "G", 106),
            BuiltinSpec("cxo_11", "music/track_11.ogg", "Purono Dinor Purono Kodha", "𑄛𑄪𑄢𑄬𑅅𑄚𑄬𑅅 𑄘𑄨𑄚𑄮𑄢𑄴 𑄛𑄪𑄢𑄬𑅅𑄚𑄧 𑄇𑄧𑄙", 307_519L, 591_976L, "Em", 96),
            BuiltinSpec("cxo_12", "music/track_12.ogg", "Amha Dechan Murhemurhi", "𑄃𑄟𑄳𑄦 𑄘𑄬𑄌𑄴𑅅𑄚𑄴 𑄟𑄪𑄢𑄳𑄦𑄬𑅅𑄟𑄪𑄢𑄳𑄦𑄨", 362_324L, 742_345L, "Am", 104),
        ).mapIndexed { i, b ->
            val tl = buildTimeline(b.key, b.dur)
            SongTrack(
                id = b.id,
                title = b.title,
                titleNative = b.native,
                artist = "ChakmaXo Classic (𑄌𑄋𑄧𑄟𑄇𑄴𑄥𑄮)",
                album = "ChakmaXo Keyboard Offline Pack",
                community = "Chakma",
                genre = "Chakma Traditional",
                assetPath = b.file,
                remoteUrl = null,
                durationMs = b.dur,
                sizeBytes = b.size,
                key = b.key,
                bpm = b.bpm,
                timeSignature = "4/4",
                strummingPattern = "D  -  D  U  -  U  D  U",
                recommendedCapo = 0,
                peaks = makePeaks(10 + i),
                chordTimeline = tl,
                lyricLines = listOf(
                    LyricSyncLine(0L, 9000L, b.native, listOf(b.key, tl[1].chord)),
                    LyricSyncLine(9000L, 18000L, "${b.title} · ChakmaXo Offline Track", listOf(tl[2].chord, tl[3].chord)),
                    LyricSyncLine(18000L, 27000L, "Tap any chord above to view fingering & strum", listOf(b.key)),
                ),
            )
        }
        return featured + cxoBuiltins
    }

    private fun loadManifestSongs(): List<SongTrack> {
        val list = mutableListOf<SongTrack>()
        runCatching {
            val raw = context.assets.open("chakma_music_manifest.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val arr = root.getJSONArray("tracks")
            val keys = arrayOf("Am", "G", "C", "Em", "D")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val title = obj.optString("title", "Track ${i + 1}")
                val filename = obj.optString("filename", "")
                val size = obj.optLong("size", 500_000L)
                val url = obj.optString("url", "")
                val key = keys[i % keys.size]
                val estDur = 210_000L + (i % 5) * 18_000L
                val tl = buildTimeline(key, estDur)
                val lower = filename.lowercase()
                val artist = when {
                    "kalayan" in lower || "kalayon" in lower -> "Kalayan Chakma"
                    "banashri" in lower -> "Banashri Chakma"
                    "ranjit" in lower -> "Ranjit Dewan"
                    "cunchu" in lower -> "Cunchu Chakma"
                    else -> "ChakmaXo Song Pack"
                }
                list.add(
                    SongTrack(
                        id = "cxo_pack_${i + 1}",
                        title = title,
                        titleNative = title,
                        artist = artist,
                        album = "Chakma Audio Song Pack",
                        community = "Chakma",
                        genre = "Chakma Folk & Modern",
                        assetPath = null,
                        remoteUrl = url,
                        durationMs = estDur,
                        sizeBytes = size,
                        key = key,
                        bpm = 96 + (i % 4) * 6,
                        timeSignature = "4/4",
                        strummingPattern = "D  -  D  U  -  U  D  U",
                        recommendedCapo = 0,
                        peaks = makePeaks(30 + i),
                        chordTimeline = tl,
                        lyricLines = listOf(
                            LyricSyncLine(0L, 9000L, title, listOf(key, tl[1].chord)),
                            LyricSyncLine(9000L, 18000L, "$artist · ChakmaXo Audio Pack", listOf(tl[2].chord, tl[3].chord)),
                        ),
                    ),
                )
            }
        }
        return list
    }
}
