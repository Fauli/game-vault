package ch.sbebe.boardgames.ui.inventory

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.os.Build
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import ch.sbebe.boardgames.domain.model.Game
import coil3.ImageLoader
import coil3.asImage
import coil3.compose.AsyncImage
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Scale
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import java.io.File
import java.io.IOException

// The list shows 80 dp covers. Keep a single square size across display densities.
internal const val COVER_PIXELS = 224
private const val CACHE_PREFIX = "collection-224-webp-v1:"
// Limit concurrent disk reads and compression when a fast fling exposes many rows.
private val thumbnailDispatcher = Dispatchers.IO.limitedParallelism(2)

internal data class CollectionThumbnail(val source: String, val revision: Long) {
    val isLocal get() = source.startsWith("file://") || source.startsWith('/')

    fun request(context: Context) = ImageRequest.Builder(context)
        .data(this)
        .size(COVER_PIXELS)
        .scale(Scale.FILL)
        .memoryCacheKey("$CACHE_PREFIX$source:$revision")
        .fetcherCoroutineContext(thumbnailDispatcher)
        .fetcherFactory(ThumbnailFetcher)
        .build()

    // Local edits can change a game's rating without changing its cover. Only the
    // file itself invalidates the disk copy. Keep all file access on the fetcher thread.
    fun diskKey(): String {
        val path = if (isLocal) source.toUri().path else null
        val stamp = if (path == null) revision.toString() else {
            val file = File(path)
            "${file.length()}:${file.lastModified()}"
        }
        return "$CACHE_PREFIX$source:$stamp"
    }
}

private object ThumbnailFetcher : Fetcher.Factory<CollectionThumbnail> {
    override fun create(data: CollectionThumbnail, options: Options, imageLoader: ImageLoader) = Fetcher {
        val key = data.diskKey()
        val disk = imageLoader.diskCache
        val cached = disk?.readThumbnail(key)
        if (cached != null) return@Fetcher ImageFetchResult(cached.asImage(), false, DataSource.DISK)

        // Use Coil's normal sampled, orientation-aware decoder. This source request
        // has no thumbnail fetcher and never stores a second bitmap in memory.
        val source = ImageRequest.Builder(options.context)
            .data(data.source)
            .size(COVER_PIXELS)
            .scale(Scale.FILL)
            .allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
        val result = imageLoader.execute(source) as? SuccessResult ?: return@Fetcher null
        currentCoroutineContext().ensureActive()
        val thumbnail = ThumbnailUtils.extractThumbnail(result.image.toBitmap(), COVER_PIXELS, COVER_PIXELS)
        disk?.writeThumbnail(key, thumbnail)
        ImageFetchResult(thumbnail.asImage(), false, result.dataSource)
    }
}

// Coil's bounded disk cache handles eviction and atomic commits. A missing, damaged
// or unwritable cache must never affect either the displayed cover or the original.
internal fun DiskCache.readThumbnail(key: String): Bitmap? {
    return try {
        openSnapshot(key)?.use { snapshot ->
            BitmapFactory.decodeFile(snapshot.data.toFile().path)?.takeIf {
                it.width == COVER_PIXELS && it.height == COVER_PIXELS
            }
        }
    } catch (_: IOException) {
        null
    }
}

internal fun DiskCache.writeThumbnail(key: String, bitmap: Bitmap) {
    try {
        val editor = openEditor(key) ?: return
        try {
            // WebP preserves transparency and avoids large PNG previews for RGBA box art.
            @Suppress("DEPRECATION")
            val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY
                else Bitmap.CompressFormat.WEBP
            val written = editor.data.toFile().outputStream().buffered().use { bitmap.compress(format, 85, it) }
            if (written) editor.commit() else editor.abort()
        } catch (error: IOException) {
            runCatching { editor.abort() }
        }
    } catch (_: IOException) {
        // Storage is optional.
    }
}

internal fun Game.collectionThumbnail(): CollectionThumbnail? {
    val source = nicePhotoUri ?: localBggImagePath ?: bggImageUrl ?: return null
    return CollectionThumbnail(source, updatedAt.toEpochMilli())
}

@Composable
internal fun CollectionCover(cover: CollectionThumbnail, title: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AsyncImage(
        model = remember(cover, context) { cover.request(context) },
        contentDescription = "Box art for $title",
        modifier = modifier,
        contentScale = ContentScale.Crop
    )
}

@Composable
internal fun PrepareNearbyCovers(games: List<Game>, listState: LazyListState) {
    val context = LocalContext.current
    LaunchedEffect(games, listState, context) {
        snapshotFlow {
            if (listState.isScrollInProgress) null else listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
        }.collectLatest { last ->
            if (last == null) return@collectLatest
            delay(300)
            // Warm a few local files in sequence only while idle. Never start a
            // network request on behalf of a game the user hasn't scrolled to.
            for (index in last + 1..minOf(last + 12, games.lastIndex)) {
                val cover = games[index].collectionThumbnail() ?: continue
                if (cover.isLocal) context.imageLoader.execute(cover.request(context))
            }
        }
    }
}
