'use client';

import React, { useCallback, useEffect, useState } from 'react';
import {
  LayoutDashboard,
  FolderKanban,
  Music,
  Users,
  Disc,
  Languages,
  AudioWaveform,
  Cpu,
  Inbox,
  BarChart3,
  Settings,
  CheckCircle2,
  Upload,
  Save,
  Download,
  RefreshCw,
} from 'lucide-react';
import SyncTimelineEditor from '@/components/SyncTimelineEditor';
import UploadAudioModal from '@/components/UploadAudioModal';
import type {
  ChordTimelineEntry,
  CommunitySubmission,
  DashboardKpis,
  LyricLine,
  PipelineJob,
  SongRecord,
} from '@/types/lyirichord';

type NavSection =
  | 'overview'
  | 'songs'
  | 'artists'
  | 'albums'
  | 'languages'
  | 'sync'
  | 'pipeline'
  | 'submissions'
  | 'analytics'
  | 'settings';

export default function AdminDashboardPage() {
  const [section, setSection] = useState<NavSection>('sync');
  const [kpis, setKpis] = useState<DashboardKpis | null>(null);
  const [songs, setSongs] = useState<SongRecord[]>([]);
  const [submissions, setSubmissions] = useState<CommunitySubmission[]>([]);
  const [pipelineJobs, setPipelineJobs] = useState<PipelineJob[]>([]);
  const [selectedSongId, setSelectedSongId] = useState<string>('chiga_segen_01');
  const [draftChords, setDraftChords] = useState<ChordTimelineEntry[]>([]);
  const [draftLyrics, setDraftLyrics] = useState<LyricLine[]>([]);
  const [chordProText, setChordProText] = useState('');
  const [savingSync, setSavingSync] = useState(false);
  const [toast, setToast] = useState<string | null>(null);
  const [uploadModalOpen, setUploadModalOpen] = useState(false);

  const loadDashboard = useCallback(async () => {
    try {
      const res = await fetch('/api/dashboard');
      const data = await res.json();
      setKpis(data.kpis);
      setSongs(data.songs || []);
      setSubmissions(data.submissions || []);
      setPipelineJobs(data.pipelineJobs || []);
    } catch {
      // ignore transient startup
    }
  }, []);

  useEffect(() => {
    loadDashboard();
    const timer = setInterval(loadDashboard, 5000);
    return () => clearInterval(timer);
  }, [loadDashboard]);

  const activeSong = songs.find((s) => s.id === selectedSongId) || songs[0] || null;

  useEffect(() => {
    if (!activeSong) return;
    setDraftChords(activeSong.chordTimeline || []);
    setDraftLyrics(activeSong.lyricLines || []);
    setChordProText(activeSong.chordProText || '');
  }, [activeSong?.id]);

  const showToast = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(null), 3200);
  };

  const handleAutoParseChordPro = () => {
    if (!activeSong) return;
    const lines = chordProText
      .split('\n')
      .map((l) => l.trim())
      .filter(Boolean);
    const parsedChords: ChordTimelineEntry[] = [];
    const parsedLyrics: LyricLine[] = [];
    let cursorMs = 0;
    const chordRegex = /\[([^\]]+)\]/g;

    for (const line of lines) {
      const lineStart = cursorMs;
      const lineChords: { charIndex: number; chord: string }[] = [];
      let cleanText = '';
      let lastIdx = 0;
      let match: RegExpExecArray | null;
      chordRegex.lastIndex = 0;
      while ((match = chordRegex.exec(line)) !== null) {
        cleanText += line.slice(lastIdx, match.index);
        const chordName = match[1].trim();
        lineChords.push({ charIndex: cleanText.length, chord: chordName });
        parsedChords.push({
          startMs: cursorMs,
          endMs: cursorMs + 3500,
          chord: chordName,
          beatCount: 4,
        });
        cursorMs += 3500;
        lastIdx = match.index + match[0].length;
      }
      cleanText += line.slice(lastIdx);
      const lineEnd = Math.max(cursorMs, lineStart + 4000);
      cursorMs = lineEnd;
      parsedLyrics.push({
        startMs: lineStart,
        endMs: lineEnd,
        text: cleanText.trim() || line,
        chords: lineChords,
      });
    }

    if (parsedChords.length > 0) setDraftChords(parsedChords);
    if (parsedLyrics.length > 0) setDraftLyrics(parsedLyrics);
    showToast(`Parsed ${parsedChords.length} chord markers & ${parsedLyrics.length} lyric lines!`);
  };

  const handleSaveTimeline = async () => {
    if (!activeSong) return;
    setSavingSync(true);
    try {
      const res = await fetch(`/api/songs/${activeSong.id}/sync`, {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          chordTimeline: draftChords,
          lyricLines: draftLyrics,
          chordProText,
          status: 'Published',
        }),
      });
      if (res.ok) {
        await loadDashboard();
        showToast('Timeline synchronized & manifest.json updated!');
      }
    } finally {
      setSavingSync(false);
    }
  };

  const handleSubmissionAction = async (id: string, action: 'review_sync' | 'approve_draft' | 'decline') => {
    const res = await fetch(`/api/submissions/${id}/action`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ action }),
    });
    const data = await res.json();
    await loadDashboard();
    if (action === 'review_sync' && data.song?.id) {
      setSelectedSongId(data.song.id);
      setSection('sync');
      showToast(`Loaded "${data.song.metadata.title}" into Visual Sync Editor`);
    } else {
      showToast(`Submission #${id} updated (${action.replace('_', ' ')})`);
    }
  };

  const pendingSubmissions = submissions.filter((s) => s.status === 'PENDING');

  const navItems: { id: NavSection; label: string; icon: React.ReactNode; badge?: string }[] = [
    { id: 'overview', label: 'Dashboard Overview', icon: <LayoutDashboard className="h-4 w-4" /> },
    { id: 'songs', label: 'Catalog Manager · Songs', icon: <Music className="h-4 w-4" /> },
    { id: 'artists', label: 'Artists', icon: <Users className="h-4 w-4" /> },
    { id: 'albums', label: 'Albums', icon: <Disc className="h-4 w-4" /> },
    { id: 'languages', label: 'Languages', icon: <Languages className="h-4 w-4" /> },
    { id: 'sync', label: 'Visual Sync Editor', icon: <AudioWaveform className="h-4 w-4" /> },
    { id: 'pipeline', label: 'Audio Processing Pipeline', icon: <Cpu className="h-4 w-4" /> },
    {
      id: 'submissions',
      label: 'Community Submissions',
      icon: <Inbox className="h-4 w-4" />,
      badge: pendingSubmissions.length > 0 ? `${pendingSubmissions.length} Pending` : undefined,
    },
    {
      id: 'analytics',
      label: 'Analytics & CDN Storage',
      icon: <BarChart3 className="h-4 w-4" />,
      badge: kpis ? `Saved: ${kpis.savedPercent}%` : undefined,
    },
    { id: 'settings', label: 'Settings & Manifest Export', icon: <Settings className="h-4 w-4" /> },
  ];

  return (
    <div className="flex min-h-screen bg-[#0D1211] text-slate-100">
      {/* Left Navigation Sidebar */}
      <aside className="flex w-64 shrink-0 flex-col border-r border-[#263533] bg-[#111716]">
        <div className="flex items-center gap-2.5 border-b border-[#263533] px-5 py-4">
          <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-emerald-400/15 text-emerald-400">
            <AudioWaveform className="h-5 w-5" />
          </div>
          <span className="text-base font-bold tracking-tight text-white">LyiriChord Admin</span>
        </div>

        <nav className="flex-1 space-y-1 p-3">
          {navItems.map((item) => {
            const active = section === item.id;
            return (
              <button
                key={item.id}
                onClick={() => setSection(item.id)}
                className={`flex w-full items-center justify-between rounded-xl px-3 py-2.5 text-left text-xs font-medium transition ${
                  active
                    ? 'border border-emerald-400/40 bg-[#0F4C4C]/60 text-emerald-300'
                    : 'text-slate-300 hover:bg-[#1E2927]/70'
                }`}
              >
                <span className="flex items-center gap-2.5">
                  <span className={active ? 'text-emerald-400' : 'text-slate-400'}>{item.icon}</span>
                  <span>{item.label}</span>
                </span>
                {item.badge && (
                  <span className="rounded-full bg-[#1E2927] px-2 py-0.5 text-[10px] text-emerald-300">
                    {item.badge}
                  </span>
                )}
              </button>
            );
          })}
        </nav>

        <div className="border-t border-[#263533] p-4">
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-full bg-[#1E2927] font-bold text-emerald-400">
              SC
            </div>
            <div>
              <div className="text-xs font-semibold text-white">Admin: S. Chakma</div>
              <div className="text-[11px] text-slate-400">Superuser</div>
            </div>
          </div>
        </div>
      </aside>

      {/* Main Content Area */}
      <main className="flex-1 overflow-y-auto p-5">
        {toast && (
          <div className="mb-4 flex items-center gap-2 rounded-xl border border-emerald-400/40 bg-[#0F4C4C] px-4 py-2.5 text-xs font-medium text-emerald-200">
            <CheckCircle2 className="h-4 w-4 text-emerald-400" />
            {toast}
          </div>
        )}

        {/* Top 4 KPI Analytics Cards */}
        <div className="mb-5 grid grid-cols-1 gap-4 md:grid-cols-2 xl:grid-cols-4">
          <KpiCard
            title="Total Catalog"
            value={`${kpis?.totalCatalog ?? songs.length} Songs`}
            subtitle={`${kpis?.publishedCount ?? 0} published · Indigenous archive`}
          />
          <KpiCard
            title="Audio Compression Saved"
            value={`${kpis?.savedPercent ?? 92.2}% Storage Saved`}
            subtitle={`${kpis?.compressedTotalMb ?? 0} MB Opus vs. ${kpis?.originalTotalMb ?? 0} MB raw`}
          />
          <KpiCard
            title="Pending Submissions"
            value={`${kpis?.pendingSubmissions ?? pendingSubmissions.length} User Sheets`}
            subtitle="Review Queue"
          />
          <KpiCard
            title="Offline Sync Downloads"
            value={`${(kpis?.offlineSyncDownloads ?? 14250).toLocaleString()} Device Packs`}
            subtitle="CDN: R2-Compatible · HTTP Range"
          />
        </div>

        {/* Action Bar */}
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <FolderKanban className="h-4 w-4 text-emerald-400" />
            <span className="text-sm font-semibold text-white">Active Song:</span>
            <select
              value={activeSong?.id || ''}
              onChange={(e) => setSelectedSongId(e.target.value)}
              className="rounded-lg border border-[#263533] bg-[#161E1D] px-3 py-1.5 text-xs text-white outline-none focus:border-emerald-400"
            >
              {songs.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.metadata.title} ({s.metadata.titleNative}) — {s.metadata.artist} [{s.status}]
                </option>
              ))}
            </select>
          </div>
          <div className="flex items-center gap-2">
            <button
              onClick={loadDashboard}
              className="flex items-center gap-1.5 rounded-lg border border-[#263533] bg-[#161E1D] px-3 py-1.5 text-xs text-slate-200 hover:bg-[#1E2927]"
            >
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </button>
            <button
              onClick={() => setUploadModalOpen(true)}
              className="flex items-center gap-1.5 rounded-lg bg-emerald-400 px-3.5 py-1.5 text-xs font-bold text-[#0D1211] hover:bg-emerald-300"
            >
              <Upload className="h-3.5 w-3.5" /> Upload &amp; Compress Audio
            </button>
          </div>
        </div>

        {/* Section Switching */}
        {(section === 'sync' || section === 'overview') && activeSong && (
          <div className="grid grid-cols-1 gap-5 xl:grid-cols-12">
            {/* Center Workspace: Visual Sync Editor + Bottom Submissions Preview */}
            <div className="space-y-5 xl:col-span-8">
              <div>
                <h2 className="mb-2 text-base font-semibold text-white">Visual Chord &amp; Lyrics Sync Editor</h2>
                <SyncTimelineEditor
                  song={activeSong}
                  chordTimeline={draftChords}
                  lyricLines={draftLyrics}
                  onChangeChords={setDraftChords}
                  onChangeLyrics={setDraftLyrics}
                />
              </div>

              {/* Community Submissions Queue (Preview) */}
              <div className="rounded-2xl border border-[#263533] bg-[#161E1D] p-4">
                <h3 className="mb-3 text-sm font-semibold text-white">
                  Community Submissions Queue (Preview)
                </h3>
                {submissions.slice(0, 3).map((sub) => (
                  <div
                    key={sub.id}
                    className="mb-2 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#263533] bg-[#0D1211] p-3 last:mb-0"
                  >
                    <div>
                      <div className="text-sm font-semibold text-white">
                        Submission #{sub.id}: {sub.songName}
                        <span className="ml-2 rounded bg-[#1E2927] px-2 py-0.5 text-[10px] text-emerald-300">
                          {sub.status}
                        </span>
                      </div>
                      <div className="text-xs text-slate-400">{sub.note}</div>
                    </div>
                    <div className="flex items-center gap-2">
                      <button
                        onClick={() => handleSubmissionAction(sub.id, 'review_sync')}
                        className="rounded-lg bg-emerald-400 px-3 py-1.5 text-xs font-bold text-[#0D1211] hover:bg-emerald-300"
                      >
                        Review &amp; Sync
                      </button>
                      <button
                        onClick={() => handleSubmissionAction(sub.id, 'approve_draft')}
                        className="rounded-lg border border-[#263533] bg-[#1E2927] px-3 py-1.5 text-xs text-slate-200 hover:bg-[#263533]"
                      >
                        Approve Draft
                      </button>
                      <button
                        onClick={() => handleSubmissionAction(sub.id, 'decline')}
                        className="rounded-lg border border-[#263533] bg-[#1E2927] px-3 py-1.5 text-xs text-red-300 hover:bg-red-500/20"
                      >
                        Decline
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </div>

            {/* Right Inspector Panel: FFmpeg Compression Pipeline + ChordPro Editor */}
            <div className="space-y-5 xl:col-span-4">
              <div className="rounded-2xl border border-[#263533] bg-[#161E1D] p-4">
                <h3 className="mb-3 text-sm font-semibold text-white">
                  Audio Compression &amp; Metadata Inspector
                </h3>
                <div className="space-y-3 rounded-xl border border-[#263533] bg-[#0D1211] p-3.5 text-xs">
                  <div className="font-semibold text-emerald-400">Automated FFmpeg Compression Pipeline</div>
                  <PipelineLine
                    label="Source"
                    value={activeSong.pipelineInfo?.sourceFile || `${activeSong.id}.wav`}
                  />
                  <PipelineLine
                    label="Loudness Normalization"
                    value={`EBU R128 (-14 LUFS, TP -1.5 dB) · ✓ ${activeSong.pipelineInfo?.measuredLufs ?? -14.0} LUFS`}
                    ok
                  />
                  <PipelineLine
                    label="Audio Transcoding"
                    value={`${activeSong.pipelineInfo?.codecLabel || activeSong.media.codec} · ✓ ${activeSong.pipelineInfo?.compressedLabel || '3.1 MB'}`}
                    ok
                  />
                  <PipelineLine
                    label="Compression Ratio"
                    value={`${activeSong.pipelineInfo?.savedPercent ?? 92.2}% reduction, transparent acoustic fidelity`}
                  />
                  <PipelineLine
                    label="Cover Art"
                    value={activeSong.pipelineInfo?.coverLabel || '320x320 WebP'}
                  />
                  <PipelineLine
                    label="CDN Status"
                    value={activeSong.pipelineInfo?.cdnStatus || 'Published to CDN · manifest.json updated'}
                    ok
                  />
                </div>
              </div>

              <div className="rounded-2xl border border-[#263533] bg-[#161E1D] p-4">
                <h3 className="mb-2 text-sm font-semibold text-white">ChordPro / Lyrics Editor</h3>
                <textarea
                  value={chordProText}
                  onChange={(e) => setChordProText(e.target.value)}
                  rows={6}
                  className="w-full rounded-xl border border-[#263533] bg-[#0D1211] p-3 font-mono text-xs text-slate-100 outline-none focus:border-emerald-400"
                />
                <div className="mt-3 flex flex-wrap justify-between gap-2">
                  <button
                    onClick={handleAutoParseChordPro}
                    className="rounded-lg border border-emerald-400/40 bg-[#1E2927] px-3 py-2 text-xs font-semibold text-emerald-300 hover:bg-[#263533]"
                  >
                    Auto-Parse ChordPro → Timeline
                  </button>
                  <button
                    onClick={handleSaveTimeline}
                    disabled={savingSync}
                    className="flex items-center gap-2 rounded-lg bg-emerald-400 px-4 py-2 text-xs font-bold text-[#0D1211] hover:bg-emerald-300 disabled:opacity-50"
                  >
                    <Save className="h-3.5 w-3.5" />
                    {savingSync ? 'Saving...' : 'Save & Synchronize Timeline'}
                  </button>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* Audio Processing Pipeline Monitor */}
        {section === 'pipeline' && (
          <div className="rounded-2xl border border-[#263533] bg-[#161E1D] p-5">
            <h2 className="mb-4 text-base font-bold text-white">
              Audio Processing Pipeline (Opus &amp; FFmpeg Monitor)
            </h2>
            <div className="space-y-3">
              {pipelineJobs.map((job) => (
                <div key={job.id} className="rounded-xl border border-[#263533] bg-[#0D1211] p-4 text-xs">
                  <div className="mb-2 flex items-center justify-between">
                    <span className="text-sm font-semibold text-white">{job.songTitle}</span>
                    <span className="rounded-full bg-emerald-500/20 px-2.5 py-0.5 font-semibold text-emerald-300">
                      {job.status}
                    </span>
                  </div>
                  <div className="grid grid-cols-2 gap-2 text-slate-300 md:grid-cols-5">
                    <div>Source: {job.steps.source.fileName}</div>
                    <div>Loudnorm: {job.steps.loudnorm.measuredLufs ?? '-14.0'} LUFS</div>
                    <div>Codec: {job.steps.transcode.codec}</div>
                    <div>Saved: {job.steps.transcode.savedPercent}%</div>
                    <div>CDN: {job.steps.cdn.manifestUpdated ? 'manifest.json ✓' : 'Pending'}</div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Catalog Manager / Artists / Albums / Languages */}
        {(section === 'songs' || section === 'artists' || section === 'albums' || section === 'languages') && (
          <div className="rounded-2xl border border-[#263533] bg-[#161E1D] p-5">
            <h2 className="mb-4 text-base font-bold text-white">Catalog Manager ({songs.length} songs)</h2>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-[#263533] text-slate-400">
                  <tr>
                    <th className="py-2 pr-4">Title</th>
                    <th className="py-2 pr-4">Artist</th>
                    <th className="py-2 pr-4">Community</th>
                    <th className="py-2 pr-4">Key / BPM</th>
                    <th className="py-2 pr-4">Codec / Size</th>
                    <th className="py-2 pr-4">Status</th>
                    <th className="py-2">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#263533]/60">
                  {songs.map((s) => (
                    <tr key={s.id}>
                      <td className="py-2.5 pr-4 font-semibold text-white">
                        {s.metadata.title} ({s.metadata.titleNative})
                      </td>
                      <td className="py-2.5 pr-4 text-slate-300">{s.metadata.artist}</td>
                      <td className="py-2.5 pr-4 text-emerald-300">{s.metadata.community}</td>
                      <td className="py-2.5 pr-4 text-slate-300">
                        {s.metadata.defaultKey} · {s.metadata.bpm} BPM
                      </td>
                      <td className="py-2.5 pr-4 text-amber-300">
                        {s.media.codec} ({(s.media.compressedSizeBytes / (1024 * 1024)).toFixed(2)} MB)
                      </td>
                      <td className="py-2.5 pr-4">{s.status}</td>
                      <td className="py-2.5">
                        <button
                          onClick={() => {
                            setSelectedSongId(s.id);
                            setSection('sync');
                          }}
                          className="rounded bg-emerald-400/20 px-2.5 py-1 text-emerald-300 hover:bg-emerald-400/30"
                        >
                          Open Sync Editor
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {/* Full Submissions View */}
        {section === 'submissions' && (
          <div className="rounded-2xl border border-[#263533] bg-[#161E1D] p-5">
            <h2 className="mb-4 text-base font-bold text-white">Community Submissions Queue</h2>
            <div className="space-y-3">
              {submissions.map((sub) => (
                <div
                  key={sub.id}
                  className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#263533] bg-[#0D1211] p-4"
                >
                  <div>
                    <div className="font-semibold text-white">
                      #{sub.id} · {sub.songName} ({sub.languageCommunity})
                    </div>
                    <div className="text-xs text-slate-400">
                      By {sub.artistCommunity} · {sub.photoCount} sheet photos · Status: {sub.status}
                    </div>
                  </div>
                  <div className="flex gap-2">
                    <button
                      onClick={() => handleSubmissionAction(sub.id, 'review_sync')}
                      className="rounded-lg bg-emerald-400 px-3 py-1.5 text-xs font-bold text-[#0D1211]"
                    >
                      Review &amp; Sync
                    </button>
                    <button
                      onClick={() => handleSubmissionAction(sub.id, 'approve_draft')}
                      className="rounded-lg bg-[#1E2927] px-3 py-1.5 text-xs text-slate-200"
                    >
                      Approve Draft
                    </button>
                    <button
                      onClick={() => handleSubmissionAction(sub.id, 'decline')}
                      className="rounded-lg bg-[#1E2927] px-3 py-1.5 text-xs text-red-300"
                    >
                      Decline
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </div>
        )}

        {/* Analytics & Settings / Manifest Export */}
        {(section === 'analytics' || section === 'settings') && (
          <div className="rounded-2xl border border-[#263533] bg-[#161E1D] p-5">
            <h2 className="mb-2 text-base font-bold text-white">CDN Storage &amp; Manifest Export</h2>
            <p className="mb-4 text-xs text-slate-400">
              Download the versioned <code>manifest.json</code> consumed by the LyiriChord Android app for offline catalog diffing.
            </p>
            <a
              href="/api/manifest"
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-2 rounded-lg bg-emerald-400 px-4 py-2 text-xs font-bold text-[#0D1211]"
            >
              <Download className="h-4 w-4" /> View / Export manifest.json
            </a>
          </div>
        )}
      </main>

      <UploadAudioModal
        open={uploadModalOpen}
        onClose={() => setUploadModalOpen(false)}
        onUploaded={(songId) => {
          setSelectedSongId(songId);
          setSection('sync');
          loadDashboard();
          showToast('Audio uploaded! FFmpeg Opus compression pipeline running.');
        }}
      />
    </div>
  );
}

function KpiCard({ title, value, subtitle }: { title: string; value: string; subtitle: string }) {
  return (
    <div className="rounded-2xl border border-[#263533] bg-[#161E1D] p-4">
      <div className="text-xs text-slate-400">{title}</div>
      <div className="mt-1 text-xl font-bold text-white">{value}</div>
      <div className="mt-1 text-xs text-emerald-400">{subtitle}</div>
    </div>
  );
}

function PipelineLine({ label, value, ok }: { label: string; value: string; ok?: boolean }) {
  return (
    <div>
      <div className="font-semibold text-slate-200">{label}</div>
      <div className={ok ? 'text-emerald-300' : 'text-slate-400'}>{value}</div>
    </div>
  );
}
