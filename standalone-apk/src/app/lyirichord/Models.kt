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
    val tuning: String = "E A D G B E",
    val sourceBadge: String? = null,
    val hasRealLyrics: Boolean = true,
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
        val allElevenIds = listOf(
            "cxo_pack_170", "cxo_pack_187", "cxo_pack_31", "cxo_pack_162", "cxo_pack_158",
            "sheet_janebar_age", "sheet_ei_jinghanit", "sheet_noneye",
            "sheet_tw_chul", "sheet_chigon_manjor", "sheet_jodi_hon_din",
        )
        if (setlists.isEmpty()) {
            setlists.addAll(
                listOf(
                    SetlistItem("set_extracted_chords", "Chakma Guitar Chords (11)", allElevenIds),
                    SetlistItem("set_patriotic", "দেশাত্মবোধক গান (Patriotic)", listOf("piren_snal_madal")),
                    SetlistItem("set_1", "ChakmaXo Classics", listOf("cxo_01", "cxo_02", "cxo_04", "cxo_10")),
                    SetlistItem("set_2", "Acoustic Jam", listOf("chiga_segen_01", "amae_maching", "cxo_03")),
                    SetlistItem("set_3", "Tripura & Hill Folk", listOf("phool_gadhon", "tanchangya_01", "garo_01")),
                ),
            )
            saveSetlists()
        } else {
            var changed = false
            if (setlists.none { it.id == "set_patriotic" }) {
                setlists.add(0, SetlistItem("set_patriotic", "দেশাত্মবোধক গান (Patriotic)", listOf("piren_snal_madal")))
                changed = true
            }
            if (setlists.none { it.id == "set_extracted_chords" }) {
                setlists.add(0, SetlistItem("set_extracted_chords", "Chakma Guitar Chords (11)", allElevenIds))
                changed = true
            }
            if (changed) saveSetlists()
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
        val bytes = songs.filter { !isDownloaded(it) && !it.remoteUrl.isNullOrBlank() }.sumOf { it.sizeBytes }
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

    private data class ExtractedSheet(
        val id: String,
        val matchedManifestId: String?,
        val title: String,
        val titleNative: String,
        val artist: String,
        val key: String,
        val bpm: Int,
        val tuning: String = "E A D G B E",
        val strumming: String = "D  -  D  U  -  U  D  U",
        val previewAsset: String? = null,
        val previewDurationMs: Long = 0L,
        val previewSizeBytes: Long = 0L,
        val lines: List<Pair<String, List<String>>>,
    )

    private fun buildSyncedFromLines(
        lines: List<Pair<String, List<String>>>,
        durationMs: Long,
    ): Pair<List<ChordTimelineItem>, List<LyricSyncLine>> {
        val safeDur = durationMs.coerceAtLeast(lines.size * 3_500L)
        val lineDur = safeDur / lines.size.coerceAtLeast(1)
        val lyrics = mutableListOf<LyricSyncLine>()
        val timeline = mutableListOf<ChordTimelineItem>()
        lines.forEachIndexed { i, (text, chords) ->
            val start = i * lineDur
            val end = if (i == lines.lastIndex) safeDur else (i + 1) * lineDur
            lyrics.add(LyricSyncLine(start, end, text, chords))
            val cList = chords.ifEmpty { listOf("C") }
            val cDur = (end - start) / cList.size
            cList.forEachIndexed { j, ch ->
                val cs = start + j * cDur
                val ce = if (j == cList.lastIndex) end else start + (j + 1) * cDur
                timeline.add(ChordTimelineItem(cs, ce, ch, if (cList.size <= 2) 4 else 2))
            }
        }
        return timeline to lyrics
    }

    private fun extractedSheets(): List<ExtractedSheet> = listOf(
        // === 5 MATCHED FULL-LENGTH SERVER TRACKS ===
        ExtractedSheet(
            id = "sheet_retto_dw",
            matchedManifestId = "cxo_pack_170",
            title = "Retto Dw Furei Elo",
            titleNative = "রেত্তৌ দ ফুরেই এলো",
            artist = "Paltu Chakma (পল্টু চাকমা)",
            key = "C#m",
            bpm = 104,
            lines = listOf(
                "রেত্তৌ দ ফুরেই এলো,,,,,," to listOf("C#m", "B"),
                "আয়না জাদি পড়ানি,,,,,, (x2)" to listOf("B", "C#m"),
                "গাংও পারত, জুনো পরত,,," to listOf("C#m"),
                "বাচ্ছেই আগং মুই,,,," to listOf("C#m", "E"),
                "রেত্তৌ দ ফুরেই এলো।" to listOf("C#m"),
                "আজি আজি জুনান উদের" to listOf("C#m", "B"),
                "গাজো মাদাত মনর সুগত" to listOf("A"),
                "বিজু পেক্কো ডগরের,,,,,, (x2)" to listOf("G#", "C#m"),
                "গাই গাই মুই আগং বই,,,, (x2)" to listOf("C#m", "B"),
                "রাঙ্গা চানান চেই চেই,,,," to listOf("E"),
                "রেত্তৌ দ ফুরেই এলো।।" to listOf("C#m"),
                "ছাড়ি দিনে ত চুলান,,,,," to listOf("C#m", "B"),
                "ওরেই দিবে পিবীর পিবীর" to listOf("B", "A"),
                "দোগিনো বুয়ারোত (x2)" to listOf("G#", "C#m"),
                "মনো সুগে গীত গেবে,,, (x2)" to listOf("C#m", "B"),
                "মৌন মুরোত পুরি,,,,," to listOf("E"),
                "রেত্তৌ দ ফুরেই এলো,,,," to listOf("C#m", "B"),
                "আয়না জাদি পড়ানি" to listOf("B", "C#m"),
                "গাংও পারত, জুনো পরত" to listOf("C#m"),
                "বাচ্ছেই আগং মুই (x2)" to listOf("C#m", "E"),
                "রেত্তৌ দ ফুরেই এলো (x3)" to listOf("C#m"),
            ),
        ),
        ExtractedSheet(
            id = "sheet_vabonar_sagorot",
            matchedManifestId = "cxo_pack_187",
            title = "Vabonar Sagorot",
            titleNative = "ভাবনার সাগরত",
            artist = "Paltu Chakma (পল্টু চাকমা)",
            key = "C",
            bpm = 96,
            lines = listOf(
                "ভাবনার সাগরত দুবেয়োজ তুই,,,," to listOf("C"),
                "স্ববন দেগেয়োজ,,,, মরে তুই,,,,," to listOf("C", "F"),
                "হোজাপানার সাগড়ত ভাজেয়োজ তুই,,,,," to listOf("C"),
                "মোনান ভাঙ্গি দিয়জ,,,, ইচ্ছে তুই,,,,,," to listOf("C", "F"),
                "মরে তুই, মরে তুই, মরে তুই,,,,,,," to listOf("G", "C", "G"),
                "রাগেলে ভারি দুগত,,,, রাগেলে জনম দুগত,,,, (x2)" to listOf("G", "C"),
                "ওই পারে সিয়ান তর হিজুদিনের হদা,,,,," to listOf("C", "E", "Am", "Dm"),
                "ওই পারে সিয়ান তর,,,,, এক্কা এক্কা মরে হোজপানা,,,, (x2)" to listOf("G", "C"),
                "সিয়ান এলো মর,,,,,,,, দুগো দিনত, সুগোর আজা,,,,," to listOf("Am", "C", "F"),
                "গাই গাই জিংহানি,,,,,,,, তরে নিনেই আদি জানা,,,,,," to listOf("Am", "C", "F"),
                "ইন্ধে সিয়েন অলো তর,,,,,,,, মজে আজা, মজে হদা (x2)" to listOf("G", "C", "E"),
                "মরে তুই, মরে তুই, মরে তুই,,,," to listOf("C", "F", "G"),
                "রাগেলে ভারি দুগত, রাগেলে জনম দুগত (x2)" to listOf("G", "C"),
                "তুই এলে মর,,, পরানর থুমান,,,,, দাগিদুং তরে পরানান ম পরানান (x2)" to listOf("C", "E", "Am", "Dm", "G", "C"),
                "এই জিংহানিত,,,,, হোজপিঅং তরে বজমান,,,," to listOf("Am", "C", "F"),
                "বারি গুরি আরও,,,, তরে হাই পেবার সাং,,,,," to listOf("Am", "C", "F"),
                "এবে হি আরও এই মোনানত,,,,, রাগেম তরে, ত মনো দগে (x2)" to listOf("G", "C", "E"),
                "মরে তুই, মরে তুই, মরে তুই,,,, নো রাগেজ ভারি দুগত, নো রাগেজ আর জনম দুগত (x3)" to listOf("C", "F", "G", "C"),
            ),
        ),
        ExtractedSheet(
            id = "sheet_turu_turu",
            matchedManifestId = "cxo_pack_31",
            title = "Turu Turu Turu Ru",
            titleNative = "তুরু তুরু তুরু রু",
            artist = "Chakma Traditional",
            key = "G",
            bpm = 116,
            strumming = "D  -  D  -  D  U  D  U",
            lines = listOf(
                "তুরু- তুরু- তুরু-রু বাজি বাজেতে" to listOf("G", "D", "G"),
                "পারা পারা বেরেবং বেক্কুন মিলিনেই" to listOf("G", "D", "G"),
                "এচ্যো বিজু বিজু বিজু" to listOf("Em", "Am", "C", "G"),
                "এচ্যো বিজু বিজু বিজু" to listOf("Em", "Am", "G"),
                "ফাগুন বোইয়ারত বেক্কুন মনত" to listOf("G", "Bm"),
                "হেজান এজের রজ'মাতল।" to listOf("G", "Dm"),
                "বেবেই'রে হিতেই এচ্যা দিনত" to listOf("G", "Am"),
                "লাগেতে হেজান নূয়া নূয়া।।" to listOf("C", "D", "G"),
                "তুরু- তুরু- তুরু-রু বাজি বাজেতে" to listOf("G", "D", "G"),
                "পারা পারা বেরেবং বেক্কুন মিলিনেই" to listOf("G", "D", "G"),
                "এচ্যো বিজু বিজু বিজু" to listOf("Em", "Am", "C", "G"),
                "এচ্যো বিজু বিজু বিজু" to listOf("Em", "Am", "G"),
                "বেক পেক্কুনে এচ্যা দিনত" to listOf("G", "Bm"),
                "নানান সুরে তারা গীত গাদন" to listOf("G", "Bm"),
                "তারা সুরে সুরে গাচ্ছুন বাচ্ছুন" to listOf("G", "Am"),
                "বোইয়ারত তালে নাজদন।।" to listOf("C", "D"),
            ),
        ),
        ExtractedSheet(
            id = "sheet_o_porani_mor",
            matchedManifestId = "cxo_pack_162",
            title = "O Porani Mor",
            titleNative = "ও পরানি মর মনত আগেনি তর",
            artist = "Subrata Chakma (সুব্রত চাকমা)",
            key = "C",
            bpm = 94,
            tuning = "D# G# C# F# A# D#",
            lines = listOf(
                "ও পরানি মর মনত আগেনি তর" to listOf("C"),
                "দ্বিজনর মন' হধানি" to listOf("C", "Dm"),
                "এক সমারে বেরদং" to listOf("Dm"),
                "আজিদং গীত গেদং" to listOf("Dm"),
                "ভিজিদং মোন' ঘরত বোই।।" to listOf("G", "C"),
                "বিল্যা অলে দ্বিজনে আমি" to listOf("C"),
                "গপ মাতোং গোই চেঙে পারত বোই" to listOf("C", "Dm", "C"),
                "দ্বিজনে হদং নানান হধা সেই বালুচরত বোই।" to listOf("C", "Dm", "C"),
                "আখি যেদোং দ্বিজনে মেঘ' সমারে মনত আগেনি তর।" to listOf("A#", "F", "C"),
                "ঈদত উদের তর চুলানি" to listOf("C"),
                "ঈদত উদের ত আজিবো" to listOf("F"),
                "দাগি যেদে চোগ' লেজে লেজে" to listOf("Dm"),
                "আখি যেদোং মোন সাগরত" to listOf("G", "C"),
                "হোচপাং মুই তরে হোচপেম মুই তরে" to listOf("C", "Dm"),
                "যেবং আখি দ্বিজনে দ্বিজনে হোচপাং, হোচপেম তরে।" to listOf("Dm", "G", "C"),
                "ও পরানি মর মনত আগেনি তর" to listOf("C"),
                "দ্বিজনর মন' হধানি" to listOf("C", "Dm"),
                "এক সমারে বেরদং" to listOf("Dm"),
                "আজিদং গীত গেদং" to listOf("Dm"),
                "ভিজিদং মোন' ঘরত বোই।।" to listOf("G", "C"),
            ),
        ),
        ExtractedSheet(
            id = "sheet_mor_porani",
            matchedManifestId = "cxo_pack_158",
            title = "Mor Porani",
            titleNative = "মর পরানি",
            artist = "Subrata & Priyanka Chakma",
            key = "Bm",
            bpm = 96,
            lines = listOf(
                "[Boy]: Mor porani... More bejar oyne tui durot jiyoj..." to listOf("Bm", "A", "Bm"),
                "Tin muro bidire hon adamot..." to listOf("Bm", "Em"),
                "Gai gai gori... Ek buk dug dinei mor ei monot..." to listOf("Bm", "A", "Bm"),
                "[Girl]: Mor poranne... More bejar oyne tui durot jiyoj..." to listOf("Bm", "A", "Bm"),
                "Tin muro bidire hon adamot... Ek buk dug dinei mor ei monot..." to listOf("Bm", "Em", "A", "Bm"),
                "[Boy & Girl]: Mor porani... Mor poranne..." to listOf("Bm"),
                "[Boy]: Hobor piyong dugot agoj... Chogo paniye poth nw degoj..." to listOf("Bm", "A", "D", "Bm"),
                "[Girl]: Hobor piyong duge din hadaj... Edok dugot o puri nw felaj... (x2)" to listOf("Bm", "A", "D", "Bm"),
                "[Boy & Girl]: Din gunong homole... Moron ebw juro gori..." to listOf("Bm", "Em", "Bm"),
                "Sukh jen nw mililo... Bhanga hobalot..." to listOf("A", "Bm"),
                "[Boy & Girl]: More bejar oine tui durot jiyoj..." to listOf("A", "Bm", "Em"),
                "[Girl]: Ehdot ude tor hojpanan... Hani ude sekke mor ei monan..." to listOf("Bm", "A", "D", "Bm"),
                "[Boy]: Retto ele gume no dore... Hodok hoda monanot ude pore... (x2)" to listOf("Bm", "A", "D", "Bm"),
                "[Boy & Girl]: Din ret hare hoi hoy nw parong... Jai hengiri..." to listOf("Bm", "Em", "Bm"),
                "Nw huye hodani baji age bugot..." to listOf("A", "Bm"),
                "[Boy & Girl]: Mor porani... Mor poranne..." to listOf("Bm", "A", "Bm"),
            ),
        ),
        // === 6 EXTRACTED CHORD SHEETS (NOT YET IN SERVER MANIFEST) ===
        ExtractedSheet(
            id = "sheet_janebar_age",
            matchedManifestId = null,
            title = "Janebar Age Bujebar Age",
            titleNative = "জানেবার আগে বুজেবার আগে",
            artist = "Paltu Chakma (পল্টু চাকমা)",
            key = "Am",
            bpm = 98,
            previewAsset = "music/sheet_janebar_age.ogg",
            previewDurationMs = 31_200L,
            previewSizeBytes = 191_488L,
            lines = listOf(
                "জানেবার আগে,,,,, বুজেবার আগে,,,,,," to listOf("Am", "G", "F"),
                "ফেলেই গেলে গই" to listOf("G", "C"),
                "জানেবার আগেএ,,, বুজেবার আগেএ,,," to listOf("Am", "G", "F"),
                "ফেলেই গেলে গোই" to listOf("G", "C"),
                ",,,আওজ গরি হদক বা আ আর আগাচ্চান ঐদু তরে বর মাগি চেই য়োঙ" to listOf("C", "F", "G", "C"),
                ",,,গঙ্গা মা সাক্ষি রাগেই,,,,,, তরে পেবাত্যেই" to listOf("Am", "G"),
                ",,,,হদক বাত্তি জ্বালে ওঙ" to listOf("F", "G"),
                "তুও-দ তুই ফিরি ন এলে দূরোত গেলে গই" to listOf("Am", "F", "G", "C"),
                "বে-ক মুজি যায় আন্দার অই যায় হোচপানা ন যায় ঝুরি" to listOf("C", "F", "C"),
                ",,,,বেলান জুনান সাক্ষি থেব জনম জনম ধরি।।" to listOf("C", "F", "C"),
                ",,,এই জিঙহানীত,,,, হত্তমান মুই,,,,, তরে পেবার চেইয়োঙ" to listOf("Am", "G", "F", "G"),
                "তুও-দ তুই ফিরি ন এলে দূরোত গেলে গই" to listOf("Am", "F", "G", "C"),
                "জানেবার আগে,,,,,, বুজেবার আগে,,,,, ফেলেই গেলে গই" to listOf("Am", "G", "F", "G", "C"),
                ",,,হদক বার তরে বুঝেবার চেইওঙ হোচ পাঙ তরে মুই" to listOf("C", "F", "C"),
                "হত্তমান তরে হোচ পেইয়োঙ ন বুজিলে তুই।।" to listOf("C", "F"),
                ",,,,ঘর হুনোত বইনেই,,,,, চোগ পানি ফেলেই" to listOf("Am", "G"),
                ",,,ম সাঝন্যে এজে · তুও দ তুই ফিরি ন এলে দূরোত গেলে গই" to listOf("F", "G", "Am", "C"),
            ),
        ),
        ExtractedSheet(
            id = "sheet_ei_jinghanit",
            matchedManifestId = null,
            title = "Ei Jinghanit Bana Tore Dw",
            titleNative = "এই জিংহানিত বানা তরে দ",
            artist = "Paltu Chakma (পল্টু চাকমা)",
            key = "G",
            bpm = 104,
            strumming = "D  -  D  -  D  U  D  U",
            previewAsset = "music/sheet_ei_jinghanit.ogg",
            previewDurationMs = 27_100L,
            previewSizeBytes = 163_840L,
            lines = listOf(
                "এই জিংহানিত বানা তরে দ" to listOf("G"),
                "হোজপিঅংগে মুই হোজপিয়ংগে" to listOf("C", "G"),
                "যেদক সবন এলো দেখ্‌কং মুই" to listOf("G"),
                "তরে নিনে বানা তরে নিনেই (x2)" to listOf("C", "G"),
                "আজি গেলো সবনানী ভাঙ্গি গেলো হোজপানানি" to listOf("G"),
                "তুইও নে,,,ই,,,,,, হিচ্ছু নেই মর হিচ্ছু নেই,,,,,," to listOf("G", "C", "D", "G"),
                "এই জিংহানিত বানা তরে দ · হোজপিঅংগে মুই হোজপিয়ংগে" to listOf("G", "C", "G"),
                "যেদক সবন এলো দেখ্‌কং মুই · তরে নিনে বানা তরে নিনেই" to listOf("G", "C", "G"),
                "পুড়ি ফেলেবার সেলেও পুঁড়ি ফেলেই ন পারং" to listOf("G"),
                "গাই গাই থেবার সেলেও, গাই গাই থেই ন পারং" to listOf("Am", "D", "G"),
                "এজ তরে হজপাং নুও গোরি পেবার সাং (x2)" to listOf("G"),
                "তুই এবে নি,,,,,,,,, নুও গড়ি হোজপানা দিবেনি" to listOf("G", "C", "D", "G"),
                "এই জিংহানিত বানা তরে দ · হোজপিঅংগে মুই হোজপিয়ংগে" to listOf("G", "C", "G"),
                "যেদক সবন এলো দেখ্‌কং মুই · তরে নিনে বানা তরে নিনেই" to listOf("G", "C", "G"),
            ),
        ),
        ExtractedSheet(
            id = "sheet_noneye",
            matchedManifestId = null,
            title = "Noneye Noneye Tor",
            titleNative = "নোনিয়ে নোনিয়ে তর",
            artist = "Koyal Chakma (কোয়েল চাকমা)",
            key = "G",
            bpm = 100,
            previewAsset = "music/sheet_noneye.ogg",
            previewDurationMs = 20_900L,
            previewSizeBytes = 131_072L,
            lines = listOf(
                "নোনিয়ে নোনিয়ে তর পণ দিবে চোগ" to listOf("G"),
                "বুগুত বান্নে রাঙ্গা হাদি" to listOf("G", "C"),
                "চোগও লেজে এক্কা রিনি চাজ তুই" to listOf("Am", "D"),
                "মিদে নুদি তর আজি,,,,," to listOf("D", "G"),
                "নোনিয়ে নোনিয়ে তর পণ দিবে চোগ" to listOf("G"),
                "আজার বজ্‌র দুরি বাঁচ্ছেই আগং হোমোলে তুই এবে" to listOf("G", "Am"),
                "তুই নো এলে হায় এই মোনানোট হিচ্ছু গম ন লাগে" to listOf("D", "G"),
                "তুই এবে আরও হাই এবে,,,, জুরেবো মর এই মোনান,,,, (x2)" to listOf("G", "C", "D", "G"),
                "নোনিয়ে নোনিয়ে তর পণ দিবে চোগ" to listOf("G"),
                "একবুক হোজপানা লুগে রাগেও · তুই এলে গোজেম তরে,,,,," to listOf("G", "Am"),
                "দুগ পেই বাঙ্গি যেব মর এই মোনান ত মোনান হাই ন পেলে (x2)" to listOf("Am", "D", "G"),
                "তুই এবে আরও হাই এবে,,, জুরেবো মর এই মোনান,,,,," to listOf("G", "C", "D", "G"),
                "নোনিয়ে নোনিয়ে তর পণ দিবে চোগ" to listOf("G"),
                "বুগুত বান্নে রাঙ্গা হাদি,,, চোগও লেজে এক্কা রিনি চাজ তুই" to listOf("G", "C", "Am", "D"),
                "মিদে নুদি তর আজি,,,, নোনিয়ে নোনিয়ে তর পণ দিবে চোগ" to listOf("D", "G"),
            ),
        ),
        ExtractedSheet(
            id = "sheet_tw_chul",
            matchedManifestId = null,
            title = "Tw Chul Chudobot Mui",
            titleNative = "তো চুল চুদোবট মুই",
            artist = "Chanchu Chakma (চঞ্চু চাকমা)",
            key = "Em",
            bpm = 102,
            previewAsset = "music/sheet_tw_chul.ogg",
            previewDurationMs = 28_700L,
            previewSizeBytes = 171_008L,
            lines = listOf(
                "তো চুল চুদোবট মুই,,,, নাকশা ফুল্লো গুজেই দি,,,, দুং,,,," to listOf("Em", "Am"),
                "তুই যদি ওদে মর,,, পরানর ধনপুদি,,,,,, (x2)" to listOf("Am", "D", "Em"),
                ",দিবার সাং মু,,, ই, নিবেনি তু,,,,,, ই,,,,," to listOf("Em", "D", "Em"),
                "ওজ যদি,,,,,, দনপুদি তু,,,,, ই,,,," to listOf("Em", "D", "Em"),
                "তর হজপনা নেই বি,,,,, লি,,,,, মানেই হুলোত দুগ সারা,,,, সু,,,, গ নেই,,,," to listOf("Em", "Am", "D", "Em"),
                "চেরো হিত্তে হরাজ দেগা দে,,,,, এই পিত্তিমিট তর পিজু,, গাজি জেনেই,,,," to listOf("Em", "Am", "D", "Em"),
                "আই তুই আ,,,, ই, আই জাদি,,,,, মো হোচপা,,,,, না তুই লোগি,,,," to listOf("Em", "D", "Em"),
                "তো চুল চুদোবট মুই,,,, নাকশা ফুল্লো গুজেই দি,,,, দুং,,,," to listOf("Em", "Am"),
                "তুই যদি ওদে মর,,, পরানর ধনপুদি,,,,, দিবার সাং মু,,, ই, নিবেনি তু,,, ই,,,," to listOf("Am", "D", "Em"),
                "তুই এলে বেগে মিলি,, ,,,, এক জোদা ওই রুয়ো বুই,, পার,, অদোং,,,,," to listOf("Em", "Am", "D", "Em"),
                "আদে পাদালে বুঝে সু,,,, জে,,,, এই মানেইরে দোল বানা চিগেই দিদং,,,,," to listOf("Em", "Am", "D", "Em"),
                "জাগেই তুলি,,, ডং আগো দিনুন,,,,, বুঝ মানে,,,, দং এই মানে,,,, ইউন,,,,," to listOf("Em", "D", "Em"),
                "তো চুল চুদোবট মুই,,,, কশা ফুল্লো গুজেই দি,,,, দুং,,,," to listOf("Em", "Am"),
                "তুই যদি ওদে মর পরানর ধনপুদি,,,,, (x2) · জাগেই তুলি,,, ডং আগ দিনুন,,,," to listOf("Am", "D", "Em"),
            ),
        ),
        ExtractedSheet(
            id = "sheet_chigon_manjor",
            matchedManifestId = null,
            title = "Cigon Manjor Cigon Monor",
            titleNative = "চিগন মানজোর চিগন মনর মানুজ মুই",
            artist = "Paltu Chakma (পল্টু চাকমা)",
            key = "Bm",
            bpm = 104,
            previewAsset = "music/sheet_chigon_manjor.ogg",
            previewDurationMs = 50_200L,
            previewSizeBytes = 280_576L,
            lines = listOf(
                "চিগন মানজোর চিগন মনোর মানুজ মুই,,,," to listOf("Bm", "A"),
                "ত মনো আজা হেনে পরেই দিম,,,,," to listOf("A", "Bm"),
                "চিগণ জাদর চিগণ আজার মানুজ মুই,,,," to listOf("Bm", "A"),
                "ত মনো আজা হেনে পরেই দিম,,,,," to listOf("A", "Bm"),
                "ও চিক্কবি,,,," to listOf("Bm", "Em"),
                "চিগন মানজোর চিগন মনোর মানুজ মুই,,,, ত মনো আজা হেনে পরেই দিম,,,,," to listOf("Em", "A", "Bm"),
                "জুম্ম জাদোর মিলে তুই · পিনোন হাদি ন পিনোজ" to listOf("Bm", "Em"),
                "দোল লাম্বা চুলানি বাদি গোচ্ছোছ,,,, (x2)" to listOf("A", "Bm"),
                "গীত রজেবাক নানান মানজে নানান দোগে,,,,," to listOf("Bm", "D", "Em", "Bm"),
                "নানান মানজে নানান হদা,,,,, হবাক তরে, হবাক তরে,,,, (x2)" to listOf("Bm", "A", "Bm"),
                "তুই ম গীত ন গেনে মানজো গীত গাজ,,,, মানজো জাদো সোমারে হোমলে মিজি জাজ (x2)" to listOf("Bm", "Em", "A", "Bm"),
                "মনোট দুঃগ বাড়ি যায়, তরে নিনে বানা তরে নিনে,,,,," to listOf("Bm", "D", "Em", "Bm"),
                "চিগন মানজোর চিগন মনোর মানুজ মুই · ত মনো আজা হেনে পরেই দিম" to listOf("Bm", "A", "Bm"),
                "চিগণ জাদর চিগণ আজোর মানুজ মুই · ত মনো আজা হেনে পরেই দিম · ও চিক্কবি,,,," to listOf("Bm", "A", "Bm", "Em"),
            ),
        ),
        ExtractedSheet(
            id = "sheet_jodi_hon_din",
            matchedManifestId = null,
            title = "Jodi Honw Din Ehdot Ude",
            titleNative = "যদি হন দিন ইদত উদে",
            artist = "Ranjit Dewan (রনজিত দেওয়ান)",
            key = "Dm",
            bpm = 96,
            previewAsset = "music/sheet_jodi_hon_din.ogg",
            previewDurationMs = 44_400L,
            previewSizeBytes = 263_168L,
            lines = listOf(
                "যদি হন দিন ইদত উদে," to listOf("Dm", "A#", "Dm"),
                "তোগেজ মরে মোন মুরো মাই," to listOf("Dm", "F"),
                "জুমে জুমে গাংএ গাংএ সরাই সরাই, (x2)" to listOf("Gm", "C", "Am", "Dm"),
                "হয়দ বাচ্ছেই থেবে তুই মর পত্তান সেই," to listOf("F", "Dm"),
                "মরে ন পেই বুগ বাঙ্গিব মুইদ হাই নেই," to listOf("F", "Dm"),
                "ওলে সেই পন পানি বড়িবো, তর চোগো মাই," to listOf("Gm", "C", "Am", "Dm"),
                "যদি হন দিন ইদত উদে, তোগেজ মরে মোন মুরো মাই," to listOf("Dm", "A#", "Dm", "F"),
                "জুমে জুমে গাংএ গাংএ সরাই সরাই, (x2)" to listOf("Gm", "C", "Am", "Dm"),
                "হয়দ নিজির রেদত জুনান উদিলে," to listOf("F", "Dm"),
                "ইদত উদিবে তর মরে ন দেলে," to listOf("F", "Dm"),
                "ওলে সেই দুগে গিলে আঙ্গি জেবে গাই গাই," to listOf("Gm", "C", "Am", "Dm"),
                "যদি হন দিন ইদত উদে, তোগেজ মরে মোন মুরো মাই," to listOf("Dm", "A#", "Dm", "F"),
                "জুমে জুমে গাংএ গাংএ সরাই সরাই, (x2)" to listOf("Gm", "C", "Am", "Dm"),
            ),
        ),
    )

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
                hasRealLyrics = false,
                lyricLines = emptyList(),
            )
        }
        val sheets = extractedSheets()
        val standaloneSheets = sheets.filter { it.matchedManifestId == null }.mapIndexed { i, sh ->
            val estDur = if (sh.previewDurationMs > 0L) sh.previewDurationMs else (sh.lines.size * 10_000L).coerceAtLeast(120_000L)
            val (tl, ly) = buildSyncedFromLines(sh.lines, estDur)
            SongTrack(
                id = sh.id,
                title = sh.title,
                titleNative = sh.titleNative,
                artist = sh.artist,
                album = "Chakma Guitar Chords Pack",
                community = "Chakma",
                genre = "Chakma Acoustic · Preview Audio + Full Lyrics",
                assetPath = sh.previewAsset,
                remoteUrl = null,
                durationMs = estDur,
                sizeBytes = sh.previewSizeBytes,
                key = sh.key,
                bpm = sh.bpm,
                timeSignature = "4/4",
                strummingPattern = sh.strumming,
                recommendedCapo = 0,
                tuning = sh.tuning,
                sourceBadge = "Preview + Lyrics",
                hasRealLyrics = true,
                peaks = makePeaks(80 + i),
                chordTimeline = tl,
                lyricLines = ly,
            )
        }
        return featured + standaloneSheets + cxoBuiltins
    }

    private fun loadManifestSongs(): List<SongTrack> {
        val list = mutableListOf<SongTrack>()
        val matchedMap = extractedSheets().filter { it.matchedManifestId != null }.associateBy { it.matchedManifestId!! }
        runCatching {
            val raw = context.assets.open("chakma_music_manifest.json").bufferedReader().use { it.readText() }
            val root = JSONObject(raw)
            val arr = root.getJSONArray("tracks")
            val keys = arrayOf("Am", "G", "C", "Em", "D")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = "cxo_pack_${i + 1}"
                val title = obj.optString("title", "Track ${i + 1}")
                val filename = obj.optString("filename", "")
                val size = obj.optLong("size", 500_000L)
                val url = obj.optString("url", "")
                val key = keys[i % keys.size]
                val estDur = 210_000L + (i % 5) * 18_000L
                val matched = matchedMap[id]
                val lower = filename.lowercase()
                val artist = matched?.artist ?: when {
                    "kalayan" in lower || "kalayon" in lower -> "Kalayan Chakma"
                    "banashri" in lower -> "Banashri Chakma"
                    "ranjit" in lower -> "Ranjit Dewan"
                    "cunchu" in lower -> "Cunchu Chakma"
                    else -> "ChakmaXo Song Pack"
                }
                val (tl, ly) = if (matched != null) {
                    buildSyncedFromLines(matched.lines, estDur)
                } else {
                    buildTimeline(key, estDur) to emptyList()
                }
                list.add(
                    SongTrack(
                        id = id,
                        title = matched?.title ?: title,
                        titleNative = matched?.titleNative ?: title,
                        artist = artist,
                        album = if (matched != null) "Chakma Guitar Chords · Full Audio" else "Chakma Audio Song Pack",
                        community = "Chakma",
                        genre = if (matched != null) "Chakma Acoustic · Full Audio + Chords" else "Chakma Folk & Modern",
                        assetPath = null,
                        remoteUrl = url,
                        durationMs = estDur,
                        sizeBytes = size,
                        key = matched?.key ?: key,
                        bpm = matched?.bpm ?: (96 + (i % 4) * 6),
                        timeSignature = "4/4",
                        strummingPattern = matched?.strumming ?: "D  -  D  U  -  U  D  U",
                        recommendedCapo = 0,
                        tuning = matched?.tuning ?: "E A D G B E",
                        sourceBadge = if (matched != null) "Full Audio + Chords" else null,
                        hasRealLyrics = matched != null,
                        peaks = makePeaks(30 + i),
                        chordTimeline = tl,
                        lyricLines = ly,
                    ),
                )
            }
        }
        // Put the 5 matched full-audio chord songs right near the top for instant discovery
        return list.sortedBy { if (it.sourceBadge != null) 0 else 1 }
    }
}
