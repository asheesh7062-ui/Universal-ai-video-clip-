package com.example.features.gaming

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.LocalAppStrings
import com.example.core.util.formatTimecode
import com.example.features.editor.EditorViewModel
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioTopBar
import com.example.ui.components.VideoPreviewStage

@Composable
fun GamingEditorScreen(
    projectId: String,
    editorViewModel: EditorViewModel,
    onBack: () -> Unit,
    onOpenFullEditor: (String) -> Unit,
    onOpenExport: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val project by editorViewModel.project.collectAsStateWithLifecycle()
    val feedback by editorViewModel.feedback.collectAsStateWithLifecycle()

    var gameTitle by remember { mutableStateOf("BGMI / Valorant / Free Fire") }
    var gameplayNotes by remember { mutableStateOf("1v4 final circle clutch and sniper headshots") }
    val gamingEffects = listOf("Cyber Neon", "Vivid HDR", "Cinema Teal", "Noir Mono")

    LaunchedEffect(projectId) {
        editorViewModel.loadProject(projectId)
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
            editorViewModel.updateProject {
                it.copy(sourceMediaUri = uri.toString(), mediaType = "VIDEO", mode = "GAMING")
            }
        }
    }

    Scaffold(
        topBar = { StudioTopBar(title = strings.gamingEditorTitle, onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val p = project
                VideoPreviewStage(
                    mediaUri = p?.sourceMediaUri,
                    mediaType = p?.mediaType ?: "VIDEO",
                    aspectRatio = p?.aspectRatio ?: "9:16",
                    filterPreset = p?.filterPreset ?: "Cyber Neon",
                    overlayText = p?.overlayText.orEmpty(),
                    activeSubtitle = null,
                    brightness = p?.brightness ?: 0f,
                    contrast = p?.contrast ?: 1.1f,
                    saturation = p?.saturation ?: 1.2f
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gaming_pick_clip_button")
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Gameplay", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            editorViewModel.updateProject {
                                it.copy(
                                    mode = "GAMING",
                                    aspectRatio = if (it.aspectRatio == "9:16") "16:9" else "9:16"
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gaming_toggle_shorts_button")
                    ) {
                        Icon(Icons.Default.SportsEsports, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(project?.aspectRatio ?: "9:16")
                    }
                }
            }

            item {
                Text("Gaming FX Presets", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(gamingEffects) { preset ->
                        FilterChip(
                            selected = project?.filterPreset == preset,
                            onClick = {
                                editorViewModel.updateProject {
                                    it.copy(filterPreset = preset, transitionPreset = "Zoom Glitch")
                                }
                            },
                            label = { Text(preset) },
                            modifier = Modifier.testTag("gaming_fx_$preset")
                        )
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("AI Highlight & Shorts Detector", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = gameTitle,
                            onValueChange = { gameTitle = it },
                            label = { Text("Game Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gaming_title_input")
                        )
                        OutlinedTextField(
                            value = gameplayNotes,
                            onValueChange = { gameplayNotes = it },
                            label = { Text("Best Moments / Kills / Action") },
                            minLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gaming_notes_input")
                        )
                        Button(
                            onClick = { editorViewModel.runGamingHighlightDetection(gameTitle, gameplayNotes) },
                            enabled = !feedback.isAiBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("gaming_detect_highlights_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.detectHighlights)
                        }
                    }
                }
            }

            item {
                StatusBanner(
                    isLoading = feedback.isAiBusy,
                    loadingLabel = feedback.aiStatusText,
                    errorMessage = feedback.errorMessage,
                    successMessage = feedback.successMessage
                )
            }

            if (feedback.gamingHighlights.isNotEmpty()) {
                items(feedback.gamingHighlights) { hl ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(hl.label, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${formatTimecode(hl.startMs)} → ${formatTimecode(hl.endMs)} • ${hl.effectSuggestion}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Caption: ${hl.hypeCaption}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { editorViewModel.applyGamingHighlight(hl) },
                                modifier = Modifier.testTag("apply_highlight_${hl.label}")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Apply")
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onOpenFullEditor(projectId) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("gaming_open_full_editor")
                    ) {
                        Icon(Icons.Default.MovieCreation, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Timeline", maxLines = 1)
                    }
                    Button(
                        onClick = { onOpenExport(projectId) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("gaming_export_shorts")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export", maxLines = 1)
                    }
                }
            }
        }
    }
}
