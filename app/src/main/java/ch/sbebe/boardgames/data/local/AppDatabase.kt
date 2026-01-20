package ch.sbebe.boardgames.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import ch.sbebe.boardgames.data.local.entity.BggCacheEntity
import ch.sbebe.boardgames.data.local.entity.BggSearchCacheEntity
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.data.local.entity.GameTagCrossRef
import ch.sbebe.boardgames.data.local.entity.LoanEntity
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import ch.sbebe.boardgames.data.local.entity.PlaySessionImageEntity
import ch.sbebe.boardgames.data.local.entity.ScanDetectionEntity
import ch.sbebe.boardgames.data.local.entity.ScanImageEntity
import ch.sbebe.boardgames.data.local.entity.ScanSessionEntity
import ch.sbebe.boardgames.data.local.entity.TagEntity

@Database(
    entities = [
        GameEntity::class,
        PlaySessionEntity::class,
        PlaySessionImageEntity::class,
        ScanSessionEntity::class,
        ScanImageEntity::class,
        ScanDetectionEntity::class,
        BggCacheEntity::class,
        BggSearchCacheEntity::class,
        TagEntity::class,
        GameTagCrossRef::class,
        LoanEntity::class
    ],
    version = 22,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun playSessionDao(): PlaySessionDao
    abstract fun playSessionImageDao(): PlaySessionImageDao
    abstract fun scanDao(): ScanDao
    abstract fun bggCacheDao(): BggCacheDao
    abstract fun tagDao(): TagDao
    abstract fun loanDao(): LoanDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Get or create the database instance.
         * Used by widgets and other components that can't use Hilt.
         */
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "boardgames.db"
                )
                    .addMigrations(
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                        MIGRATION_17_18,
                        MIGRATION_18_19,
                        MIGRATION_19_20,
                        MIGRATION_20_21,
                        MIGRATION_21_22
                    )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
