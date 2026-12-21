package ch.sbebe.boardgames.di

import android.content.Context
import ch.sbebe.boardgames.data.local.AppDatabase
import ch.sbebe.boardgames.data.local.BggCacheDao
import ch.sbebe.boardgames.data.local.GameDao
import ch.sbebe.boardgames.data.local.LoanDao
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.local.PlaySessionImageDao
import ch.sbebe.boardgames.data.local.ScanDao
import ch.sbebe.boardgames.data.local.TagDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase = AppDatabase.getInstance(context)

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
