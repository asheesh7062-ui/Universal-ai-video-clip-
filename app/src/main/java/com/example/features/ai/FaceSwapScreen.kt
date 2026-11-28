package com.example.features.ai

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.util.LocalAppStrings
import com.example.ui.components.StatusBanner
import com.example.ui.components.StudioTopBar

@Composable
fun FaceSwapScreen(
    aiToolsViewModel: AiToolsViewModel,
    onBack: () -> Unit,
    onOpenEditor: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val state by aiToolsViewModel.faceSwapState.collectAsStateWithLifecycle()

    var sourceUri by remember { mutableStateOf<Uri?>(null) }
    var targetUri by remember { mutableStateOf<Uri?>(null) }
    var styleNote by remember { mutableStateOf("") }

    val pickSource = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) sourceUri = uri
    }
    val pickTarget = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) targetUri = uri
    }

    Scaffold(
        topBar = { StudioTopBar(title = strings.faceSwapTitle, onBack = onBack) }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PhotoSlotCard(
                        title = strings.pickSourceFace,
                        uri = sourceUri,
                        onClick = {
                            pickSource.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("faceswap_source_picker")
                    )
                    PhotoSlotCard(
                        title = strings.pickTargetScene,
                        uri = targetUri,
                        onClick = {
                            pickTarget.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("faceswap_target_picker")
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = styleNote,
                    onValueChange = { styleNote = it },
                    label = { Text("Lighting / Blending instruction (optional)") },
                    placeholder = { Text("e.g. Match warm golden-hour rim light") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("faceswap_instruction_input")
                )
            }

            item {
                Button(
                    onClick = { aiToolsViewModel.runFaceSwap(context, sourceUri, targetUri, styleNote) },
                    enabled = state !is FaceSwapUiState.Loading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("faceswap_run_button")
                ) {
                    Icon(Icons.Default.FaceRetouchingNatural, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.runFaceSwap)
                }
            }

            when (val current = state) {
                is FaceSwapUiState.Idle -> Unit
                is FaceSwapUiState.Loading -> {
                    item {
                        StatusBanner(
                            isLoading = true,
                            loadingLabel = "Gemini Vision AI blending facial features & scene lighting (30-60s)..."
                        )
                    }
                }
                is FaceSwapUiState.Error -> {
                    item {
                        StatusBanner(isLoading = false, errorMessage = current.message)
                    }
                }
                is FaceSwapUiState.Success -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Image(
                                    bitmap = current.resultBitmap.asImageBitmap(),
                                    contentDescription = "AI Face Swap Output",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(280.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                if (current.savedGalleryUri != null) {
                                    StatusBanner(
                                        isLoading = false,
                                        successMessage = "Saved to Pictures/UniversalAIClipMaker!"
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { aiToolsViewModel.saveFaceSwapOutput() },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("faceswap_save_button")
                                    ) {
                                        Icon(Icons.Default.SaveAlt, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.saveOutput, maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = { aiToolsViewModel.saveFaceSwapOutput(onSavedToEditor = onOpenEditor) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("faceswap_open_editor_button")
                                    ) {
                                        Icon(Icons.Default.MovieCreation, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("To Editor", maxLines = 1)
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

@Composable
private fun PhotoSlotCard(
    title: String,
    uri: Uri?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .height(176.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        if (uri != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = uri,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
