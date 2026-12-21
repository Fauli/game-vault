package ch.sbebe.boardgames.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tests for Room database migrations.
 *
 * These tests verify that migration SQL statements:
 * 1. Execute without errors
 * 2. Add columns with correct types and defaults
 *
 * Note: These tests use a simplified approach without MigrationTestHelper
 * since exportSchema is disabled in the project.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {

    private lateinit var db: SupportSQLiteDatabase

    @Before
    fun setup() {
        // Create an in-memory database for testing
        val config = SupportSQLiteOpenHelper.Configuration.builder(
            ApplicationProvider.getApplicationContext()
        )
            .name(null) // in-memory
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    // Create minimal schema similar to version 11
                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS games (
                            id TEXT PRIMARY KEY NOT NULL,
                            title TEXT NOT NULL,
                            normalizedTitle TEXT NOT NULL,
                            bggId INTEGER,
                            bggRating REAL,
                            minPlayers INTEGER,
                            maxPlayers INTEGER,
                            yearPublished INTEGER,
                            playingTime INTEGER,
                            weight REAL,
                            description TEXT,
                            myRating INTEGER,
                            played INTEGER NOT NULL DEFAULT 0,
                            lastPlayedAt INTEGER,
                            isWishlist INTEGER NOT NULL DEFAULT 0,
                            nicePhotoUri TEXT,
                            notes TEXT,
                            createdAt INTEGER NOT NULL,
                            updatedAt INTEGER NOT NULL
                        )
                    """)

                    db.execSQL("""
                        CREATE TABLE IF NOT EXISTS bgg_cache (
                            id INTEGER PRIMARY KEY NOT NULL,
                            title TEXT NOT NULL,
                            bggRating REAL,
                            minPlayers INTEGER,
                            maxPlayers INTEGER,
                            yearPublished INTEGER,
                            playingTime INTEGER,
                            weight REAL,
                            description TEXT,
                            fetchedAt INTEGER NOT NULL
                        )
                    """)
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        db = helper.writableDatabase
    }

    @After
    fun tearDown() {
        if (::db.isInitialized && db.isOpen) {
            db.close()
        }
    }

    // ==================== Migration SQL Tests ====================

    @Test
    fun `MIGRATION_11_12 SQL executes without error`() {
        // Execute migration SQL
        db.execSQL("ALTER TABLE games ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN mechanicsJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE bgg_cache ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE bgg_cache ADD COLUMN mechanicsJson TEXT DEFAULT NULL")

        // Verify columns exist
        val gamesCursor = db.query("PRAGMA table_info(games)")
        val columnNames = mutableListOf<String>()
        while (gamesCursor.moveToNext()) {
            columnNames.add(gamesCursor.getString(1))
        }
        gamesCursor.close()

        assertThat(columnNames).contains("categoriesJson")
        assertThat(columnNames).contains("mechanicsJson")
    }

    @Test
    fun `MIGRATION_12_13 SQL executes without error`() {
        // First run 11->12
        db.execSQL("ALTER TABLE games ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN mechanicsJson TEXT DEFAULT NULL")

        // Execute 12->13 migration
        db.execSQL("ALTER TABLE games ADD COLUMN bggImageUrl TEXT DEFAULT NULL")

        // Verify column exists
        val cursor = db.query("PRAGMA table_info(games)")
        val columnNames = mutableListOf<String>()
        while (cursor.moveToNext()) {
            columnNames.add(cursor.getString(1))
        }
        cursor.close()

        assertThat(columnNames).contains("bggImageUrl")
    }

    @Test
    fun `MIGRATION_13_14 SQL executes without error`() {
        // Run previous migrations
        db.execSQL("ALTER TABLE games ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN mechanicsJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bggImageUrl TEXT DEFAULT NULL")

        // Execute 13->14 migration
        db.execSQL("ALTER TABLE games ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE bgg_cache ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")

        // Verify columns exist
        val gamesCursor = db.query("PRAGMA table_info(games)")
        val gamesColumns = mutableListOf<String>()
        while (gamesCursor.moveToNext()) {
            gamesColumns.add(gamesCursor.getString(1))
        }
        gamesCursor.close()

        assertThat(gamesColumns).contains("bestPlayerCount")

        val cacheCursor = db.query("PRAGMA table_info(bgg_cache)")
        val cacheColumns = mutableListOf<String>()
        while (cacheCursor.moveToNext()) {
            cacheColumns.add(cacheCursor.getString(1))
        }
        cacheCursor.close()

        assertThat(cacheColumns).contains("bestPlayerCount")
    }

    @Test
    fun `MIGRATION_14_15 SQL executes without error`() {
        // Run previous migrations
        db.execSQL("ALTER TABLE games ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN mechanicsJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bggImageUrl TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE bgg_cache ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")

        // Execute 14->15 migration
        db.execSQL("ALTER TABLE games ADD COLUMN isExpansion INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE games ADD COLUMN parentGameId TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN parentBggId INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE bgg_cache ADD COLUMN isExpansion INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE bgg_cache ADD COLUMN parentBggId INTEGER DEFAULT NULL")

        // Verify columns exist
        val cursor = db.query("PRAGMA table_info(games)")
        val columns = mutableListOf<String>()
        while (cursor.moveToNext()) {
            columns.add(cursor.getString(1))
        }
        cursor.close()

        assertThat(columns).contains("isExpansion")
        assertThat(columns).contains("parentGameId")
        assertThat(columns).contains("parentBggId")
    }

    @Test
    fun `MIGRATION_15_16 SQL executes without error`() {
        // Run previous migrations
        db.execSQL("ALTER TABLE games ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN mechanicsJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bggImageUrl TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN isExpansion INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE games ADD COLUMN parentGameId TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN parentBggId INTEGER DEFAULT NULL")

        // Execute 15->16 migration
        db.execSQL("ALTER TABLE games ADD COLUMN localBggImagePath TEXT DEFAULT NULL")

        // Verify column exists
        val cursor = db.query("PRAGMA table_info(games)")
        val columns = mutableListOf<String>()
        while (cursor.moveToNext()) {
            columns.add(cursor.getString(1))
        }
        cursor.close()

        assertThat(columns).contains("localBggImagePath")
    }

    @Test
    fun `MIGRATION_16_17 SQL executes without error`() {
        // Run previous migrations
        db.execSQL("ALTER TABLE games ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN mechanicsJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bggImageUrl TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN isExpansion INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE games ADD COLUMN parentGameId TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN parentBggId INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN localBggImagePath TEXT DEFAULT NULL")

        // Execute 16->17 migration
        db.execSQL("ALTER TABLE games ADD COLUMN isPlayedElsewhere INTEGER NOT NULL DEFAULT 0")

        // Verify column exists
        val cursor = db.query("PRAGMA table_info(games)")
        val columns = mutableListOf<String>()
        while (cursor.moveToNext()) {
            columns.add(cursor.getString(1))
        }
        cursor.close()

        assertThat(columns).contains("isPlayedElsewhere")
    }

    // ==================== Data Preservation Tests ====================

    @Test
    fun `migrations preserve existing data`() {
        val now = System.currentTimeMillis()

        // Insert test data before migrations
        db.execSQL("""
            INSERT INTO games (id, title, normalizedTitle, bggId, bggRating, played, createdAt, updatedAt)
            VALUES ('test-id', 'Catan', 'catan', 13, 7.2, 1, $now, $now)
        """)

        // Run all migrations
        db.execSQL("ALTER TABLE games ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN mechanicsJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bggImageUrl TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN isExpansion INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE games ADD COLUMN parentGameId TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN parentBggId INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN localBggImagePath TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN isPlayedElsewhere INTEGER NOT NULL DEFAULT 0")

        // Verify data is preserved
        val cursor = db.query("SELECT title, bggId, bggRating, played FROM games WHERE id = 'test-id'")
        cursor.moveToFirst()

        assertThat(cursor.getString(0)).isEqualTo("Catan")
        assertThat(cursor.getInt(1)).isEqualTo(13)
        assertThat(cursor.getDouble(2)).isWithin(0.01).of(7.2)
        assertThat(cursor.getInt(3)).isEqualTo(1)

        cursor.close()
    }

    @Test
    fun `new columns have correct default values`() {
        val now = System.currentTimeMillis()

        // Insert test data
        db.execSQL("""
            INSERT INTO games (id, title, normalizedTitle, createdAt, updatedAt)
            VALUES ('test-id', 'Test Game', 'test game', $now, $now)
        """)

        // Run all migrations
        db.execSQL("ALTER TABLE games ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN mechanicsJson TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bggImageUrl TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN isExpansion INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE games ADD COLUMN parentGameId TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN parentBggId INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN localBggImagePath TEXT DEFAULT NULL")
        db.execSQL("ALTER TABLE games ADD COLUMN isPlayedElsewhere INTEGER NOT NULL DEFAULT 0")

        // Verify default values
        val cursor = db.query("""
            SELECT categoriesJson, mechanicsJson, bggImageUrl, bestPlayerCount,
                   isExpansion, parentGameId, parentBggId, localBggImagePath, isPlayedElsewhere
            FROM games WHERE id = 'test-id'
        """)
        cursor.moveToFirst()

        // Nullable columns should be null
        assertThat(cursor.isNull(0)).isTrue() // categoriesJson
        assertThat(cursor.isNull(1)).isTrue() // mechanicsJson
        assertThat(cursor.isNull(2)).isTrue() // bggImageUrl
        assertThat(cursor.isNull(3)).isTrue() // bestPlayerCount
        assertThat(cursor.getInt(4)).isEqualTo(0) // isExpansion defaults to 0
        assertThat(cursor.isNull(5)).isTrue() // parentGameId
        assertThat(cursor.isNull(6)).isTrue() // parentBggId
        assertThat(cursor.isNull(7)).isTrue() // localBggImagePath
        assertThat(cursor.getInt(8)).isEqualTo(0) // isPlayedElsewhere defaults to 0

        cursor.close()
    }

    // ==================== Migration Object Tests ====================

    @Test
    fun `MIGRATION_11_12 object has correct version numbers`() {
        assertThat(MIGRATION_11_12.startVersion).isEqualTo(11)
        assertThat(MIGRATION_11_12.endVersion).isEqualTo(12)
    }

    @Test
    fun `MIGRATION_12_13 object has correct version numbers`() {
        assertThat(MIGRATION_12_13.startVersion).isEqualTo(12)
        assertThat(MIGRATION_12_13.endVersion).isEqualTo(13)
    }

    @Test
    fun `MIGRATION_13_14 object has correct version numbers`() {
        assertThat(MIGRATION_13_14.startVersion).isEqualTo(13)
        assertThat(MIGRATION_13_14.endVersion).isEqualTo(14)
    }

    @Test
    fun `MIGRATION_14_15 object has correct version numbers`() {
        assertThat(MIGRATION_14_15.startVersion).isEqualTo(14)
        assertThat(MIGRATION_14_15.endVersion).isEqualTo(15)
    }

    @Test
    fun `MIGRATION_15_16 object has correct version numbers`() {
        assertThat(MIGRATION_15_16.startVersion).isEqualTo(15)
        assertThat(MIGRATION_15_16.endVersion).isEqualTo(16)
    }

    @Test
    fun `MIGRATION_16_17 object has correct version numbers`() {
        assertThat(MIGRATION_16_17.startVersion).isEqualTo(16)
        assertThat(MIGRATION_16_17.endVersion).isEqualTo(17)
    }

    @Test
    fun `MIGRATION_17_18 object has correct version numbers`() {
        assertThat(MIGRATION_17_18.startVersion).isEqualTo(17)
        assertThat(MIGRATION_17_18.endVersion).isEqualTo(18)
    }

    @Test
    fun `MIGRATION_18_19 object has correct version numbers`() {
        assertThat(MIGRATION_18_19.startVersion).isEqualTo(18)
        assertThat(MIGRATION_18_19.endVersion).isEqualTo(19)
    }

    @Test
    fun `MIGRATION_19_20 object has correct version numbers`() {
        assertThat(MIGRATION_19_20.startVersion).isEqualTo(19)
        assertThat(MIGRATION_19_20.endVersion).isEqualTo(20)
    }

    @Test
    fun `MIGRATION_20_21 object has correct version numbers`() {
        assertThat(MIGRATION_20_21.startVersion).isEqualTo(20)
        assertThat(MIGRATION_20_21.endVersion).isEqualTo(21)
    }

    @Test
    fun `MIGRATION_21_22 object has correct version numbers`() {
        assertThat(MIGRATION_21_22.startVersion).isEqualTo(21)
        assertThat(MIGRATION_21_22.endVersion).isEqualTo(22)
    }

    @Test
    fun `MIGRATION_21_22 SQL creates play_session_images table`() {
        // First create the play_sessions table (required for foreign key)
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS play_sessions (
                id TEXT PRIMARY KEY NOT NULL,
                gameId TEXT NOT NULL,
                playedAt INTEGER NOT NULL,
                playerCount INTEGER,
                players TEXT,
                winner TEXT,
                notes TEXT,
                durationMinutes INTEGER,
                createdAt INTEGER NOT NULL
            )
        """)

        // Execute migration SQL
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS play_session_images (
                id TEXT NOT NULL PRIMARY KEY,
                playSessionId TEXT NOT NULL,
                imageUri TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                FOREIGN KEY (playSessionId) REFERENCES play_sessions(id) ON DELETE CASCADE
            )
        """)
        db.execSQL("CREATE INDEX IF NOT EXISTS index_play_session_images_playSessionId ON play_session_images(playSessionId)")

        // Verify table and columns exist
        val cursor = db.query("PRAGMA table_info(play_session_images)")
        val columnNames = mutableListOf<String>()
        while (cursor.moveToNext()) {
            columnNames.add(cursor.getString(1))
        }
        cursor.close()

        assertThat(columnNames).contains("id")
        assertThat(columnNames).contains("playSessionId")
        assertThat(columnNames).contains("imageUri")
        assertThat(columnNames).contains("createdAt")
    }

    @Test
    fun `MIGRATION_21_22 creates index on playSessionId`() {
        // Create play_sessions table first
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS play_sessions (
                id TEXT PRIMARY KEY NOT NULL,
                gameId TEXT NOT NULL,
                playedAt INTEGER NOT NULL,
                playerCount INTEGER,
                players TEXT,
                winner TEXT,
                notes TEXT,
                durationMinutes INTEGER,
                createdAt INTEGER NOT NULL
            )
        """)

        // Execute migration SQL
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS play_session_images (
                id TEXT NOT NULL PRIMARY KEY,
                playSessionId TEXT NOT NULL,
                imageUri TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                FOREIGN KEY (playSessionId) REFERENCES play_sessions(id) ON DELETE CASCADE
            )
        """)
        db.execSQL("CREATE INDEX IF NOT EXISTS index_play_session_images_playSessionId ON play_session_images(playSessionId)")

        // Verify index exists
        val indexCursor = db.query("PRAGMA index_list(play_session_images)")
        val indexNames = mutableListOf<String>()
        while (indexCursor.moveToNext()) {
            indexNames.add(indexCursor.getString(1))
        }
        indexCursor.close()

        assertThat(indexNames).contains("index_play_session_images_playSessionId")
    }

    @Test
    fun `play_session_images table can store and retrieve data`() {
        // Create play_sessions table first
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS play_sessions (
                id TEXT PRIMARY KEY NOT NULL,
                gameId TEXT NOT NULL,
                playedAt INTEGER NOT NULL,
                playerCount INTEGER,
                players TEXT,
                winner TEXT,
                notes TEXT,
                durationMinutes INTEGER,
                createdAt INTEGER NOT NULL
            )
        """)

        // Execute migration SQL
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS play_session_images (
                id TEXT NOT NULL PRIMARY KEY,
                playSessionId TEXT NOT NULL,
                imageUri TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                FOREIGN KEY (playSessionId) REFERENCES play_sessions(id) ON DELETE CASCADE
            )
        """)

        val now = System.currentTimeMillis()

        // Insert test play session
        db.execSQL("""
            INSERT INTO play_sessions (id, gameId, playedAt, createdAt)
            VALUES ('session-1', 'game-1', $now, $now)
        """)

        // Insert test image record
        db.execSQL("""
            INSERT INTO play_session_images (id, playSessionId, imageUri, createdAt)
            VALUES ('img-1', 'session-1', 'file:///data/app/photos/img-1.jpg', $now)
        """)

        // Verify data
        val cursor = db.query("SELECT id, playSessionId, imageUri FROM play_session_images WHERE playSessionId = 'session-1'")
        cursor.moveToFirst()

        assertThat(cursor.getString(0)).isEqualTo("img-1")
        assertThat(cursor.getString(1)).isEqualTo("session-1")
        assertThat(cursor.getString(2)).isEqualTo("file:///data/app/photos/img-1.jpg")

        cursor.close()
    }

    @Test
    fun `migration 22 to 23 keeps games and sessions with no shelf or expansions`() {
        db.execSQL("CREATE TABLE play_sessions (id TEXT PRIMARY KEY, gameId TEXT NOT NULL)")
        db.execSQL("INSERT INTO play_sessions VALUES ('old', 'g')")
        MIGRATION_22_23.migrate(db)
        db.query("SELECT id, expansionNames FROM play_sessions").use {
            assertThat(it.moveToFirst()).isTrue()
            assertThat(it.getString(0)).isEqualTo("old")
            assertThat(it.isNull(1)).isTrue()
        }
        db.query("SELECT shelfLocation FROM games").use { assertThat(it.columnCount).isEqualTo(1) }
    }
}
