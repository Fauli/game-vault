package ch.sbebe.boardgames.data.report

import androidx.core.graphics.scale
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.BitmapShader
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import ch.sbebe.boardgames.R
import ch.sbebe.boardgames.data.local.GameDao
import ch.sbebe.boardgames.data.local.PlaySessionDao
import ch.sbebe.boardgames.data.local.entity.GameEntity
import ch.sbebe.boardgames.domain.model.Game
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReportRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gameDao: GameDao,
    private val playSessionDao: PlaySessionDao
) {
    companion object {
        private const val REPORT_WIDTH = 1080
        private const val HEADER_HEIGHT = 180
        private const val STATS_HEIGHT = 120
        private const val FOOTER_HEIGHT = 80
        private const val THUMBNAIL_SIZE = 160
        private const val GRID_COLUMNS = 6
        private const val GRID_PADDING = 8
        private const val MAX_GAMES_SHOWN = 48
        private const val SECTION_PADDING = 24

        // Colors
        private const val COLOR_PRIMARY = 0xFF6200EE.toInt()
        private const val COLOR_PRIMARY_DARK = 0xFF3700B3.toInt()
        private const val COLOR_ACCENT = 0xFFFFD700.toInt()
        private const val COLOR_WHITE = 0xFFFFFFFF.toInt()
        private const val COLOR_WHITE_70 = 0xB3FFFFFF.toInt()
        private const val COLOR_BACKGROUND = 0xFF1A1A2E.toInt()
        private const val COLOR_CARD = 0xFF252542.toInt()
    }

    /**
     * Generate a shareable game card image for a single game.
     */
    suspend fun generateGameShareImage(game: Game): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val bitmap = renderGameShareCard(game)
            val uri = saveShareImageToCache(bitmap, game.id)
            bitmap.recycle()
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun renderGameShareCard(game: Game): Bitmap {
        val cardWidth = 800
        val margin = 32f
        val sectionGap = 24f
        val cornerRadius = 24f

        // Use a tall canvas for long descriptions, will crop to actual content
        val maxHeight = 2400
        val bitmap = androidx.core.graphics.createBitmap(cardWidth, maxHeight)
        val canvas = Canvas(bitmap)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Background gradient
        paint.shader = LinearGradient(
            0f, 0f, cardWidth.toFloat(), maxHeight.toFloat(),
            COLOR_BACKGROUND, 0xFF0f3460.toInt(),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, cardWidth.toFloat(), maxHeight.toFloat(), paint)
        paint.shader = null

        var yOffset = sectionGap

        // Game image (320px)
        val imageSize = 320
        val imagePath = game.localBggImagePath ?: game.nicePhotoUri ?: game.bggImageUrl
        val gameBitmap = loadGameImage(imagePath, imageSize)

        val imageX = (cardWidth - imageSize) / 2f
        if (gameBitmap != null) {
            val shader = BitmapShader(gameBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = android.graphics.Matrix()
            matrix.postTranslate(imageX, yOffset)
            shader.setLocalMatrix(matrix)

            paint.shader = shader
            val imageRect = RectF(imageX, yOffset, imageX + imageSize, yOffset + imageSize)
            canvas.drawRoundRect(imageRect, 16f, 16f, paint)
            paint.shader = null

            // Subtle border
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = 0x40FFFFFF
            canvas.drawRoundRect(imageRect, 16f, 16f, paint)
            paint.style = Paint.Style.FILL

            gameBitmap.recycle()
        } else {
            paint.color = COLOR_CARD
            val imageRect = RectF(imageX, yOffset, imageX + imageSize, yOffset + imageSize)
            canvas.drawRoundRect(imageRect, 16f, 16f, paint)

            paint.color = COLOR_WHITE_70
            paint.textSize = 64f
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(
                game.title.firstOrNull()?.uppercase() ?: "?",
                cardWidth / 2f,
                yOffset + imageSize / 2f + 24f,
                paint
            )
        }
        yOffset += imageSize + sectionGap

        // Title (36sp bold) - increment BEFORE drawing to position baseline correctly
        paint.color = COLOR_WHITE
        paint.textSize = 36f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER

        val titleLines = wrapText(game.title, paint, cardWidth - margin * 2)
        for (line in titleLines.take(2)) {
            yOffset += 40f  // Move down first, then draw
            canvas.drawText(line, cardWidth / 2f, yOffset, paint)
        }

        // Year - proper gap after title
        game.yearPublished?.let { year ->
            yOffset += 28f  // Enough space below 36sp title
            paint.color = COLOR_WHITE_70
            paint.textSize = 16f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("($year)", cardWidth / 2f, yOffset, paint)
            yOffset += 8f
        }

        yOffset += sectionGap

        // Info chips row with outlined style
        val chips = mutableListOf<String>()
        game.playerCountDisplay?.let { chips.add(it) }
        game.playingTimeDisplay?.let { chips.add(it) }
        game.complexityLabel?.let { chips.add(it) }

        if (chips.isNotEmpty()) {
            drawInfoChipsOutlined(canvas, chips, cardWidth / 2f, yOffset, paint)
            yOffset += 44f
        }

        yOffset += sectionGap

        // Ratings section
        val hasRatings = game.bggRating != null || game.myRating != null
        if (hasRatings) {
            val ratingBoxWidth = 140f
            val ratingBoxHeight = 80f
            val ratingSpacing = 24f

            val ratingsCount = listOfNotNull(game.bggRating, game.myRating).size
            val totalWidth = ratingsCount * ratingBoxWidth + (ratingsCount - 1) * ratingSpacing
            var ratingX = (cardWidth - totalWidth) / 2f

            game.bggRating?.let { rating ->
                drawRatingBoxImproved(
                    canvas, ratingX, yOffset, ratingBoxWidth, ratingBoxHeight,
                    String.format(java.util.Locale.getDefault(), "%.1f", rating), "BGG Rating",
                    getRatingColor(rating), paint
                )
                ratingX += ratingBoxWidth + ratingSpacing
            }

            game.myRating?.let { rating ->
                drawRatingBoxImproved(
                    canvas, ratingX, yOffset, ratingBoxWidth, ratingBoxHeight,
                    rating.toString(), "My Rating",
                    getMyRatingColor(rating), paint
                )
            }

            yOffset += ratingBoxHeight
        }

        yOffset += sectionGap

        // Description - FULL TEXT, left-aligned, regular weight, better line height
        if (!game.description.isNullOrBlank()) {
            paint.color = 0xFFB0B0B0.toInt() // Consistent gray, not opacity-based
            paint.textSize = 16f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL) // Not italic
            paint.textAlign = Paint.Align.LEFT

            // No truncation - show full description
            val descLines = wrapText(game.description, paint, cardWidth - margin * 2)
            for (line in descLines) { // No line limit
                canvas.drawText(line, margin, yOffset, paint)
                yOffset += 24f // 1.5x line height for readability
            }
            yOffset += 16f
        }

        // Categories (smaller, muted)
        if (game.categories.isNotEmpty()) {
            paint.color = 0xFF808080.toInt()
            paint.textSize = 14f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.textAlign = Paint.Align.CENTER
            val categoriesText = game.categories.take(4).joinToString(" • ")
            canvas.drawText(categoriesText, cardWidth / 2f, yOffset, paint)
            yOffset += sectionGap
        }

        // Footer with app branding (centered)
        yOffset += 8f
        val footerY = yOffset

        val logoSize = 28
        val logoBitmap = loadHighQualityLogo(logoSize)

        // Calculate centered position for logo + text
        paint.textSize = 14f
        val brandText = "Board Game Vault"
        val textWidth = paint.measureText(brandText)
        val totalFooterWidth = logoSize + 8f + textWidth
        val footerStartX = (cardWidth - totalFooterWidth) / 2f

        if (logoBitmap != null) {
            canvas.drawBitmap(logoBitmap, footerStartX, footerY, paint)
            logoBitmap.recycle()
        }

        paint.color = COLOR_WHITE_70
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(brandText, footerStartX + logoSize + 8f, footerY + 20f, paint)

        // Crop to actual content height
        val actualHeight = (footerY + logoSize + sectionGap).toInt()
        val croppedBitmap = Bitmap.createBitmap(bitmap, 0, 0, cardWidth, actualHeight)
        bitmap.recycle()

        // Apply rounded corners to final bitmap
        val finalBitmap = androidx.core.graphics.createBitmap(cardWidth, actualHeight)
        val finalCanvas = Canvas(finalBitmap)
        val finalPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val shader = BitmapShader(croppedBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        finalPaint.shader = shader
        finalCanvas.drawRoundRect(
            RectF(0f, 0f, cardWidth.toFloat(), actualHeight.toFloat()),
            cornerRadius, cornerRadius, finalPaint
        )
        croppedBitmap.recycle()

        return finalBitmap
    }

    private fun drawInfoChipsOutlined(
        canvas: Canvas,
        chips: List<String>,
        centerX: Float,
        y: Float,
        paint: Paint
    ) {
        paint.textSize = 16f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

        val chipPadding = 16f
        val chipSpacing = 12f
        val chipHeight = 36f

        val chipWidths = chips.map { paint.measureText(it) + chipPadding * 2 }
        val totalWidth = chipWidths.sum() + (chips.size - 1) * chipSpacing

        var chipX = centerX - totalWidth / 2

        chips.forEachIndexed { index, text ->
            val chipWidth = chipWidths[index]
            val chipRect = RectF(chipX, y, chipX + chipWidth, y + chipHeight)

            // Outlined style - transparent fill with border
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f
            paint.color = 0xFF4A4A6A.toInt()
            canvas.drawRoundRect(chipRect, chipHeight / 2, chipHeight / 2, paint)

            // Text
            paint.style = Paint.Style.FILL
            paint.color = COLOR_WHITE
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(text, chipX + chipWidth / 2, y + chipHeight / 2 + 6f, paint)

            chipX += chipWidth + chipSpacing
        }
    }

    private fun drawRatingBoxImproved(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        value: String,
        label: String,
        color: Int,
        paint: Paint
    ) {
        // Background
        paint.color = COLOR_CARD
        paint.style = Paint.Style.FILL
        val rect = RectF(x, y, x + width, y + height)
        canvas.drawRoundRect(rect, 12f, 12f, paint)

        // Accent bar at top - thicker (10px) with rounded ends
        paint.color = color
        val accentRect = RectF(x + 8f, y, x + width - 8f, y + 10f)
        canvas.drawRoundRect(accentRect, 5f, 5f, paint)

        // Value
        paint.color = COLOR_WHITE
        paint.textSize = 34f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(value, x + width / 2, y + height / 2 + 10f, paint)

        // Label
        paint.color = COLOR_WHITE_70
        paint.textSize = 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(label, x + width / 2, y + height - 10f, paint)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var currentLine = ""

        for (word in words) {
            val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (paint.measureText(testLine) <= maxWidth) {
                currentLine = testLine
            } else {
                if (currentLine.isNotEmpty()) lines.add(currentLine)
                currentLine = word
            }
        }
        if (currentLine.isNotEmpty()) lines.add(currentLine)

        return lines
    }

    private fun drawInfoChips(
        canvas: Canvas,
        chips: List<String>,
        centerX: Float,
        y: Float,
        paint: Paint
    ) {
        paint.textSize = 18f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

        val chipPadding = 16f
        val chipSpacing = 12f
        val chipHeight = 36f

        // Calculate total width
        val chipWidths = chips.map { paint.measureText(it) + chipPadding * 2 }
        val totalWidth = chipWidths.sum() + (chips.size - 1) * chipSpacing

        var chipX = centerX - totalWidth / 2

        chips.forEachIndexed { index, text ->
            val chipWidth = chipWidths[index]

            // Chip background
            paint.color = COLOR_CARD
            val chipRect = RectF(chipX, y, chipX + chipWidth, y + chipHeight)
            canvas.drawRoundRect(chipRect, chipHeight / 2, chipHeight / 2, paint)

            // Chip text
            paint.color = COLOR_WHITE
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(text, chipX + chipWidth / 2, y + chipHeight / 2 + 6f, paint)

            chipX += chipWidth + chipSpacing
        }
    }

    private fun drawRatingBox(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        value: String,
        label: String,
        color: Int,
        paint: Paint
    ) {
        // Background
        paint.color = COLOR_CARD
        val rect = RectF(x, y, x + width, y + height)
        canvas.drawRoundRect(rect, 12f, 12f, paint)

        // Accent bar at top
        paint.color = color
        canvas.drawRoundRect(
            RectF(x, y, x + width, y + 6f),
            3f, 3f, paint
        )

        // Value
        paint.color = COLOR_WHITE
        paint.textSize = 32f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(value, x + width / 2, y + height / 2 + 8f, paint)

        // Label
        paint.color = COLOR_WHITE_70
        paint.textSize = 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(label, x + width / 2, y + height - 10f, paint)
    }

    private fun getRatingColor(rating: Double): Int {
        return when {
            rating >= 8.0 -> 0xFF4CAF50.toInt() // Green
            rating >= 7.0 -> 0xFF8BC34A.toInt() // Light green
            rating >= 6.0 -> 0xFFFFC107.toInt() // Amber
            rating >= 5.0 -> 0xFFFF9800.toInt() // Orange
            else -> 0xFFF44336.toInt() // Red
        }
    }

    private fun getMyRatingColor(rating: Int): Int {
        return when {
            rating >= 9 -> 0xFF4CAF50.toInt() // Green
            rating >= 7 -> 0xFF8BC34A.toInt() // Light green
            rating >= 5 -> 0xFFFFC107.toInt() // Amber
            rating >= 3 -> 0xFFFF9800.toInt() // Orange
            else -> 0xFFF44336.toInt() // Red
        }
    }

    private fun saveShareImageToCache(bitmap: Bitmap, gameId: String): Uri {
        val shareDir = File(context.cacheDir, "share")
        if (shareDir.exists()) {
            // Clean old share images
            shareDir.listFiles()?.forEach { it.delete() }
        } else {
            shareDir.mkdirs()
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(shareDir, "game_${gameId}_$timestamp.png")
        file.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    /**
     * Generate a report and return a shareable Uri.
     */
    suspend fun generateReport(options: ReportOptions): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            // 1. Gather data
            val data = gatherReportData(options)

            // 2. Generate based on format
            val uri = when (options.format) {
                ReportFormat.PNG -> {
                    val bitmap = renderReportBitmap(data, options)
                    val resultUri = saveBitmapToCache(bitmap)
                    bitmap.recycle()
                    resultUri
                }
                ReportFormat.PDF -> {
                    generatePdfReport(data, options)
                }
            }

            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun gatherReportData(options: ReportOptions): ReportData {
        // For PNG reports, exclude expansions to save space
        val excludeExpansions = options.format == ReportFormat.PNG

        val inventoryGames = if (options.includeInventory) {
            val games = gameDao.getInventoryGames().first()
            if (excludeExpansions) games.filter { !it.isExpansion } else games
        } else emptyList()

        val wishlistGames = if (options.includeWishlist) {
            val games = gameDao.getWishlistGames().first()
            if (excludeExpansions) games.filter { !it.isExpansion } else games
        } else emptyList()

        val stats = if (options.includeStats) {
            val totalCount = gameDao.getTotalGameCount().first()
            val playedCount = gameDao.getPlayedGameCount().first()
            val avgBgg = gameDao.getAverageBggRating().first()
            val avgMy = gameDao.getAverageMyRating().first()
            val avgTime = gameDao.getAveragePlayingTime().first()
            val playCount = playSessionDao.getTotalPlaySessionCount().first()

            ReportStats(
                totalGames = totalCount,
                playedCount = playedCount,
                playedPercentage = if (totalCount > 0) (playedCount * 100 / totalCount) else 0,
                avgBggRating = avgBgg,
                avgMyRating = avgMy,
                avgPlayingTime = avgTime?.toInt(),
                totalPlaySessions = playCount
            )
        } else null

        // Gather personal stats if requested
        val personalStats = if (options.includePersonalStats) {
            val totalSessions = playSessionDao.getTotalPlaySessionCount().first()
            val mostPlayedIds = playSessionDao.getMostPlayedGameIds(5).first()

            // Get game titles for most played
            val mostPlayedGames = mostPlayedIds.mapNotNull { gamePlayCount ->
                gameDao.getGameById(gamePlayCount.gameId)?.let { game ->
                    MostPlayedGame(
                        title = game.title,
                        playCount = gamePlayCount.playCount
                    )
                }
            }

            ReportPersonalStats(
                totalPlaySessions = totalSessions,
                mostPlayedGames = mostPlayedGames
            )
        } else null

        // Apply selected sort order
        val comparator = when (options.sortOrder) {
            ReportSortOrder.MY_RATING -> compareByDescending<GameEntity> { it.myRating ?: 0 }
                .thenByDescending { it.bggRating ?: 0.0 }
            ReportSortOrder.BGG_RATING -> compareByDescending<GameEntity> { it.bggRating ?: 0.0 }
                .thenByDescending { it.myRating ?: 0 }
            ReportSortOrder.ALPHABETICAL -> compareBy<GameEntity> { it.title.lowercase() }
            ReportSortOrder.YEAR -> compareByDescending<GameEntity> { it.yearPublished ?: 0 }
                .thenBy { it.title.lowercase() }
        }

        // For PNG, limit to MAX_GAMES_SHOWN; for PDF, show all games
        val maxGames = if (options.format == ReportFormat.PDF) Int.MAX_VALUE else MAX_GAMES_SHOWN

        val sortedInventory = inventoryGames.sortedWith(comparator)
        val inventoryReportGames = sortedInventory.take(maxGames).map { it.toReportGameData() }

        val sortedWishlist = wishlistGames.sortedWith(comparator)
        val wishlistReportGames = sortedWishlist.take(maxGames).map { it.toReportGameData() }

        return ReportData(
            stats = stats,
            personalStats = personalStats,
            inventoryGames = inventoryReportGames,
            wishlistGames = wishlistReportGames,
            totalInventoryCount = inventoryGames.size,
            totalWishlistCount = wishlistGames.size
        )
    }

    private suspend fun renderReportBitmap(data: ReportData, options: ReportOptions): Bitmap {
        // Calculate height based on content
        var height = HEADER_HEIGHT + FOOTER_HEIGHT + SECTION_PADDING * 2

        if (data.stats != null) {
            height += STATS_HEIGHT + SECTION_PADDING
        }

        // Personal stats section height (45 for title with underline)
        if (data.personalStats != null) {
            height += 45 + (data.personalStats.mostPlayedGames.size * 24) + SECTION_PADDING + 30
        }

        val inventoryRows = if (options.includeInventory && data.inventoryGames.isNotEmpty()) {
            (data.inventoryGames.size + GRID_COLUMNS - 1) / GRID_COLUMNS
        } else 0
        val wishlistRows = if (options.includeWishlist && data.wishlistGames.isNotEmpty()) {
            (data.wishlistGames.size + GRID_COLUMNS - 1) / GRID_COLUMNS
        } else 0

        if (inventoryRows > 0) {
            height += 45 + inventoryRows * (THUMBNAIL_SIZE + GRID_PADDING) + SECTION_PADDING
            if (data.totalInventoryCount > MAX_GAMES_SHOWN) {
                height += 30 // "...and X more" text
            }
        }
        if (wishlistRows > 0) {
            height += 45 + wishlistRows * (THUMBNAIL_SIZE + GRID_PADDING) + SECTION_PADDING
            if (data.totalWishlistCount > MAX_GAMES_SHOWN) {
                height += 30
            }
        }

        val bitmap = androidx.core.graphics.createBitmap(REPORT_WIDTH, height)
        val canvas = Canvas(bitmap)

        // Draw background
        canvas.drawColor(COLOR_BACKGROUND)

        var yOffset = 0f

        // Draw header
        drawHeader(canvas)
        yOffset += HEADER_HEIGHT + SECTION_PADDING

        // Draw stats section
        if (data.stats != null) {
            drawStatsSection(canvas, data.stats, yOffset)
            yOffset += STATS_HEIGHT + SECTION_PADDING
        }

        // Draw personal stats section
        if (data.personalStats != null) {
            yOffset = drawPersonalStatsSection(canvas, data.personalStats, yOffset)
        }

        // Draw inventory games grid
        if (options.includeInventory && data.inventoryGames.isNotEmpty()) {
            yOffset = drawGamesSection(
                canvas,
                "My Collection",
                data.inventoryGames,
                data.totalInventoryCount,
                yOffset
            )
        }

        // Draw wishlist games grid
        if (options.includeWishlist && data.wishlistGames.isNotEmpty()) {
            yOffset = drawGamesSection(
                canvas,
                "Wishlist",
                data.wishlistGames,
                data.totalWishlistCount,
                yOffset
            )
        }

        // Draw footer
        drawFooter(canvas, height.toFloat())

        return bitmap
    }

    private fun drawHeader(canvas: Canvas) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Gradient background
        paint.shader = LinearGradient(
            0f, 0f, REPORT_WIDTH.toFloat(), HEADER_HEIGHT.toFloat(),
            COLOR_PRIMARY, COLOR_PRIMARY_DARK,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, REPORT_WIDTH.toFloat(), HEADER_HEIGHT.toFloat(), paint)
        paint.shader = null

        // Load and draw logo
        val logoSize = 80
        val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.top_left_logo)
        if (logoBitmap != null) {
            val scaledLogo = logoBitmap.scale(logoSize, logoSize)
            val logoX = (REPORT_WIDTH - logoSize) / 2f
            val logoY = 20f
            canvas.drawBitmap(scaledLogo, logoX, logoY, paint)
            if (scaledLogo != logoBitmap) logoBitmap.recycle()
            scaledLogo.recycle()
        }

        // App title (below logo)
        paint.color = COLOR_WHITE
        paint.textSize = 36f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("BOARD GAME VAULT", REPORT_WIDTH / 2f, 130f, paint)

        // Subtitle
        paint.textSize = 18f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = COLOR_WHITE_70
        canvas.drawText("My Collection Report", REPORT_WIDTH / 2f, 158f, paint)
    }

    private fun drawStatsSection(canvas: Canvas, stats: ReportStats, yOffset: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Draw stat boxes
        val boxWidth = (REPORT_WIDTH - SECTION_PADDING * 4) / 3f
        val boxHeight = STATS_HEIGHT - 20f

        val statItems = listOf(
            Pair("${stats.totalGames}", "Games"),
            Pair("${stats.playedPercentage}%", "Played"),
            Pair(stats.avgBggRating?.let { String.format(java.util.Locale.getDefault(), "%.1f", it) } ?: "-", "Avg Rating")
        )

        statItems.forEachIndexed { index, pair ->
            val x = SECTION_PADDING + index * (boxWidth + SECTION_PADDING / 2)
            drawStatBox(canvas, x, yOffset, boxWidth, boxHeight, pair.first, pair.second, paint)
        }
    }

    private fun drawStatBox(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        value: String,
        label: String,
        paint: Paint
    ) {
        // Background with subtle shadow
        paint.color = COLOR_CARD
        paint.setShadowLayer(8f, 0f, 4f, 0x40000000)
        val rect = RectF(x, y, x + width, y + height)
        canvas.drawRoundRect(rect, 16f, 16f, paint)
        paint.clearShadowLayer()

        // Value
        paint.color = COLOR_WHITE
        paint.textSize = 36f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(value, x + width / 2, y + height / 2 + 5f, paint)

        // Label
        paint.color = COLOR_WHITE_70
        paint.textSize = 14f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(label, x + width / 2, y + height - 15f, paint)
    }

    private fun drawPersonalStatsSection(
        canvas: Canvas,
        personalStats: ReportPersonalStats,
        yOffset: Float
    ): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var currentY = yOffset

        // Section title with accent underline
        paint.color = COLOR_WHITE
        paint.textSize = 24f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("Personal Stats", SECTION_PADDING.toFloat(), currentY + 28f, paint)
        // Accent underline
        val titleWidth = paint.measureText("Personal Stats")
        paint.color = COLOR_ACCENT
        canvas.drawRoundRect(
            RectF(SECTION_PADDING.toFloat(), currentY + 34f, SECTION_PADDING + titleWidth, currentY + 38f),
            2f, 2f, paint
        )
        currentY += 45f

        // Total play sessions
        paint.textSize = 16f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = COLOR_WHITE_70
        canvas.drawText("Total Play Sessions: ${personalStats.totalPlaySessions}", SECTION_PADDING.toFloat(), currentY, paint)
        currentY += 30f

        // Most played games
        if (personalStats.mostPlayedGames.isNotEmpty()) {
            paint.color = COLOR_WHITE
            paint.textSize = 18f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Most Played", SECTION_PADDING.toFloat(), currentY, paint)
            currentY += 24f

            paint.textSize = 14f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            personalStats.mostPlayedGames.forEachIndexed { index, game ->
                paint.color = COLOR_WHITE_70
                val playWord = if (game.playCount == 1) "play" else "plays"
                val text = "${index + 1}. ${game.title} (${game.playCount} $playWord)"
                canvas.drawText(text, SECTION_PADDING.toFloat() + 8f, currentY, paint)
                currentY += 24f
            }
        }

        return currentY + SECTION_PADDING
    }

    private suspend fun drawGamesSection(
        canvas: Canvas,
        title: String,
        games: List<ReportGameData>,
        totalCount: Int,
        yOffset: Float
    ): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        var currentY = yOffset

        // Section title with accent underline
        paint.color = COLOR_WHITE
        paint.textSize = 24f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(title, SECTION_PADDING.toFloat(), currentY + 28f, paint)
        // Accent underline
        val titleWidth = paint.measureText(title)
        paint.color = COLOR_ACCENT
        canvas.drawRoundRect(
            RectF(SECTION_PADDING.toFloat(), currentY + 34f, SECTION_PADDING + titleWidth, currentY + 38f),
            2f, 2f, paint
        )
        currentY += 45f

        // Draw game thumbnails grid
        val thumbSize = THUMBNAIL_SIZE
        val startX = (REPORT_WIDTH - (GRID_COLUMNS * thumbSize + (GRID_COLUMNS - 1) * GRID_PADDING)) / 2f

        games.forEachIndexed { index, game ->
            val col = index % GRID_COLUMNS
            val row = index / GRID_COLUMNS
            val x = startX + col * (thumbSize + GRID_PADDING)
            val y = currentY + row * (thumbSize + GRID_PADDING)

            drawGameThumbnail(canvas, game, x, y, thumbSize.toFloat(), paint)
        }

        val rows = (games.size + GRID_COLUMNS - 1) / GRID_COLUMNS
        currentY += rows * (thumbSize + GRID_PADDING)

        // "...and X more" text
        if (totalCount > MAX_GAMES_SHOWN) {
            paint.color = COLOR_WHITE_70
            paint.textSize = 16f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                "...and ${totalCount - MAX_GAMES_SHOWN} more games",
                REPORT_WIDTH / 2f,
                currentY + 20f,
                paint
            )
            currentY += 30f
        }

        return currentY + SECTION_PADDING
    }

    private suspend fun drawGameThumbnail(
        canvas: Canvas,
        game: ReportGameData,
        x: Float,
        y: Float,
        size: Float,
        paint: Paint
    ) {
        val cornerRadius = 12f

        // Try to load image
        val bitmap = loadGameImage(game.imagePath, size.toInt())

        if (bitmap != null) {
            // Draw image with rounded corners using BitmapShader
            val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = android.graphics.Matrix()
            matrix.postTranslate(x, y)
            shader.setLocalMatrix(matrix)

            paint.shader = shader
            val rect = RectF(x, y, x + size, y + size)
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)
            paint.shader = null

            bitmap.recycle()
        } else {
            // Draw placeholder with rounded corners
            paint.color = COLOR_CARD
            val rect = RectF(x, y, x + size, y + size)
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, paint)

            // Draw first letter of title
            paint.color = COLOR_WHITE_70
            paint.textSize = 32f
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText(
                game.title.firstOrNull()?.uppercase() ?: "?",
                x + size / 2,
                y + size / 2 + 12f,
                paint
            )
        }
    }

    /**
     * Load logo with high-quality downsampling for crisp results in PDF.
     * Uses inSampleSize to efficiently reduce large source images.
     */
    private fun loadHighQualityLogo(targetSize: Int): Bitmap? {
        return try {
            // First, decode bounds only to calculate inSampleSize
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.top_left_logo, options)

            // Calculate inSampleSize (power of 2 for efficient decoding)
            val sourceSize = maxOf(options.outWidth, options.outHeight)
            var inSampleSize = 1
            while (sourceSize / inSampleSize > targetSize * 2) {
                inSampleSize *= 2
            }

            // Decode with inSampleSize for efficient memory use
            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val sampledBitmap = BitmapFactory.decodeResource(
                context.resources,
                R.drawable.top_left_logo,
                decodeOptions
            ) ?: return null

            // Final scale to exact target size with high quality
            val finalBitmap = sampledBitmap.scale(targetSize, targetSize)
            if (finalBitmap != sampledBitmap) {
                sampledBitmap.recycle()
            }
            finalBitmap
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun loadGameImage(imagePath: String?, targetSize: Int): Bitmap? {
        if (imagePath.isNullOrBlank()) return null

        return withContext(Dispatchers.IO) {
            try {
                val bitmap = when {
                    imagePath.startsWith("/") || imagePath.startsWith("file://") -> {
                        val path = imagePath.removePrefix("file://")
                        BitmapFactory.decodeFile(path)
                    }
                    imagePath.startsWith("http") -> {
                        BitmapFactory.decodeStream(URL(imagePath).openStream())
                    }
                    else -> null
                }
                bitmap?.let { scaleBitmap(it, targetSize) }
            } catch (e: Exception) {
                null
            }
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, targetSize: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        // Calculate scaling to fill the target size (crop if needed)
        val scale = maxOf(targetSize.toFloat() / width, targetSize.toFloat() / height)
        val scaledWidth = (width * scale).toInt()
        val scaledHeight = (height * scale).toInt()

        val scaled = bitmap.scale(scaledWidth, scaledHeight)
        bitmap.recycle()

        // Crop to exact target size
        val x = (scaledWidth - targetSize) / 2
        val y = (scaledHeight - targetSize) / 2
        val cropped = Bitmap.createBitmap(
            scaled,
            maxOf(0, x),
            maxOf(0, y),
            minOf(targetSize, scaledWidth),
            minOf(targetSize, scaledHeight)
        )
        if (cropped != scaled) scaled.recycle()

        return cropped
    }

    private fun drawFooter(canvas: Canvas, totalHeight: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val footerY = totalHeight - FOOTER_HEIGHT

        // Separator line
        paint.color = COLOR_CARD
        canvas.drawRect(SECTION_PADDING.toFloat(), footerY, REPORT_WIDTH - SECTION_PADDING.toFloat(), footerY + 2f, paint)

        // Branding text
        paint.color = COLOR_WHITE_70
        paint.textSize = 16f
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Generated with Board Game Vault", REPORT_WIDTH / 2f, footerY + 35f, paint)

        // Date
        paint.textSize = 14f
        val dateFormat = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        canvas.drawText(dateFormat.format(Date()), REPORT_WIDTH / 2f, footerY + 58f, paint)
    }

    private fun saveBitmapToCache(bitmap: Bitmap): Uri {
        // Clean up old reports
        val reportsDir = File(context.cacheDir, "reports")
        if (reportsDir.exists()) {
            reportsDir.listFiles()?.forEach { it.delete() }
        } else {
            reportsDir.mkdirs()
        }

        // Save new report
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(reportsDir, "collection_report_$timestamp.png")
        file.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        // Return FileProvider Uri
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    // ==================== PDF Generation ====================

    private suspend fun generatePdfReport(data: ReportData, options: ReportOptions): Uri {
        val document = PdfDocument()
        val pageWidth = 595  // A4 width in points (72 dpi)
        val pageHeight = 842 // A4 height in points

        var pageNumber = 1

        // Page 1: Cover page with stats and top games grid
        val coverPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        val coverPage = document.startPage(coverPageInfo)
        drawPdfCoverPage(coverPage.canvas, data, pageWidth, pageHeight)
        document.finishPage(coverPage)
        pageNumber++

        // Subsequent pages: Game details with separate sections (2 columns, 10 games per column = 20 per page)
        // Create tagged game list to track which section each game belongs to
        data class TaggedGame(val game: ReportGameData, val section: String)

        val taggedGames = mutableListOf<TaggedGame>()
        if (options.includeInventory && data.inventoryGames.isNotEmpty()) {
            taggedGames.addAll(data.inventoryGames.map { TaggedGame(it, "My Collection") })
        }
        if (options.includeWishlist && data.wishlistGames.isNotEmpty()) {
            taggedGames.addAll(data.wishlistGames.map { TaggedGame(it, "Wishlist") })
        }

        val gamesPerPage = 18  // Slightly fewer to accommodate section headers
        val gameChunks = taggedGames.chunked(gamesPerPage)

        for (chunk in gameChunks) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = document.startPage(pageInfo)
            drawPdfGameDetailsPage(page.canvas, chunk, pageNumber, gameChunks.size + 1, pageWidth, pageHeight)
            document.finishPage(page)
            pageNumber++
        }

        // Save PDF
        val reportsDir = File(context.cacheDir, "reports")
        if (reportsDir.exists()) {
            reportsDir.listFiles()?.forEach { it.delete() }
        } else {
            reportsDir.mkdirs()
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(reportsDir, "collection_report_$timestamp.pdf")
        file.outputStream().use { out ->
            document.writeTo(out)
        }
        document.close()

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun drawPdfCoverPage(canvas: Canvas, data: ReportData, pageWidth: Int, pageHeight: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val margin = 40f

        // White background
        canvas.drawColor(Color.WHITE)

        // Header with gradient
        paint.shader = LinearGradient(
            0f, 0f, pageWidth.toFloat(), 120f,
            COLOR_PRIMARY, COLOR_PRIMARY_DARK,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 120f, paint)
        paint.shader = null

        // Logo - use high quality downsampling for PDF
        val logoSize = 70
        val logoBitmap = loadHighQualityLogo(logoSize)
        if (logoBitmap != null) {
            paint.isFilterBitmap = true
            canvas.drawBitmap(logoBitmap, margin, 25f, paint)
            paint.isFilterBitmap = false
            logoBitmap.recycle()
        }

        // Title - vertically centered with logo
        paint.color = COLOR_WHITE
        paint.textSize = 26f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("BOARD GAME VAULT", margin + logoSize + 15, 65f, paint)

        paint.textSize = 13f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("Collection Report", margin + logoSize + 15, 85f, paint)

        var yOffset = 150f

        // Stats section (detailed)
        if (data.stats != null) {
            paint.color = Color.BLACK
            paint.textSize = 18f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Collection Overview", margin, yOffset, paint)
            yOffset += 30f

            paint.textSize = 12f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

            val stats = listOf(
                "Total Games: ${data.stats.totalGames}",
                "Played: ${data.stats.playedCount} (${data.stats.playedPercentage}%)",
                "Average BGG Rating: ${data.stats.avgBggRating?.let { String.format(java.util.Locale.getDefault(), "%.1f", it) } ?: "N/A"}",
                "Average My Rating: ${data.stats.avgMyRating?.let { String.format(java.util.Locale.getDefault(), "%.1f", it) } ?: "N/A"}",
                "Total Play Sessions: ${data.stats.totalPlaySessions}"
            )

            for (stat in stats) {
                canvas.drawText(stat, margin, yOffset, paint)
                yOffset += 18f
            }
            yOffset += 20f
        } else {
            // Simple summary when stats are disabled
            paint.color = Color.BLACK
            paint.textSize = 14f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            val totalGames = data.inventoryGames.size + data.wishlistGames.size
            canvas.drawText("$totalGames games in this report", margin, yOffset, paint)
            yOffset += 30f
        }

        // Personal stats section
        if (data.personalStats != null) {
            paint.color = Color.BLACK
            paint.textSize = 18f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Personal Stats", margin, yOffset, paint)
            yOffset += 25f

            paint.textSize = 12f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText("Total Play Sessions: ${data.personalStats.totalPlaySessions}", margin, yOffset, paint)
            yOffset += 20f

            if (data.personalStats.mostPlayedGames.isNotEmpty()) {
                paint.textSize = 14f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                canvas.drawText("Most Played Games:", margin, yOffset, paint)
                yOffset += 18f

                paint.textSize = 11f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                for ((index, game) in data.personalStats.mostPlayedGames.withIndex()) {
                    val playWord = if (game.playCount == 1) "play" else "plays"
                    canvas.drawText("${index + 1}. ${game.title} (${game.playCount} $playWord)", margin + 10f, yOffset, paint)
                    yOffset += 16f
                }
            }
            yOffset += 15f
        }

        // My Collection section
        if (data.inventoryGames.isNotEmpty()) {
            paint.color = Color.BLACK
            paint.textSize = 18f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("My Collection", margin, yOffset, paint)
            yOffset += 25f

            paint.textSize = 11f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

            // Show up to 15 inventory games on cover
            val topInventory = data.inventoryGames.take(15)
            for ((index, game) in topInventory.withIndex()) {
                val ratingText = buildString {
                    append("${index + 1}. ${game.title}")
                    game.myRating?.let { append(" - My: $it") }
                    game.bggRating?.let { append(" | BGG: ${String.format(java.util.Locale.getDefault(), "%.1f", it)}") }
                }
                canvas.drawText(ratingText, margin, yOffset, paint)
                yOffset += 16f
            }

            // Show "and X more" if there are more inventory games
            if (data.totalInventoryCount > topInventory.size) {
                yOffset += 4f
                paint.color = Color.GRAY
                canvas.drawText("...and ${data.totalInventoryCount - topInventory.size} more in collection", margin, yOffset, paint)
                yOffset += 16f
            }
            yOffset += 15f
        }

        // Wishlist section
        if (data.wishlistGames.isNotEmpty()) {
            paint.color = Color.BLACK
            paint.textSize = 18f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("Wishlist", margin, yOffset, paint)
            yOffset += 25f

            paint.textSize = 11f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

            // Show up to 10 wishlist games on cover (less than collection since it's secondary)
            val topWishlist = data.wishlistGames.take(10)
            for ((index, game) in topWishlist.withIndex()) {
                val ratingText = buildString {
                    append("${index + 1}. ${game.title}")
                    game.bggRating?.let { append(" - BGG: ${String.format(java.util.Locale.getDefault(), "%.1f", it)}") }
                }
                canvas.drawText(ratingText, margin, yOffset, paint)
                yOffset += 16f
            }

            // Show "and X more" if there are more wishlist games
            if (data.totalWishlistCount > topWishlist.size) {
                yOffset += 4f
                paint.color = Color.GRAY
                canvas.drawText("...and ${data.totalWishlistCount - topWishlist.size} more on wishlist", margin, yOffset, paint)
            }
        }

        // Footer
        paint.color = Color.GRAY
        paint.textSize = 10f
        paint.textAlign = Paint.Align.CENTER
        val dateFormat = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        canvas.drawText(
            "Generated with Board Game Vault - ${dateFormat.format(Date())}",
            pageWidth / 2f,
            pageHeight - 30f,
            paint
        )
    }

    private suspend fun <T> drawPdfGameDetailsPage(
        canvas: Canvas,
        taggedGames: List<T>,
        pageNumber: Int,
        totalPages: Int,
        pageWidth: Int,
        pageHeight: Int
    ) where T : Any {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val margin = 20f
        val columnWidth = (pageWidth - margin * 3) / 2  // 2 columns with gap
        val imageSize = 50
        val gameHeight = 78f  // Tighter spacing
        val sectionHeaderHeight = 22f

        // White background
        canvas.drawColor(Color.WHITE)

        // Header
        paint.color = COLOR_PRIMARY
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("Game Details", margin, 25f, paint)

        paint.color = Color.GRAY
        paint.textSize = 9f
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Page $pageNumber of $totalPages", pageWidth - margin, 25f, paint)

        // Separator line
        paint.color = Color.LTGRAY
        canvas.drawRect(margin, 32f, pageWidth - margin, 33f, paint)

        // Extract game and section info using reflection-free approach
        // Since we're using local data class, we access properties dynamically
        val games = taggedGames.map { tagged ->
            val game = tagged.javaClass.getDeclaredField("game").apply { isAccessible = true }.get(tagged) as ReportGameData
            val section = tagged.javaClass.getDeclaredField("section").apply { isAccessible = true }.get(tagged) as String
            game to section
        }

        var startY = 45f
        var currentSection: String? = null

        // Balance columns: distribute games evenly between left and right
        val leftColumnCount = (games.size + 1) / 2  // Ceiling division for slightly more on left

        // Calculate left and right column games with their indices
        val leftGames = games.take(leftColumnCount)
        val rightGames = games.drop(leftColumnCount)

        // Track section headers per column
        var leftY = startY
        var rightY = startY
        var leftCurrentSection: String? = null
        var rightCurrentSection: String? = null

        // Draw left column
        for ((game, section) in leftGames) {
            val columnX = margin

            // Draw section header if section changes
            if (section != leftCurrentSection) {
                paint.color = COLOR_PRIMARY
                paint.textSize = 12f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textAlign = Paint.Align.LEFT
                canvas.drawText(section, columnX, leftY + 12f, paint)

                // Accent underline
                val textWidth = paint.measureText(section)
                paint.color = COLOR_ACCENT
                canvas.drawRect(columnX, leftY + 16f, columnX + textWidth, leftY + 18f, paint)

                leftY += sectionHeaderHeight
                leftCurrentSection = section
            }

            drawGameEntry(canvas, game, columnX, leftY, imageSize, columnWidth, paint)
            leftY += gameHeight
        }

        // Draw right column
        for ((game, section) in rightGames) {
            val columnX = margin + columnWidth + margin

            // Draw section header if section changes
            if (section != rightCurrentSection) {
                paint.color = COLOR_PRIMARY
                paint.textSize = 12f
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textAlign = Paint.Align.LEFT
                canvas.drawText(section, columnX, rightY + 12f, paint)

                // Accent underline
                val textWidth = paint.measureText(section)
                paint.color = COLOR_ACCENT
                canvas.drawRect(columnX, rightY + 16f, columnX + textWidth, rightY + 18f, paint)

                rightY += sectionHeaderHeight
                rightCurrentSection = section
            }

            drawGameEntry(canvas, game, columnX, rightY, imageSize, columnWidth, paint)
            rightY += gameHeight
        }

        // Footer
        paint.color = Color.GRAY
        paint.textSize = 8f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            "Board Game Vault",
            pageWidth / 2f,
            pageHeight - 15f,
            paint
        )
    }

    private suspend fun drawGameEntry(
        canvas: Canvas,
        game: ReportGameData,
        columnX: Float,
        yOffset: Float,
        imageSize: Int,
        columnWidth: Float,
        paint: Paint
    ) {
        // Game image
        val bitmap = loadGameImage(game.imagePath, imageSize)
        if (bitmap != null) {
            canvas.drawBitmap(bitmap, columnX, yOffset, paint)
            bitmap.recycle()
        } else {
            // Placeholder
            paint.color = Color.LTGRAY
            canvas.drawRect(columnX, yOffset, columnX + imageSize, yOffset + imageSize, paint)
            paint.color = Color.GRAY
            paint.textSize = 16f
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                game.title.firstOrNull()?.uppercase() ?: "?",
                columnX + imageSize / 2,
                yOffset + imageSize / 2 + 5,
                paint
            )
        }

        // Game info
        val textX = columnX + imageSize + 6
        val maxTextWidth = columnWidth - imageSize - 10
        paint.textAlign = Paint.Align.LEFT

        // Title (truncate if too long)
        paint.color = Color.BLACK
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val title = truncateText(game.title, paint, maxTextWidth)
        canvas.drawText(title, textX, yOffset + 11f, paint)

        paint.textSize = 8f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        var infoY = yOffset + 22f

        // Year
        game.yearPublished?.let {
            paint.color = Color.GRAY
            canvas.drawText("($it)", textX, infoY, paint)
            infoY += 10f
        }

        // Ratings
        val ratingsText = buildString {
            game.myRating?.let { append("My: $it") }
            if (game.myRating != null && game.bggRating != null) append(" | ")
            game.bggRating?.let { append("BGG: ${String.format(java.util.Locale.getDefault(), "%.1f", it)}") }
        }
        if (ratingsText.isNotEmpty()) {
            paint.color = Color.BLACK
            canvas.drawText(ratingsText, textX, infoY, paint)
            infoY += 10f
        }

        // Players & time on one line
        val detailsText = buildString {
            game.playerCount?.let { append("$it pl") }
            if (game.playerCount != null && game.playingTime != null) append(" | ")
            game.playingTime?.let { append(it) }
        }
        if (detailsText.isNotEmpty()) {
            paint.color = Color.DKGRAY
            canvas.drawText(detailsText, textX, infoY, paint)
        }
    }

    private fun truncateText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var truncated = text
        while (truncated.isNotEmpty() && paint.measureText("$truncated...") > maxWidth) {
            truncated = truncated.dropLast(1)
        }
        return "$truncated..."
    }

    // Extension function to convert GameEntity to ReportGameData
    private fun GameEntity.toReportGameData(): ReportGameData {
        val playerCountStr = when {
            minPlayers != null && maxPlayers != null && minPlayers == maxPlayers -> "$minPlayers"
            minPlayers != null && maxPlayers != null -> "$minPlayers-$maxPlayers"
            minPlayers != null -> "$minPlayers+"
            maxPlayers != null -> "1-$maxPlayers"
            else -> null
        }

        val playingTimeStr = playingTime?.takeIf { it > 0 }?.let { "${it} min" }

        val complexityStr = weight?.let {
            when {
                it < 1.5 -> "Light"
                it < 2.5 -> "Medium Light"
                it < 3.5 -> "Medium"
                it < 4.0 -> "Medium Heavy"
                else -> "Heavy"
            }
        }

        return ReportGameData(
            title = title,
            imagePath = localBggImagePath ?: nicePhotoUri ?: bggImageUrl,
            myRating = myRating,
            bggRating = bggRating,
            playerCount = playerCountStr,
            playingTime = playingTimeStr,
            complexity = complexityStr,
            yearPublished = yearPublished
        )
    }
}
