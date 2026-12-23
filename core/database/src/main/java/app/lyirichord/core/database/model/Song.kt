package app.lyirichord.core.database.model

import kotlinx.serialization.Serializable

/**
 * Versioned synced-song JSON schema (spec §5).
 *
 * `schemaVersion` lets the client detect shape changes and migrate safely.
 * The nested [chordTimeline] and [lyricLines] are the raw, untransformed
 * payloads; transposition/capo math happens in-memory at the feature layer,
 * never against the persisted record.
 */
@Serializable
data class Song(
    val schemaVersion: Int = 1,
    val id: String,
    val metadata: SongMetadata,
    val media: SongMedia,
    val chordTimeline: List<ChordTimelineEntry> = emptyList(),
    val lyricLines: List<LyricLine> = emptyList(),
)

@Serializable
data class SongMetadata(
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
    val strummingPattern: String = "D - D U - U D U",
    val durationMs: Long,
)

@Serializable
data class SongMedia(
    val audioUrl: String,
    val fallbackAudioUrl: String,
    val codec: String,
    val compressedSizeBytes: Long,
    val coverArtUrl: String,
    val waveformPeaks: List<Float>,
)

@Serializable
data class ChordTimelineEntry(
    val startMs: Long,
    val endMs: Long,
    val chord: String,
    val beatCount: Int,
)

@Serializable
data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val chords: List<LyricChord> = emptyList(),
)

@Serializable
data class LyricChord(
    val charIndex: Int,
    val chord: String,
)
