package ch.sbebe.boardgames.data.backup

import android.content.Context
import ch.sbebe.boardgames.ui.history.matchesHistory
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import ch.sbebe.boardgames.data.local.AppDatabase
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.data.local.entity.GameTagCrossRef
import ch.sbebe.boardgames.data.local.entity.LoanEntity
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import ch.sbebe.boardgames.data.local.entity.PlaySessionImageEntity
import ch.sbebe.boardgames.data.local.entity.TagEntity
import ch.sbebe.boardgames.data.repository.GameRepository
import ch.sbebe.boardgames.data.repository.PlaySessionRepository
import ch.sbebe.boardgames.data.settings.SettingsRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], manifest = Config.NONE)
class PhotoBackupTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: BackupRepository
    private lateinit var backup: File
    private val json = Json { encodeDefaults = true }
    private val game = GameEntity(id = "game", title = "Test", normalizedTitle = "test", bggId = 10)
    private val play = PlaySessionEntity(id = "play", gameId = "game", winner = "Ada", notes = "Fun")

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = BackupRepository(context, db, json, mockk<SettingsRepository>(relaxed = true))
        backup = File(context.cacheDir, "backup.dat")
    }

    @After
    fun close() = db.close()

    private fun photo(folder: String, name: String, content: String): File =
        File(context.filesDir, "$folder/$name.jpg").apply {
            parentFile!!.mkdirs()
            writeText(content)
        }

    private fun uri(file: File) = Uri.fromFile(file).toString()
    private fun read(value: String?) = File(Uri.parse(value).path!!).readText()

    @Test
    fun `pre-upgrade ZIP restores through standard import with full photos and history`() = runBlocking<Unit> {
        val box = photo(GAME_PHOTOS, "game_box", "box")
        val table = photo(SESSION_PHOTOS, "session_play", "table")
        db.gameDao().insertGame(game.copy(nicePhotoUri = uri(box), isSeenElsewhere = true, shelfLocation = "B3"))
        val history = play.copy(expansionNames = listOf("Harbor", "Boats"))
        db.playSessionDao().insertPlaySession(history)
        db.playSessionImageDao().insertImage(PlaySessionImageEntity("image", play.id, uri(table)))
        db.loanDao().insertLoan(LoanEntity("loan", game.id, "LENT", "Ada"))
        val snapshot = UpgradeBackup(context)
        snapshot.create(db.openHelper.writableDatabase)
        assertThat(snapshot.info()!!.photos).isEqualTo(2)
        db.clearAllTables()
        box.delete()
        table.delete()
        val result = repository.importFromUri(Uri.fromFile(snapshot.file)).getOrThrow()
        assertThat(result.photosRestored).isEqualTo(2)
        val stored = db.gameDao().getGameById(game.id)!!
        assertThat(stored.shelfLocation).isEqualTo("B3")
        assertThat(stored.isSeenElsewhere).isTrue()
        assertThat(read(stored.nicePhotoUri)).isEqualTo("box")
        assertThat(db.playSessionDao().getPlaySessionById(play.id)).isEqualTo(history)
        assertThat(read(db.playSessionImageDao().getAllImages().single().imageUri)).isEqualTo("table")
        assertThat(db.loanDao().getLoanById("loan")!!.personName).isEqualTo("Ada")
    }

    @Test
    fun `ZIP restores photos and relations over seeded games without duplicating or replacing local files`() = runBlocking<Unit> {
        val box = photo(GAME_PHOTOS, "game_box", "box")
        val cover = photo(GAME_PHOTOS, "bgg_art", "art")
        val table = photo(SESSION_PHOTOS, "session_play", "table")
        photo(SESSION_PHOTOS, "session_deleted", "removed")
        db.gameDao().insertGame(game.copy(nicePhotoUri = uri(box), localBggImagePath = uri(cover)))
        db.gameDao().insertGame(GameEntity("extra", "Addon", "addon", parentGameId = game.id))
        db.tagDao().insertTag(TagEntity("tag", "Good", 12))
        db.tagDao().addTagToGame(GameTagCrossRef(game.id, "tag"))
        db.playSessionDao().insertPlaySession(play)
        db.playSessionImageDao().insertImage(PlaySessionImageEntity("image", play.id, uri(table)))
        db.loanDao().insertLoan(LoanEntity("loan", game.id, "LENT", "Ada"))
        assertThat(repository.getBackupWithImagesSize().second).isEqualTo(3)
        assertThat(repository.exportToZip(Uri.fromFile(backup)).getOrThrow()).isEqualTo(2)
        ZipFile(backup).use { assertThat(it.size()).isEqualTo(4) }

        db.clearAllTables()
        box.delete()
        cover.delete()
        table.writeText("unrelated")
        db.gameDao().insertGame(game.copy(id = "seed", title = "Localized", normalizedTitle = "localized"))
        db.tagDao().insertTag(TagEntity("other", "Good", 15))
        val result = repository.importFromUri(Uri.fromFile(backup)).getOrThrow()
        assertThat(result.photosRestored).isEqualTo(3)
        assertThat(result.photosMissing).isEqualTo(0)
        val stored = db.gameDao().getGameById("seed")!!
        assertThat(read(stored.nicePhotoUri)).isEqualTo("box")
        assertThat(read(stored.localBggImagePath)).isEqualTo("art")
        assertThat(stored.played).isTrue()
        assertThat(db.gameDao().getGameById("extra")!!.parentGameId).isEqualTo("seed")
        assertThat(db.tagDao().getTagsForGameOnce("seed").single().id).isEqualTo("other")
        assertThat(db.loanDao().getLoanById("loan")!!.gameId).isEqualTo("seed")
        assertThat(db.playSessionDao().getPlaySessionById(play.id)).isEqualTo(play.copy(gameId = "seed"))
        val image = db.playSessionImageDao().getImagesForGame("seed").first().single()
        assertThat(read(image.imageUri)).isEqualTo("table")
        assertThat(table.readText()).isEqualTo("unrelated")
        val again = repository.importFromUri(Uri.fromFile(backup)).getOrThrow()
        assertThat(again.playSessionsImported).isEqualTo(0)
        assertThat(again.photosRestored).isEqualTo(0)
        assertThat(db.playSessionImageDao().getAllImages()).containsExactly(image)
    }

    @Test
    fun `JSON preserves plays on a different phone and reports missing personal photos`() = runBlocking<Unit> {
        db.gameDao().insertGame(game.copy(localBggImagePath = "file:///old/cover.jpg"))
        db.playSessionDao().insertPlaySession(play)
        db.playSessionImageDao().insertImage(PlaySessionImageEntity("image", play.id, "file:///old/image.jpg"))
        assertThat(repository.exportToZip(Uri.fromFile(backup)).isFailure).isTrue()
        repository.exportToUri(Uri.fromFile(backup)).getOrThrow()
        db.clearAllTables()
        db.gameDao().insertGame(game.copy(id = "existing", bggId = null))
        val result = repository.importFromUri(Uri.fromFile(backup)).getOrThrow()
        assertThat(result.photosMissing).isEqualTo(1)
        assertThat(db.playSessionImageDao().getAllImages()).isEmpty()
        assertThat(db.playSessionDao().getPlaySessionById(play.id)!!.gameId).isEqualTo("existing")
        assertThat(db.gameDao().getGameById("existing")!!.localBggImagePath).isNull()
    }

    @Test
    fun `rejected ZIP and failed relation leave existing photos and database untouched`() = runBlocking<Unit> {
        val box = photo(GAME_PHOTOS, "game_box", "original")
        val data = BackupData(
            games = listOf(GameBackup("new", "New", "new", nicePhotoUri = "file:///old/game_box.jpg", createdAt = 1, updatedAt = 2)),
            gameTags = listOf(GameTagBackup("new", "missing"))
        )
        for (invalidEntry in listOf(true, false)) {
            ZipOutputStream(backup.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(json.encodeToString(if (invalidEntry) data.copy(gameTags = emptyList()) else data).toByteArray())
                zip.putNextEntry(ZipEntry("game_photos/game_box.jpg"))
                zip.write("changed".toByteArray())
                if (invalidEntry) zip.putNextEntry(ZipEntry("game_photos/../escape"))
            }
            assertThat(repository.importFromUri(Uri.fromFile(backup)).isFailure).isTrue()
            assertThat(db.gameDao().getAllGamesForBackup().first()).isEmpty()
            assertThat(box.readText()).isEqualTo("original")
            assertThat(box.parentFile!!.listFiles()!!.toList()).containsExactly(box)
        }
    }

    @Test
    fun `a duplicate edition cannot replace the original game and cascade its history`() = runBlocking<Unit> {
        db.gameDao().insertGame(game)
        db.playSessionDao().insertPlaySession(play)
        db.playSessionImageDao().insertImage(PlaySessionImageEntity("img", play.id, "file:///table.jpg"))
        val duplicate = runCatching { db.gameDao().insertGame(game.copy(id = "duplicate")) }
        assertThat(duplicate.isFailure).isTrue()
        assertThat(db.gameDao().getGameByBggId(10)).isEqualTo(game)
        assertThat(db.playSessionDao().getPlaySessionById(play.id)).isEqualTo(play)
        assertThat(db.playSessionImageDao().getAllImages().single().id).isEqualTo("img")
    }

    @Test
    fun `games with identical names keep separate histories`() = runBlocking<Unit> {
        db.gameDao().insertGame(game)
        db.gameDao().insertGame(game.copy(id = "second", bggId = null))
        db.playSessionDao().insertPlaySession(play)
        db.playSessionDao().insertPlaySession(play.copy(id = "other", gameId = "second"))
        repository.exportToUri(Uri.fromFile(backup)).getOrThrow()
        db.clearAllTables()
        val result = repository.importFromUri(Uri.fromFile(backup)).getOrThrow()
        assertThat(result.imported).isEqualTo(2)
        assertThat(db.playSessionDao().getPlaySessionById("other")!!.gameId).isEqualTo("second")
        assertThat(db.playSessionDao().getPlaySessionById("play")!!.gameId).isEqualTo("game")
    }

    @Test
    fun `deleting a play removes its own photos and never arbitrary files`() = runBlocking<Unit> {
        val repo = PlaySessionRepository(db.playSessionDao(), db.playSessionImageDao(), repository, context)
        val table = photo(SESSION_PHOTOS, "session_play", "table")
        val box = photo(GAME_PHOTOS, "game_box", "box")
        db.gameDao().insertGame(game)
        db.playSessionDao().insertPlaySession(play)
        db.playSessionImageDao().insertImage(PlaySessionImageEntity("image", play.id, uri(table)))
        db.playSessionImageDao().insertImage(PlaySessionImageEntity("foreign", play.id, uri(box)))
        repo.deletePlaySession(play.id)
        assertThat(table.exists()).isFalse()
        assertThat(box.exists()).isTrue()
    }

    @Test
    fun `new games share shelf suggestions without moving existing editions`() = runBlocking<Unit> {
        val games = GameRepository(db.gameDao(), db.loanDao(), repository, mockk(), context)
        val first = games.createGame("Game A", shelfLocation = "  Kallax B1 ")
        val second = games.createGameWithBgg("Game B", 85, null, shelfLocation = "Kallax B1")
        games.createGameWithBgg("Duplicate", 85, null, shelfLocation = "Other shelf")
        games.createGame("No shelf", shelfLocation = " ")
        games.createGame("Wish", isWishlist = true, shelfLocation = "Skip me")
        games.createGame("Borrowed", isSeenElsewhere = true, shelfLocation = "Skip me too")
        assertThat(first.shelfLocation).isEqualTo("Kallax B1")
        assertThat(games.getGameById(second.id)?.shelfLocation).isEqualTo("Kallax B1")
        assertThat(games.getShelfLocations()).containsExactly("Kallax B1")
    }

    @Test
    fun `shelf and expansion records survive backup and verification leaves the library alone`() = runBlocking<Unit> {
        db.gameDao().insertGame(game.copy(shelfLocation = "Left shelf B2"))
        val extras = listOf("Traders, Builders", "River")
        db.playSessionDao().insertPlaySession(play.copy(expansionNames = extras, players = "Ada,Ken"))
        repository.exportToUri(Uri.fromFile(backup)).getOrThrow()
        db.clearAllTables()
        val check = repository.verify(Uri.fromFile(backup)).getOrThrow()
        assertThat(check.games).isEqualTo(1)
        assertThat(check.plays).isEqualTo(1)
        assertThat(check.photoArchive).isFalse()
        assertThat(db.gameDao().getAllGamesForBackup().first()).isEmpty()
        repository.importFromUri(Uri.fromFile(backup)).getOrThrow()
        assertThat(db.gameDao().getGameById(game.id)?.shelfLocation).isEqualTo("Left shelf B2")
        val repo = PlaySessionRepository(db.playSessionDao(), db.playSessionImageDao(), repository, context)
        val restored = repo.getAllPlaySessionsWithGames().first().single()
        assertThat(restored.expansionNames).isEqualTo(extras)
        for (term in listOf("test", "keN", "adA", "FUN", "river")) {
            assertThat(restored.matchesHistory(term)).isTrue()
        }
        assertThat(restored.matchesHistory("unknown")).isFalse()
    }

    @Test
    fun `backdating edits and deletions recompute the last played date`() = runBlocking<Unit> {
        db.gameDao().insertGame(game)
        val repo = PlaySessionRepository(db.playSessionDao(), db.playSessionImageDao(), repository, context)
        val now = java.time.Instant.now()
        val latest = repo.createPlaySession(game.id, now)
        val earlier = repo.createPlaySession(game.id, now.minusSeconds(86400))
        assertThat(db.gameDao().getGameById(game.id)?.lastPlayedAt).isEqualTo(now.toEpochMilli())
        repo.updatePlaySession(latest.copy(playedAt = now.minusSeconds(172800)))
        assertThat(db.gameDao().getGameById(game.id)?.lastPlayedAt).isEqualTo(earlier.playedAt.toEpochMilli())
        repo.deletePlaySession(earlier.id)
        assertThat(db.gameDao().getGameById(game.id)?.lastPlayedAt).isEqualTo(now.minusSeconds(172800).toEpochMilli())
        repo.deletePlaySession(latest.id)
        assertThat(db.gameDao().getGameById(game.id)?.lastPlayedAt).isNull()
    }

    @Test
    fun `verify detects a missing photo and rejects a truncated zip`() = runBlocking<Unit> {
        db.gameDao().insertGame(game)
        db.playSessionDao().insertPlaySession(play)
        db.playSessionImageDao().insertImage(PlaySessionImageEntity("one", play.id, "file:///old/a.jpg"))
        repository.exportToUri(Uri.fromFile(backup)).getOrThrow()
        assertThat(repository.verify(Uri.fromFile(backup)).getOrThrow().missing).isEqualTo(1)
        backup.writeText("PKinvalid")
        assertThat(repository.verify(Uri.fromFile(backup)).isFailure).isTrue()
        assertThat(db.playSessionDao().getPlaySessionById(play.id)).isEqualTo(play)
    }

    @Test
    fun `document write detects full storage truncated uploads and changed contents`() = runBlocking<Unit> {
        backup.writeBytes(ByteArray(200000) { (it % 251).toByte() })
        val output = java.io.ByteArrayOutputStream()
        writeVerifiedBackup(backup, { output }, { output.toByteArray().inputStream() })
        for (bad in listOf(output.toByteArray().copyOf(65000), ByteArray(output.size()))) {
            val failure = runCatching { writeVerifiedBackup(backup, { output }, { bad.inputStream() }) }
            assertThat(failure.isFailure).isTrue()
        }
        val full = object : java.io.OutputStream() {
            override fun write(value: Int) { throw java.io.IOException("Storage full") }
        }
        val failed = runCatching { writeVerifiedBackup(backup, { full }, { error("Unexpected read") }) }
        assertThat(failed.exceptionOrNull()).isInstanceOf(java.io.IOException::class.java)
    }
}
