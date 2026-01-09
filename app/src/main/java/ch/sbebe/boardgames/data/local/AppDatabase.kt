package ch.sbebe.boardgames.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import ch.sbebe.boardgames.data.local.entity.BggCacheEntity
import ch.sbebe.boardgames.data.local.entity.BggSearchCacheEntity
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.data.local.entity.GameTagCrossRef
import ch.sbebe.boardgames.data.local.entity.PlaySessionEntity
import ch.sbebe.boardgames.data.local.entity.ScanDetectionEntity
import ch.sbebe.boardgames.data.local.entity.ScanImageEntity
import ch.sbebe.boardgames.data.local.entity.ScanSessionEntity
import ch.sbebe.boardgames.data.local.entity.TagEntity

@Database(
    entities = [
        GameEntity::class,
        PlaySessionEntity::class,
        ScanSessionEntity::class,
        ScanImageEntity::class,
        ScanDetectionEntity::class,
        BggCacheEntity::class,
        BggSearchCacheEntity::class,
        TagEntity::class,
        GameTagCrossRef::class
    ],
    version = 12,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao
    abstract fun playSessionDao(): PlaySessionDao
    abstract fun scanDao(): ScanDao
    abstract fun bggCacheDao(): BggCacheDao
    abstract fun tagDao(): TagDao
}
