package ch.sbebe.boardgames.widget

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import androidx.datastore.dataStoreFile
import androidx.glance.state.GlanceStateDefinition
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * State for the Game of the Day widget.
 * Persisted via DataStore and survives reboots.
 */
@Serializable
data class GameOfDayState(
    val gameId: String = "",
    val title: String = "Game of the Day",
    val imageUri: String? = null,
    val rating: Double? = null,
    val playerCount: String? = null,
    val playingTime: String? = null,
    val complexity: String? = null,
    val lastUpdatedDate: String = "",  // "2024-01-15" format for cache invalidation
    val hasGames: Boolean = true  // false when collection is empty
) {
    companion object {
        val Empty = GameOfDayState(
            title = "No games yet",
            hasGames = false
        )
    }
}

/**
 * Serializer for GameOfDayState using kotlinx.serialization.
 */
object GameOfDayStateSerializer : Serializer<GameOfDayState> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue: GameOfDayState = GameOfDayState.Empty

    override suspend fun readFrom(input: InputStream): GameOfDayState {
        return try {
            json.decodeFromString(
                GameOfDayState.serializer(),
                input.readBytes().decodeToString()
            )
        } catch (e: SerializationException) {
            throw CorruptionException("Failed to parse GameOfDayState", e)
        }
    }

    override suspend fun writeTo(t: GameOfDayState, output: OutputStream) {
        output.write(
            json.encodeToString(GameOfDayState.serializer(), t).toByteArray()
        )
    }
}

/**
 * GlanceStateDefinition for the Game of the Day widget.
 * Each widget instance gets its own DataStore file.
 */
object GameOfDayStateDefinition : GlanceStateDefinition<GameOfDayState> {

    private const val FILE_NAME = "game_of_day_widget_state"

    private val Context.dataStore by dataStore(FILE_NAME, GameOfDayStateSerializer)

    override suspend fun getDataStore(context: Context, fileKey: String): DataStore<GameOfDayState> {
        return context.dataStore
    }

    override fun getLocation(context: Context, fileKey: String): File {
        return context.dataStoreFile(FILE_NAME)
    }
}
