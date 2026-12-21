package ch.sbebe.boardgames.ui.inventory

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.request.ErrorResult
import coil3.request.SuccessResult
import coil3.toBitmap
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CollectionThumbnailTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val disk = DiskCache.Builder()
        .directory(File(context.cacheDir, "test-covers").toOkioPath())
        .maxSizeBytes(4L * 1024 * 1024)
        .build()
    private val loader = ImageLoader.Builder(context).diskCache(disk).build()
    private val file = File(context.filesDir, "portrait cover.png")
    private val cover = CollectionThumbnail(Uri.fromFile(file).toString(), 1)

    @After
    fun close() {
        loader.shutdown()
        disk.shutdown()
    }

    private fun write(color: Int, height: Int = 1100) {
        val bitmap = Bitmap.createBitmap(800, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    }

    private suspend fun load(model: CollectionThumbnail): Bitmap {
        val result = loader.execute(model.request(context))
        if (result is ErrorResult) throw result.throwable
        return (result as SuccessResult).image.toBitmap()
    }

    @Test
    fun `list requests cache square previews and clearing the caches leaves the original intact`() = runBlocking<Unit> {
        write(Color.BLUE)
        val original = file.readBytes()
        val thumbnail = load(cover)
        assertThat(thumbnail.width).isEqualTo(COVER_PIXELS)
        assertThat(thumbnail.height).isEqualTo(COVER_PIXELS)
        val key = cover.diskKey()
        assertThat(checkNotNull(disk.readThumbnail(key)).width).isEqualTo(COVER_PIXELS)
        assertThat(disk.size).isLessThan(file.length())
        loader.memoryCache?.clear()
        assertThat(load(cover).height).isEqualTo(COVER_PIXELS)
        disk.clear()
        loader.memoryCache?.clear()
        assertThat(disk.readThumbnail(key)).isNull()
        assertThat(load(cover).width).isEqualTo(COVER_PIXELS)
        assertThat(disk.readThumbnail(key)).isNotNull()
        assertThat(file.readBytes()).isEqualTo(original)
    }

    @Test
    fun `damaged thumbnails are regenerated and replacing a cover invalidates both caches`() = runBlocking<Unit> {
        write(Color.BLUE)
        val key = cover.diskKey()
        checkNotNull(disk.openEditor(key)).apply {
            data.toFile().writeText("interrupted")
            commit()
        }
        assertThat(disk.readThumbnail(key)).isNull()
        assertThat(Color.blue(load(cover).getPixel(20, 20))).isGreaterThan(240)
        assertThat(disk.readThumbnail(key)).isNotNull()
        val edited = cover.copy(revision = 2)
        assertThat(edited.diskKey()).isEqualTo(key)
        write(Color.RED, 700)
        assertThat(edited.diskKey()).isNotEqualTo(key)
        assertThat(Color.red(load(edited).getPixel(20, 20))).isGreaterThan(240)
    }
}
