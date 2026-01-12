package ch.sbebe.boardgames.data.report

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

        val bitmap = Bitmap.createBitmap(REPORT_WIDTH, height, Bitmap.Config.ARGB_8888)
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
            val scaledLogo = Bitmap.createScaledBitmap(logoBitmap, logoSize, logoSize, true)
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
            Pair(stats.avgBggRating?.let { String.format("%.1f", it) } ?: "-", "Avg Rating")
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
            val finalBitmap = Bitmap.createScaledBitmap(sampledBitmap, targetSize, targetSize, true)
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

        val scaled = Bitmap.createScaledBitmap(bitmap, scaledWidth, scaledHeight, true)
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

        // Subsequent pages: Game details (2 columns, 10 games per column = 20 per page)
        val allGames = mutableListOf<ReportGameData>()
        if (options.includeInventory) allGames.addAll(data.inventoryGames)
        if (options.includeWishlist) allGames.addAll(data.wishlistGames)

        val gamesPerPage = 20
        val gameChunks = allGames.chunked(gamesPerPage)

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
                "Average BGG Rating: ${data.stats.avgBggRating?.let { String.format("%.1f", it) } ?: "N/A"}",
                "Average My Rating: ${data.stats.avgMyRating?.let { String.format("%.1f", it) } ?: "N/A"}",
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

        // Top games section - combine inventory and wishlist
        val allGames = data.inventoryGames + data.wishlistGames
        if (allGames.isNotEmpty()) {
            paint.color = Color.BLACK
            paint.textSize = 18f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val sectionTitle = when {
                data.inventoryGames.isNotEmpty() && data.wishlistGames.isNotEmpty() -> "Top Games"
                data.inventoryGames.isNotEmpty() -> "Top Rated Games"
                else -> "Wishlist Highlights"
            }
            canvas.drawText(sectionTitle, margin, yOffset, paint)
            yOffset += 25f

            paint.textSize = 11f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

            // Show more games on the cover page (up to 20)
            val topGames = allGames.take(20)
            for ((index, game) in topGames.withIndex()) {
                val ratingText = buildString {
                    append("${index + 1}. ${game.title}")
                    game.myRating?.let { append(" - My: $it") }
                    game.bggRating?.let { append(" | BGG: ${String.format("%.1f", it)}") }
                }
                canvas.drawText(ratingText, margin, yOffset, paint)
                yOffset += 16f
            }

            // Show "and X more" if there are more games
            val remainingCount = (data.totalInventoryCount + data.totalWishlistCount) - topGames.size
            if (remainingCount > 0) {
                yOffset += 8f
                paint.color = Color.GRAY
                canvas.drawText("...and $remainingCount more games", margin, yOffset, paint)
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

    private suspend fun drawPdfGameDetailsPage(
        canvas: Canvas,
        games: List<ReportGameData>,
        pageNumber: Int,
        totalPages: Int,
        pageWidth: Int,
        pageHeight: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val margin = 20f
        val columnWidth = (pageWidth - margin * 3) / 2  // 2 columns with gap
        val imageSize = 50
        val gameHeight = 78f  // Tighter spacing
        val gamesPerColumn = 10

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

        val startY = 45f

        // Balance columns: distribute games evenly between left and right
        val leftColumnCount = (games.size + 1) / 2  // Ceiling division for slightly more on left

        games.forEachIndexed { index, game ->
            val column = if (index < leftColumnCount) 0 else 1
            val rowInColumn = if (index < leftColumnCount) index else index - leftColumnCount

            val columnX = margin + column * (columnWidth + margin)
            val yOffset = startY + rowInColumn * gameHeight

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
                game.bggRating?.let { append("BGG: ${String.format("%.1f", it)}") }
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
