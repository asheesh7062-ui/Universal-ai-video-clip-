package com.example.features.home

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.LocalAppStrings
import com.example.features.projects.ProjectsViewModel
import com.example.ui.components.ProjectListCard
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

@Composable
fun HomeScreen(
    projectsViewModel: ProjectsViewModel,
    onOpenEditor: (String) -> Unit,
    onOpenGamingEditor: (String) -> Unit,
    onOpenSubtitles: (String) -> Unit,
    onOpenVoiceStudio: (String) -> Unit,
    onOpenTextToVideo: () -> Unit,
    onOpenFaceSwap: () -> Unit,
    onOpenCloudBackup: () -> Unit,
    onOpenProjectsTab: () -> Unit,
    onOpenExport: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val projects by projectsViewModel.localProjects.collectAsStateWithLifecycle()
    val userDisplayName = remember {
        runCatching { Firebase.auth.currentUser?.displayName?.split(" ")?.firstOrNull() }.getOrNull()
    } ?: "Creator"

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            projectsViewModel.createProject(
                title = "Video Clip ${projects.size + 1}",
                mode = "MANUAL",
                aspectRatio = "16:9",
                sourceMediaUri = uri.toString(),
                mediaType = "VIDEO",
                onCreated = onOpenEditor
            )
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            projectsViewModel.createProject(
                title = "Photo Reel ${projects.size + 1}",
                mode = "AUTO",
                aspectRatio = "9:16",
                sourceMediaUri = uri.toString(),
                mediaType = "IMAGE",
                onCreated = onOpenEditor
            )
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${strings.welcomeBack}, $userDisplayName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.studioSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.MovieCreation,
                            contentDescription = "Studio Badge",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Hero Studio Creation Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                        )
                    )
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                    MaterialTheme.colorScheme.surfaceContainer,
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f)
                                )
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Button(
                        onClick = {
                            projectsViewModel.createProject(
                                title = "Studio Clip #${projects.size + 1}",
                                mode = "MANUAL",
                                aspectRatio = "16:9",
                                onCreated = onOpenEditor
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("home_new_project_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.newProject,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_import_video_button")
                        ) {
                            Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.importVideo, maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("home_import_photo_button")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.importPhoto, maxLines = 1)
                        }
                    }
                }
            }
        }

        // AI & Pro Tools Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.aiToolsHub,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolShortcutTile(
                        title = strings.textToVideoTitle,
                        subtitle = "Prompt → Scene",
                        icon = Icons.Default.AutoAwesome,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onOpenTextToVideo,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_text_to_video")
                    )
                    ToolShortcutTile(
                        title = strings.faceSwapTitle,
                        subtitle = "AI Portrait Blend",
                        icon = Icons.Default.FaceRetouchingNatural,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onOpenFaceSwap,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_face_swap")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolShortcutTile(
                        title = strings.gamingEditorTitle,
                        subtitle = "Highlights & 9:16",
                        icon = Icons.Default.SportsEsports,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = {
                            val latest = projects.firstOrNull()
                            if (latest != null) onOpenGamingEditor(latest.id)
                            else projectsViewModel.createProject(
                                title = "Gaming Highlights #1",
                                mode = "GAMING",
                                aspectRatio = "9:16",
                                onCreated = onOpenGamingEditor
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_gaming_editor")
                    )
                    ToolShortcutTile(
                        title = strings.subtitlesChaptersTitle,
                        subtitle = "Auto Captions",
                        icon = Icons.Default.Subtitles,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = {
                            val latest = projects.firstOrNull()
                            if (latest != null) onOpenSubtitles(latest.id)
                            else projectsViewModel.createProject(
                                title = "Captioned Clip #1",
                                mode = "AUTO",
                                onCreated = onOpenSubtitles
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_subtitles")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToolShortcutTile(
                        title = strings.voiceStudioTitle,
                        subtitle = "TTS & Mic Studio",
                        icon = Icons.Default.GraphicEq,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = {
                            val latest = projects.firstOrNull()
                            if (latest != null) onOpenVoiceStudio(latest.id)
                            else projectsViewModel.createProject(
                                title = "Voiceover Clip #1",
                                mode = "VOICE_STUDIO",
                                onCreated = onOpenVoiceStudio
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_voice_studio")
                    )
                    ToolShortcutTile(
                        title = strings.cloudBackupTitle,
                        subtitle = "Firebase Sync",
                        icon = Icons.Default.CloudUpload,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenCloudBackup,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tool_cloud_backup")
                    )
                }
            }
        }

        // Recent Projects Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.recentProjects,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (projects.isNotEmpty()) {
                    TextButton(
                        onClick = onOpenProjectsTab,
                        modifier = Modifier.testTag("home_view_all_projects")
                    ) {
                        Text(strings.viewAll)
                    }
                }
            }
        }

        if (projects.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.MovieCreation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = strings.noProjectsYet,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.createFirstClip,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(projects.take(4), key = { it.id }) { project ->
                ProjectListCard(
                    project = project,
                    onEdit = { onOpenEditor(project.id) },
                    onExport = { onOpenExport(project.id) },
                    onDelete = { projectsViewModel.deleteProject(project.id) }
                )
            }
        }
    }
}

@Composable
private fun ToolShortcutTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
