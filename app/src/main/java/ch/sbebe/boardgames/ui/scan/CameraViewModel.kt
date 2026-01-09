package ch.sbebe.boardgames.ui.scan

import android.content.Context
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.repository.ScanRepository
import ch.sbebe.boardgames.domain.model.ScanStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

data class CameraState(
    val sessionId: String? = null,
    val imageUri: String? = null,
    val isCapturing: Boolean = false,
    val captureComplete: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val scanRepository: ScanRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(CameraState())
    val state: StateFlow<CameraState> = _state.asStateFlow()

    init {
        createSession()
    }

    private fun createSession() {
        viewModelScope.launch {
            try {
                val session = scanRepository.createSession()
                _state.update { it.copy(sessionId = session.id) }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Failed to create scan session") }
            }
        }
    }

    fun capturePhoto(imageCapture: ImageCapture) {
        val sessionId = _state.value.sessionId ?: return

        _state.update { it.copy(isCapturing = true) }

        val photoFile = createPhotoFile()
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

        imageCapture.takePicture(
            outputOptions,
            context.mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val savedUri = Uri.fromFile(photoFile)
                    viewModelScope.launch {
                        try {
                            scanRepository.addImageToSession(sessionId, savedUri.toString())
                            scanRepository.updateSessionStatus(sessionId, ScanStatus.PROCESSING)
                            _state.update {
                                it.copy(
                                    isCapturing = false,
                                    imageUri = savedUri.toString(),
                                    captureComplete = true
                                )
                            }
                        } catch (e: Exception) {
                            _state.update {
                                it.copy(
                                    isCapturing = false,
                                    error = "Failed to save image"
                                )
                            }
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    _state.update {
                        it.copy(
                            isCapturing = false,
                            error = "Failed to capture photo: ${exception.message}"
                        )
                    }
                }
            }
        )
    }

    private fun createPhotoFile(): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        val storageDir = File(context.filesDir, "scan_images")
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }
        return File(storageDir, "SCAN_${timestamp}.jpg")
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}
