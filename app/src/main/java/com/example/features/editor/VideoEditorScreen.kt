package com.example.features.editor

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
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioTopBar
import com.example.ui.components.TimelineTrackVisualizer
import com.example.ui.components.VideoPreviewStage
import kotlin.math.roundToLong

@Composable
fun VideoEditorScreen(
    projectId: String,
    languageCode: String,
    editorViewModel: EditorViewModel,
    onBack: () -> Unit,
    onOpenSubtitles: (String) -> Unit,
    onOpenVoiceStudio: (String) -> Unit,
    onOpenGamingEditor: (String) -> Unit,
    onOpenExport: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val project by editorViewModel.project.collectAsStateWithLifecycle()
    val subtitles by editorViewModel.subtitles.collectAsStateWithLifecycle()
    val feedback by editorViewModel.feedback.collectAsStateWithLifecycle()

    var autoMode by remember { mutableStateOf(false) }
    var aiGoalPrompt by remember { mutableStateOf("") }
    var selectedToolTab by remember { mutableIntStateOf(0) }

    val filters = listOf("Original", "Cinema Teal", "Cyber Neon", "Warm Sunset", "Noir Mono", "Vivid HDR")
    val transitions = listOf("Crossfade", "Zoom Glitch", "Whip Pan", "Flash Cut", "Slide Up")
    val aspects = listOf("16:9", "9:16", "1:1", "4:5")
    val musicTracks = listOf("None", "Synthwave Pulse", "Lo-Fi Chill", "Epic Trailer", "Gaming Trap")

    LaunchedEffect(projectId) {
        editorViewModel.loadProject(projectId)
    }

    val primaryMediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
            val mime = context.contentResolver.getType(uri).orEmpty()
            val mediaType = if (mime.startsWith("image")) "IMAGE" else "VIDEO"
            editorViewModel.updateProject {
                it.copy(sourceMediaUri = uri.toString(), mediaType = mediaType)
            }
        }
    }

    val mergeClipPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
            editorViewModel.updateProject {
                it.copy(secondaryClipUri = uri.toString())
            }
        }
    }

    Scaffold(
        topBar = {
            StudioTopBar(
                title = project?.title ?: strings.videoEditorTitle,
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { editorViewModel.syncCurrentProjectToCloud() },
                        modifier = Modifier.testTag("editor_cloud_sync_action")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = "Sync to Cloud")
                    }
                    IconButton(
                        onClick = { onOpenExport(projectId) },
                        modifier = Modifier.testTag("editor_export_action")
                    ) {
                        Icon(
                            Icons.Default.FileDownload,
                            contentDescription = "Export Video",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { padding ->
        val p = project
        if (p == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Loading project...")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Auto vs Manual Toggle
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !autoMode,
                        onClick = { autoMode = false },
                        label = { Text(strings.manualEdit) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_manual_mode_chip")
                    )
                    FilterChip(
                        selected = autoMode,
                        onClick = { autoMode = true },
                        label = { Text(strings.autoEdit) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_auto_mode_chip")
                    )
                }
            }

            // Live Video / Photo Preview Stage
            item {
                VideoPreviewStage(
                    mediaUri = p.sourceMediaUri,
                    mediaType = p.mediaType,
                    aspectRatio = p.aspectRatio,
                    filterPreset = p.filterPreset,
                    overlayText = p.overlayText,
                    activeSubtitle = subtitles.firstOrNull()?.text,
                    brightness = p.brightness,
                    contrast = p.contrast,
                    saturation = p.saturation
                )
            }

            // Timeline Visualizer
            item {
                TimelineTrackVisualizer(
                    durationMs = p.durationMs,
                    trimStartMs = p.trimStartMs,
                    trimEndMs = p.trimEndMs,
                    musicTrackName = p.musicTrackName,
                    subtitleCount = subtitles.size
                )
            }

            // Feedback Banner
            item {
                StatusBanner(
                    isLoading = feedback.isAiBusy,
                    loadingLabel = feedback.aiStatusText,
                    errorMessage = feedback.errorMessage,
                    successMessage = feedback.successMessage
                )
            }

            // Quick Studio Tool Launchers (Subtitles, Voice, Gaming, Media)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilledTonalButton(
                            onClick = {
                                primaryMediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            modifier = Modifier.testTag("editor_pick_media_button")
                        ) {
                            Icon(Icons.Default.VideoLibrary, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Media")
                        }
                    }
                    item {
                        FilledTonalButton(
                            onClick = { onOpenSubtitles(p.id) },
                            modifier = Modifier.testTag("editor_open_subtitles")
                        ) {
                            Icon(Icons.Default.Subtitles, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Subtitles (${subtitles.size})")
                        }
                    }
                    item {
                        FilledTonalButton(
                            onClick = { onOpenVoiceStudio(p.id) },
                            modifier = Modifier.testTag("editor_open_voice_studio")
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Voice")
                        }
                    }
                    item {
                        FilledTonalButton(
                            onClick = { onOpenGamingEditor(p.id) },
                            modifier = Modifier.testTag("editor_open_gaming")
                        ) {
                            Icon(Icons.Default.SportsEsports, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Gaming")
                        }
                    }
                }
            }

            if (autoMode) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Gemini AI Smart Cut & Auto-Grade", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = aiGoalPrompt,
                                onValueChange = { aiGoalPrompt = it },
                                label = { Text("Describe target style (e.g. Fast viral travel reel)") },
                                minLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_ai_goal_input")
                            )
                            Button(
                                onClick = { editorViewModel.runAiAutoEdit(aiGoalPrompt, languageCode) },
                                enabled = !feedback.isAiBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("editor_run_auto_edit_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Run AI Auto-Edit")
                            }
                        }
                    }
                }
            } else {
                // Manual Editing Tool Tabs
                item {
                    val tabTitles = listOf(
                        strings.trimAndCut,
                        strings.colorAdjust,
                        strings.effectsTransitions,
                        strings.textAndMusic
                    )
                    TabRow(
                        selectedTabIndex = selectedToolTab,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        tabTitles.forEachIndexed { idx, title ->
                            Tab(
                                selected = selectedToolTab == idx,
                                onClick = { selectedToolTab = idx },
                                text = { Text(title, maxLines = 1) },
                                modifier = Modifier.testTag("editor_tab_$idx")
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
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (selectedToolTab) {
                                0 -> {
                                    // Trim, Cut & Merge Clips
                                    Text(
                                        text = "Trim Window: ${formatTimecode(p.trimStartMs)} – ${formatTimecode(p.trimEndMs)}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    val dur = p.durationMs.coerceAtLeast(3000L).toFloat()
                                    RangeSlider(
                                        value = p.trimStartMs.toFloat().coerceIn(0f, dur - 500f)..
                                            p.trimEndMs.toFloat().coerceIn(500f, dur),
                                        onValueChange = { range ->
                                            editorViewModel.updateProject {
                                                it.copy(
                                                    trimStartMs = range.start.roundToLong(),
                                                    trimEndMs = range.endInclusive.roundToLong().coerceAtLeast(range.start.roundToLong() + 500L)
                                                )
                                            }
                                        },
                                        valueRange = 0f..dur,
                                        modifier = Modifier.testTag("editor_trim_slider")
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                editorViewModel.updateProject {
                                                    it.copy(trimStartMs = 0L, trimEndMs = minOf(15000L, it.durationMs))
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("15s Cut") }
                                        OutlinedButton(
                                            onClick = {
                                                editorViewModel.updateProject {
                                                    it.copy(trimStartMs = 0L, trimEndMs = it.durationMs)
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) { Text("Full Clip") }
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            mergeClipPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("editor_merge_second_clip")
                                    ) {
                                        Icon(Icons.Default.AddCircleOutline, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (p.secondaryClipUri.isNullOrBlank()) "Add 2nd Video Clip to Merge"
                                            else "2nd Clip Attached (Tap to Replace)"
                                        )
                                    }
                                }

                                1 -> {
                                    // Color Adjustment
                                    Text("Brightness (${String.format("%.2f", p.brightness)})", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = p.brightness,
                                        onValueChange = { v -> editorViewModel.updateProject { it.copy(brightness = v) } },
                                        valueRange = -0.5f..0.5f,
                                        modifier = Modifier.testTag("editor_brightness_slider")
                                    )
                                    Text("Contrast (${String.format("%.2f", p.contrast)})", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = p.contrast,
                                        onValueChange = { v -> editorViewModel.updateProject { it.copy(contrast = v) } },
                                        valueRange = 0.5f..1.8f,
                                        modifier = Modifier.testTag("editor_contrast_slider")
                                    )
                                    Text("Saturation (${String.format("%.2f", p.saturation)})", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = p.saturation,
                                        onValueChange = { v -> editorViewModel.updateProject { it.copy(saturation = v) } },
                                        valueRange = 0f..2.0f,
                                        modifier = Modifier.testTag("editor_saturation_slider")
                                    )
                                }

                                2 -> {
                                    // Filters, Transitions & Aspect Ratio
                                    Text("Color Filter", style = MaterialTheme.typography.titleSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(filters) { f ->
                                            FilterChip(
                                                selected = p.filterPreset == f,
                                                onClick = { editorViewModel.updateProject { it.copy(filterPreset = f) } },
                                                label = { Text(f) }
                                            )
                                        }
                                    }
                                    Text("Transition", style = MaterialTheme.typography.titleSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(transitions) { tr ->
                                            FilterChip(
                                                selected = p.transitionPreset == tr,
                                                onClick = { editorViewModel.updateProject { it.copy(transitionPreset = tr) } },
                                                label = { Text(tr) }
                                            )
                                        }
                                    }
                                    Text("Canvas Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        aspects.forEach { ratio ->
                                            FilterChip(
                                                selected = p.aspectRatio == ratio,
                                                onClick = { editorViewModel.updateProject { it.copy(aspectRatio = ratio) } },
                                                label = { Text(ratio) }
                                            )
                                        }
                                    }
                                }

                                else -> {
                                    // Project Title, Text Overlay & Background Music
                                    OutlinedTextField(
                                        value = p.title,
                                        onValueChange = { v -> editorViewModel.updateProject { it.copy(title = v.take(120)) } },
                                        label = { Text("Project Title") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = p.overlayText,
                                        onValueChange = { v -> editorViewModel.updateProject { it.copy(overlayText = v.take(200)) } },
                                        label = { Text("On-Screen Text Overlay") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("editor_overlay_text_input")
                                    )
                                    Text("Background Music Track", style = MaterialTheme.typography.titleSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(musicTracks) { track ->
                                            val chosen = if (track == "None") "" else track
                                            FilterChip(
                                                selected = p.musicTrackName == chosen,
                                                onClick = { editorViewModel.updateProject { it.copy(musicTrackName = chosen) } },
                                                label = { Text(track) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = { onOpenExport(p.id) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("editor_proceed_export_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export & Publish Video")
                }
            }
        }
    }
}
