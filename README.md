# LyiriChord

Professional-grade, offline-first **native Android application** (Kotlin + Jetpack Compose + Material 3) paired with a **Web Admin Dashboard & Automated FFmpeg Audio Processing Backend** for playing along with Indigenous songs (Chakma, Marma, Tripura, Santali, Garo, Tanchangya) on guitar — beat-synced chords, karaoke-style scrolling lyrics, a realistic interactive wooden fretboard, a real-time YIN DSP tuner, and a pro metronome.

---

## Project Structure

```
LyiriChord/
├── app/                         # :app — MainActivity, root nav graph, Hilt entry point
├── core/
│   ├── designsystem/            # :core:designsystem — Obsidian Dark M3 theme + Canvas Fretboard, Headstock, Cents Gauge, Metronome Ring, Waveform Scrubber
│   ├── audio/                   # :core:audio — Media3 ExoPlayer + SimpleCache, Pitch-Preserved Tempo, A-B Loop, WorkManager Offline Downloads, PCM MetronomeEngine
│   ├── tuner/                   # :core:tuner — Pure-Kotlin YIN Pitch Detector + AudioRecord TunerEngine, Karplus-Strong ReferenceTonePlayer, ChordDictionary & Transpose/Capo math
│   ├── database/                # :core:database — Room AppDatabase, Entities, DAOs, SeedCatalog, CatalogRepository
│   └── network/                 # :core:network — Retrofit LyiriChordApi, Hilt NetworkModule, CatalogSyncManager
├── feature/
│   ├── home/                    # :feature:home — HomeScreen + HomeViewModel
│   ├── browse/                  # :feature:browse — BrowseScreen + BrowseViewModel
│   ├── library/                 # :feature:library — LibraryScreen + LibraryViewModel
│   ├── submit/                  # :feature:submit — SubmitLyricsScreen + SubmitLyricsViewModel (Multi-photo picker + backend sync)
│   ├── player/                  # :feature:player — PlayerScreen + PlayerViewModel (Dual View Modes, Chord Popover, Practice Toolkit)
│   └── tuner/                   # :feature:tuner — TunerToolsScreen + TunerToolsViewModel (Tuner, Chords, Metronome)
├── backend/                     # Node.js + Express API + Real FFmpeg EBU R128 / Opus / AAC / WebP / Waveform Pipeline + HTTP Range CDN
└── admin-web/                   # Next.js + React + Tailwind Dark-Mode Web Admin Dashboard + Visual Chord/Lyrics Sync Editor
```

---

## Running & Building

### 1. Automated Audio Backend (`backend/`)
Requires Node.js 18+, `pnpm`, and `ffmpeg` / `ffprobe` on `PATH`:
```bash
cd backend
pnpm install
pnpm start
# Listening on http://localhost:4000
```

### 2. Web Admin Dashboard (`admin-web/`)
```bash
cd admin-web
pnpm install
pnpm build
pnpm start
# Listening on http://localhost:3000 (proxies /api and /cdn to :4000)
```

### 3. Native Android App (`:app`)
Requires Android SDK (API 35) and JDK 17+:
```bash
./gradlew :app:assembleDebug
./gradlew :core:tuner:testDebugUnitTest
```
