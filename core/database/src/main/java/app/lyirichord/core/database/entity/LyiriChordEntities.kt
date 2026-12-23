package app.lyirichord.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import app.lyirichord.core.database.model.ChordTimelineEntry
import app.lyirichord.core.database.model.LyricLine
import app.lyirichord.core.database.model.Song
import app.lyirichord.core.database.model.SongMedia
import app.lyirichord.core.database.model.SongMetadata
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val schemaVersion: Int,
    val title: String,
    val titleNative: String,
    val artist: String,
    val artistNative: String,
    val album: String,
    val community: String,
    val languageCode: String,
    val genre: String,
    val bpm: Int,
    val timeSignature: String,
    val defaultKey: String,
    val recommendedCapo: Int,
    val durationMs: Long,
    val audioUrl: String,
    val fallbackAudioUrl: String,
    val codec: String,
    val compressedSizeBytes: Long,
    val coverArtUrl: String,
    val waveformPeaks: List<Float>,
    val chordTimeline: List<ChordTimelineEntry>,
    val lyricLines: List<LyricLine>,
    val isFavorite: Boolean = false,
    val isDownloaded: Boolean = false,
    val localAudioPath: String? = null,
    val downloadProgress: Float = 0f,
    val lastPlayedAt: Long = 0L,
) {
    fun toDomainSong(): Song = Song(
        schemaVersion = schemaVersion,
        id = id,
        metadata = SongMetadata(
            title = title,
            titleNative = titleNative,
            artist = artist,
            artistNative = artistNative,
            album = album,
            community = community,
            languageCode = languageCode,
            genre = genre,
            bpm = bpm,
            timeSignature = timeSignature,
            defaultKey = defaultKey,
            recommendedCapo = recommendedCapo,
            durationMs = durationMs,
        ),
        media = SongMedia(
            audioUrl = audioUrl,
            fallbackAudioUrl = fallbackAudioUrl,
            codec = codec,
            compressedSizeBytes = compressedSizeBytes,
            coverArtUrl = coverArtUrl,
            waveformPeaks = waveformPeaks,
        ),
        chordTimeline = chordTimeline,
        lyricLines = lyricLines,
    )

    companion object {
        fun fromDomainSong(
            song: Song,
            isFavorite: Boolean = false,
            isDownloaded: Boolean = false,
            localAudioPath: String? = null,
            lastPlayedAt: Long = 0L,
        ): SongEntity = SongEntity(
            id = song.id,
            schemaVersion = song.schemaVersion,
            title = song.metadata.title,
            titleNative = song.metadata.titleNative,
            artist = song.metadata.artist,
            artistNative = song.metadata.artistNative,
            album = song.metadata.album,
            community = song.metadata.community,
            languageCode = song.metadata.languageCode,
            genre = song.metadata.genre,
            bpm = song.metadata.bpm,
            timeSignature = song.metadata.timeSignature,
            defaultKey = song.metadata.defaultKey,
            recommendedCapo = song.metadata.recommendedCapo,
            durationMs = song.metadata.durationMs,
            audioUrl = song.media.audioUrl,
            fallbackAudioUrl = song.media.fallbackAudioUrl,
            codec = song.media.codec,
            compressedSizeBytes = song.media.compressedSizeBytes,
            coverArtUrl = song.media.coverArtUrl,
            waveformPeaks = song.media.waveformPeaks,
            chordTimeline = song.chordTimeline,
            lyricLines = song.lyricLines,
            isFavorite = isFavorite,
            isDownloaded = isDownloaded,
            localAudioPath = localAudioPath,
            downloadProgress = if (isDownloaded) 1f else 0f,
            lastPlayedAt = lastPlayedAt,
        )
    }
}

@Entity(tableName = "setlists")
data class SetlistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val subtitle: String = "Setlist",
    val songIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "submissions")
data class SubmissionEntity(
    @PrimaryKey val id: String,
    val songName: String,
    val artistCommunity: String,
    val album: String,
    val languageCommunity: String,
    val lyricsText: String,
    val photoUris: List<String> = emptyList(),
    val status: String = "PENDING",
    val createdAt: Long = System.currentTimeMillis(),
)

class LyiriChordTypeConverters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromFloatList(list: List<Float>): String = json.encodeToString(list)

    @TypeConverter
    fun toFloatList(raw: String): List<Float> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromStringList(list: List<String>): String = json.encodeToString(list)

    @TypeConverter
    fun toStringList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromChordTimeline(list: List<ChordTimelineEntry>): String = json.encodeToString(list)

    @TypeConverter
    fun toChordTimeline(raw: String): List<ChordTimelineEntry> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromLyricLines(list: List<LyricLine>): String = json.encodeToString(list)

    @TypeConverter
    fun toLyricLines(raw: String): List<LyricLine> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)
}
