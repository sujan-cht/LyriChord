package app.lyirichord.feature.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lyirichord.core.database.model.ChordTimelineEntry
import app.lyirichord.core.database.model.LyricLine
import app.lyirichord.core.designsystem.components.ChordDiagramSpec
import app.lyirichord.core.designsystem.components.GuitarFretboard
import app.lyirichord.core.designsystem.components.MiniChordDiagram
import app.lyirichord.core.designsystem.components.WaveformScrubber
import app.lyirichord.core.designsystem.theme.LyiriChordColors
import app.lyirichord.core.designsystem.theme.emerald
import app.lyirichord.core.designsystem.theme.warmAmber
import app.lyirichord.core.tuner.ChordDictionary
import app.lyirichord.core.tuner.ChordVoicing
import kotlin.math.roundToInt

enum class PlayerViewMode {
    CHORDS_OVER_LYRICS,
    DIAGRAM_TIMELINE;

    fun toggle() = if (this == CHORDS_OVER_LYRICS) DIAGRAM_TIMELINE else CHORDS_OVER_LYRICS
}

private fun ChordVoicing.toDiagramSpec() = ChordDiagramSpec(
    name = name,
    frets = frets,
    fingers = fingers,
    baseFret = baseFret,
)

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return "%02d:%02d".format(m, s)
}

/**
 * Synchronized Play-Along Player — spec §3, Screen Group B (core experience).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    songId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    LaunchedEffect(songId) {
        viewModel.loadSong(songId)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PlayerHeader(
                state = state,
                onBack = onBack,
                onViewModeToggle = viewModel::toggleViewMode,
                onOpenToolkit = { viewModel.openToolkit(true) },
                onToggleFavorite = viewModel::toggleFavorite,
                onDownloadSong = viewModel::downloadCurrentSong,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            AnimatedContent(
                targetState = state.viewMode,
                label = "player_view_mode",
            ) { mode ->
                when (mode) {
                    PlayerViewMode.CHORDS_OVER_LYRICS -> ChordsOverLyricsView(
                        state = state,
                        onChordTap = { chord ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.openChordPopover(chord)
                        },
                        onSeekFraction = { frac -> viewModel.seekTo((frac * state.durationMs).toLong()) },
                        onPlayPause = viewModel::togglePlayPause,
                        onRestart = viewModel::restart,
                        onRewind5 = { viewModel.seekBy(-5_000L) },
                        onForward5 = { viewModel.seekBy(5_000L) },
                        onToggleLoop = viewModel::toggleLoop,
                        onAdjustTranspose = viewModel::adjustTranspose,
                        onAdjustCapo = viewModel::adjustCapo,
                        onSelectSpeed = viewModel::setPlaybackSpeed,
                        onOpenToolkit = { viewModel.openToolkit(true) },
                    )

                    PlayerViewMode.DIAGRAM_TIMELINE -> DiagramTimelineView(
                        state = state,
                        onStringPluck = { voicing, strIdx ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.pluckString(voicing, strIdx)
                        },
                        onChordCardTap = { chord -> viewModel.openChordPopover(chord) },
                        onSeekFraction = { frac -> viewModel.seekTo((frac * state.durationMs).toLong()) },
                        onPlayPause = viewModel::togglePlayPause,
                        onRestart = viewModel::restart,
                        onRewind5 = { viewModel.seekBy(-5_000L) },
                        onForward5 = { viewModel.seekBy(5_000L) },
                        onToggleLoop = viewModel::toggleLoop,
                        onCycleSpeed = {
                            val next = when {
                                state.playbackSpeed < 0.9f -> 1.0f
                                state.playbackSpeed < 1.15f -> 1.25f
                                else -> 0.85f
                            }
                            viewModel.setPlaybackSpeed(next)
                        },
                    )
                }
            }
        }

        if (state.popoverChord != null) {
            ChordTapPreviewPopover(
                chord = state.popoverChord!!,
                voicingIndex = state.popoverVoicingIndex,
                isFavorite = state.song?.isFavorite ?: false,
                onCycleVoicing = viewModel::cyclePopoverVoicing,
                onStrum = viewModel::strumVoicing,
                onToggleFavorite = viewModel::toggleFavorite,
                onDismiss = viewModel::dismissChordPopover,
            )
        }

        if (state.toolkitOpen) {
            MusicianPracticeToolkit(
                state = state,
                onTransposeChange = viewModel::setTranspose,
                onCapoToggle = viewModel::toggleCapoEnabled,
                onCapoFretChange = viewModel::setCapoFret,
                onSpeedChange = viewModel::setPlaybackSpeed,
                onAbLoopToggle = viewModel::setAbLoopEnabled,
                onClickTrackToggle = viewModel::toggleClickTrack,
                onDismiss = { viewModel.openToolkit(false) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerHeader(
    state: PlayerUiState,
    onBack: () -> Unit,
    onViewModeToggle: () -> Unit,
    onOpenToolkit: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownloadSong: () -> Unit,
) {
    var overflowOpen by remember { mutableStateOf(false) }
    val song = state.song

    Column(modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = song?.let { "${it.title} (${it.titleNative})" } ?: "Loading...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LyiriChordColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song?.let { "${it.artist} · ${it.genre}" } ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = LyiriChordColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = LyiriChordColors.TextPrimary,
                    )
                }
            },
            actions = {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (song?.isFavorite == true) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (song?.isFavorite == true) emerald else LyiriChordColors.TextSecondary,
                    )
                }
                Box {
                    IconButton(onClick = { overflowOpen = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "More options",
                            tint = LyiriChordColors.TextPrimary,
                        )
                    }
                    DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Musician Practice Toolkit") },
                            leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                            onClick = {
                                overflowOpen = false
                                onOpenToolkit()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(if (song?.isDownloaded == true) "Offline Cached ✓" else "Download for Offline") },
                            leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                            onClick = {
                                overflowOpen = false
                                onDownloadSong()
                            },
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
            ),
        )

        // Sub-header row: Hi-Res Opus badge + Dual View Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(warmAmber.copy(alpha = 0.16f))
                    .border(1.dp, warmAmber.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "Hi-Res · ${song?.codec ?: "Opus 96k"}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = warmAmber,
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(LyiriChordColors.DarkSlatePine)
                    .border(1.dp, LyiriChordColors.BorderSubtle, RoundedCornerShape(10.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val lyricsSelected = state.viewMode == PlayerViewMode.CHORDS_OVER_LYRICS
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (lyricsSelected) emerald else LyiriChordColors.DarkSlatePine)
                        .clickable { if (!lyricsSelected) onViewModeToggle() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ViewList,
                        contentDescription = "Chords over Lyrics",
                        tint = if (lyricsSelected) LyiriChordColors.ObsidianCharcoal else LyiriChordColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (!lyricsSelected) emerald else LyiriChordColors.DarkSlatePine)
                        .clickable { if (lyricsSelected) onViewModeToggle() }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.GridView,
                        contentDescription = "Diagram Timeline",
                        tint = if (!lyricsSelected) LyiriChordColors.ObsidianCharcoal else LyiriChordColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// View 1: Chords over Lyrics View
// ---------------------------------------------------------------------------

@Composable
private fun ChordsOverLyricsView(
    state: PlayerUiState,
    onChordTap: (String) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onPlayPause: () -> Unit,
    onRestart: () -> Unit,
    onRewind5: () -> Unit,
    onForward5: () -> Unit,
    onToggleLoop: () -> Unit,
    onAdjustTranspose: (Int) -> Unit,
    onAdjustCapo: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onOpenToolkit: () -> Unit,
) {
    val listState = rememberLazyListState()
    val lyrics = state.song?.lyricLines.orEmpty()
    LaunchedEffect(state.activeLyricIndex) {
        if (lyrics.isNotEmpty() && state.activeLyricIndex in lyrics.indices) {
            listState.animateScrollToItem(state.activeLyricIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Pinned Mini Chord Diagram Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.uniqueDisplayChords) { chord ->
                val voicing = ChordDictionary.getVoicings(chord).firstOrNull()
                if (voicing != null) {
                    MiniChordDiagram(
                        spec = voicing.toDiagramSpec(),
                        isActive = chord == state.activeChordName,
                        onClick = { onChordTap(chord) },
                    )
                }
            }
        }

        // Session Metadata Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LyiriChordColors.DarkSlatePine)
                .clickable(onClick = onOpenToolkit)
                .padding(horizontal = 16.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val capoText = if (state.capoEnabled && state.capoFret > 0) "Fret ${state.capoFret}" else "Off"
            Text(
                text = "Key: ${state.effectiveKey} · Capo: $capoText · Tempo: ${"%.2g".format(state.playbackSpeed)}x · Transpose: ${if (state.transposeSemitones > 0) "+${state.transposeSemitones}" else state.transposeSemitones}",
                style = MaterialTheme.typography.labelSmall,
                color = LyiriChordColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Auto-Scrolling Synced Lyric Sheet
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(lyrics) { index, line ->
                SyncedLyricRow(
                    line = line,
                    isActive = index == state.activeLyricIndex,
                    displayChord = state::displayChord,
                    onChordTap = onChordTap,
                    onLineTap = { onSeekFraction(line.startMs.toFloat() / state.durationMs.toFloat()) },
                )
            }
        }

        // Thumb-Zone Practice & Playback Dock
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(LyiriChordColors.DarkSlatePine)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val dur = state.durationMs.coerceAtLeast(1L)
            WaveformScrubber(
                peaks = state.song?.waveformPeaks.orEmpty(),
                progressFraction = state.positionMs.toFloat() / dur.toFloat(),
                onSeekFraction = onSeekFraction,
                abLoopStartFraction = if (state.abLoopEnabled) state.abLoopStartMs.toFloat() / dur else null,
                abLoopEndFraction = if (state.abLoopEnabled) state.abLoopEndMs.toFloat() / dur else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (state.abLoopEnabled) {
                    Text(
                        text = "[A] ${formatMs(state.abLoopStartMs)} - [B] ${formatMs(state.abLoopEndMs)} Loop Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = warmAmber,
                    )
                } else {
                    Text(
                        text = if (state.clickTrackEnabled) "Metronome Overlay: ON" else "Tap any chord for fingering",
                        style = MaterialTheme.typography.labelSmall,
                        color = LyiriChordColors.TextSecondary,
                    )
                }
                Text(
                    text = "${formatMs(state.positionMs)} / ${formatMs(state.durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LyiriChordColors.TextSecondary,
                )
            }

            // Quick inline Transpose / Capo / Speed controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LyiriChordColors.MutedCharcoalTeal)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Transpose down",
                        tint = LyiriChordColors.TextPrimary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onAdjustTranspose(-1) },
                    )
                    Text(
                        text = "Key ${state.effectiveKey} (${if (state.transposeSemitones > 0) "+${state.transposeSemitones}" else state.transposeSemitones})",
                        style = MaterialTheme.typography.labelSmall,
                        color = LyiriChordColors.TextPrimary,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Transpose up",
                        tint = LyiriChordColors.TextPrimary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onAdjustTranspose(1) },
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LyiriChordColors.MutedCharcoalTeal)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Capo down",
                        tint = LyiriChordColors.TextPrimary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onAdjustCapo(-1) },
                    )
                    Text(
                        text = "Capo: ${state.capoFret}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LyiriChordColors.TextPrimary,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Capo up",
                        tint = LyiriChordColors.TextPrimary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onAdjustCapo(1) },
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LyiriChordColors.MutedCharcoalTeal)
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(0.85f, 1.0f, 1.25f).forEach { spd ->
                        val active = kotlin.math.abs(state.playbackSpeed - spd) < 0.03f
                        Text(
                            text = "${spd}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) emerald else LyiriChordColors.TextSecondary,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .clickable { onSelectSpeed(spd) }
                                .padding(horizontal = 4.dp),
                        )
                    }
                }
            }

            TransportRow(
                isPlaying = state.isPlaying,
                isLooping = state.isLooping,
                onRestart = onRestart,
                onRewind5 = onRewind5,
                onPlayPause = onPlayPause,
                onForward5 = onForward5,
                onToggleLoop = onToggleLoop,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SyncedLyricRow(
    line: LyricLine,
    isActive: Boolean,
    displayChord: (String) -> String,
    onChordTap: (String) -> Unit,
    onLineTap: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) LyiriChordColors.DeepTeal.copy(alpha = 0.5f) else LyiriChordColors.ObsidianCharcoal,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lyric_line_bg",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                width = if (isActive) 1.dp else 0.dp,
                color = if (isActive) emerald.copy(alpha = 0.45f) else bgColor,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onLineTap)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (line.chords.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                line.chords.forEach { lc ->
                    val shown = displayChord(lc.chord)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isActive) emerald.copy(alpha = 0.22f) else LyiriChordColors.MutedCharcoalTeal)
                            .clickable { onChordTap(shown) }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = shown,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = emerald,
                        )
                    }
                }
            }
        }
        Text(
            text = line.text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
            color = if (isActive) emerald else LyiriChordColors.TextPrimary.copy(alpha = 0.7f),
        )
    }
}

// ---------------------------------------------------------------------------
// View 2: Diagram Timeline View (Beat-Synced Fretboard Mode)
// ---------------------------------------------------------------------------

@Composable
private fun DiagramTimelineView(
    state: PlayerUiState,
    onStringPluck: (ChordVoicing, Int) -> Unit,
    onChordCardTap: (String) -> Unit,
    onSeekFraction: (Float) -> Unit,
    onPlayPause: () -> Unit,
    onRestart: () -> Unit,
    onRewind5: () -> Unit,
    onForward5: () -> Unit,
    onToggleLoop: () -> Unit,
    onCycleSpeed: () -> Unit,
) {
    val timeline = state.song?.chordTimeline.orEmpty()
    val activeIdx = state.activeTimelineIndex
    val activeChordName = state.activeChordName
    val voicing = ChordDictionary.getVoicings(activeChordName).firstOrNull()
        ?: ChordVoicing("Am", listOf(-1, 0, 2, 2, 1, 0), listOf(0, 0, 2, 3, 1, 0))
    val beatsPerChord = state.activeChordEntry?.beatCount ?: 4
    val currentBeat = state.currentBeatInChord

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Beat-Synced Chord Progression Bar
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            itemsIndexed(timeline) { index, entry ->
                val isActive = index == activeIdx
                val shown = state.displayChord(entry.chord)
                val subtitle = when {
                    isActive -> "Beat $currentBeat of ${entry.beatCount}"
                    index > activeIdx -> {
                        val beatsAway = ((entry.startMs - state.positionMs).coerceAtLeast(0L) /
                            (60_000L / (state.song?.bpm ?: 108).coerceAtLeast(40))).toInt().coerceAtLeast(1)
                        "in $beatsAway beats"
                    }
                    else -> "${entry.beatCount} beats"
                }
                ChordTimelineBlock(
                    chord = shown,
                    subtitle = subtitle,
                    isActive = isActive,
                    onClick = { onChordCardTap(shown) },
                )
            }
        }

        // Beat Pulse Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (b in 1..beatsPerChord.coerceAtMost(6)) {
                val activeDot = b == currentBeat
                Box(
                    modifier = Modifier
                        .size(if (activeDot) 12.dp else 9.dp)
                        .clip(CircleShape)
                        .background(if (activeDot) emerald else LyiriChordColors.MutedCharcoalTeal),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${state.song?.bpm ?: 108} BPM",
                style = MaterialTheme.typography.labelMedium,
                color = LyiriChordColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
            )
        }

        // Large Interactive Realistic Wooden Fretboard
        GuitarFretboard(
            spec = voicing.toDiagramSpec(),
            highlightedStringIndex = state.highlightedStringIndex,
            isVibrating = state.isPlaying,
            onStringPluck = { strIdx -> onStringPluck(voicing, strIdx) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        // Finger legend
        Text(
            text = "1: Index (Blue) · 2: Middle (Green) · 3: Ring (Orange) · 4: Pinky (Yellow)",
            style = MaterialTheme.typography.labelSmall,
            color = LyiriChordColors.TextSecondary,
            textAlign = TextAlign.Center,
        )

        // Synced Karaoke Lyric Line
        Text(
            text = state.activeLyricLine?.text ?: "Instrumental / Intro...",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = emerald,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        // Compact Bottom Transport
        val dur = state.durationMs.coerceAtLeast(1L)
        WaveformScrubber(
            peaks = state.song?.waveformPeaks.orEmpty(),
            progressFraction = state.positionMs.toFloat() / dur.toFloat(),
            onSeekFraction = onSeekFraction,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${"%.2g".format(state.playbackSpeed)}x",
                style = MaterialTheme.typography.labelMedium,
                color = emerald,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(LyiriChordColors.MutedCharcoalTeal)
                    .clickable(onClick = onCycleSpeed)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            TransportRow(
                isPlaying = state.isPlaying,
                isLooping = state.isLooping,
                onRestart = onRestart,
                onRewind5 = onRewind5,
                onPlayPause = onPlayPause,
                onForward5 = onForward5,
                onToggleLoop = onToggleLoop,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ChordTimelineBlock(
    chord: String,
    subtitle: String,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(104.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isActive) LyiriChordColors.DeepTeal.copy(alpha = 0.7f) else LyiriChordColors.DarkSlatePine)
            .border(
                width = if (isActive) 1.5.dp else 1.dp,
                color = if (isActive) emerald else LyiriChordColors.BorderSubtle,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = chord,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (isActive) emerald else LyiriChordColors.TextPrimary,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) emerald else LyiriChordColors.TextSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun TransportRow(
    isPlaying: Boolean,
    isLooping: Boolean,
    onRestart: () -> Unit,
    onRewind5: () -> Unit,
    onPlayPause: () -> Unit,
    onForward5: () -> Unit,
    onToggleLoop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onRestart) {
            Icon(Icons.Filled.SkipPrevious, contentDescription = "Restart", tint = LyiriChordColors.TextPrimary)
        }
        IconButton(onClick = onRewind5) {
            Icon(Icons.Filled.Replay5, contentDescription = "Rewind 5s", tint = LyiriChordColors.TextPrimary)
        }
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(emerald)
                .clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = LyiriChordColors.ObsidianCharcoal,
                modifier = Modifier.size(30.dp),
            )
        }
        IconButton(onClick = onForward5) {
            Icon(Icons.Filled.Forward5, contentDescription = "Forward 5s", tint = LyiriChordColors.TextPrimary)
        }
        IconButton(onClick = onToggleLoop) {
            Icon(
                imageVector = Icons.Filled.Repeat,
                contentDescription = "Loop",
                tint = if (isLooping) warmAmber else LyiriChordColors.TextSecondary,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Interactive Overlays
// ---------------------------------------------------------------------------

@Composable
private fun ChordTapPreviewPopover(
    chord: String,
    voicingIndex: Int,
    isFavorite: Boolean,
    onCycleVoicing: (Int) -> Unit,
    onStrum: (ChordVoicing) -> Unit,
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
) {
    val voicings = ChordDictionary.getVoicings(chord)
    val safeIdx = voicingIndex.coerceIn(0, (voicings.size - 1).coerceAtLeast(0))
    val voicing = voicings.getOrNull(safeIdx)
        ?: ChordVoicing(chord, listOf(-1, 0, 2, 2, 1, 0), listOf(0, 0, 2, 3, 1, 0))

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = LyiriChordColors.DarkSlatePine),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$chord chord fingering — Voice #${safeIdx + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = LyiriChordColors.TextPrimary,
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = LyiriChordColors.TextSecondary)
                    }
                }

                if (voicings.size > 1) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconButton(onClick = { onCycleVoicing(-1) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous voicing", tint = emerald)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            voicings.indices.forEach { idx ->
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (idx == safeIdx) emerald else LyiriChordColors.MutedCharcoalTeal),
                                )
                            }
                        }
                        IconButton(onClick = { onCycleVoicing(1) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next voicing", tint = emerald)
                        }
                    }
                }

                GuitarFretboard(
                    spec = voicing.toDiagramSpec(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { onStrum(voicing) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = emerald,
                            contentColor = LyiriChordColors.ObsidianCharcoal,
                        ),
                    ) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Strum chord", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = null,
                            tint = emerald,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isFavorite) "Saved" else "Favorite")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicianPracticeToolkit(
    state: PlayerUiState,
    onTransposeChange: (Int) -> Unit,
    onCapoToggle: (Boolean) -> Unit,
    onCapoFretChange: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onAbLoopToggle: (Boolean) -> Unit,
    onClickTrackToggle: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = LyiriChordColors.DarkSlatePine,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.MusicNote, contentDescription = null, tint = emerald)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Musician Practice Toolkit",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LyiriChordColors.TextPrimary,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = LyiriChordColors.TextSecondary)
                }
            }

            // 1. Instant Transpose
            Column {
                val baseKey = state.song?.defaultKey ?: "Am"
                Text(
                    text = "Instant Transpose: $baseKey → ${state.effectiveKey} (${if (state.transposeSemitones > 0) "+${state.transposeSemitones}" else state.transposeSemitones} semitones)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LyiriChordColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Slider(
                    value = state.transposeSemitones.toFloat(),
                    onValueChange = { onTransposeChange(it.roundToInt()) },
                    valueRange = -6f..6f,
                    steps = 11,
                    colors = SliderDefaults.colors(thumbColor = emerald, activeTrackColor = emerald),
                )
            }

            HorizontalDivider(color = LyiriChordColors.BorderSubtle)

            // 2. Capo Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Capo Mode", color = LyiriChordColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (state.capoEnabled) {
                            "Capo ${state.capoFret} — Shapes: ${state.uniqueDisplayChords.joinToString(", ")}"
                        } else {
                            "No capo (concert pitch)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LyiriChordColors.TextSecondary,
                    )
                }
                Switch(
                    checked = state.capoEnabled,
                    onCheckedChange = onCapoToggle,
                    colors = SwitchDefaults.colors(checkedThumbColor = emerald, checkedTrackColor = LyiriChordColors.DeepTeal),
                )
            }
            if (state.capoEnabled) {
                Slider(
                    value = state.capoFret.toFloat(),
                    onValueChange = { onCapoFretChange(it.roundToInt()) },
                    valueRange = 1f..10f,
                    steps = 8,
                    colors = SliderDefaults.colors(thumbColor = emerald, activeTrackColor = emerald),
                )
            }

            HorizontalDivider(color = LyiriChordColors.BorderSubtle)

            // 3. Tempo / Speed Control (pitch preserved)
            Column {
                Text(
                    text = "Tempo / Speed: ${"%.2f".format(state.playbackSpeed)}x (Pitch Preserved)",
                    color = LyiriChordColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Slider(
                    value = state.playbackSpeed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.5f..1.25f,
                    colors = SliderDefaults.colors(thumbColor = emerald, activeTrackColor = emerald),
                )
            }

            HorizontalDivider(color = LyiriChordColors.BorderSubtle)

            // 4. A-B Loop Practice
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("A-B Loop Practice", color = LyiriChordColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Repeat Chorus [${formatMs(state.abLoopStartMs)} - ${formatMs(state.abLoopEndMs)}]",
                        style = MaterialTheme.typography.bodySmall,
                        color = warmAmber,
                    )
                }
                Switch(
                    checked = state.abLoopEnabled,
                    onCheckedChange = onAbLoopToggle,
                    colors = SwitchDefaults.colors(checkedThumbColor = emerald, checkedTrackColor = LyiriChordColors.DeepTeal),
                )
            }

            // 5. Metronome Click-Track Overlay
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("Metronome Click-Track Overlay", color = LyiriChordColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (state.clickTrackEnabled) {
                            "ON · ${state.song?.timeSignature ?: "4/4"}, Woodblock"
                        } else {
                            "Layer beat-synced click over playback"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LyiriChordColors.TextSecondary,
                    )
                }
                Switch(
                    checked = state.clickTrackEnabled,
                    onCheckedChange = onClickTrackToggle,
                    colors = SwitchDefaults.colors(checkedThumbColor = emerald, checkedTrackColor = LyiriChordColors.DeepTeal),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
