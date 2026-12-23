import fs from 'node:fs/promises';
import path from 'node:path';

function makePeaks(seed) {
  return Array.from({ length: 72 }, (_, idx) => {
    const val = Math.abs(Math.sin((idx + seed * 3) * 0.36)) * 0.72 + 0.18;
    return Number(Math.min(0.96, Math.max(0.14, val)).toFixed(3));
  });
}

function createInitialDb() {
  return {
    schemaVersion: 1,
    stats: {
      offlineSyncDownloads: 14250,
    },
    songs: [
      {
        schemaVersion: 1,
        id: 'chiga_segen_01',
        status: 'Published',
        metadata: {
          title: 'Chiga Segen',
          titleNative: 'চিগা সেগেন',
          artist: 'Pancham Chakma',
          artistNative: 'পঞ্চম চাকমা',
          album: 'Rangamati Acoustic',
          community: 'Chakma',
          languageCode: 'ccp',
          genre: 'Chakma Folk Rock',
          bpm: 108,
          timeSignature: '4/4',
          defaultKey: 'Am',
          recommendedCapo: 2,
          durationMs: 225000,
        },
        media: {
          audioUrl: '/cdn/audio/chiga_segen_01.opus',
          fallbackAudioUrl: '/cdn/audio/chiga_segen_01.m4a',
          codec: 'Opus VBR 96k',
          originalSizeBytes: 44669337,
          compressedSizeBytes: 3250585,
          coverArtUrl: '/cdn/covers/chiga_segen_01.webp',
          waveformPeaks: makePeaks(1),
        },
        pipelineInfo: {
          sourceFile: 'chiga_segen_orig.wav (42.6 MB)',
          measuredLufs: -14.2,
          codecLabel: 'Opus VBR 96 kbps, 48kHz, WebM/Ogg',
          compressedLabel: '3.1 MB',
          savedPercent: 92.7,
          coverLabel: 'chiga_segen_cover.webp (320x320, 28 KB)',
          cdnStatus: 'Published to CDN · manifest.json updated',
        },
        chordProText:
          '[Am] Moner bhitorke [C] chiga segen\n[G] ronge [F] rangiye...\n\n[C] Jajabor ponkhi [G] ure chole\n[Am] gane gane...',
        chordTimeline: [
          { startMs: 14200, endMs: 17500, chord: 'Am', beatCount: 4 },
          { startMs: 17500, endMs: 21000, chord: 'C', beatCount: 4 },
          { startMs: 21000, endMs: 24300, chord: 'G', beatCount: 4 },
          { startMs: 24300, endMs: 28100, chord: 'F', beatCount: 4 },
          { startMs: 28100, endMs: 32000, chord: 'Am', beatCount: 4 },
        ],
        lyricLines: [
          {
            startMs: 14200,
            endMs: 17500,
            text: 'Moner bhitorke',
            chords: [{ charIndex: 0, chord: 'Am' }],
          },
          {
            startMs: 17500,
            endMs: 21000,
            text: 'chiga segen',
            chords: [{ charIndex: 0, chord: 'C' }],
          },
          {
            startMs: 21000,
            endMs: 24300,
            text: 'ronge',
            chords: [{ charIndex: 0, chord: 'G' }],
          },
          {
            startMs: 24300,
            endMs: 28100,
            text: 'rangiye...',
            chords: [{ charIndex: 0, chord: 'F' }],
          },
        ],
      },
      {
        schemaVersion: 1,
        id: 'amae_maching',
        status: 'Published',
        metadata: {
          title: 'Amae',
          titleNative: 'আমায়ে',
          artist: 'Maching Marma',
          artistNative: 'মাচিং মার্মা',
          album: 'Bandarban Echoes',
          community: 'Marma',
          languageCode: 'mrh',
          genre: 'Marma Acoustic',
          bpm: 96,
          timeSignature: '4/4',
          defaultKey: 'G',
          recommendedCapo: 0,
          durationMs: 198000,
        },
        media: {
          audioUrl: '/cdn/audio/amae_maching.opus',
          fallbackAudioUrl: '/cdn/audio/amae_maching.m4a',
          codec: 'Opus VBR 96k',
          originalSizeBytes: 34200000,
          compressedSizeBytes: 2890120,
          coverArtUrl: '/cdn/covers/amae_maching.webp',
          waveformPeaks: makePeaks(2),
        },
        pipelineInfo: {
          sourceFile: 'amae_master.wav (32.6 MB)',
          measuredLufs: -14.0,
          codecLabel: 'Opus VBR 96 kbps, 48kHz',
          compressedLabel: '2.8 MB',
          savedPercent: 91.5,
          coverLabel: 'amae.webp (320x320, 24 KB)',
          cdnStatus: 'Published to CDN · manifest.json updated',
        },
        chordProText: '[G] Amae rong dhali de [Em] paharer buke\n[C] Sangu nodir jole [D] bheshe ashe gaan',
        chordTimeline: [
          { startMs: 4000, endMs: 9000, chord: 'G', beatCount: 4 },
          { startMs: 9000, endMs: 14000, chord: 'Em', beatCount: 4 },
          { startMs: 14000, endMs: 19000, chord: 'C', beatCount: 4 },
          { startMs: 19000, endMs: 24000, chord: 'D', beatCount: 4 },
        ],
        lyricLines: [
          { startMs: 4000, endMs: 14000, text: 'Amae rong dhali de paharer buke', chords: [{ charIndex: 0, chord: 'G' }] },
          { startMs: 14000, endMs: 24000, text: 'Sangu nodir jole bheshe ashe gaan', chords: [{ charIndex: 0, chord: 'C' }] },
        ],
      },
      {
        schemaVersion: 1,
        id: 'phool_gadhon',
        status: 'Published',
        metadata: {
          title: 'Phool Gadhon',
          titleNative: 'ফুল গাথন',
          artist: 'Tushar Tripura',
          artistNative: 'তুষার ত্রিপুরা',
          album: 'Khagrachari Strings',
          community: 'Tripura',
          languageCode: 'trp',
          genre: 'Tripura Folk',
          bpm: 112,
          timeSignature: '3/4',
          defaultKey: 'Em',
          recommendedCapo: 3,
          durationMs: 210000,
        },
        media: {
          audioUrl: '/cdn/audio/phool_gadhon.opus',
          fallbackAudioUrl: '/cdn/audio/phool_gadhon.m4a',
          codec: 'Opus VBR 96k',
          originalSizeBytes: 36800000,
          compressedSizeBytes: 3045400,
          coverArtUrl: '/cdn/covers/phool_gadhon.webp',
          waveformPeaks: makePeaks(3),
        },
        pipelineInfo: {
          sourceFile: 'phool_gadhon.flac (35.1 MB)',
          measuredLufs: -13.9,
          codecLabel: 'Opus VBR 96 kbps, 48kHz',
          compressedLabel: '2.9 MB',
          savedPercent: 91.7,
          coverLabel: 'phool_gadhon.webp (320x320, 26 KB)',
          cdnStatus: 'Published to CDN · manifest.json updated',
        },
        chordProText: '[Em] Baisabi sokale [C] phool gadhon\n[G] Surjer aloy [D] bhorer batash',
        chordTimeline: [
          { startMs: 3000, endMs: 7500, chord: 'Em', beatCount: 3 },
          { startMs: 7500, endMs: 12000, chord: 'C', beatCount: 3 },
          { startMs: 12000, endMs: 16500, chord: 'G', beatCount: 3 },
          { startMs: 16500, endMs: 21000, chord: 'D', beatCount: 3 },
        ],
        lyricLines: [
          { startMs: 3000, endMs: 12000, text: 'Baisabi sokale phool gadhon', chords: [{ charIndex: 0, chord: 'Em' }] },
          { startMs: 12000, endMs: 21000, text: 'Surjer aloy bhorer batash', chords: [{ charIndex: 0, chord: 'G' }] },
        ],
      },
    ],
    submissions: [
      {
        id: '1240',
        songName: 'Rangamati Mon',
        artistCommunity: 'Chakma_Musician99',
        album: 'Kaptai Lake Sessions',
        languageCommunity: 'Chakma (চাকমা)',
        lyricsText: '[Am] Moner bhitorke [C] chiga segen\n[G] ronge [F] rangiye...',
        photoCount: 2,
        note: 'Handwritten sheet, Chakma language, photo by user Chakma_Musician99',
        status: 'PENDING',
        createdAt: '2026-12-22T14:20:00Z',
      },
      {
        id: '1241',
        songName: 'Baha Sereng',
        artistCommunity: 'Soren Murmu',
        album: 'Varendra Roots',
        languageCommunity: 'Santali',
        lyricsText: '[D] Baha porob elo re, [G] madol baje dure...',
        photoCount: 1,
        note: 'Printed songbook scan, Santali community',
        status: 'PENDING',
        createdAt: '2026-12-23T08:15:00Z',
      },
    ],
    pipelineJobs: [
      {
        id: 'job_seed_01',
        songId: 'chiga_segen_01',
        songTitle: 'Chiga Segen (চিগা সেগেন)',
        status: 'COMPLETED',
        createdAt: '2026-12-22T10:00:00Z',
        completedAt: '2026-12-22T10:00:09Z',
        steps: {
          source: { status: 'done', fileName: 'chiga_segen_orig.wav', sizeBytes: 44669337, codec: 'pcm_s24le' },
          loudnorm: { status: 'done', targetLufs: -14, truePeakDb: -1.5, measuredLufs: -14.2 },
          transcode: { status: 'done', codec: 'Opus VBR 96 kbps · 48kHz', compressedBytes: 3250585, savedPercent: 92.7 },
          coverArt: { status: 'done', fileName: 'chiga_segen_cover.webp', dimensions: '320x320', sizeBytes: 28672 },
          cdn: { status: 'done', provider: 'Local CDN / R2-Compatible', manifestUpdated: true },
        },
      },
    ],
  };
}

export class JsonStore {
  constructor(dataDir) {
    this.dataDir = dataDir;
    this.dbPath = path.join(dataDir, 'db.json');
    this.manifestPath = path.join(dataDir, 'manifest.json');
    this.db = null;
  }

  async init() {
    await fs.mkdir(this.dataDir, { recursive: true });
    try {
      const raw = await fs.readFile(this.dbPath, 'utf8');
      this.db = JSON.parse(raw);
    } catch {
      this.db = createInitialDb();
      await this.save();
    }
    await this.writeManifest();
  }

  async save() {
    await fs.writeFile(this.dbPath, JSON.stringify(this.db, null, 2), 'utf8');
    await this.writeManifest();
  }

  async writeManifest() {
    const published = this.db.songs.filter((s) => s.status === 'Published');
    const totalCompressedBytes = published.reduce((sum, s) => sum + (s.media?.compressedSizeBytes || 0), 0);
    const manifest = {
      schemaVersion: this.db.schemaVersion || 1,
      generatedAt: new Date().toISOString(),
      totalCompressedBytes,
      songs: published.map(({ schemaVersion, id, metadata, media, chordTimeline, lyricLines }) => ({
        schemaVersion,
        id,
        metadata,
        media,
        chordTimeline,
        lyricLines,
      })),
    };
    await fs.writeFile(this.manifestPath, JSON.stringify(manifest, null, 2), 'utf8');
    return manifest;
  }
}
