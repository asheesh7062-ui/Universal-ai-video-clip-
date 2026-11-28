package com.example.features.cloud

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
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.features.projects.CloudUiState
import com.example.features.projects.ProjectsViewModel
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioTopBar
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CloudBackupScreen(
    projectsViewModel: ProjectsViewModel,
    onBack: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val localProjects by projectsViewModel.localProjects.collectAsStateWithLifecycle()
    val cloudProjectsState by projectsViewModel.cloudProjectsState.collectAsStateWithLifecycle()
    val snapshotsState by projectsViewModel.backupSnapshotsState.collectAsStateWithLifecycle()
    val actionStatus by projectsViewModel.cloudAction.collectAsStateWithLifecycle()
    var snapshotLabel by remember { mutableStateOf("Studio Backup") }
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.getDefault()) }

    val cloudCount = (cloudProjectsState as? CloudUiState.Success)?.data?.size ?: 0

    Scaffold(
        topBar = { StudioTopBar(title = strings.cloudBackupTitle, onBack = onBack) }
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
                StatusBanner(
                    isLoading = actionStatus.isBusy,
                    loadingLabel = "Syncing with Firebase Firestore...",
                    errorMessage = actionStatus.error
                        ?: (cloudProjectsState as? CloudUiState.Error)?.message,
                    successMessage = actionStatus.message
                )
            }

            // Summary metrics card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Local Projects", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${localProjects.size}", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Firebase Cloud", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("$cloudCount", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }

                        OutlinedTextField(
                            value = snapshotLabel,
                            onValueChange = { snapshotLabel = it },
                            label = { Text("Backup Snapshot Label") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloud_backup_label_input")
                        )

                        Button(
                            onClick = { projectsViewModel.backupAllNow(snapshotLabel) },
                            enabled = !actionStatus.isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("cloud_backup_now_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.backupNow)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { projectsViewModel.restoreFromCloud() },
                                enabled = !actionStatus.isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cloud_restore_button")
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.restoreCloud, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { projectsViewModel.scheduleBackgroundBackup(context, snapshotLabel) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cloud_schedule_worker_button")
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Auto Sync", maxLines = 1)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = strings.cloudSyncHistory,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            when (val state = snapshotsState) {
                is CloudUiState.Loading -> {
                    item {
                        Text(
                            text = "Loading cloud snapshots...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is CloudUiState.Error -> {
                    item {
                        StatusBanner(isLoading = false, errorMessage = state.message)
                    }
                }
                is CloudUiState.Success -> {
                    if (state.data.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No cloud snapshots yet. Tap '${strings.backupNow}' to create your first backup.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        }
                    } else {
                        items(state.data, key = { it.id }) { snap ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(snap.label, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${snap.projectCount} projects • ${formatTimecode(snap.totalDurationMs)} • ${snap.deviceName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        snap.createdAt?.toDate()?.let { d ->
                                            Text(
                                                text = dateFormatter.format(d),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
