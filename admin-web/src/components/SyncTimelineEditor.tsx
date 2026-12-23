'use client';

import React, { useEffect, useRef, useState } from 'react';
import {
  Play,
  Pause,
  Rewind,
  FastForward,
  Repeat,
  ZoomIn,
  ZoomOut,
  Plus,
  Magnet,
  Trash2,
} from 'lucide-react';
import type { ChordTimelineEntry, LyricLine, SongRecord } from '@/types/lyirichord';

interface Props {
  song: SongRecord;
  chordTimeline: ChordTimelineEntry[];
  lyricLines: LyricLine[];
  onChangeChords: (next: ChordTimelineEntry[]) => void;
  onChangeLyrics: (next: LyricLine[]) => void;
}

const CHORD_COLORS: Record<string, string> = {
  Am: 'bg-indigo-500/30 border-indigo-400 text-indigo-200',
  C: 'bg-sky-500/30 border-sky-400 text-sky-200',
  G: 'bg-emerald-500/30 border-emerald-400 text-emerald-200',
  F: 'bg-teal-500/30 border-teal-400 text-teal-200',
  Em: 'bg-amber-500/30 border-amber-400 text-amber-200',
  D: 'bg-purple-500/30 border-purple-400 text-purple-200',
};

function fmtTime(ms: number) {
  const totalSec = Math.max(0, ms / 1000);
  const mins = Math.floor(totalSec / 60);
  const secs = (totalSec % 60).toFixed(1).padStart(4, '0');
  return `${String(mins).padStart(2, '0')}:${secs}`;
}

export default function SyncTimelineEditor({
  song,
  chordTimeline,
  lyricLines,
  onChangeChords,
  onChangeLyrics,
}: Props) {
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const timelineRef = useRef<HTMLDivElement | null>(null);

  const [isPlaying, setIsPlaying] = useState(false);
  const [playheadMs, setPlayheadMs] = useState(14200);
  const [zoom, setZoom] = useState(1.2); // pixels per 25ms -> ~48px/s * zoom
  const [beatSnap, setBeatSnap] = useState(true);
  const [loopEnabled, setLoopEnabled] = useState(false);
  const [selectedChordIdx, setSelectedChordIdx] = useState<number | null>(null);
  const [draggingIdx, setDraggingIdx] = useState<number | null>(null);
  const [dragStartX, setDragStartX] = useState(0);
  const [dragOrigStartMs, setDragOrigStartMs] = useState(0);

  const totalTimelineMs = Math.max(song.metadata.durationMs || 42000, 42000);
  const viewDurationMs = Math.min(totalTimelineMs, 45000);
  const pxPerSec = 32 * zoom;
  const trackWidthPx = Math.max(760, Math.round((viewDurationMs / 1000) * pxPerSec));

  useEffect(() => {
    setIsPlaying(false);
    setPlayheadMs(0);
    setSelectedChordIdx(null);
  }, [song.id]);

  useEffect(() => {
    const audio = audioRef.current;
    if (!audio) return;
    const onTime = () => {
      const ms = Math.round(audio.currentTime * 1000);
      if (loopEnabled && ms >= 32000) {
        audio.currentTime = 12;
        setPlayheadMs(12000);
      } else {
        setPlayheadMs(ms);
      }
    };
    const onEnded = () => setIsPlaying(false);
    audio.addEventListener('timeupdate', onTime);
    audio.addEventListener('ended', onEnded);
    return () => {
      audio.removeEventListener('timeupdate', onTime);
      audio.removeEventListener('ended', onEnded);
    };
  }, [loopEnabled]);

  const togglePlay = () => {
    const audio = audioRef.current;
    if (!audio) return;
    if (isPlaying) {
      audio.pause();
      setIsPlaying(false);
    } else {
      audio.currentTime = playheadMs / 1000;
      audio.play().catch(() => {});
      setIsPlaying(true);
    }
  };

  const seekMs = (ms: number) => {
    const clamped = Math.max(0, Math.min(viewDurationMs, ms));
    setPlayheadMs(clamped);
    if (audioRef.current) audioRef.current.currentTime = clamped / 1000;
  };

  const snapMs = (ms: number) => {
    if (!beatSnap) return Math.round(ms);
    const beatMs = 60000 / Math.max(40, song.metadata.bpm || 108);
    return Math.round(Math.round(ms / (beatMs / 2)) * (beatMs / 2));
  };

  const handleTimelineClick = (e: React.MouseEvent<HTMLDivElement>) => {
    if (!timelineRef.current || draggingIdx !== null) return;
    const rect = timelineRef.current.getBoundingClientRect();
    const x = e.clientX - rect.left + timelineRef.current.scrollLeft;
    const ms = (x / pxPerSec) * 1000;
    seekMs(snapMs(ms));
  };

  const handleChordMouseDown = (e: React.MouseEvent, idx: number) => {
    e.stopPropagation();
    setSelectedChordIdx(idx);
    setDraggingIdx(idx);
    setDragStartX(e.clientX);
    setDragOrigStartMs(chordTimeline[idx].startMs);
  };

  useEffect(() => {
    if (draggingIdx === null) return;
    const onMove = (e: MouseEvent) => {
      const dx = e.clientX - dragStartX;
      const deltaMs = (dx / pxPerSec) * 1000;
      const entry = chordTimeline[draggingIdx];
      const dur = entry.endMs - entry.startMs;
      const nextStart = Math.max(0, snapMs(dragOrigStartMs + deltaMs));
      const updated = chordTimeline.map((item, idx) =>
        idx === draggingIdx ? { ...item, startMs: nextStart, endMs: nextStart + dur } : item,
      );
      onChangeChords(updated);
    };
    const onUp = () => setDraggingIdx(null);
    window.addEventListener('mousemove', onMove);
    window.addEventListener('mouseup', onUp);
    return () => {
      window.removeEventListener('mousemove', onMove);
      window.removeEventListener('mouseup', onUp);
    };
  }, [draggingIdx, dragStartX, dragOrigStartMs, pxPerSec, chordTimeline, onChangeChords]);

  const addChordMarker = () => {
    const startMs = snapMs(playheadMs);
    const next: ChordTimelineEntry = {
      startMs,
      endMs: startMs + 3500,
      chord: song.metadata.defaultKey || 'Am',
      beatCount: 4,
    };
    onChangeChords([...chordTimeline, next].sort((a, b) => a.startMs - b.startMs));
  };

  const addLyricMarker = () => {
    const startMs = snapMs(playheadMs);
    const next: LyricLine = {
      startMs,
      endMs: startMs + 4000,
      text: 'New lyric segment...',
      chords: [],
    };
    onChangeLyrics([...lyricLines, next].sort((a, b) => a.startMs - b.startMs));
  };

  const peaks = song.media.waveformPeaks?.length ? song.media.waveformPeaks : Array(64).fill(0.4);
  const beatMs = 60000 / Math.max(40, song.metadata.bpm || 108);
  const totalBeats = Math.floor(viewDurationMs / beatMs);

  return (
    <div className="rounded-2xl border border-[#263533] bg-[#161E1D] p-4 shadow-xl">
      <audio ref={audioRef} src={song.media.audioUrl} preload="metadata" />

      {/* Song Header Strip */}
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#263533] bg-[#1E2927]/70 px-4 py-2.5">
        <div>
          <span className="text-xs uppercase tracking-wider text-slate-400">Song: </span>
          <span className="font-semibold text-white">
            {song.metadata.title} ({song.metadata.titleNative}) — {song.metadata.artist}
          </span>
        </div>
        <div className="flex flex-wrap items-center gap-4 text-xs text-slate-300">
          <span>
            Community: <strong className="text-emerald-400">{song.metadata.community}</strong>
          </span>
          <span>
            BPM: <strong className="text-white">{song.metadata.bpm}</strong>
          </span>
          <span>
            Key: <strong className="text-white">{song.metadata.defaultKey}</strong>
          </span>
          <span>
            Duration: <strong className="text-white">{fmtTime(song.metadata.durationMs)}</strong>
          </span>
          <span
            className={`rounded-full px-2.5 py-0.5 font-semibold ${
              song.status === 'Published'
                ? 'bg-emerald-500/20 text-emerald-300'
                : 'bg-amber-500/20 text-amber-300'
            }`}
          >
            {song.status}
          </span>
        </div>
      </div>

      {/* Multi-Track Scrollable Timeline */}
      <div
        ref={timelineRef}
        onClick={handleTimelineClick}
        className="relative overflow-x-auto rounded-xl border border-[#263533] bg-[#0D1211] select-none"
      >
        <div style={{ width: `${trackWidthPx}px` }} className="relative py-2">
          {/* Time Ruler + Beat Grid */}
          <div className="relative h-10 border-b border-[#263533] text-[10px] text-slate-400">
            {Array.from({ length: Math.floor(viewDurationMs / 5000) + 1 }).map((_, idx) => {
              const ms = idx * 5000;
              const left = (ms / 1000) * pxPerSec;
              return (
                <div key={idx} style={{ left }} className="absolute top-0 flex flex-col items-start pl-1">
                  <span className="font-mono text-slate-300">{fmtTime(ms).slice(0, 5)}</span>
                </div>
              );
            })}
            {Array.from({ length: totalBeats }).map((_, b) => {
              const left = ((b * beatMs) / 1000) * pxPerSec;
              const bar = Math.floor(b / 4) + 1;
              const beat = (b % 4) + 1;
              return (
                <div
                  key={b}
                  style={{ left }}
                  className="absolute bottom-0 top-5 border-l border-[#263533]/60 pl-1 font-mono text-[9px] text-slate-500"
                >
                  {bar}.{beat}
                </div>
              );
            })}
          </div>

          {/* Track 1: Chord Sync Timeline */}
          <div className="relative h-16 border-b border-[#263533]/80 bg-[#121918]">
            <span className="pointer-events-none sticky left-2 top-1 z-10 inline-block rounded bg-[#0D1211]/80 px-2 py-0.5 text-[11px] font-medium text-slate-400">
              Chord Sync Timeline
            </span>
            {chordTimeline.map((entry, idx) => {
              const left = (entry.startMs / 1000) * pxPerSec;
              const width = Math.max(46, ((entry.endMs - entry.startMs) / 1000) * pxPerSec);
              const colorCls = CHORD_COLORS[entry.chord] || 'bg-emerald-500/25 border-emerald-400 text-emerald-200';
              const isSelected = selectedChordIdx === idx;
              return (
                <div
                  key={`${entry.chord}_${idx}`}
                  onMouseDown={(e) => handleChordMouseDown(e, idx)}
                  style={{ left, width }}
                  className={`absolute top-5 flex cursor-grab flex-col items-center rounded-md border px-2 py-1 text-xs font-bold shadow ${colorCls} ${
                    isSelected ? 'ring-2 ring-emerald-400' : ''
                  }`}
                >
                  <span>{entry.chord}</span>
                  <span className="text-[9px] font-normal opacity-80">{fmtTime(entry.startMs)}</span>
                </div>
              );
            })}
          </div>

          {/* Track 2: Waveform & Peak Data */}
          <div className="relative flex h-24 items-center border-b border-[#263533]/80 px-1">
            <span className="pointer-events-none absolute left-2 top-1 z-10 rounded bg-[#0D1211]/80 px-2 py-0.5 text-[11px] font-medium text-slate-400">
              Waveform &amp; Peak Data
            </span>
            <div className="flex h-16 w-full items-center justify-between gap-[2px]">
              {peaks.map((amp, i) => {
                const frac = i / peaks.length;
                const played = frac <= playheadMs / viewDurationMs;
                return (
                  <div
                    key={i}
                    style={{ height: `${Math.round(amp * 100)}%` }}
                    className={`flex-1 rounded-full transition-colors ${
                      played ? 'bg-emerald-400' : 'bg-emerald-500/45'
                    }`}
                  />
                );
              })}
            </div>
          </div>

          {/* Track 3: Synced Lyrics Line Track */}
          <div className="relative h-16 bg-[#121918]">
            <span className="pointer-events-none sticky left-2 top-1 z-10 inline-block rounded bg-[#0D1211]/80 px-2 py-0.5 text-[11px] font-medium text-slate-400">
              Synced Lyrics Line Track
            </span>
            {lyricLines.map((line, idx) => {
              const left = (line.startMs / 1000) * pxPerSec;
              const width = Math.max(96, ((line.endMs - line.startMs) / 1000) * pxPerSec);
              return (
                <div
                  key={idx}
                  style={{ left, width }}
                  className="absolute top-6 truncate rounded-md border border-[#263533] bg-[#1E2927] px-2 py-1 text-xs text-slate-100"
                  title={line.text}
                >
                  <span className="mr-1.5 font-mono text-[10px] text-emerald-400">{fmtTime(line.startMs)}</span>
                  {line.text}
                </div>
              );
            })}
          </div>

          {/* Vertical Playhead */}
          <div
            style={{ left: `${(playheadMs / 1000) * pxPerSec}px` }}
            className="pointer-events-none absolute bottom-0 top-0 z-20 w-0.5 bg-emerald-400 shadow-[0_0_10px_#34D399]"
          >
            <div className="-ml-1.5 h-3 w-3 rounded-full bg-emerald-400" />
          </div>
        </div>
      </div>

      {/* Selected Chord Quick Editor */}
      {selectedChordIdx !== null && chordTimeline[selectedChordIdx] && (
        <div className="mt-3 flex flex-wrap items-center gap-3 rounded-lg border border-emerald-500/30 bg-[#1E2927]/70 px-3 py-2 text-xs">
          <span className="text-emerald-300 font-semibold">Selected Chord Marker:</span>
          <input
            type="text"
            value={chordTimeline[selectedChordIdx].chord}
            onChange={(e) => {
              const val = e.target.value;
              onChangeChords(
                chordTimeline.map((c, i) => (i === selectedChordIdx ? { ...c, chord: val } : c)),
              );
            }}
            className="w-20 rounded border border-[#263533] bg-[#0D1211] px-2 py-1 text-white"
          />
          <span className="text-slate-400">
            Start: {fmtTime(chordTimeline[selectedChordIdx].startMs)} · Drag block horizontally to re-sync
          </span>
          <button
            onClick={() => {
              onChangeChords(chordTimeline.filter((_, i) => i !== selectedChordIdx));
              setSelectedChordIdx(null);
            }}
            className="ml-auto flex items-center gap-1 rounded bg-red-500/20 px-2 py-1 text-red-300 hover:bg-red-500/30"
          >
            <Trash2 className="h-3.5 w-3.5" /> Remove
          </button>
        </div>
      )}

      {/* Editing Toolbar */}
      <div className="mt-3 flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-1.5">
          <button
            onClick={togglePlay}
            className="flex h-9 w-9 items-center justify-center rounded-lg bg-emerald-400 text-[#0D1211] hover:bg-emerald-300"
            title="Play / Pause"
          >
            {isPlaying ? <Pause className="h-4 w-4" /> : <Play className="h-4 w-4" />}
          </button>
          <button
            onClick={() => seekMs(playheadMs - 5000)}
            className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#1E2927] text-slate-200 hover:bg-[#263533]"
            title="Rewind 5s"
          >
            <Rewind className="h-4 w-4" />
          </button>
          <button
            onClick={() => seekMs(playheadMs + 5000)}
            className="flex h-9 w-9 items-center justify-center rounded-lg bg-[#1E2927] text-slate-200 hover:bg-[#263533]"
            title="Forward 5s"
          >
            <FastForward className="h-4 w-4" />
          </button>
          <button
            onClick={() => setLoopEnabled((v) => !v)}
            className={`flex items-center gap-1.5 rounded-lg border px-3 py-1.5 text-xs font-medium ${
              loopEnabled
                ? 'border-amber-400/60 bg-amber-500/20 text-amber-300'
                : 'border-[#263533] bg-[#1E2927] text-slate-300'
            }`}
          >
            <Repeat className="h-3.5 w-3.5" />
            Loop 00:12.0 - 00:32.0
          </button>
          <span className="ml-2 font-mono text-xs text-emerald-400">{fmtTime(playheadMs)}</span>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="flex items-center gap-1.5 rounded-lg bg-[#1E2927] px-2.5 py-1.5 text-xs text-slate-300">
            <ZoomOut className="h-3.5 w-3.5 cursor-pointer" onClick={() => setZoom((z) => Math.max(0.6, z - 0.2))} />
            <input
              type="range"
              min={0.6}
              max={2.5}
              step={0.1}
              value={zoom}
              onChange={(e) => setZoom(Number(e.target.value))}
              className="w-20 accent-emerald-400"
            />
            <ZoomIn className="h-3.5 w-3.5 cursor-pointer" onClick={() => setZoom((z) => Math.min(2.5, z + 0.2))} />
          </div>

          <button
            onClick={() => setBeatSnap((v) => !v)}
            className={`flex items-center gap-1 rounded-lg border px-2.5 py-1.5 text-xs ${
              beatSnap
                ? 'border-emerald-400/50 bg-emerald-500/15 text-emerald-300'
                : 'border-[#263533] bg-[#1E2927] text-slate-400'
            }`}
            title="Beat Snap"
          >
            <Magnet className="h-3.5 w-3.5" /> Snap
          </button>

          <button
            onClick={addChordMarker}
            className="flex items-center gap-1 rounded-lg border border-[#263533] bg-[#1E2927] px-3 py-1.5 text-xs font-medium text-slate-100 hover:border-emerald-400/60"
          >
            <Plus className="h-3.5 w-3.5 text-emerald-400" /> Add Chord Marker
          </button>
          <button
            onClick={addLyricMarker}
            className="flex items-center gap-1 rounded-lg border border-[#263533] bg-[#1E2927] px-3 py-1.5 text-xs font-medium text-slate-100 hover:border-emerald-400/60"
          >
            <Plus className="h-3.5 w-3.5 text-emerald-400" /> Add Lyric Marker
          </button>
        </div>
      </div>
    </div>
  );
}
