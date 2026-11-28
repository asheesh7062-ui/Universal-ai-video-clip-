package com.example.features.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.LocalAppStrings
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioTopBar

@Composable
fun TextToVideoScreen(
    aiToolsViewModel: AiToolsViewModel,
    onBack: () -> Unit,
    onOpenEditor: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val state by aiToolsViewModel.textToVideoState.collectAsStateWithLifecycle()

    var prompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf("Cinematic") }
    var selectedAspect by remember { mutableStateOf("9:16") }

    val styles = listOf("Cinematic", "Cyberpunk", "Anime", "Gaming 3D", "Documentary")
    val aspects = listOf("9:16", "16:9", "1:1")

    Scaffold(
        topBar = { StudioTopBar(title = strings.textToVideoTitle, onBack = onBack) }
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
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Describe your AI video scene prompt") },
                    placeholder = { Text("e.g. Neon-lit cyberpunk racer drifting through rain-soaked Tokyo streets at night") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("t2v_prompt_input")
                )
            }

            item {
                Text("Visual Style", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(styles) { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = { selectedStyle = style },
                            label = { Text(style) },
                            modifier = Modifier.testTag("t2v_style_$style")
                        )
                    }
                }
            }

            item {
                Text("Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    aspects.forEach { ratio ->
                        FilterChip(
                            selected = selectedAspect == ratio,
                            onClick = { selectedAspect = ratio },
                            label = { Text(ratio) },
                            modifier = Modifier.testTag("t2v_aspect_$ratio")
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = { aiToolsViewModel.generateTextToVideo(prompt, selectedStyle, selectedAspect) },
                    enabled = state !is TextToVideoUiState.Loading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("t2v_generate_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.generateScene)
                }
            }

            when (val current = state) {
                is TextToVideoUiState.Idle -> Unit
                is TextToVideoUiState.Loading -> {
                    item {
                        StatusBanner(
                            isLoading = true,
                            loadingLabel = "Gemini AI generating storyboard & 1K visual keyframe (may take 30-60s)..."
                        )
                    }
                }
                is TextToVideoUiState.Error -> {
                    item {
                        StatusBanner(isLoading = false, errorMessage = current.message)
                    }
                }
                is TextToVideoUiState.Success -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    bitmap = current.previewBitmap.asImageBitmap(),
                                    contentDescription = current.plan.sceneTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(260.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Text(
                                    text = current.plan.sceneTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Camera: ${current.plan.cameraMovement} • ${current.plan.recommendedDurationSec}s • ${current.plan.filterPreset}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = current.plan.narrationScript,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FilledTonalButton(
                                    onClick = {
                                        aiToolsViewModel.sendGeneratedSceneToEditor(
                                            aspectRatio = selectedAspect,
                                            onProjectReady = onOpenEditor
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("t2v_send_to_editor_button")
                                ) {
                                    Icon(Icons.Default.MovieCreation, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(strings.sendToEditor)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
