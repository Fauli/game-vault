package ch.sbebe.boardgames.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import ch.sbebe.boardgames.data.local.entity.GameEntity
import java.util.UUID

internal class SeedDatabaseCallback : RoomDatabase.Callback() {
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
