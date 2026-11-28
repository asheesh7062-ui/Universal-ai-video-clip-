package com.example.features.subtitles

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.LocalAppStrings
import com.example.core.util.formatTimecode
import com.example.data.local.ChapterEntity
import com.example.data.local.SubtitleCueEntity
import com.example.features.editor.EditorViewModel
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioTopBar

@Composable
fun SubtitlesChaptersScreen(
    projectId: String,
    languageCode: String,
    editorViewModel: EditorViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val subtitles by editorViewModel.subtitles.collectAsStateWithLifecycle()
    val chapters by editorViewModel.chapters.collectAsStateWithLifecycle()
    val feedback by editorViewModel.feedback.collectAsStateWithLifecycle()

    var topicPrompt by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var newCaptionText by remember { mutableStateOf("") }
    var newChapterTitle by remember { mutableStateOf("") }

    LaunchedEffect(projectId) {
        editorViewModel.loadProject(projectId)
    }

    Scaffold(
        topBar = { StudioTopBar(title = strings.subtitlesChaptersTitle, onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = topicPrompt,
                            onValueChange = { topicPrompt = it },
                            label = { Text("Video speech / topic for AI captions & chapters") },
                            placeholder = { Text("e.g. Top 5 smartphone cinematography tricks for beginners") },
                            minLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subtitles_topic_input")
                        )
                        Button(
                            onClick = { editorViewModel.generateAiSubtitlesAndChapters(topicPrompt, languageCode) },
                            enabled = !feedback.isAiBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("subtitles_ai_generate_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.autoGenerateCaptions)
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

            item {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Subtitles (${subtitles.size})") },
                        modifier = Modifier.testTag("tab_subtitles")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Chapters (${chapters.size})") },
                        modifier = Modifier.testTag("tab_chapters")
                    )
                }
            }

            if (selectedTab == 0) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCaptionText,
                            onValueChange = { newCaptionText = it },
                            label = { Text("Add manual subtitle cue") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_subtitle_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                if (newCaptionText.isNotBlank()) {
                                    val start = (subtitles.lastOrNull()?.endMs ?: 0L)
                                    editorViewModel.upsertSubtitle(
                                        SubtitleCueEntity(
                                            projectId = projectId,
                                            startMs = start,
                                            endMs = start + 3500L,
                                            text = newCaptionText.trim()
                                        )
                                    )
                                    newCaptionText = ""
                                }
                            },
                            modifier = Modifier.testTag("add_subtitle_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add subtitle")
                        }
                    }
                }

                items(subtitles, key = { it.id }) { cue ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${formatTimecode(cue.startMs)} → ${formatTimecode(cue.endMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = cue.text,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            IconButton(
                                onClick = { editorViewModel.deleteSubtitle(cue.id) },
                                modifier = Modifier.testTag("delete_subtitle_${cue.id}")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete subtitle",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newChapterTitle,
                            onValueChange = { newChapterTitle = it },
                            label = { Text("Add video chapter marker") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_chapter_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                if (newChapterTitle.isNotBlank()) {
                                    val ts = (chapters.lastOrNull()?.timestampMs ?: -8000L) + 8000L
                                    editorViewModel.upsertChapter(
                                        ChapterEntity(
                                            projectId = projectId,
                                            timestampMs = ts.coerceAtLeast(0L),
                                            title = newChapterTitle.trim()
                                        )
                                    )
                                    newChapterTitle = ""
                                }
                            },
                            modifier = Modifier.testTag("add_chapter_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add chapter")
                        }
                    }
                }

                items(chapters, key = { it.id }) { chapter ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = formatTimecode(chapter.timestampMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = chapter.title,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { editorViewModel.deleteChapter(chapter.id) },
                                modifier = Modifier.testTag("delete_chapter_${chapter.id}")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete chapter",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
