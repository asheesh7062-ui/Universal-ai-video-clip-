package com.example.features.voicestudio

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.util.LocalAppStrings
import com.example.core.util.formatTimecode
import com.example.features.editor.EditorViewModel
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioTopBar

@Composable
fun VoiceStudioScreen(
    projectId: String,
    languageCode: String,
    editorViewModel: EditorViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val voiceClips by editorViewModel.voiceClips.collectAsStateWithLifecycle()
    val feedback by editorViewModel.feedback.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var ttsText by remember { mutableStateOf("") }
    var ttsLang by remember { mutableStateOf(languageCode) }
    var pitch by remember { mutableFloatStateOf(1.0f) }
    var rate by remember { mutableFloatStateOf(1.0f) }
    var noiseReduction by remember { mutableStateOf(true) }
    var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(projectId) {
        editorViewModel.loadProject(projectId)
    }

    LaunchedEffect(feedback.generatedVoiceScript) {
        if (feedback.generatedVoiceScript.isNotBlank()) {
            ttsText = feedback.generatedVoiceScript
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedMsg = null
            editorViewModel.startVoiceRecording()
        } else {
            permissionDeniedMsg = "Microphone permission is required to record voiceovers."
        }
    }

    Scaffold(
        topBar = { StudioTopBar(title = strings.voiceStudioTitle, onBack = onBack) }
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
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text(strings.textToSpeechTab) },
                        modifier = Modifier.testTag("voice_tab_tts")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text(strings.voiceoverTab) },
                        modifier = Modifier.testTag("voice_tab_mic")
                    )
                }
            }

            item {
                StatusBanner(
                    isLoading = feedback.isAiBusy,
                    loadingLabel = feedback.aiStatusText,
                    errorMessage = permissionDeniedMsg ?: feedback.errorMessage,
                    successMessage = feedback.successMessage
                )
            }

            if (selectedTab == 0) {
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
                            OutlinedTextField(
                                value = ttsText,
                                onValueChange = { ttsText = it },
                                label = { Text("Voiceover Script (English or Hindi)") },
                                placeholder = { Text("Enter text to speak or tap AI Script Writer...") },
                                minLines = 3,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("voice_tts_input")
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = ttsLang == "en",
                                    onClick = { ttsLang = "en" },
                                    label = { Text("English Voice") }
                                )
                                FilterChip(
                                    selected = ttsLang == "hi",
                                    onClick = { ttsLang = "hi" },
                                    label = { Text("हिन्दी Voice") }
                                )
                            }

                            Text("Pitch: ${String.format("%.2f", pitch)}", style = MaterialTheme.typography.labelLarge)
                            Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.6f..1.6f)

                            Text("Speech Speed: ${String.format("%.2f", rate)}x", style = MaterialTheme.typography.labelLarge)
                            Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.6f..1.6f)

                            FilledTonalButton(
                                onClick = {
                                    editorViewModel.generateAiVoiceScript(
                                        topic = ttsText.ifBlank { "Exciting tech & gaming video intro" },
                                        tone = "Energetic Creator",
                                        languageCode = ttsLang
                                    )
                                },
                                enabled = !feedback.isAiBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("voice_ai_script_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AI Write Script")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (ttsText.isNotBlank()) {
                                            editorViewModel.speakTtsPreview(ttsText, ttsLang, pitch, rate)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("voice_speak_button")
                                ) {
                                    Icon(Icons.Default.RecordVoiceOver, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Preview", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        if (ttsText.isNotBlank()) {
                                            editorViewModel.synthesizeTtsToProject(ttsText, ttsLang, pitch, rate)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("voice_save_tts_button")
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save WAV", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    val primary = MaterialTheme.colorScheme.primary
                    val secondary = MaterialTheme.colorScheme.secondary
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                            ) {
                                val bars = 28
                                val step = size.width / bars
                                val level = if (feedback.isRecordingVoice) {
                                    (feedback.recordingAmplitude * 0.9f + 0.15f).coerceIn(0.15f, 1f)
                                } else 0.1f
                                for (i in 0 until bars) {
                                    val wave = kotlin.math.abs(kotlin.math.sin(i * 0.6f + level * 8f))
                                    val h = size.height * (0.15f + 0.8f * level * wave)
                                    drawLine(
                                        color = if (feedback.isRecordingVoice) secondary else primary.copy(alpha = 0.4f),
                                        start = Offset(i * step + step / 2f, (size.height - h) / 2f),
                                        end = Offset(i * step + step / 2f, (size.height + h) / 2f),
                                        strokeWidth = 4.dp.toPx()
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Studio Noise Reduction", style = MaterialTheme.typography.titleSmall)
                                Switch(checked = noiseReduction, onCheckedChange = { noiseReduction = it })
                            }

                            Button(
                                onClick = {
                                    if (feedback.isRecordingVoice) {
                                        editorViewModel.stopVoiceRecording(noiseReduction, pitch)
                                    } else {
                                        val hasMic = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasMic) {
                                            editorViewModel.startVoiceRecording()
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (feedback.isRecordingVoice) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("voice_record_toggle_button")
                            ) {
                                Icon(
                                    imageVector = if (feedback.isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = null
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (feedback.isRecordingVoice) strings.stopRecording else strings.recordVoice)
                            }
                        }
                    }
                }
            }

            item {
                Text("Saved Audio Tracks (${voiceClips.size})", style = MaterialTheme.typography.titleMedium)
            }

            items(voiceClips, key = { it.id }) { clip ->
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
                        IconButton(
                            onClick = { editorViewModel.playVoiceClip(clip.filePath) },
                            modifier = Modifier.testTag("play_voice_${clip.id}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Play audio", tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(clip.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${clip.sourceType} • ${formatTimecode(clip.durationMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { editorViewModel.deleteVoiceClip(clip.id) },
                            modifier = Modifier.testTag("delete_voice_${clip.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete audio", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}
