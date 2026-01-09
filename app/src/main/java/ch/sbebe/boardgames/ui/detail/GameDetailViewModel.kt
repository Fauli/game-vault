package ch.sbebe.boardgames.ui.detail

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.domain.model.Game
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class GameDetailState(
    val isLoading: Boolean = true,
    val isNewGame: Boolean = false,
    val title: String = "",
    val myRating: Int? = null,
    val played: Boolean = false,
    val notes: String = "",
    val nicePhotoUri: String? = null,
    val bggRating: Double? = null,
    val bggId: Int? = null,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class GameDetailViewModel @Inject constructor(
    private val repository: GameRepository,
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val gameId: String? = savedStateHandle.get<String>("gameId")

    private val _state = MutableStateFlow(GameDetailState())
    val state: StateFlow<GameDetailState> = _state.asStateFlow()

    private var existingGame: Game? = null

    init {
        if (gameId == null || gameId == "new") {
            _state.update { it.copy(isLoading = false, isNewGame = true) }
        } else {
            loadGame(gameId)
        }
    }

    private fun loadGame(id: String) {
        viewModelScope.launch {
            try {
                val game = repository.getGameById(id)
                if (game != null) {
                    existingGame = game
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isNewGame = false,
                            title = game.title,
                            myRating = game.myRating,
                            played = game.played,
                            notes = game.notes ?: "",
                            nicePhotoUri = game.nicePhotoUri,
                            bggRating = game.bggRating,
                            bggId = game.bggId
                        )
                    }
                } else {
                    _state.update {
                        it.copy(isLoading = false, error = "Game not found")
                    }
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(isLoading = false, error = e.message ?: "Unknown error")
                }
            }
        }
    }

    fun onTitleChange(title: String) {
        _state.update { it.copy(title = title) }
    }

    fun onRatingChange(rating: Int?) {
        _state.update { it.copy(myRating = rating) }
    }

    fun onPlayedChange(played: Boolean) {
        _state.update { it.copy(played = played) }
    }

    fun onNotesChange(notes: String) {
        _state.update { it.copy(notes = notes) }
    }

    fun onPhotoSelected(uri: Uri) {
        viewModelScope.launch {
            try {
                val savedUri = copyPhotoToAppStorage(uri)
                _state.update { it.copy(nicePhotoUri = savedUri) }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Failed to save photo: ${e.message}") }
            }
        }
    }

    fun removePhoto() {
        val currentPhotoUri = _state.value.nicePhotoUri
        if (currentPhotoUri != null) {
            // Delete the file if it's in our app storage
            try {
                val file = File(Uri.parse(currentPhotoUri).path ?: "")
                if (file.exists() && file.absolutePath.contains(context.filesDir.absolutePath)) {
                    file.delete()
                }
            } catch (e: Exception) {
                // Ignore deletion errors
            }
        }
        _state.update { it.copy(nicePhotoUri = null) }
    }

    private suspend fun copyPhotoToAppStorage(sourceUri: Uri): String = withContext(Dispatchers.IO) {
        val photosDir = File(context.filesDir, "game_photos")
        if (!photosDir.exists()) {
            photosDir.mkdirs()
        }

        val fileName = "game_${UUID.randomUUID()}.jpg"
        val destFile = File(photosDir, fileName)

        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw Exception("Could not open source file")

        Uri.fromFile(destFile).toString()
    }

    fun createPhotoFile(): File {
        val photosDir = File(context.filesDir, "game_photos")
        if (!photosDir.exists()) {
            photosDir.mkdirs()
        }
        return File(photosDir, "game_${UUID.randomUUID()}.jpg")
    }

    fun save() {
        val currentState = _state.value
        if (currentState.title.isBlank()) {
            _state.update { it.copy(error = "Title cannot be empty") }
            return
        }

        viewModelScope.launch {
            try {
                if (currentState.isNewGame) {
                    val game = repository.createGame(
                        title = currentState.title,
                        notes = currentState.notes.ifBlank { null }
                    )
                    // Update with rating, played status, and photo
                    repository.updateGame(
                        game.copy(
                            myRating = currentState.myRating,
                            played = currentState.played,
                            nicePhotoUri = currentState.nicePhotoUri
                        )
                    )
                } else {
                    existingGame?.let { game ->
                        repository.updateGame(
                            game.copy(
                                title = currentState.title,
                                normalizedTitle = Game.normalizeTitle(currentState.title),
                                myRating = currentState.myRating,
                                played = currentState.played,
                                notes = currentState.notes.ifBlank { null },
                                nicePhotoUri = currentState.nicePhotoUri
                            )
                        )
                    }
                }
                _state.update { it.copy(isSaved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Failed to save") }
            }
        }
    }

    fun delete() {
        if (gameId == null || gameId == "new") return

        viewModelScope.launch {
            try {
                repository.deleteGame(gameId)
                _state.update { it.copy(isDeleted = true) }
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: "Failed to delete") }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }
}
