package ch.sbebe.boardgames.data.report

/**
 * Report format types.
 */
enum class ReportFormat {
    PNG,  // Single image infographic
    PDF   // Multi-page detailed report
}

/**
 * Sorting options for games in reports.
 */
enum class ReportSortOrder(val displayName: String) {
    MY_RATING("My"),
    BGG_RATING("BGG"),
    ALPHABETICAL("A-Z"),
    YEAR("Year")
}

/**
 * Configuration options for generating a collection report.
 */
data class ReportOptions(
    val includeInventory: Boolean = true,
    val includeWishlist: Boolean = false,
    val includeStats: Boolean = true,
    val includePersonalStats: Boolean = false,
    val format: ReportFormat = ReportFormat.PNG,
    val sortOrder: ReportSortOrder = ReportSortOrder.MY_RATING
)

/**
 * Statistics for the report header.
 */
data class ReportStats(
    val totalGames: Int,
    val playedCount: Int,
    val playedPercentage: Int,
    val avgBggRating: Double?,
    val avgMyRating: Double?,
    val avgPlayingTime: Int?,
    val totalPlaySessions: Int
)

/**
 * Personal stats data (play sessions, most played).
 */
data class ReportPersonalStats(
    val totalPlaySessions: Int,
    val mostPlayedGames: List<MostPlayedGame>
)

data class MostPlayedGame(
    val title: String,
    val playCount: Int
)

/**
 * Game data needed for report rendering.
 */
data class ReportGameData(
    val title: String,
    val imagePath: String?, // local path preferred, falls back to URL
    val myRating: Int? = null,
    val bggRating: Double? = null,
    val playerCount: String? = null,
    val playingTime: String? = null,
    val complexity: String? = null,
    val yearPublished: Int? = null
)

/**
 * Complete data package for rendering the report.
 */
data class ReportData(
    val stats: ReportStats?,
    val personalStats: ReportPersonalStats?,
    val inventoryGames: List<ReportGameData>,
    val wishlistGames: List<ReportGameData>,
    val totalInventoryCount: Int,
    val totalWishlistCount: Int
)
