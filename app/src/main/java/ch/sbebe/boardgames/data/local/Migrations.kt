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
