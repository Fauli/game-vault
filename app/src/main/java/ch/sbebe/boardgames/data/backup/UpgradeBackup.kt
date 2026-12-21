package ch.sbebe.boardgames.data.backup

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.net.Uri
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

// Wrap the single upgrade callback, not each migration step. This runs in SQLite's
// transaction before Room changes anything, including when a worker opens the DB first.
internal object UpgradeBackupFactory : SupportSQLiteOpenHelper.Factory {
    override fun create(configuration: SupportSQLiteOpenHelper.Configuration): SupportSQLiteOpenHelper {
        val room = configuration.callback
        val callback = object : SupportSQLiteOpenHelper.Callback(room.version) {
            override fun onConfigure(db: SupportSQLiteDatabase) = room.onConfigure(db)
            override fun onCreate(db: SupportSQLiteDatabase) = room.onCreate(db)
            override fun onOpen(db: SupportSQLiteDatabase) = room.onOpen(db)
            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                room.onDowngrade(db, oldVersion, newVersion)

            override fun onCorruption(db: SupportSQLiteDatabase) {
                // The default handler can delete the affected file.
                throw SQLiteDatabaseCorruptException("Game Vault could not read the library")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                try {
                    UpgradeBackup(configuration.context).create(db)
                } catch (error: Exception) {
                    throw UpgradeBackupException(error)
                }
                room.onUpgrade(db, oldVersion, newVersion)
            }
        }
        return FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(configuration.context)
                .name(configuration.name)
                .noBackupDirectory(configuration.useNoBackupDirectory)
                .allowDataLossOnRecovery(false)
                .callback(callback)
                .build()
        )
    }
}

internal class UpgradeBackupException(cause: Throwable) : IOException("Pre-upgrade backup failed", cause)

internal class UpgradeBackup(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
    private val archive = PhotoArchive(context, json)
    internal val file get() = File(context.noBackupFilesDir, "library-before-upgrade.zip")

    // Room DAOs cannot read an older schema. Use only library tables and the same
    // data classes as normal exports. Missing fields use their historical defaults.
    private inline fun <reified T> SupportSQLiteDatabase.rows(table: String): List<T> {
        if (table != "games" && !query(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name=?", arrayOf(table)
            ).use { it.moveToFirst() }) return emptyList()
        return query("SELECT * FROM $table").use { cursor ->
            val names = cursor.columnNames
            buildList {
                while (cursor.moveToNext()) {
                    val record = buildJsonObject {
                        for ((index, column) in names.withIndex()) {
                            if (cursor.isNull(index)) continue
                            val name = if (column == "isSeenElsewhere") "isPlayedElsewhere" else column
                            val field = when (name) {
                                "played", "isWishlist", "isPlayedElsewhere", "isExpansion", "isActive" ->
                                    JsonPrimitive(cursor.getInt(index) != 0)
                                "expansionNames" -> json.parseToJsonElement(cursor.getString(index))
                                else -> when (cursor.getType(index)) {
                                    Cursor.FIELD_TYPE_INTEGER -> JsonPrimitive(cursor.getLong(index))
                                    Cursor.FIELD_TYPE_FLOAT -> JsonPrimitive(cursor.getDouble(index))
                                    else -> JsonPrimitive(cursor.getString(index))
                                }
                            }
                            put(name, field)
                        }
                    }
                    add(json.decodeFromJsonElement<T>(record))
                }
            }
        }
    }

    fun create(db: SupportSQLiteDatabase) {
        val games = db.rows<GameBackup>("games")
        val ids = games.mapTo(hashSetOf()) { it.id }
        val data = BackupData(
            // Very old versions allowed pointers to removed base games.
            games = games.map { game ->
                if (game.parentGameId == null || game.parentGameId in ids && game.parentGameId != game.id) game
                else game.copy(parentGameId = null)
            },
            tags = db.rows("tags"),
            gameTags = db.rows("game_tag_cross_ref"),
            playSessions = db.rows("play_sessions"),
            playSessionImages = db.rows("play_session_images"),
            loans = db.rows("loans")
        )
        val pending = File(context.noBackupFilesDir, "library-before-upgrade.tmp")
        try {
            pending.outputStream().use { archive.write(data, it, includePhotos = true, upgrading = true) }
            RandomAccessFile(pending, "rw").use { it.fd.sync() }
            archive.checkUpgrade(pending, data)
            Files.move(pending.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            pending.delete()
        }
    }

    suspend fun info(): BackupCheck? = withContext(Dispatchers.IO) {
        if (!file.isFile) null else archive.upgradeInfo(file)
    }

    suspend fun saveTo(uri: Uri) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        writeVerifiedBackup(file, { checkNotNull(resolver.openOutputStream(uri, "wt")) },
            { checkNotNull(resolver.openInputStream(uri)) })
    }
}
