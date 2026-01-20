package ch.sbebe.boardgames.ui.detail

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.automirrored.filled.Note
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import ch.sbebe.boardgames.ui.components.AddPhotoBottomSheet
import ch.sbebe.boardgames.ui.components.FullScreenPhotoViewer
import ch.sbebe.boardgames.ui.components.PhotoThumbnailRow
import java.io.File
import java.util.UUID

private const val MAX_PHOTOS_PER_SESSION = 5

data class LogPlayInput(
    val sessionId: String?, // Non-null when editing an existing session
    val playerCount: Int?,
    val players: String,
    val winner: String,
    val notes: String,
    val durationMinutes: Int?,
    val newImageUris: List<Uri> = emptyList(),
    val deletedImageIds: List<String> = emptyList()
)

data class PlaySessionEditData(
    val id: String,
    val playerCount: Int?,
    val players: List<String>,
    val winner: String?,
    val notes: String?,
    val durationMinutes: Int?,
    val images: List<SessionImageData> = emptyList()
)

data class SessionImageData(
    val id: String,
    val imageUri: String
)

@Composable
fun LogPlayDialog(
    gameTitle: String,
    existingSession: PlaySessionEditData? = null,
    onDismiss: () -> Unit,
    onConfirm: (LogPlayInput) -> Unit
) {
    val context = LocalContext.current
    val isEditMode = existingSession != null
    var playerCount by remember { mutableIntStateOf(existingSession?.playerCount ?: 2) }
    var players by remember { mutableStateOf(existingSession?.players?.joinToString(", ") ?: "") }
    var winner by remember { mutableStateOf(existingSession?.winner ?: "") }
    var notes by remember { mutableStateOf(existingSession?.notes ?: "") }
    var durationText by remember { mutableStateOf(existingSession?.durationMinutes?.toString() ?: "") }

    // Photo state
    var existingImages by remember { mutableStateOf(existingSession?.images ?: emptyList()) }
    var newImageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var deletedImageIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var showAddPhotoSheet by remember { mutableStateOf(false) }
    var showPhotoViewer by remember { mutableStateOf(false) }
    var photoViewerIndex by remember { mutableIntStateOf(0) }

    // Total photo count (existing - deleted + new)
    val totalPhotoCount = existingImages.size - deletedImageIds.size + newImageUris.size
    val canAddMorePhotos = totalPhotoCount < MAX_PHOTOS_PER_SESSION

    // Combined list of all images for display
    val allDisplayImages: List<String> = remember(existingImages, deletedImageIds, newImageUris) {
        val existing = existingImages
            .filter { it.id !in deletedImageIds }
            .map { it.imageUri }
        val new = newImageUris.map { it.toString() }
        existing + new
    }

    // Camera file URI for taking photos
    var cameraImageUri by remember { mutableStateOf<Uri?>(null) }

    // Photo picker launcher
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            if (canAddMorePhotos) {
                newImageUris = newImageUris + it
            }
        }
    }

    // Camera launcher
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && cameraImageUri != null) {
            newImageUris = newImageUris + cameraImageUri!!
        }
    }

    fun createTempImageFile(): Uri {
        val photosDir = File(context.cacheDir, "temp_photos")
        if (!photosDir.exists()) photosDir.mkdirs()
        val file = File(photosDir, "photo_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Text(
                    text = if (isEditMode) "Edit Play" else "Log Play",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = gameTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Player count
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Group,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Players",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )

                    // Counter
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledIconButton(
                            onClick = { if (playerCount > 1) playerCount-- },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease")
                        }
                        Text(
                            text = playerCount.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(32.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        FilledIconButton(
                            onClick = { if (playerCount < 20) playerCount++ },
                            modifier = Modifier.size(36.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Increase")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Player names (optional)
                OutlinedTextField(
                    value = players,
                    onValueChange = { players = it },
                    label = { Text("Player names (optional)") },
                    placeholder = { Text("Alice, Bob, Carol") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words
                    ),
                    leadingIcon = {
                        Icon(
                            Icons.Default.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Winner
                OutlinedTextField(
                    value = winner,
                    onValueChange = { winner = it },
                    label = { Text("Winner (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words
                    ),
                    leadingIcon = {
                        Icon(
                            Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Duration
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { text ->
                        // Only allow digits
                        durationText = text.filter { it.isDigit() }
                    },
                    label = { Text("Duration in minutes (optional)") },
                    placeholder = { Text("60") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    leadingIcon = {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Notes
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    placeholder = { Text("Great game! Close finish...") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences
                    ),
                    leadingIcon = {
                        Icon(
                            Icons.AutoMirrored.Filled.Note,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Photos section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Photos",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = " (optional, $totalPhotoCount/$MAX_PHOTOS_PER_SESSION)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                PhotoThumbnailRow(
                    images = allDisplayImages,
                    maxVisible = 4,
                    thumbnailSize = 56.dp,
                    onImageClick = { index ->
                        photoViewerIndex = index
                        showPhotoViewer = true
                    },
                    onAddClick = if (canAddMorePhotos) {
                        { showAddPhotoSheet = true }
                    } else null
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            onConfirm(
                                LogPlayInput(
                                    sessionId = existingSession?.id,
                                    playerCount = playerCount,
                                    players = players.trim(),
                                    winner = winner.trim(),
                                    notes = notes.trim(),
                                    durationMinutes = durationText.toIntOrNull(),
                                    newImageUris = newImageUris,
                                    deletedImageIds = deletedImageIds
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isEditMode) "Save" else "Log Play")
                    }
                }
            }
        }
    }

    // Add photo bottom sheet
    if (showAddPhotoSheet) {
        AddPhotoBottomSheet(
            onTakePhoto = {
                cameraImageUri = createTempImageFile()
                cameraLauncher.launch(cameraImageUri)
            },
            onChooseFromGallery = {
                photoPickerLauncher.launch("image/*")
            },
            onDismiss = { showAddPhotoSheet = false }
        )
    }

    // Full screen photo viewer
    if (showPhotoViewer && allDisplayImages.isNotEmpty()) {
        FullScreenPhotoViewer(
            images = allDisplayImages,
            initialIndex = photoViewerIndex,
            onDismiss = { showPhotoViewer = false },
            onDelete = { index ->
                // Determine if this is an existing image or a new one
                val existingVisibleImages = existingImages.filter { it.id !in deletedImageIds }
                if (index < existingVisibleImages.size) {
                    // Deleting an existing image
                    val imageToDelete = existingVisibleImages[index]
                    deletedImageIds = deletedImageIds + imageToDelete.id
                } else {
                    // Deleting a new image
                    val newIndex = index - existingVisibleImages.size
                    newImageUris = newImageUris.toMutableList().apply {
                        removeAt(newIndex)
                    }
                }
                // Close viewer if no images left
                if (allDisplayImages.size <= 1) {
                    showPhotoViewer = false
                }
            }
        )
    }
}
