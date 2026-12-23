package app.lyirichord.feature.submit.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lyirichord.core.designsystem.theme.LyiriChordColors
import app.lyirichord.core.designsystem.theme.coralRed
import app.lyirichord.core.designsystem.theme.emerald
import coil.compose.AsyncImage

private const val MAX_LYRIC_PAGES = 10

private val languageOptions = listOf(
    "Chakma (চাকমা)",
    "Marma (মারমা)",
    "Tripura (ত্রিপুরা)",
    "Santali",
    "Garo",
    "Tanchangya",
)

/**
 * Community "Share Lyrics & Chords" Submission Screen — spec §3, Screen Group A, item 3.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmitLyricsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SubmitLyricsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var languageDropdownOpen by remember { mutableStateOf(false) }
    var infoDialogOpen by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = MAX_LYRIC_PAGES),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onPhotosAdded(uris.map { it.toString() })
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = emerald,
        unfocusedBorderColor = LyiriChordColors.BorderSubtle,
        focusedTextColor = LyiriChordColors.TextPrimary,
        unfocusedTextColor = LyiriChordColors.TextPrimary,
        focusedLabelColor = emerald,
        unfocusedLabelColor = LyiriChordColors.TextSecondary,
        cursorColor = emerald,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Share Lyrics & Chords",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = LyiriChordColors.TextPrimary,
                    )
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
                    IconButton(onClick = { infoDialogOpen = true }) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "Info",
                            tint = LyiriChordColors.TextSecondary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column {
                    Text(
                        text = "Submit Indigenous Songs",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = LyiriChordColors.TextPrimary,
                    )
                    Text(
                        text = "Help preserve Indigenous lyrics & chord sheets",
                        style = MaterialTheme.typography.bodySmall,
                        color = LyiriChordColors.TextSecondary,
                    )
                }
            }

            if (state.submittedId != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LyiriChordColors.DeepTeal)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, tint = emerald)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Submitted (#${state.submittedId}) for Admin Review! Thank you for preserving Indigenous music.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LyiriChordColors.TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = viewModel::clearSubmittedBanner, modifier = Modifier.size(24.dp)) {
                            Icon(imageVector = Icons.Filled.Close, contentDescription = "Dismiss", tint = LyiriChordColors.TextSecondary)
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Lyrics pages · ${state.photoUris.size}/$MAX_LYRIC_PAGES",
                        style = MaterialTheme.typography.labelLarge,
                        color = LyiriChordColors.TextPrimary,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(LyiriChordColors.MutedCharcoalTeal)
                                    .border(1.dp, emerald.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Filled.AddAPhoto,
                                        contentDescription = "Add Photo",
                                        tint = emerald,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "+ Add Photo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = emerald,
                                    )
                                }
                            }
                        }
                        items(state.photoUris) { uri ->
                            Box(modifier = Modifier.size(92.dp)) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Uploaded lyric sheet",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(LyiriChordColors.DarkSlatePine),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(LyiriChordColors.ObsidianCharcoal.copy(alpha = 0.85f))
                                        .clickable { viewModel.onRemovePhoto(uri) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove",
                                        tint = LyiriChordColors.TextPrimary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.songName,
                    onValueChange = viewModel::onSongNameChange,
                    label = { Text("Song name (e.g., Rangamati Mon)") },
                    supportingText = { Text("${state.songName.length}/100") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = state.artistCommunity,
                    onValueChange = viewModel::onArtistChange,
                    label = { Text("Artist / Community") },
                    supportingText = { Text("${state.artistCommunity.length}/100") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = state.album,
                    onValueChange = viewModel::onAlbumChange,
                    label = { Text("Album (Optional)") },
                    supportingText = { Text("${state.album.length}/100") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(LyiriChordColors.DarkSlatePine)
                            .border(1.dp, LyiriChordColors.BorderSubtle, RoundedCornerShape(8.dp))
                            .clickable { languageDropdownOpen = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Language / Community",
                                style = MaterialTheme.typography.labelSmall,
                                color = LyiriChordColors.TextSecondary,
                            )
                            Text(
                                text = state.selectedLanguage,
                                style = MaterialTheme.typography.bodyLarge,
                                color = LyiriChordColors.TextPrimary,
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = "Select language",
                            tint = LyiriChordColors.TextSecondary,
                        )
                    }
                    DropdownMenu(
                        expanded = languageDropdownOpen,
                        onDismissRequest = { languageDropdownOpen = false },
                    ) {
                        languageOptions.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    viewModel.onLanguageSelected(option)
                                    languageDropdownOpen = false
                                },
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.lyricsText,
                    onValueChange = viewModel::onLyricsChange,
                    label = { Text("Paste lyrics & chords here (Optional)") },
                    minLines = 4,
                    maxLines = 8,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.errorMessage != null) {
                item {
                    Text(
                        text = state.errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = coralRed,
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LyiriChordColors.DarkSlatePine)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = LyiriChordColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Submissions are secure and reviewed by admins for verification before being added to the catalog.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LyiriChordColors.TextSecondary,
                    )
                }
            }

            item {
                Button(
                    onClick = viewModel::submit,
                    enabled = !state.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = emerald,
                        contentColor = LyiriChordColors.ObsidianCharcoal,
                    ),
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = LyiriChordColors.ObsidianCharcoal,
                        )
                    } else {
                        Icon(imageVector = Icons.Filled.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Submit to Admin Review",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (infoDialogOpen) {
        AlertDialog(
            onDismissRequest = { infoDialogOpen = false },
            containerColor = LyiriChordColors.DarkSlatePine,
            title = { Text("Community Guidelines", color = LyiriChordColors.TextPrimary) },
            text = {
                Text(
                    "Upload clear photos of handwritten or printed chord sheets, or paste ChordPro text like [Am]Moner bhitorke [C]chiga segen. Admins sync timestamps in the Web Sync Editor before publishing.",
                    color = LyiriChordColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { infoDialogOpen = false }) {
                    Text("Got it", color = emerald)
                }
            },
        )
    }
}
