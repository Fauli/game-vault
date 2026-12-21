package ch.sbebe.boardgames.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// The first 1.0 builds predate the migration chain. Check columns
// directly because the game metadata fields were added in stages.
internal class LegacyLibraryMigration(start: Int) : Migration(start, 11) {
    override fun migrate(database: SupportSQLiteDatabase) = with(database) {
        val columns = query("SELECT * FROM games LIMIT 0").use { it.columnNames.toSet() }
        for (field in listOf("minPlayers INTEGER", "maxPlayers INTEGER", "yearPublished INTEGER",
            "playingTime INTEGER", "weight REAL", "description TEXT", "lastPlayedAt INTEGER",
            "isWishlist INTEGER NOT NULL DEFAULT 0")) {
            if (field.substringBefore(' ') !in columns) execSQL("ALTER TABLE games ADD COLUMN $field")
        }
        execSQL("""CREATE TABLE IF NOT EXISTS play_sessions (
            id TEXT NOT NULL PRIMARY KEY, gameId TEXT NOT NULL, playedAt INTEGER NOT NULL,
            playerCount INTEGER, players TEXT, winner TEXT, notes TEXT, durationMinutes INTEGER,
            createdAt INTEGER NOT NULL, FOREIGN KEY (gameId) REFERENCES games(id) ON DELETE CASCADE)""")
        execSQL("CREATE INDEX IF NOT EXISTS index_play_sessions_gameId ON play_sessions(gameId)")
        execSQL("CREATE INDEX IF NOT EXISTS index_play_sessions_playedAt ON play_sessions(playedAt)")
        execSQL("""CREATE TABLE IF NOT EXISTS bgg_cache (
            bggId INTEGER NOT NULL PRIMARY KEY, name TEXT NOT NULL, yearPublished INTEGER,
            rating REAL, weight REAL, minPlayers INTEGER, maxPlayers INTEGER, playingTime INTEGER,
            thumbnailUrl TEXT, imageUrl TEXT, description TEXT, cachedAt INTEGER NOT NULL)""")
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bgg_cache_bggId ON bgg_cache(bggId)")
        execSQL("""CREATE TABLE IF NOT EXISTS bgg_search_cache (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, normalizedQuery TEXT NOT NULL,
            resultsJson TEXT NOT NULL, cachedAt INTEGER NOT NULL)""")
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_bgg_search_cache_normalizedQuery ON bgg_search_cache(normalizedQuery)")
        execSQL("""CREATE TABLE IF NOT EXISTS tags (
            id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, color INTEGER NOT NULL, createdAt INTEGER NOT NULL)""")
        execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_tags_name ON tags(name)")
        execSQL("""CREATE TABLE IF NOT EXISTS game_tag_cross_ref (
            gameId TEXT NOT NULL, tagId TEXT NOT NULL, PRIMARY KEY (gameId, tagId),
            FOREIGN KEY (gameId) REFERENCES games(id) ON DELETE CASCADE,
            FOREIGN KEY (tagId) REFERENCES tags(id) ON DELETE CASCADE)""")
        execSQL("CREATE INDEX IF NOT EXISTS index_game_tag_cross_ref_gameId ON game_tag_cross_ref(gameId)")
        execSQL("CREATE INDEX IF NOT EXISTS index_game_tag_cross_ref_tagId ON game_tag_cross_ref(tagId)")
    }
}

/**
 * Migration from version 11 to 12.
 * Adds categoriesJson and mechanicsJson columns to games and bgg_cache tables.
 */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // Add columns to games table
        database.execSQL("ALTER TABLE games ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        database.execSQL("ALTER TABLE games ADD COLUMN mechanicsJson TEXT DEFAULT NULL")

        // Add columns to bgg_cache table
        database.execSQL("ALTER TABLE bgg_cache ADD COLUMN categoriesJson TEXT DEFAULT NULL")
        database.execSQL("ALTER TABLE bgg_cache ADD COLUMN mechanicsJson TEXT DEFAULT NULL")
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE games ADD COLUMN bggImageUrl TEXT DEFAULT NULL")
    }
}

val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE games ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")
        database.execSQL("ALTER TABLE bgg_cache ADD COLUMN bestPlayerCount INTEGER DEFAULT NULL")
    }
}

val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE games ADD COLUMN isExpansion INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE games ADD COLUMN parentGameId TEXT DEFAULT NULL")
        database.execSQL("ALTER TABLE games ADD COLUMN parentBggId INTEGER DEFAULT NULL")
        database.execSQL("ALTER TABLE bgg_cache ADD COLUMN isExpansion INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE bgg_cache ADD COLUMN parentBggId INTEGER DEFAULT NULL")
    }
}

val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE games ADD COLUMN localBggImagePath TEXT DEFAULT NULL")
    }
}

val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE games ADD COLUMN isPlayedElsewhere INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * DROP TABLE can trigger CASCADE on plays/tags and SET NULL on expansion links.
 * Keep these rows inside Room's upgrade transaction and reattach them after the swap.
 * A failed check throws so SQLite rolls the whole upgrade back.
 */
private fun SupportSQLiteDatabase.installRebuiltGames() {
    fun checkPreserved(before: String, after: String) {
        query("$before EXCEPT $after LIMIT 1").use {
            check(!it.moveToFirst()) { "Library upgrade would lose data" }
        }
    }
    checkPreserved("SELECT id FROM games", "SELECT id FROM games_new")
    execSQL("""CREATE TEMP TABLE saved_parents AS
        SELECT id, parentGameId FROM games WHERE parentGameId IN (SELECT id FROM games)""")
    val children = listOf("play_sessions", "game_tag_cross_ref")
    for (table in children) execSQL("CREATE TEMP TABLE saved_$table AS SELECT * FROM $table")

    execSQL("DROP TABLE games")
    execSQL("ALTER TABLE games_new RENAME TO games")
    execSQL("""UPDATE games SET parentGameId = (SELECT parentGameId FROM saved_parents WHERE id = games.id)
        WHERE id IN (SELECT id FROM saved_parents)""")
    checkPreserved("SELECT id, parentGameId FROM saved_parents", "SELECT id, parentGameId FROM games")
    execSQL("DROP TABLE saved_parents")
    for (table in children) {
        // With foreign keys disabled the original rows are still present.
        execSQL("INSERT INTO $table SELECT * FROM saved_$table EXCEPT SELECT * FROM $table")
        checkPreserved("SELECT * FROM saved_$table", "SELECT * FROM $table")
        execSQL("DROP TABLE saved_$table")
    }
}

/**
 * Migration from version 17 to 18.
 * Adds ForeignKey constraint on parentGameId and performance indices.
 *
 * SQLite doesn't support adding FK to existing table, so we recreate the table.
 */
val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // Create new table with FK constraint and indices
        database.execSQL("""
            CREATE TABLE games_new (
                id TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                normalizedTitle TEXT NOT NULL,
                bggId INTEGER,
                bggRating REAL,
                minPlayers INTEGER,
                maxPlayers INTEGER,
                bestPlayerCount INTEGER,
                yearPublished INTEGER,
                playingTime INTEGER,
                weight REAL,
                description TEXT,
                myRating INTEGER,
                played INTEGER NOT NULL DEFAULT 0,
                lastPlayedAt INTEGER,
                isWishlist INTEGER NOT NULL DEFAULT 0,
                isPlayedElsewhere INTEGER NOT NULL DEFAULT 0,
                nicePhotoUri TEXT,
                notes TEXT,
                categoriesJson TEXT,
                mechanicsJson TEXT,
                bggImageUrl TEXT,
                localBggImagePath TEXT,
                isExpansion INTEGER NOT NULL DEFAULT 0,
                parentGameId TEXT,
                parentBggId INTEGER,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL,
                FOREIGN KEY (parentGameId) REFERENCES games(id) ON DELETE SET NULL
            )
        """.trimIndent())

        // Copy data from old table
        database.execSQL("""
            INSERT INTO games_new (
                id, title, normalizedTitle, bggId, bggRating, minPlayers, maxPlayers,
                bestPlayerCount, yearPublished, playingTime, weight, description,
                myRating, played, lastPlayedAt, isWishlist, isPlayedElsewhere,
                nicePhotoUri, notes, categoriesJson, mechanicsJson, bggImageUrl,
                localBggImagePath, isExpansion, parentGameId, parentBggId, createdAt, updatedAt
            )
            SELECT
                id, title, normalizedTitle, bggId, bggRating, minPlayers, maxPlayers,
                bestPlayerCount, yearPublished, playingTime, weight, description,
                myRating, played, lastPlayedAt, isWishlist, isPlayedElsewhere,
                nicePhotoUri, notes, categoriesJson, mechanicsJson, bggImageUrl,
                localBggImagePath, isExpansion, NULL, parentBggId, createdAt, updatedAt
            FROM games
        """.trimIndent())

        database.installRebuiltGames()

        // Create indices for performance
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_games_bggId ON games(bggId)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_normalizedTitle ON games(normalizedTitle)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_parentGameId ON games(parentGameId)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_isWishlist ON games(isWishlist)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_isPlayedElsewhere ON games(isPlayedElsewhere)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_played ON games(played)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_createdAt ON games(createdAt)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_lastPlayedAt ON games(lastPlayedAt)")
    }
}

/**
 * Migration from version 18 to 19.
 * Adds minAge column to games and bgg_cache tables.
 */
val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE games ADD COLUMN minAge INTEGER DEFAULT NULL")
        database.execSQL("ALTER TABLE bgg_cache ADD COLUMN minAge INTEGER DEFAULT NULL")
    }
}

/**
 * Migration from version 19 to 20.
 * Renames isPlayedElsewhere column to isSeenElsewhere.
 *
 * SQLite doesn't support renaming columns directly, so we recreate the table.
 */
val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // Create new table with isSeenElsewhere column
        database.execSQL("""
            CREATE TABLE games_new (
                id TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                normalizedTitle TEXT NOT NULL,
                bggId INTEGER,
                bggRating REAL,
                minPlayers INTEGER,
                maxPlayers INTEGER,
                bestPlayerCount INTEGER,
                yearPublished INTEGER,
                playingTime INTEGER,
                minAge INTEGER,
                weight REAL,
                description TEXT,
                myRating INTEGER,
                played INTEGER NOT NULL DEFAULT 0,
                lastPlayedAt INTEGER,
                isWishlist INTEGER NOT NULL DEFAULT 0,
                isSeenElsewhere INTEGER NOT NULL DEFAULT 0,
                nicePhotoUri TEXT,
                notes TEXT,
                categoriesJson TEXT,
                mechanicsJson TEXT,
                bggImageUrl TEXT,
                localBggImagePath TEXT,
                isExpansion INTEGER NOT NULL DEFAULT 0,
                parentGameId TEXT,
                parentBggId INTEGER,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL,
                FOREIGN KEY (parentGameId) REFERENCES games(id) ON DELETE SET NULL
            )
        """.trimIndent())

        // Copy data from old table, mapping isPlayedElsewhere to isSeenElsewhere
        database.execSQL("""
            INSERT INTO games_new (
                id, title, normalizedTitle, bggId, bggRating, minPlayers, maxPlayers,
                bestPlayerCount, yearPublished, playingTime, minAge, weight, description,
                myRating, played, lastPlayedAt, isWishlist, isSeenElsewhere,
                nicePhotoUri, notes, categoriesJson, mechanicsJson, bggImageUrl,
                localBggImagePath, isExpansion, parentGameId, parentBggId, createdAt, updatedAt
            )
            SELECT
                id, title, normalizedTitle, bggId, bggRating, minPlayers, maxPlayers,
                bestPlayerCount, yearPublished, playingTime, minAge, weight, description,
                myRating, played, lastPlayedAt, isWishlist, isPlayedElsewhere,
                nicePhotoUri, notes, categoriesJson, mechanicsJson, bggImageUrl,
                localBggImagePath, isExpansion, NULL, parentBggId, createdAt, updatedAt
            FROM games
        """.trimIndent())

        database.installRebuiltGames()

        // Recreate indices with new column name
        database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_games_bggId ON games(bggId)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_normalizedTitle ON games(normalizedTitle)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_parentGameId ON games(parentGameId)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_isWishlist ON games(isWishlist)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_isSeenElsewhere ON games(isSeenElsewhere)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_played ON games(played)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_createdAt ON games(createdAt)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_games_lastPlayedAt ON games(lastPlayedAt)")
    }
}

/**
 * Migration from version 20 to 21.
 * Adds loan tracking fields to games table and creates loans table for history.
 */
val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // Add loan tracking columns to games table
        database.execSQL("ALTER TABLE games ADD COLUMN lentToPersonName TEXT DEFAULT NULL")
        database.execSQL("ALTER TABLE games ADD COLUMN lentAt INTEGER DEFAULT NULL")
        database.execSQL("ALTER TABLE games ADD COLUMN borrowedFromPersonName TEXT DEFAULT NULL")
        database.execSQL("ALTER TABLE games ADD COLUMN borrowedAt INTEGER DEFAULT NULL")

        // Create loans table for history tracking
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS loans (
                id TEXT NOT NULL PRIMARY KEY,
                gameId TEXT NOT NULL,
                loanType TEXT NOT NULL,
                personName TEXT NOT NULL,
                startedAt INTEGER NOT NULL,
                returnedAt INTEGER,
                isActive INTEGER NOT NULL DEFAULT 1,
                notes TEXT,
                FOREIGN KEY (gameId) REFERENCES games(id) ON DELETE CASCADE
            )
        """.trimIndent())

        // Create indices for loans table
        database.execSQL("CREATE INDEX IF NOT EXISTS index_loans_gameId ON loans(gameId)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_loans_isActive ON loans(isActive)")
        database.execSQL("CREATE INDEX IF NOT EXISTS index_loans_personName ON loans(personName)")
    }
}

/**
 * Migration from version 21 to 22.
 * Creates play_session_images table for storing photos attached to play sessions.
 */
val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS play_session_images (
                id TEXT NOT NULL PRIMARY KEY,
                playSessionId TEXT NOT NULL,
                imageUri TEXT NOT NULL,
                createdAt INTEGER NOT NULL,
                FOREIGN KEY (playSessionId) REFERENCES play_sessions(id) ON DELETE CASCADE
            )
        """.trimIndent())

        database.execSQL("CREATE INDEX IF NOT EXISTS index_play_session_images_playSessionId ON play_session_images(playSessionId)")
    }
}

// Store expansion names as played, so the record survives a rename or removal.
val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE games ADD COLUMN shelfLocation TEXT")
        database.execSQL("ALTER TABLE play_sessions ADD COLUMN expansionNames TEXT")
    }
}
