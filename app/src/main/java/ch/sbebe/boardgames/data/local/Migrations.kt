package ch.sbebe.boardgames.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
