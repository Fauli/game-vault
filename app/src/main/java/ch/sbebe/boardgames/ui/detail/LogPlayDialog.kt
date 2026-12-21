package ch.sbebe.boardgames.ui.detail

import android.net.Uri
import android.app.DatePickerDialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import ch.sbebe.boardgames.domain.model.PlaySession
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ch.sbebe.boardgames.ui.components.AddPhotoBottomSheet
import ch.sbebe.boardgames.ui.components.FullScreenPhotoViewer
import ch.sbebe.boardgames.ui.components.PhotoThumbnailRow

private const val MAX_PHOTOS_PER_SESSION = 5

data class LogPlayInput(
    val sessionId: String?, // Non-null when editing an existing session
    val playerCount: Int?,
    val players: String,
    val winner: String,
    val notes: String,
    val playedAt: Instant,
    val expansionNames: List<String>,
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
    val playedAt: Instant,
    val expansionNames: List<String>,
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
    lastSession: PlaySession? = null,
    expansionOptions: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (LogPlayInput) -> Unit
) {
    val isEditMode = existingSession != null
    var playerCount by remember { mutableIntStateOf(existingSession?.playerCount ?: 2) }
    var players by remember { mutableStateOf(existingSession?.players?.joinToString(", ") ?: "") }
    var winner by remember { mutableStateOf(existingSession?.winner ?: "") }
    var notes by remember { mutableStateOf(existingSession?.notes ?: "") }
    var durationText by remember { mutableStateOf(existingSession?.durationMinutes?.toString() ?: "") }

    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val original = remember { existingSession?.playedAt ?: Instant.now() }
    var date by remember { mutableStateOf(original.atZone(zone).toLocalDate()) }
    val options = (expansionOptions + existingSession?.expansionNames.orEmpty()).distinct()
    var expansions by remember { mutableStateOf(existingSession?.expansionNames.orEmpty().toSet()) }
    var showExpansions by remember { mutableStateOf(false) }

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

    val takePhoto = rememberPhotoCapture { uri ->
        if (canAddMorePhotos) newImageUris = newImageUris + uri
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

                androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth()) {
                    TextButton(onClick = {
                        DatePickerDialog(context, { _, year, month, day ->
                            date = LocalDate.of(year, month + 1, day)
                        }, date.year, date.monthValue - 1, date.dayOfMonth).apply {
                            datePicker.maxDate = System.currentTimeMillis()
                        }.show()
                    }) {
                        val day = if (date == LocalDate.now()) "Today"
                            else date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
                        Text("Date · $day")
                    }
                    if (!isEditMode && lastSession != null) {
                        TextButton(onClick = {
                            players = lastSession.players.joinToString(", ")
                            playerCount = lastSession.playerCount ?: lastSession.players.size.coerceAtLeast(1)
                            expansions = lastSession.expansionNames.intersect(options.toSet())
                        }) { Text("Repeat last") }
                    }
                }
                if (options.isNotEmpty()) {
                    TextButton(onClick = { showExpansions = !showExpansions }) {
                        Text("Expansions · ${expansions.size} selected")
                    }
                    if (showExpansions) options.forEach { name ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(name in expansions, onCheckedChange = {
                                expansions = if (it) expansions + name else expansions - name
                            })
                            Text(name)
                        }
                    }
                }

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
                                    playedAt = if (original.atZone(zone).toLocalDate() == date) original
                                        else date.atTime(original.atZone(zone).toLocalTime()).atZone(zone)
                                            .toInstant().coerceAtMost(Instant.now()),
                                    expansionNames = expansions.toList(),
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
            onTakePhoto = takePhoto,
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
