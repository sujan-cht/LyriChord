'use client';

import React, { useState } from 'react';
import { Upload, X, Loader2 } from 'lucide-react';

interface Props {
  open: boolean;
  onClose: () => void;
  onUploaded: (songId: string) => void;
}

export default function UploadAudioModal({ open, onClose, onUploaded }: Props) {
  const [title, setTitle] = useState('');
  const [titleNative, setTitleNative] = useState('');
  const [artist, setArtist] = useState('');
  const [community, setCommunity] = useState('Chakma');
  const [bpm, setBpm] = useState('108');
  const [defaultKey, setDefaultKey] = useState('Am');
  const [audioFile, setAudioFile] = useState<File | null>(null);
  const [coverFile, setCoverFile] = useState<File | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!open) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!audioFile) {
      setError('Please select a source audio file (WAV, FLAC, MP3, M4A, or OGG).');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const form = new FormData();
      form.append('audio', audioFile);
      if (coverFile) form.append('cover', coverFile);
      form.append('title', title || audioFile.name.replace(/\.[^.]+$/, ''));
      form.append('titleNative', titleNative);
      form.append('artist', artist || 'Indigenous Artist');
      form.append('community', community);
      form.append('bpm', bpm);
      form.append('defaultKey', defaultKey);

      const res = await fetch('/api/songs/upload', { method: 'POST', body: form });
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Upload failed');
      onUploaded(data.songId);
      onClose();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Upload failed');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4 backdrop-blur-sm">
      <div className="w-full max-w-lg rounded-2xl border border-[#263533] bg-[#161E1D] p-6 shadow-2xl">
        <div className="mb-4 flex items-center justify-between">
          <div>
            <h3 className="text-lg font-bold text-white">Upload Song to FFmpeg Opus Pipeline</h3>
            <p className="text-xs text-slate-400">
              Auto-runs EBU R128 (-14 LUFS), Opus VBR 96k, AAC fallback, WebP cover &amp; waveform peaks
            </p>
          </div>
          <button onClick={onClose} className="rounded-lg p-1 text-slate-400 hover:bg-[#1E2927]">
            <X className="h-5 w-5" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-3 text-sm">
          <div className="grid grid-cols-2 gap-3">
            <input
              type="text"
              placeholder="Song Title (e.g., Rangamati Mon)"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              className="rounded-lg border border-[#263533] bg-[#0D1211] px-3 py-2 text-white outline-none focus:border-emerald-400"
            />
            <input
              type="text"
              placeholder="Native Title (e.g., রাঙ্গামাটি মন)"
              value={titleNative}
              onChange={(e) => setTitleNative(e.target.value)}
              className="rounded-lg border border-[#263533] bg-[#0D1211] px-3 py-2 text-white outline-none focus:border-emerald-400"
            />
          </div>

          <div className="grid grid-cols-3 gap-3">
            <input
              type="text"
              placeholder="Artist"
              value={artist}
              onChange={(e) => setArtist(e.target.value)}
              className="rounded-lg border border-[#263533] bg-[#0D1211] px-3 py-2 text-white outline-none focus:border-emerald-400"
            />
            <select
              value={community}
              onChange={(e) => setCommunity(e.target.value)}
              className="rounded-lg border border-[#263533] bg-[#0D1211] px-3 py-2 text-white outline-none focus:border-emerald-400"
            >
              {['Chakma', 'Marma', 'Tripura', 'Santali', 'Garo', 'Tanchangya'].map((c) => (
                <option key={c} value={c}>{c}</option>
              ))}
            </select>
            <div className="flex gap-2">
              <input
                type="number"
                placeholder="BPM"
                value={bpm}
                onChange={(e) => setBpm(e.target.value)}
                className="w-1/2 rounded-lg border border-[#263533] bg-[#0D1211] px-2 py-2 text-white outline-none focus:border-emerald-400"
              />
              <input
                type="text"
                placeholder="Key"
                value={defaultKey}
                onChange={(e) => setDefaultKey(e.target.value)}
                className="w-1/2 rounded-lg border border-[#263533] bg-[#0D1211] px-2 py-2 text-white outline-none focus:border-emerald-400"
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <label className="flex cursor-pointer flex-col items-center justify-center rounded-xl border border-dashed border-emerald-400/50 bg-[#1E2927]/50 p-4 text-center hover:bg-[#1E2927]">
              <Upload className="mb-1 h-5 w-5 text-emerald-400" />
              <span className="text-xs font-medium text-white">
                {audioFile ? audioFile.name : 'Select Source Audio (WAV/MP3/FLAC)'}
              </span>
              <input
                type="file"
                accept="audio/*"
                className="hidden"
                onChange={(e) => setAudioFile(e.target.files?.[0] || null)}
              />
            </label>

            <label className="flex cursor-pointer flex-col items-center justify-center rounded-xl border border-dashed border-[#263533] bg-[#1E2927]/30 p-4 text-center hover:bg-[#1E2927]">
              <Upload className="mb-1 h-5 w-5 text-slate-400" />
              <span className="text-xs font-medium text-slate-300">
                {coverFile ? coverFile.name : 'Cover Art (Optional -> WebP)'}
              </span>
              <input
                type="file"
                accept="image/*"
                className="hidden"
                onChange={(e) => setCoverFile(e.target.files?.[0] || null)}
              />
            </label>
          </div>

          {error && <p className="text-xs text-red-400">{error}</p>}

          <div className="flex justify-end gap-2 pt-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-[#263533] px-4 py-2 text-slate-300 hover:bg-[#1E2927]"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="flex items-center gap-2 rounded-lg bg-emerald-400 px-4 py-2 font-semibold text-[#0D1211] hover:bg-emerald-300 disabled:opacity-50"
            >
              {submitting && <Loader2 className="h-4 w-4 animate-spin" />}
              Upload &amp; Run FFmpeg Pipeline
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
