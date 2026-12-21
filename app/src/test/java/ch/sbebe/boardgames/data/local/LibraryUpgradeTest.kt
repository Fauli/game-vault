package ch.sbebe.boardgames.data.local

import android.content.Context
import ch.sbebe.boardgames.data.backup.UpgradeBackup
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.zip.ZipFile
import kotlinx.serialization.json.Json
import ch.sbebe.boardgames.data.backup.BackupData
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@Config(sdk = [29], manifest = Config.NONE)
class LibraryUpgradeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private val backup = UpgradeBackup(context)

    private fun snapshot() = ZipFile(backup.file).use { zip ->
        val text = zip.getInputStream(zip.getEntry("backup.json")).bufferedReader().use { it.readText() }
        Json.decodeFromString<BackupData>(text)
    }

    @Test
    fun `open every historical library through the app builder without losing or reseeding games`() {
        for (version in 4..23) {
            val name = "library-$version.db"
            backup.file.delete()
            fixture(name, version).use { it.writableDatabase }
            try {
                openLibrary(name) { verify(it, version) }
                assertThat(backup.file.exists()).isEqualTo(version < 23)
                if (version < 23) {
                    val data = snapshot()
                    assertThat(data.games.map { it.id }).containsExactly("A", "B", "C")
                    assertThat(data.games.first { it.id == "A" }.notes).isEqualTo("keep")
                    if (version >= 8) assertThat(data.playSessions.single().winner).isEqualTo("Ada")
                    if (version >= 11) assertThat(data.gameTags.single().tagId).isEqualTo("T")
                    if (version >= 17) assertThat(data.games.first { it.id == "C" }.isSeenElsewhere).isTrue()
                    if (version >= 21) assertThat(data.loans.single().personName).isEqualTo("Pat")
                    if (version >= 22) assertThat(data.playSessionImages.single().playSessionId).isEqualTo("P")
                    assertThat(runBlocking { backup.info() }!!.missing).isEqualTo(if (version >= 22) 2 else 1)
                    openLibrary(name) { }
                    assertThat(snapshot()).isEqualTo(data)
                }
            } catch (error: Throwable) {
                throw AssertionError("Upgrade from schema $version failed", error)
            } finally {
                context.deleteDatabase(name)
            }
        }
    }

    @Test
    fun `rebuilding the parent table also preserves children with cascades enabled`() {
        fixture(null, 17).use { helper ->
            val db = helper.writableDatabase
            db.setForeignKeyConstraintsEnabled(true)
            db.beginTransaction()
            try {
                MIGRATION_17_18.migrate(db)
                MIGRATION_18_19.migrate(db)
                MIGRATION_19_20.migrate(db)
                verify(db, 17)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    @Test
    fun `failed upgrade rolls back to the original database`() {
        val name = "rollback.db"
        fixture(name, 17).use { it.writableDatabase.execSQL("CREATE TABLE games_new (unexpected TEXT)") }
        val failed = runCatching {
            openLibrary(name) { }
        }
        assertThat(failed.isFailure).isTrue()
        assertThat(snapshot().games).hasSize(3)
        fixture(name, 17).use {
            val db = it.writableDatabase
            assertThat(db.version).isEqualTo(17)
            assertThat(db.rows("SELECT id FROM games ORDER BY id")).containsExactly("A", "B", "C")
            assertThat(db.rows("SELECT winner FROM play_sessions")).containsExactly("Ada")
            assertThat(db.rows("SELECT tagId FROM game_tag_cross_ref")).containsExactly("T")
        }
        context.deleteDatabase(name)
    }

    @Test
    fun `backup failure leaves the original database and previous snapshot intact for retry`() {
        val name = "blocked.db"
        fixture(name, 17).use { it.writableDatabase }
        backup.file.writeText("previous")
        val blocker = File(context.noBackupFilesDir, "library-before-upgrade.tmp")
        blocker.mkdirs()
        File(blocker, "busy").writeText("busy")
        try {
            assertThat(runCatching { openLibrary(name) { } }.isFailure).isTrue()
            assertThat(backup.file.readText()).isEqualTo("previous")
            fixture(name, 17).use {
                assertThat(it.writableDatabase.version).isEqualTo(17)
                assertThat(it.writableDatabase.rows("SELECT id FROM games")).containsExactly("A", "B", "C")
            }
        } finally {
            blocker.deleteRecursively()
        }
        openLibrary(name) { verify(it, 17) }
        assertThat(snapshot().games).hasSize(3)
        context.deleteDatabase(name)
    }

    private fun openLibrary(name: String, check: (SupportSQLiteDatabase) -> Unit) {
        val room = AppDatabase.builder(context, name).build()
        try {
            check(room.openHelper.writableDatabase)
        } finally {
            room.close()
        }
    }

    private fun SupportSQLiteDatabase.rows(sql: String) = query(sql).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
    }

    private fun verify(db: SupportSQLiteDatabase, version: Int) {
        assertThat(db.rows("SELECT id FROM games")).containsExactly("A", "B", "C")
        assertThat(db.rows("SELECT title FROM games WHERE bggId=42 AND played=1 AND myRating=8 AND notes='keep' AND nicePhotoUri='file:///box.jpg'"))
            .containsExactly("Original")
        if (version >= 8) assertThat(db.rows("SELECT winner FROM play_sessions WHERE gameId='A'")).containsExactly("Ada")
        if (version >= 9) assertThat(db.rows("SELECT id FROM games WHERE isWishlist=1")).containsExactly("B")
        if (version >= 11) assertThat(db.rows("SELECT tagId FROM game_tag_cross_ref WHERE gameId='A'")).containsExactly("T")
        if (version >= 15) assertThat(db.rows("SELECT parentGameId FROM games WHERE isExpansion=1")).containsExactly("A")
        if (version >= 17) assertThat(db.rows("SELECT id FROM games WHERE isSeenElsewhere=1")).containsExactly("C")
        if (version >= 21) assertThat(db.rows("SELECT personName FROM loans WHERE gameId='A'")).containsExactly("Pat")
        if (version >= 22) assertThat(db.rows("SELECT imageUri FROM play_session_images WHERE playSessionId='P'")).containsExactly("file:///play.jpg")
        if (version >= 23) assertThat(db.rows("SELECT shelfLocation FROM games WHERE id='A'")).containsExactly("B3")
        assertThat(db.rows("PRAGMA foreign_key_check")).isEmpty()
        assertThat(db.rows("PRAGMA integrity_check")).containsExactly("ok")
    }

    private fun fixture(name: String?, version: Int) = FrameworkSQLiteOpenHelperFactory().create(
        SupportSQLiteOpenHelper.Configuration.builder(context).name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) = createLibrary(db, version)
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                    error("Expected the original schema")
            }).build()
    )

    // Historical entity definitions, independent of the migration code being exercised.
    private fun createLibrary(db: SupportSQLiteDatabase, v: Int) = with(db) {
        fun index(table: String, field: String, unique: Boolean = false) {
            val prefix = if (unique) "UNIQUE " else ""
            execSQL("CREATE ${prefix}INDEX index_${table}_$field ON $table($field)")
        }
        val elsewhere = if (v < 20) "isPlayedElsewhere" else "isSeenElsewhere"
        val fields = buildList {
            add("id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, normalizedTitle TEXT NOT NULL")
            add("bggId INTEGER, bggRating REAL, myRating INTEGER, played INTEGER NOT NULL")
            add("nicePhotoUri TEXT, notes TEXT, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL")
            if (v >= 6) add("minPlayers INTEGER, maxPlayers INTEGER, yearPublished INTEGER, playingTime INTEGER, weight REAL, description TEXT")
            if (v >= 8) add("lastPlayedAt INTEGER")
            if (v >= 9) add("isWishlist INTEGER NOT NULL DEFAULT 0")
            if (v >= 12) add("categoriesJson TEXT, mechanicsJson TEXT")
            if (v >= 13) add("bggImageUrl TEXT")
            if (v >= 14) add("bestPlayerCount INTEGER")
            if (v >= 15) add("isExpansion INTEGER NOT NULL DEFAULT 0, parentGameId TEXT, parentBggId INTEGER")
            if (v >= 16) add("localBggImagePath TEXT")
            if (v >= 17) add("$elsewhere INTEGER NOT NULL DEFAULT 0")
            if (v >= 19) add("minAge INTEGER")
            if (v >= 21) add("lentToPersonName TEXT, lentAt INTEGER, borrowedFromPersonName TEXT, borrowedAt INTEGER")
            if (v >= 23) add("shelfLocation TEXT")
            if (v >= 18) add("FOREIGN KEY(parentGameId) REFERENCES games(id) ON DELETE SET NULL")
        }
        execSQL("CREATE TABLE games (${fields.joinToString()})")
        index("games", "bggId", unique = true)
        index("games", "normalizedTitle")
        if (v >= 18) listOf("parentGameId", "isWishlist", elsewhere, "played", "createdAt", "lastPlayedAt").forEach { index("games", it) }
        execSQL("""INSERT INTO games (id,title,normalizedTitle,bggId,myRating,played,nicePhotoUri,notes,createdAt,updatedAt)
            VALUES ('A','Original','original',42,8,1,'file:///box.jpg','keep',1,2),
                   ('B','Second','second',NULL,NULL,0,NULL,NULL,2,3),
                   ('C','Third','third',NULL,NULL,0,NULL,NULL,3,4)""")
        execSQL("CREATE TABLE scan_sessions (id TEXT NOT NULL PRIMARY KEY, status TEXT NOT NULL, createdAt INTEGER NOT NULL)")
        execSQL("""CREATE TABLE scan_images (id TEXT NOT NULL PRIMARY KEY, scanSessionId TEXT NOT NULL,
            imageUri TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(scanSessionId) REFERENCES scan_sessions(id) ON DELETE CASCADE)""")
        index("scan_images", "scanSessionId")
        execSQL("""CREATE TABLE scan_detections (id TEXT NOT NULL PRIMARY KEY, scanImageId TEXT NOT NULL,
            rawTitle TEXT NOT NULL, confidence REAL NOT NULL, bboxX REAL, bboxY REAL, bboxW REAL, bboxH REAL,
            matchedGameId TEXT, matchType TEXT NOT NULL, createdAt INTEGER NOT NULL,
            FOREIGN KEY(scanImageId) REFERENCES scan_images(id) ON DELETE CASCADE)""")
        index("scan_detections", "scanImageId")
        index("scan_detections", "matchedGameId")
        if (v >= 8) {
            execSQL("""CREATE TABLE play_sessions (id TEXT NOT NULL PRIMARY KEY, gameId TEXT NOT NULL, playedAt INTEGER NOT NULL,
                playerCount INTEGER, players TEXT, winner TEXT, notes TEXT, durationMinutes INTEGER, createdAt INTEGER NOT NULL,
                FOREIGN KEY(gameId) REFERENCES games(id) ON DELETE CASCADE)""")
            index("play_sessions", "gameId")
            index("play_sessions", "playedAt")
            execSQL("INSERT INTO play_sessions(id,gameId,playedAt,winner,createdAt) VALUES('P','A',2,'Ada',3)")
        }
        if (v >= 9) execSQL("UPDATE games SET isWishlist=1 WHERE id='B'")
        if (v >= 10) {
            execSQL("""CREATE TABLE bgg_cache (bggId INTEGER NOT NULL PRIMARY KEY, name TEXT NOT NULL, yearPublished INTEGER,
                rating REAL, weight REAL, minPlayers INTEGER, maxPlayers INTEGER, playingTime INTEGER, thumbnailUrl TEXT,
                imageUrl TEXT, description TEXT, cachedAt INTEGER NOT NULL)""")
            index("bgg_cache", "bggId", unique = true)
            execSQL("""CREATE TABLE bgg_search_cache (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                normalizedQuery TEXT NOT NULL, resultsJson TEXT NOT NULL, cachedAt INTEGER NOT NULL)""")
            index("bgg_search_cache", "normalizedQuery", unique = true)
        }
        if (v >= 11) {
            execSQL("CREATE TABLE tags(id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, color INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
            index("tags", "name", unique = true)
            execSQL("""CREATE TABLE game_tag_cross_ref (gameId TEXT NOT NULL, tagId TEXT NOT NULL, PRIMARY KEY(gameId,tagId),
                FOREIGN KEY(gameId) REFERENCES games(id) ON DELETE CASCADE, FOREIGN KEY(tagId) REFERENCES tags(id) ON DELETE CASCADE)""")
            index("game_tag_cross_ref", "gameId")
            index("game_tag_cross_ref", "tagId")
            execSQL("INSERT INTO tags VALUES('T','Family',1,2)")
            execSQL("INSERT INTO game_tag_cross_ref VALUES('A','T')")
        }
        if (v >= 12) {
            execSQL("ALTER TABLE bgg_cache ADD COLUMN categoriesJson TEXT")
            execSQL("ALTER TABLE bgg_cache ADD COLUMN mechanicsJson TEXT")
        }
        if (v >= 14) execSQL("ALTER TABLE bgg_cache ADD COLUMN bestPlayerCount INTEGER")
        if (v >= 15) {
            execSQL("ALTER TABLE bgg_cache ADD COLUMN isExpansion INTEGER NOT NULL DEFAULT 0")
            execSQL("ALTER TABLE bgg_cache ADD COLUMN parentBggId INTEGER")
            execSQL("UPDATE games SET isExpansion=1, parentGameId='A' WHERE id='C'")
        }
        if (v >= 17) execSQL("UPDATE games SET $elsewhere=1 WHERE id='C'")
        if (v >= 19) execSQL("ALTER TABLE bgg_cache ADD COLUMN minAge INTEGER")
        if (v >= 21) {
            execSQL("""CREATE TABLE loans (id TEXT NOT NULL PRIMARY KEY, gameId TEXT NOT NULL, loanType TEXT NOT NULL,
                personName TEXT NOT NULL, startedAt INTEGER NOT NULL, returnedAt INTEGER, isActive INTEGER NOT NULL,
                notes TEXT, FOREIGN KEY(gameId) REFERENCES games(id) ON DELETE CASCADE)""")
            listOf("gameId", "isActive", "personName").forEach { index("loans", it) }
            execSQL("INSERT INTO loans VALUES('L','A','LENT','Pat',5,NULL,1,NULL)")
        }
        if (v >= 22) {
            execSQL("""CREATE TABLE play_session_images (id TEXT NOT NULL PRIMARY KEY, playSessionId TEXT NOT NULL,
                imageUri TEXT NOT NULL, createdAt INTEGER NOT NULL, FOREIGN KEY(playSessionId) REFERENCES play_sessions(id) ON DELETE CASCADE)""")
            index("play_session_images", "playSessionId")
            execSQL("INSERT INTO play_session_images VALUES('I','P','file:///play.jpg',7)")
        }
        if (v >= 23) {
            execSQL("ALTER TABLE play_sessions ADD COLUMN expansionNames TEXT")
            execSQL("UPDATE games SET shelfLocation='B3' WHERE id='A'")
        }
    }
}
