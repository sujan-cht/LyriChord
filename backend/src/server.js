import express from 'express';
import cors from 'cors';
import multer from 'multer';
import path from 'node:path';
import fs from 'node:fs/promises';
import { fileURLToPath } from 'node:url';
import { JsonStore } from './store.js';
import { ensureDemoOpusAsset, runAudioPipeline } from './audioPipeline.js';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, '..');
const dataDir = path.join(rootDir, 'data');
const uploadsDir = path.join(dataDir, 'uploads');
const cdnDir = path.join(dataDir, 'cdn');
const cdnAudioDir = path.join(cdnDir, 'audio');
const cdnCoverDir = path.join(cdnDir, 'covers');

const PORT = Number(process.env.PORT || 4000);

const store = new JsonStore(dataDir);
await store.init();
await fs.mkdir(uploadsDir, { recursive: true });
await fs.mkdir(cdnAudioDir, { recursive: true });
await fs.mkdir(cdnCoverDir, { recursive: true });

// Ensure demo Opus audio assets exist on disk so the Sync Editor plays real audio immediately
for (const song of store.db.songs) {
  await ensureDemoOpusAsset(path.join(cdnAudioDir, `${song.id}.opus`), 42);
}

const upload = multer({
  dest: uploadsDir,
  limits: { fileSize: 150 * 1024 * 1024 },
});

const app = express();
app.use(cors());
app.use(express.json({ limit: '10mb' }));
app.use('/cdn', express.static(cdnDir, { acceptRanges: true }));

function computeKpis() {
  const songs = store.db.songs;
  const totalOrig = songs.reduce((s, x) => s + (x.media?.originalSizeBytes || 0), 0);
  const totalComp = songs.reduce((s, x) => s + (x.media?.compressedSizeBytes || 0), 0);
  const savedPct = totalOrig > 0 ? Number((((totalOrig - totalComp) / totalOrig) * 100).toFixed(1)) : 0;
  const pendingCount = store.db.submissions.filter((s) => s.status === 'PENDING').length;

  return {
    totalCatalog: songs.length,
    publishedCount: songs.filter((s) => s.status === 'Published').length,
    savedPercent: savedPct,
    compressedTotalMb: Number((totalComp / (1024 * 1024)).toFixed(2)),
    originalTotalMb: Number((totalOrig / (1024 * 1024)).toFixed(2)),
    pendingSubmissions: pendingCount,
    offlineSyncDownloads: store.db.stats?.offlineSyncDownloads || 0,
  };
}

app.get('/api/health', (_req, res) => {
  res.json({ ok: true, service: 'lyirichord-backend', ffmpegPipeline: 'ready' });
});

app.get('/api/catalog', (_req, res) => {
  res.json({ songs: store.db.songs });
});

app.get('/api/manifest', async (_req, res) => {
  const manifest = await store.writeManifest();
  res.json(manifest);
});

app.get('/api/dashboard', (_req, res) => {
  res.json({
    kpis: computeKpis(),
    songs: store.db.songs,
    submissions: store.db.submissions,
    pipelineJobs: store.db.pipelineJobs,
  });
});

app.put('/api/songs/:id/sync', async (req, res) => {
  const song = store.db.songs.find((s) => s.id === req.params.id);
  if (!song) return res.status(404).json({ error: 'Song not found' });

  const { chordTimeline, lyricLines, chordProText, metadata, status } = req.body;
  if (Array.isArray(chordTimeline)) song.chordTimeline = chordTimeline;
  if (Array.isArray(lyricLines)) song.lyricLines = lyricLines;
  if (typeof chordProText === 'string') song.chordProText = chordProText;
  if (metadata && typeof metadata === 'object') {
    song.metadata = { ...song.metadata, ...metadata };
  }
  if (typeof status === 'string') song.status = status;

  await store.save();
  res.json({ ok: true, song, kpis: computeKpis() });
});

app.post(
  '/api/songs/upload',
  upload.fields([
    { name: 'audio', maxCount: 1 },
    { name: 'cover', maxCount: 1 },
  ]),
  async (req, res) => {
    const audioFile = req.files?.audio?.[0];
    if (!audioFile) {
      return res.status(400).json({ error: 'Audio file is required (field: audio).' });
    }
    const coverFile = req.files?.cover?.[0] || null;
    const title = (req.body.title || path.parse(audioFile.originalname).name || 'Untitled Song').trim();
    const titleNative = (req.body.titleNative || '').trim();
    const artist = (req.body.artist || 'Unknown Artist').trim();
    const community = (req.body.community || 'Chakma').trim();
    const bpm = Number(req.body.bpm || 104);
    const defaultKey = (req.body.defaultKey || 'Am').trim();

    const slug = `${title.toLowerCase().replace(/[^a-z0-9]+/g, '_').replace(/^_|_$/g, '')}_${Date.now().toString().slice(-4)}`;
    const jobId = `job_${Date.now().toString(36)}`;

    const job = {
      id: jobId,
      songId: slug,
      songTitle: titleNative ? `${title} (${titleNative})` : title,
      status: 'PROCESSING',
      createdAt: new Date().toISOString(),
      completedAt: null,
      steps: {
        source: { status: 'running', fileName: audioFile.originalname, sizeBytes: audioFile.size },
        loudnorm: { status: 'pending', targetLufs: -14, truePeakDb: -1.5, measuredLufs: null },
        transcode: { status: 'pending', codec: 'Opus VBR 96 kbps · 48kHz', compressedBytes: 0, savedPercent: 0 },
        coverArt: { status: 'pending', fileName: coverFile?.originalname || 'default.webp', dimensions: '320x320', sizeBytes: 0 },
        cdn: { status: 'pending', provider: 'Local CDN / R2-Compatible', manifestUpdated: false },
      },
    };
    store.db.pipelineJobs.unshift(job);
    await store.save();

    // Run real FFmpeg pipeline asynchronously
    (async () => {
      try {
        const result = await runAudioPipeline({
          job,
          sourceAudioPath: audioFile.path,
          sourceCoverPath: coverFile?.path || null,
          cdnAudioDir,
          cdnCoverDir,
          slug,
          onProgress: async () => {
            await store.save();
          },
        });

        const newSong = {
          schemaVersion: 1,
          id: slug,
          status: 'Published',
          metadata: {
            title,
            titleNative: titleNative || title,
            artist,
            artistNative: artist,
            album: req.body.album || 'Single',
            community,
            languageCode: 'ccp',
            genre: `${community} Folk`,
            bpm,
            timeSignature: '4/4',
            defaultKey,
            recommendedCapo: 0,
            durationMs: result.durationMs,
          },
          media: {
            audioUrl: `/cdn/audio/${result.opusFileName}`,
            fallbackAudioUrl: `/cdn/audio/${result.m4aFileName}`,
            codec: 'Opus VBR 96k',
            originalSizeBytes: result.originalBytes,
            compressedSizeBytes: result.compressedSizeBytes,
            coverArtUrl: result.coverFileName ? `/cdn/covers/${result.coverFileName}` : '/cdn/covers/default.webp',
            waveformPeaks: result.waveformPeaks,
          },
          pipelineInfo: {
            sourceFile: `${audioFile.originalname} (${(result.originalBytes / (1024 * 1024)).toFixed(2)} MB)`,
            measuredLufs: result.measuredLufs,
            codecLabel: 'Opus VBR 96 kbps, 48kHz, WebM/Ogg',
            compressedLabel: `${(result.compressedSizeBytes / (1024 * 1024)).toFixed(2)} MB`,
            savedPercent: result.savedPercent,
            coverLabel: `${result.coverFileName || 'default.webp'} (320x320)`,
            cdnStatus: 'Published to CDN · manifest.json updated',
          },
          chordProText: `[${defaultKey}] Verse 1...\n[C] Chorus...`,
          chordTimeline: [
            { startMs: 0, endMs: Math.min(4000, result.durationMs), chord: defaultKey, beatCount: 4 },
            { startMs: Math.min(4000, result.durationMs), endMs: Math.min(8000, result.durationMs), chord: 'C', beatCount: 4 },
          ],
          lyricLines: [
            { startMs: 0, endMs: Math.min(8000, result.durationMs), text: 'Tap + Add Lyric Marker to sync lyrics', chords: [{ charIndex: 0, chord: defaultKey }] },
          ],
        };
        store.db.songs.unshift(newSong);
        await store.save();
      } catch (err) {
        job.status = 'FAILED';
        job.error = err.message;
        await store.save();
      }
    })();

    res.status(202).json({ ok: true, jobId, songId: slug, job });
  },
);

app.get('/api/pipeline', (_req, res) => {
  res.json({ jobs: store.db.pipelineJobs });
});

app.get('/api/pipeline/:jobId', (req, res) => {
  const job = store.db.pipelineJobs.find((j) => j.id === req.params.jobId);
  if (!job) return res.status(404).json({ error: 'Job not found' });
  res.json({ job });
});

app.get('/api/submissions', (_req, res) => {
  res.json({ submissions: store.db.submissions });
});

app.post('/api/submissions', async (req, res) => {
  const { songName, artistCommunity, album = '', languageCommunity = 'Chakma', lyricsText = '', photoCount = 0 } = req.body;
  if (!songName || !artistCommunity) {
    return res.status(400).json({ error: 'songName and artistCommunity are required' });
  }
  const id = String(1242 + store.db.submissions.length);
  const sub = {
    id,
    songName,
    artistCommunity,
    album,
    languageCommunity,
    lyricsText,
    photoCount,
    note: `${languageCommunity} submission by ${artistCommunity}`,
    status: 'PENDING',
    createdAt: new Date().toISOString(),
  };
  store.db.submissions.unshift(sub);
  await store.save();
  res.status(201).json({ id, status: 'PENDING', message: 'Submitted for admin review' });
});

app.post('/api/submissions/:id/action', async (req, res) => {
  const sub = store.db.submissions.find((s) => s.id === req.params.id);
  if (!sub) return res.status(404).json({ error: 'Submission not found' });

  const { action } = req.body;
  if (action === 'decline') {
    sub.status = 'DECLINED';
    await store.save();
    return res.json({ ok: true, submission: sub, kpis: computeKpis() });
  }

  // approve_draft or review_sync: convert into a Draft song if not already created
  sub.status = action === 'review_sync' ? 'IN_SYNC' : 'APPROVED_DRAFT';
  const existingSong = store.db.songs.find((s) => s.id === `sub_${sub.id}`);
  let createdSong = existingSong;
  if (!existingSong) {
    const slug = `sub_${sub.id}`;
    await ensureDemoOpusAsset(path.join(cdnAudioDir, `${slug}.opus`), 36);
    createdSong = {
      schemaVersion: 1,
      id: slug,
      status: 'Draft',
      metadata: {
        title: sub.songName,
        titleNative: sub.songName,
        artist: sub.artistCommunity,
        artistNative: sub.artistCommunity,
        album: sub.album || 'Community Archive',
        community: sub.languageCommunity.split(' ')[0],
        languageCode: 'ccp',
        genre: 'Community Folk',
        bpm: 100,
        timeSignature: '4/4',
        defaultKey: 'Am',
        recommendedCapo: 0,
        durationMs: 36000,
      },
      media: {
        audioUrl: `/cdn/audio/${slug}.opus`,
        fallbackAudioUrl: `/cdn/audio/${slug}.opus`,
        codec: 'Opus VBR 96k',
        originalSizeBytes: 18500000,
        compressedSizeBytes: 1420000,
        coverArtUrl: '/cdn/covers/default.webp',
        waveformPeaks: Array.from({ length: 72 }, (_, i) => Number((0.2 + 0.65 * Math.abs(Math.sin(i * 0.35))).toFixed(3))),
      },
      pipelineInfo: {
        sourceFile: 'Community submission draft',
        measuredLufs: -14.0,
        codecLabel: 'Opus VBR 96 kbps, 48kHz',
        compressedLabel: '1.4 MB',
        savedPercent: 92.3,
        coverLabel: 'default.webp (320x320)',
        cdnStatus: 'Draft · Ready in Visual Sync Editor',
      },
      chordProText: sub.lyricsText || '[Am] Verse 1...',
      chordTimeline: [
        { startMs: 0, endMs: 4500, chord: 'Am', beatCount: 4 },
        { startMs: 4500, endMs: 9000, chord: 'C', beatCount: 4 },
      ],
      lyricLines: [
        { startMs: 0, endMs: 9000, text: sub.lyricsText.split('\n')[0] || sub.songName, chords: [{ charIndex: 0, chord: 'Am' }] },
      ],
    };
    store.db.songs.unshift(createdSong);
  }
  await store.save();
  res.json({ ok: true, submission: sub, song: createdSong, kpis: computeKpis() });
});

app.listen(PORT, () => {
  console.log(`LyiriChord Backend listening on http://localhost:${PORT}`);
});
