package com.example.features.publish

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.LocalAppStrings
import com.example.features.export.ExportPublishViewModel
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioTopBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SocialPublishScreen(
    projectId: String,
    languageCode: String,
    viewModel: ExportPublishViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val socialState by viewModel.socialState.collectAsStateWithLifecycle()
    val publishHistory by viewModel.publishHistory.collectAsStateWithLifecycle()

    val platforms = listOf(
        "YOUTUBE" to "YouTube",
        "YOUTUBE_SHORTS" to "YT Shorts",
        "FACEBOOK" to "Facebook",
        "FACEBOOK_REELS" to "FB Reels"
    )
    val visibilities = listOf("PUBLIC", "UNLISTED", "PRIVATE")

    LaunchedEffect(projectId) {
        viewModel.loadProject(projectId)
    }

    Scaffold(
        topBar = { StudioTopBar(title = strings.socialPublishTitle, onBack = onBack) }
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
                    isLoading = socialState.isAiGenerating,
                    loadingLabel = "Gemini AI generating viral Title, Description & Hashtags...",
                    errorMessage = socialState.errorMessage,
                    successMessage = socialState.statusMessage
                )
            }

            item {
                Text("Target Platform", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    platforms.forEach { (key, label) ->
                        FilterChip(
                            selected = socialState.platform == key,
                            onClick = { viewModel.updateSocialForm(platform = key) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("publish_platform_$key")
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
                        FilledTonalButton(
                            onClick = { viewModel.optimizeWithAi(languageCode) },
                            enabled = !socialState.isAiGenerating,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("publish_ai_seo_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.aiOptimizeSeo)
                        }

                        OutlinedTextField(
                            value = socialState.title,
                            onValueChange = { viewModel.updateSocialForm(title = it.take(100)) },
                            label = { Text("Video Title") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publish_title_input")
                        )

                        OutlinedTextField(
                            value = socialState.description,
                            onValueChange = { viewModel.updateSocialForm(description = it.take(2000)) },
                            label = { Text("Description") },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publish_description_input")
                        )

                        Text("Visibility", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            visibilities.forEach { vis ->
                                FilterChip(
                                    selected = socialState.visibility == vis,
                                    onClick = { viewModel.updateSocialForm(visibility = vis) },
                                    label = { Text(vis) }
                                )
                            }
                        }

                        if (socialState.hashtags.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                socialState.hashtags.forEach { tag ->
                                    AssistChip(onClick = {}, label = { Text(tag) })
                                }
                            }
                        }

                        Button(
                            onClick = { viewModel.saveAndShareToSocial(context) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("publish_share_now_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.shareVideoNow)
                        }
                    }
                }
            }

            if (publishHistory.isNotEmpty()) {
                item {
                    Text("Publish History (${publishHistory.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(publishHistory, key = { it.id }) { rec ->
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
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${rec.platform.replace('_', ' ')} • ${rec.visibility} • ${rec.publishStatus}",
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
