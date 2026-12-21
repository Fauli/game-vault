package ch.sbebe.boardgames.widget

import androidx.core.net.toUri
import androidx.core.graphics.scale
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ch.sbebe.boardgames.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL

/**
 * Game of the Day home screen widget.
 * Beautiful, image-focused design with the game art as hero element.
 */
class GameOfDayWidget : GlanceAppWidget() {

    override val stateDefinition = GameOfDayStateDefinition

    override val sizeMode = SizeMode.Responsive(
        setOf(SMALL_SIZE, MEDIUM_SIZE, LARGE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val state = getAppWidgetState(context, GameOfDayStateDefinition, id)
        val gameBitmap = loadGameImage(context, state.imageUri)

        provideContent {
            WidgetContent(gameBitmap)
        }
    }

    private suspend fun loadGameImage(context: Context, imageUri: String?): Bitmap? {
        if (imageUri.isNullOrBlank()) return null

        return withContext(Dispatchers.IO) {
            try {
                when {
                    imageUri.startsWith("/") || imageUri.startsWith("file://") -> {
                        val path = imageUri.removePrefix("file://")
                        val file = File(path)
                        if (file.exists()) {
                            BitmapFactory.decodeFile(path)?.let { scaleBitmap(it, MAX_IMAGE_SIZE) }
                        } else null
                    }
                    imageUri.startsWith("http") -> {
                        val cacheFile = File(context.filesDir, "widget_image_cache.jpg")
                        if (cacheFile.exists()) {
                            BitmapFactory.decodeFile(cacheFile.absolutePath)?.let { scaleBitmap(it, MAX_IMAGE_SIZE) }
                        } else {
                            val bitmap = BitmapFactory.decodeStream(URL(imageUri).openStream())
                            bitmap?.let {
                                val scaled = scaleBitmap(it, MAX_IMAGE_SIZE)
                                cacheFile.outputStream().use { out ->
                                    scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                                }
                                scaled
                            }
                        }
                    }
                    else -> null
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load game image: ${e.message}")
                null
            }
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxSize: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxSize && height <= maxSize) return bitmap

        val ratio = width.toFloat() / height.toFloat()
        val (newWidth, newHeight) = if (width > height) {
            maxSize to (maxSize / ratio).toInt()
        } else {
            (maxSize * ratio).toInt() to maxSize
        }
        return bitmap.scale(newWidth, newHeight)
    }

    companion object {
        private const val TAG = "GameOfDayWidget"
        private const val MAX_IMAGE_SIZE = 400

        private val SMALL_SIZE = DpSize(120.dp, 120.dp)
        private val MEDIUM_SIZE = DpSize(200.dp, 120.dp)
        private val LARGE_SIZE = DpSize(200.dp, 180.dp)

        // Colors
        private val TextWhite = ColorProvider(Color.White)
        private val TextWhite70 = ColorProvider(Color.White.copy(alpha = 0.85f))
        private val AccentGold = ColorProvider(Color(0xFFFFD700))
        private val OverlayDark = ColorProvider(Color(0xCC000000)) // 80% black
        private val OverlayDarker = ColorProvider(Color(0xE6000000)) // 90% black
    }

    @Composable
    private fun formatRating(rating: Double): String {
        val locale = LocalContext.current.resources.configuration.locales[0]
        return String.format(locale, "%.1f", rating)
    }

    @Composable
    private fun WidgetContent(gameBitmap: Bitmap?) {
        val state = currentState<GameOfDayState>()
        val size = LocalSize.current

        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(16.dp)
                .clickable(actionStartActivity(createOpenGameIntent(state.gameId))),
            contentAlignment = Alignment.BottomStart
        ) {
            if (!state.hasGames) {
                EmptyStateContent()
            } else {
                when {
                    size.width < MEDIUM_SIZE.width -> SmallLayout(state, gameBitmap)
                    size.height < LARGE_SIZE.height -> MediumLayout(state, gameBitmap)
                    else -> LargeLayout(state, gameBitmap)
                }
            }
        }
    }

    @Composable
    private fun EmptyStateContent() {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(OverlayDark)
                .cornerRadius(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    provider = ImageProvider(R.mipmap.ic_launcher),
                    contentDescription = null,
                    modifier = GlanceModifier.size(40.dp)
                )
                Spacer(modifier = GlanceModifier.height(8.dp))
                Text(
                    text = "No games yet",
                    style = TextStyle(
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }

    /**
     * Small (2x2): Full-bleed image with text overlay at bottom
     */
    @Composable
    private fun SmallLayout(state: GameOfDayState, gameBitmap: Bitmap?) {
        Box(
            modifier = GlanceModifier.fillMaxSize().cornerRadius(16.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Background image or gradient
            if (gameBitmap != null) {
                Image(
                    provider = ImageProvider(gameBitmap),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxSize().cornerRadius(16.dp),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(OverlayDark)
                        .cornerRadius(16.dp)
                ) {}
            }

            // Dark gradient overlay at bottom for text
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_gradient_bottom))
                    .cornerRadius(16.dp)
            ) {}

            // Content overlay
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalAlignment = Alignment.Start
            ) {
                // Title
                Text(
                    text = state.title,
                    style = TextStyle(
                        color = TextWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2
                )

                // Stats row: Rating · Players · Time
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.rating != null) {
                        Text(
                            text = "★${formatRating(state.rating)}",
                            style = TextStyle(
                                color = AccentGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    val extras = buildList {
                        state.playerCount?.let { add(it.replace(" Players", "P").replace(" Player", "P")) }
                        state.playingTime?.let { add(it.replace(" min", "m")) }
                    }.joinToString(" · ")

                    if (extras.isNotEmpty()) {
                        Text(
                            text = if (state.rating != null) " · $extras" else extras,
                            style = TextStyle(
                                color = TextWhite70,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
            }
        }
    }

    /**
     * Medium (4x2): Large image on left, info on right with dark background
     */
    @Composable
    private fun MediumLayout(state: GameOfDayState, gameBitmap: Bitmap?) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(OverlayDark)
                .cornerRadius(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Large game image
            Box(
                modifier = GlanceModifier
                    .fillMaxHeight()
                    .width(100.dp)
                    .cornerRadius(16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (gameBitmap != null) {
                    Image(
                        provider = ImageProvider(gameBitmap),
                        contentDescription = state.title,
                        modifier = GlanceModifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Image(
                        provider = ImageProvider(R.mipmap.ic_launcher),
                        contentDescription = state.title,
                        modifier = GlanceModifier.size(48.dp)
                    )
                }
            }

            // Info section
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)
            ) {
                // Header badge
                Text(
                    text = "GAME OF THE DAY",
                    style = TextStyle(
                        color = AccentGold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = GlanceModifier.height(2.dp))

                // Title
                Text(
                    text = state.title,
                    style = TextStyle(
                        color = TextWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2
                )

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Rating row
                if (state.rating != null) {
                    Text(
                        text = "★ ${formatRating(state.rating)}",
                        style = TextStyle(
                            color = AccentGold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                // Stats
                val stats = buildList {
                    state.playerCount?.let { add(it) }
                    state.playingTime?.let { add(it) }
                }.joinToString(" · ")

                if (stats.isNotEmpty()) {
                    Text(
                        text = stats,
                        style = TextStyle(
                            color = TextWhite70,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }
    }

    /**
     * Large (4x3): Hero image with overlay info
     */
    @Composable
    private fun LargeLayout(state: GameOfDayState, gameBitmap: Bitmap?) {
        Box(
            modifier = GlanceModifier.fillMaxSize().cornerRadius(16.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            // Full background image
            if (gameBitmap != null) {
                Image(
                    provider = ImageProvider(gameBitmap),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxSize().cornerRadius(16.dp),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(OverlayDark)
                        .cornerRadius(16.dp)
                ) {}
            }

            // Gradient overlay
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_gradient_bottom))
                    .cornerRadius(16.dp)
            ) {}

            // Content overlay at bottom
            Column(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                // Header badge
                Text(
                    text = "GAME OF THE DAY",
                    style = TextStyle(
                        color = AccentGold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = GlanceModifier.height(2.dp))

                // Title
                Text(
                    text = state.title,
                    style = TextStyle(
                        color = TextWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2
                )

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Stats row
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.rating != null) {
                        Text(
                            text = "★ ${formatRating(state.rating)}",
                            style = TextStyle(
                                color = AccentGold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    val stats = buildList {
                        state.playerCount?.let { add(it) }
                        state.playingTime?.let { add(it) }
                        state.complexity?.let { add(it) }
                    }.joinToString(" · ")

                    if (stats.isNotEmpty()) {
                        Text(
                            text = if (state.rating != null) " · $stats" else stats,
                            style = TextStyle(
                                color = TextWhite70,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }
    }

    private fun createOpenGameIntent(gameId: String): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            data = "boardgamevault://game/$gameId".toUri()
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
    }
}
