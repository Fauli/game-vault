package ch.sbebe.boardgames.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import ch.sbebe.boardgames.data.local.AppDatabase
import ch.sbebe.boardgames.data.local.BggCacheDao
import ch.sbebe.boardgames.data.local.GameDao
import ch.sbebe.boardgames.data.local.LoanDao
import ch.sbebe.boardgames.data.local.MIGRATION_11_12
import ch.sbebe.boardgames.data.local.MIGRATION_12_13
import ch.sbebe.boardgames.data.local.MIGRATION_13_14
import ch.sbebe.boardgames.data.local.MIGRATION_14_15
import ch.sbebe.boardgames.data.local.MIGRATION_15_16
import ch.sbebe.boardgames.data.local.MIGRATION_16_17
import ch.sbebe.boardgames.data.local.MIGRATION_17_18
import ch.sbebe.boardgames.data.local.MIGRATION_18_19
import ch.sbebe.boardgames.data.local.MIGRATION_19_20
import ch.sbebe.boardgames.data.local.MIGRATION_20_21
import ch.sbebe.boardgames.data.local.MIGRATION_21_22
import ch.sbebe.boardgames.data.local.MIGRATION_22_23
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.local.PlaySessionImageDao
import ch.sbebe.boardgames.data.local.ScanDao
import ch.sbebe.boardgames.data.local.TagDao
import ch.sbebe.boardgames.data.local.entity.GameEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "boardgames.db"
        )
            .addMigrations(MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23)
            .addCallback(SeedDatabaseCallback())
            .build()
    }

    private class SeedDatabaseCallback : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            val seedGames = listOf(
                GameEntity(
                    id = UUID.randomUUID().toString(),
                    title = "Carcassonne",
                    normalizedTitle = "carcassonne",
                    bggId = 822,
                    bggRating = 7.4,
                    minPlayers = 2,
                    maxPlayers = 5,
                    myRating = 8,
                    played = true
                ),
                GameEntity(
                    id = UUID.randomUUID().toString(),
                    title = "Uno",
                    normalizedTitle = "uno",
                    bggId = 2223,
                    bggRating = 5.5,
                    minPlayers = 2,
                    maxPlayers = 10,
                    myRating = 6,
                    played = true
                ),
                GameEntity(
                    id = UUID.randomUUID().toString(),
                    title = "Gloomhaven",
                    normalizedTitle = "gloomhaven",
                    bggId = 174430,
                    bggRating = 8.6,
                    minPlayers = 1,
                    maxPlayers = 4,
                    myRating = null,
                    played = false
                ),
                GameEntity(
                    id = UUID.randomUUID().toString(),
                    title = "Wingspan",
                    normalizedTitle = "wingspan",
                    bggId = 266192,
                    bggRating = 8.1,
                    minPlayers = 1,
                    maxPlayers = 5,
                    myRating = 9,
                    played = true
                )
            )

            seedGames.forEach { game ->
                db.execSQL(
                    """
                    INSERT INTO games (id, title, normalizedTitle, bggId, bggRating, minPlayers, maxPlayers,
                                       myRating, played, isWishlist, isSeenElsewhere, isExpansion,
                                       nicePhotoUri, notes, createdAt, updatedAt)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf<Any?>(
                        game.id,
                        game.title,
                        game.normalizedTitle,
                        game.bggId,
                        game.bggRating,
                        game.minPlayers,
                        game.maxPlayers,
                        game.myRating,
                        if (game.played) 1 else 0,
                        if (game.isWishlist) 1 else 0,
                        0,  // isSeenElsewhere = false
                        0,  // isExpansion = false
                        game.nicePhotoUri,
                        game.notes,
                        game.createdAt,
                        game.updatedAt
                    )
                )
            }
        }
    }

    @Provides
    @Singleton
    fun provideGameDao(database: AppDatabase): GameDao {
        return database.gameDao()
    }

    @Provides
    @Singleton
    fun provideScanDao(database: AppDatabase): ScanDao {
        return database.scanDao()
    }

    @Provides
    @Singleton
    fun providePlaySessionDao(database: AppDatabase): PlaySessionDao {
        return database.playSessionDao()
    }

    @Provides
    @Singleton
    fun providePlaySessionImageDao(database: AppDatabase): PlaySessionImageDao {
        return database.playSessionImageDao()
    }

    @Provides
    @Singleton
    fun provideBggCacheDao(database: AppDatabase): BggCacheDao {
        return database.bggCacheDao()
    }

    @Provides
    @Singleton
    fun provideTagDao(database: AppDatabase): TagDao {
        return database.tagDao()
    }

    @Provides
    @Singleton
    fun provideLoanDao(database: AppDatabase): LoanDao {
        return database.loanDao()
    }
}
