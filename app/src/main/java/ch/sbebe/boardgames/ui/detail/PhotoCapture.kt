package ch.sbebe.boardgames.ui.detail

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/** Both game and play photos are copied to permanent storage when saved. */
@Composable
internal fun rememberPhotoCapture(onCaptured: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    var pendingUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingUri
        pendingUri = null
        if (success && uri != null) onCaptured(uri)
    }

    fun openCamera() {
        val folder = File(context.cacheDir, "temp_photos")
        if (!folder.isDirectory && !folder.mkdirs()) {
            Toast.makeText(context, "Could not create photo folder", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            File(folder, "photo_${UUID.randomUUID()}.jpg")
        )
        pendingUri = uri
        try {
            camera.launch(uri)
        } catch (_: ActivityNotFoundException) {
            pendingUri = null
            Toast.makeText(context, "No camera app available", Toast.LENGTH_SHORT).show()
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            openCamera()
        } else {
            Toast.makeText(context, "Camera access denied. Choose a photo from the gallery.", Toast.LENGTH_LONG).show()
        }
    }

    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            openCamera()
        } else {
            permission.launch(Manifest.permission.CAMERA)
        }
    }
}
