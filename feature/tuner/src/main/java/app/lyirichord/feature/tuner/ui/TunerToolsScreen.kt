package app.lyirichord.feature.tuner.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lyirichord.core.audio.MetronomeSoundProfile
import app.lyirichord.core.audio.MetronomeState
import app.lyirichord.core.audio.MetronomeSubdivision
import app.lyirichord.core.audio.MetronomeTimeSignature
import app.lyirichord.core.designsystem.components.ChordDiagramSpec
import app.lyirichord.core.designsystem.components.GuitarFretboard
import app.lyirichord.core.designsystem.components.GuitarHeadstock
import app.lyirichord.core.designsystem.components.MetronomeProgressRing
import app.lyirichord.core.designsystem.components.TunerCentsGauge
import app.lyirichord.core.designsystem.theme.LyiriChordColors
import app.lyirichord.core.designsystem.theme.coralRed
import app.lyirichord.core.designsystem.theme.emerald
import app.lyirichord.core.designsystem.theme.warmAmber
import app.lyirichord.core.tuner.ChordDictionary
import app.lyirichord.core.tuner.TunerMode
import app.lyirichord.core.tuner.TunerPreset
import app.lyirichord.core.tuner.TunerState
import kotlin.math.roundToInt

private val subTabs = listOf("Tuner", "Chords", "Metronome")

/**
 * Unified "Tuner & Tools" screen — spec §3, Screen Group C: `Tuner` | `Chords` | `Metronome`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TunerToolsScreen(
    modifier: Modifier = Modifier,
    viewModel: TunerToolsViewModel = hiltViewModel(),
) {
    var selectedTab by remember { mutableStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }

    val tunerState by viewModel.tunerState.collectAsStateWithLifecycle()
    val chordState by viewModel.chordState.collectAsStateWithLifecycle()
    val metronomeState by viewModel.metronomeState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "Tuner & Tools",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LyiriChordColors.TextPrimary,
                        )
                    },
                    actions = {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "More",
                                    tint = LyiriChordColors.TextPrimary,
                                )
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (tunerState.noiseGateEnabled) "Noise Gate: ON" else "Noise Gate: OFF",
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        viewModel.toggleNoiseGate()
                                    },
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = emerald,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = emerald,
                        )
                    },
                ) {
                    subTabs.forEachIndexed { index, label ->
                        val selected = index == selectedTab
                        Tab(
                            selected = selected,
                            onClick = { selectedTab = index },
                            text = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) emerald else LyiriChordColors.TextSecondary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        when (selectedTab) {
            0 -> TunerTab(
                state = tunerState,
                onPermissionResult = viewModel::onAudioPermissionResult,
                onStartIfPermitted = viewModel::startTunerIfPermitted,
                onStop = viewModel::stopTuner,
                onPresetSelected = viewModel::selectPreset,
                onModeToggle = viewModel::setTunerMode,
                onStringButtonTap = viewModel::onStringButtonTap,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )

            1 -> ChordsTab(
                state = chordState,
                onSelectRoot = viewModel::selectRoot,
                onSelectQuality = viewModel::selectQuality,
                onCycleVoicing = viewModel::cycleVoicing,
                onStrumChord = viewModel::strumCurrentChord,
                onStringPluck = viewModel::pluckChordString,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )

            else -> MetronomeTab(
                state = metronomeState,
                onTapTempo = viewModel::tapTempo,
                onAdjustBpm = viewModel::adjustBpm,
                onSetBpm = viewModel::setBpm,
                onTogglePlay = viewModel::toggleMetronome,
                onTimeSignatureChange = viewModel::setTimeSignature,
                onSoundProfileChange = viewModel::setSoundProfile,
                onSubdivisionChange = viewModel::setSubdivision,
                onVolumeChange = viewModel::setMetronomeVolume,
                onAccentChange = viewModel::setAccentDownbeat,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 1. Pro Real-Time Guitar Tuner
// ---------------------------------------------------------------------------

@Composable
private fun TunerTab(
    state: TunerState,
    onPermissionResult: (Boolean) -> Unit,
    onStartIfPermitted: () -> Unit,
    onStop: () -> Unit,
    onPresetSelected: (TunerPreset) -> Unit,
    onModeToggle: (TunerMode) -> Unit,
    onStringButtonTap: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var presetMenuOpen by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        onPermissionResult(granted)
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        onPermissionResult(granted)
        if (!granted) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onStartIfPermitted()
        onDispose { onStop() }
    }

    // Haptic lock when pitch settles in tune
    LaunchedEffect(state.isInTune) {
        if (state.isInTune && state.hasSignal) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top control strip: Preset dropdown + AUTO/Manual switch
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LyiriChordColors.DarkSlatePine)
                            .border(1.dp, LyiriChordColors.BorderSubtle, RoundedCornerShape(10.dp))
                            .clickable { presetMenuOpen = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.preset.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = LyiriChordColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = "Select tuning preset",
                            tint = LyiriChordColors.TextSecondary,
                        )
                    }
                    DropdownMenu(expanded = presetMenuOpen, onDismissRequest = { presetMenuOpen = false }) {
                        TunerPreset.entries.forEach { preset ->
                            DropdownMenuItem(
                                text = { Text(preset.label) },
                                onClick = {
                                    presetMenuOpen = false
                                    onPresetSelected(preset)
                                },
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LyiriChordColors.DarkSlatePine)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (state.mode == TunerMode.AUTO) "AUTO" else "Manual",
                        style = MaterialTheme.typography.labelSmall,
                        color = emerald,
                        fontWeight = FontWeight.Bold,
                    )
                    Switch(
                        checked = state.mode == TunerMode.AUTO,
                        onCheckedChange = { isAuto ->
                            onModeToggle(if (isAuto) TunerMode.AUTO else TunerMode.MANUAL)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = emerald,
                            checkedTrackColor = LyiriChordColors.DeepTeal,
                        ),
                    )
                }
            }
        }

        if (!state.hasPermission) {
            item {
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = emerald,
                        contentColor = LyiriChordColors.ObsidianCharcoal,
                    ),
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enable Microphone for Live YIN Tuner", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Semicircular Cents Gauge
        item {
            TunerCentsGauge(
                centsOffset = state.centsOffset,
                isInTune = state.isInTune,
                hasSignal = state.hasSignal,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp),
            )
        }

        // Pitch Feedback Readout
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val pillColor = when {
                    !state.hasSignal -> LyiriChordColors.MutedCharcoalTeal
                    state.isInTune -> emerald
                    else -> coralRed
                }
                val textColor = if (state.hasSignal) LyiriChordColors.ObsidianCharcoal else LyiriChordColors.TextSecondary
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(pillColor)
                        .padding(horizontal = 20.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = state.statusText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                    )
                }

                val freqText = if (state.hasSignal) {
                    "%.2f Hz · %s".format(state.detectedFrequencyHz, state.targetStringLabel)
                } else {
                    "Listening · ${state.targetStringLabel}"
                }
                Text(
                    text = freqText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = LyiriChordColors.TextPrimary,
                )
                Text(
                    text = "±0.1 Hz accuracy · YIN DSP Engine · Noise Gate: ${if (state.noiseGateEnabled) "On" else "Off"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LyiriChordColors.TextSecondary,
                )
            }
        }

        // Realistic 3D-textured wooden headstock flanked by interactive string buttons
        item {
            val strings = state.preset.openStrings.ifEmpty {
                TunerPreset.GUITAR_STANDARD.openStrings
            }
            val half = strings.size / 2
            val leftStrings = strings.take(half).reversed()
            val rightStrings = strings.drop(half)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    leftStrings.forEach { note ->
                        val actualIdx = strings.indexOf(note)
                        StringPegButton(
                            label = note,
                            isSelected = state.selectedStringIndex == actualIdx,
                            isInTune = state.isInTune && state.selectedStringIndex == actualIdx,
                            onClick = { onStringButtonTap(actualIdx, note) },
                        )
                    }
                }

                GuitarHeadstock(
                    activeStringIndex = if (state.hasSignal || state.mode == TunerMode.MANUAL) state.selectedStringIndex else null,
                    isInTune = state.isInTune,
                    stringCount = strings.size,
                    modifier = Modifier
                        .weight(1f)
                        .height(205.dp)
                        .padding(horizontal = 12.dp),
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    rightStrings.forEach { note ->
                        val actualIdx = strings.indexOf(note)
                        StringPegButton(
                            label = note,
                            isSelected = state.selectedStringIndex == actualIdx,
                            isInTune = state.isInTune && state.selectedStringIndex == actualIdx,
                            onClick = { onStringButtonTap(actualIdx, note) },
                        )
                    }
                }
            }
        }

        item {
            val centsInt = state.centsOffset.roundToInt()
            val footer = when {
                !state.hasSignal -> "Tap any string to hear reference tone"
                state.isInTune -> "In Tune (0 cents)"
                centsInt > 0 -> "+$centsInt cents sharp"
                else -> "$centsInt cents flat"
            }
            Text(
                text = footer,
                style = MaterialTheme.typography.labelMedium,
                color = if (state.isInTune) emerald else LyiriChordColors.TextSecondary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun StringPegButton(
    label: String,
    isSelected: Boolean,
    isInTune: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = when {
        isSelected && isInTune -> emerald
        isSelected -> warmAmber
        else -> LyiriChordColors.BorderSubtle
    }
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(if (isSelected) LyiriChordColors.DeepTeal else LyiriChordColors.DarkSlatePine)
            .border(if (isSelected) 2.dp else 1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) emerald else LyiriChordColors.TextPrimary,
        )
    }
}

// ---------------------------------------------------------------------------
// 2. Interactive Realistic Chord Library
// ---------------------------------------------------------------------------

@Composable
private fun ChordsTab(
    state: ChordLibraryState,
    onSelectRoot: (String) -> Unit,
    onSelectQuality: (String) -> Unit,
    onCycleVoicing: (Int) -> Unit,
    onStrumChord: () -> Unit,
    onStringPluck: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val voicing = state.currentVoicing
    val totalVoicings = state.voicings.size.coerceAtLeast(1)
    val safeIdx = state.voicingIndex.coerceIn(0, totalVoicings - 1)

    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Root Note Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Root Note Selector",
                style = MaterialTheme.typography.labelMedium,
                color = LyiriChordColors.TextSecondary,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ChordDictionary.rootNotes) { root ->
                    val active = root == state.selectedRoot
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) emerald else LyiriChordColors.MutedCharcoalTeal)
                            .clickable { onSelectRoot(root) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = root,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (active) LyiriChordColors.ObsidianCharcoal else LyiriChordColors.TextPrimary,
                        )
                    }
                }
            }
        }

        // Chord Quality Selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Chord Quality Selector",
                style = MaterialTheme.typography.labelMedium,
                color = LyiriChordColors.TextSecondary,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ChordDictionary.chordQualities) { quality ->
                    val active = quality == state.selectedQuality
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) emerald else LyiriChordColors.MutedCharcoalTeal)
                            .clickable { onSelectQuality(quality) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = quality,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) LyiriChordColors.ObsidianCharcoal else LyiriChordColors.TextPrimary,
                        )
                    }
                }
            }
        }

        // Voicing Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(LyiriChordColors.DarkSlatePine)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onCycleVoicing(-1) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Prev", tint = emerald)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${state.selectedRoot} ${state.selectedQuality} — Voicing ${safeIdx + 1} of $totalVoicings",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = LyiriChordColors.TextPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    repeat(totalVoicings) { idx ->
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (idx == safeIdx) emerald else LyiriChordColors.MutedCharcoalTeal),
                        )
                    }
                }
            }
            IconButton(onClick = { onCycleVoicing(1) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next", tint = emerald)
            }
        }

        // Realistic Vertical Wooden Fretboard
        GuitarFretboard(
            spec = ChordDiagramSpec(
                name = voicing.name,
                frets = voicing.frets,
                fingers = voicing.fingers,
                baseFret = voicing.baseFret,
            ),
            highlightedStringIndex = state.highlightedStringIndex,
            onStringPluck = { idx ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onStringPluck(idx)
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        )

        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onStrumChord()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = emerald,
                contentColor = LyiriChordColors.ObsidianCharcoal,
            ),
        ) {
            Icon(Icons.Filled.VolumeUp, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Strum Chord (Audio Sample)", fontWeight = FontWeight.Bold)
        }

        Text(
            text = "Tap individual strings to pluck\n1: Index (Blue) · 2: Middle (Green) · 3: Ring (Orange) · 4: Pinky (Yellow)",
            style = MaterialTheme.typography.labelSmall,
            color = LyiriChordColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

// ---------------------------------------------------------------------------
// 3. Pro Metronome
// ---------------------------------------------------------------------------

@Composable
private fun MetronomeTab(
    state: MetronomeState,
    onTapTempo: () -> Unit,
    onAdjustBpm: (Int) -> Unit,
    onSetBpm: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onTimeSignatureChange: (MetronomeTimeSignature) -> Unit,
    onSoundProfileChange: (MetronomeSoundProfile) -> Unit,
    onSubdivisionChange: (MetronomeSubdivision) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onAccentChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(state.currentBeat, state.isPlaying) {
        if (state.isPlaying && state.currentBeat == 1 && state.accentDownbeat) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            MetronomeProgressRing(
                bpm = state.bpm,
                tempoLabel = state.tempoMarking,
                currentBeat = state.currentBeat,
                beatsPerBar = state.timeSignature.beatsPerBar,
                isPlaying = state.isPlaying,
                onTapTempo = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTapTempo()
                },
            )
        }

        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Beat ${state.currentBeat} / ${state.timeSignature.beatsPerBar}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LyiriChordColors.TextPrimary,
                )
                Text(
                    text = if (state.accentDownbeat) "Accent downbeat" else "Uniform beat",
                    style = MaterialTheme.typography.bodySmall,
                    color = LyiriChordColors.TextSecondary,
                )
            }
        }

        // Tactile BPM Slider flanked by - and +
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = { onAdjustBpm(-1) },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LyiriChordColors.DarkSlatePine),
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease BPM", tint = LyiriChordColors.TextPrimary)
                }
                Slider(
                    value = state.bpm.toFloat(),
                    onValueChange = { onSetBpm(it.roundToInt()) },
                    valueRange = 40f..240f,
                    colors = SliderDefaults.colors(thumbColor = emerald, activeTrackColor = emerald),
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { onAdjustBpm(1) },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(LyiriChordColors.DarkSlatePine),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase BPM", tint = LyiriChordColors.TextPrimary)
                }
            }
        }

        // 2x2 Control Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetronomeDropdownCard(
                        title = "Time Signature",
                        selectedLabel = state.timeSignature.label,
                        subtitle = "3/4, 6/8, 2/4",
                        options = MetronomeTimeSignature.entries.map { it.label to it },
                        onSelect = onTimeSignatureChange,
                        modifier = Modifier.weight(1f),
                    )
                    MetronomeDropdownCard(
                        title = "Sound Profile",
                        selectedLabel = state.soundProfile.label,
                        subtitle = "Woodblock, Rimshot...",
                        options = MetronomeSoundProfile.entries.map { it.label to it },
                        onSelect = onSoundProfileChange,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetronomeDropdownCard(
                        title = "Subdivision",
                        selectedLabel = state.subdivision.label,
                        subtitle = "Eighth, Triplet, 16th",
                        options = MetronomeSubdivision.entries.map { it.label to it },
                        onSelect = onSubdivisionChange,
                        modifier = Modifier.weight(1f),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(LyiriChordColors.DarkSlatePine)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Volume & Accent",
                            style = MaterialTheme.typography.labelMedium,
                            color = LyiriChordColors.TextSecondary,
                        )
                        Slider(
                            value = state.volume,
                            onValueChange = onVolumeChange,
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = emerald, activeTrackColor = emerald),
                            modifier = Modifier.height(26.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Accent Downbeat",
                                style = MaterialTheme.typography.labelSmall,
                                color = LyiriChordColors.TextPrimary,
                            )
                            Switch(
                                checked = state.accentDownbeat,
                                onCheckedChange = onAccentChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = emerald,
                                    checkedTrackColor = LyiriChordColors.DeepTeal,
                                ),
                            )
                        }
                    }
                }
            }
        }

        // Primary Emerald Play/Pause button
        item {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(emerald)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.isPlaying) "Stop Metronome" else "Start Metronome",
                    tint = LyiriChordColors.ObsidianCharcoal,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
    }
}

@Composable
private fun <T> MetronomeDropdownCard(
    title: String,
    selectedLabel: String,
    subtitle: String,
    options: List<Pair<String, T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(LyiriChordColors.DarkSlatePine)
                .clickable { expanded = true }
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = LyiriChordColors.TextSecondary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = selectedLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = LyiriChordColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = emerald,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = LyiriChordColors.TextSecondary,
                maxLines = 1,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (label, value) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}
