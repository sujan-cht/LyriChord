export interface ChordTimelineEntry {
  startMs: number;
  endMs: number;
  chord: string;
  beatCount: number;
}

export interface LyricChord {
  charIndex: number;
  chord: string;
}

export interface LyricLine {
  startMs: number;
  endMs: number;
  text: string;
  chords: LyricChord[];
}

export interface SongRecord {
  schemaVersion: number;
  id: string;
  status: 'Published' | 'Draft' | string;
  metadata: {
    title: string;
    titleNative: string;
    artist: string;
    artistNative: string;
    album: string;
    community: string;
    languageCode: string;
    genre: string;
    bpm: number;
    timeSignature: string;
    defaultKey: string;
    recommendedCapo: number;
    durationMs: number;
  };
  media: {
    audioUrl: string;
    fallbackAudioUrl: string;
    codec: string;
    originalSizeBytes?: number;
    compressedSizeBytes: number;
    coverArtUrl: string;
    waveformPeaks: number[];
  };
  pipelineInfo?: {
    sourceFile: string;
    measuredLufs: number;
    codecLabel: string;
    compressedLabel: string;
    savedPercent: number;
    coverLabel: string;
    cdnStatus: string;
  };
  chordProText?: string;
  chordTimeline: ChordTimelineEntry[];
  lyricLines: LyricLine[];
}

export interface CommunitySubmission {
  id: string;
  songName: string;
  artistCommunity: string;
  album: string;
  languageCommunity: string;
  lyricsText: string;
  photoCount: number;
  note: string;
  status: string;
  createdAt: string;
}

export interface PipelineJob {
  id: string;
  songId: string;
  songTitle: string;
  status: string;
  createdAt: string;
  completedAt: string | null;
  steps: {
    source: { status: string; fileName: string; sizeBytes: number; codec?: string };
    loudnorm: { status: string; targetLufs: number; truePeakDb: number; measuredLufs: number | null };
    transcode: { status: string; codec: string; compressedBytes: number; savedPercent: number };
    coverArt: { status: string; fileName: string; dimensions: string; sizeBytes: number };
    cdn: { status: string; provider: string; manifestUpdated: boolean };
  };
}

export interface DashboardKpis {
  totalCatalog: number;
  publishedCount: number;
  savedPercent: number;
  compressedTotalMb: number;
  originalTotalMb: number;
  pendingSubmissions: number;
  offlineSyncDownloads: number;
}
