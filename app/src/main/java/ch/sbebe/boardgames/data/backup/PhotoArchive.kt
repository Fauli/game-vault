package ch.sbebe.boardgames.data.backup

import androidx.core.net.toUri
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

private const val METADATA = "backup.json"
internal const val GAME_PHOTOS = "game_photos"
internal const val SESSION_PHOTOS = "session_photos"
private const val MAX_JSON = 64L * 1024 * 1024
private const val MAX_PHOTO = 64L * 1024 * 1024
private const val MAX_TOTAL = 2L * 1024 * 1024 * 1024
private const val MAX_ENTRIES = 50_000

// Only app-owned files are eligible for export, reuse on the same phone, or deletion.
internal fun Context.managedPhoto(folder: String, value: String?): File? {
    val uri = value?.toUri() ?: return null
    if (uri.scheme != "file") return null
    val file = File(uri.path ?: return null).canonicalFile
    val legacy = folder == GAME_PHOTOS && file.parentFile == filesDir.canonicalFile &&
        file.name.startsWith("game_photo_")
    if (!legacy && file.parentFile != File(filesDir, folder).canonicalFile) return null
    return file.takeIf { it.isFile && it.length() > 0 }
}

private fun BackupData.photoReferences() = sequence {
    games.forEach { game ->
        game.nicePhotoUri?.let { yield(Reference(GAME_PHOTOS, it, true)) }
        game.localBggImagePath?.let { yield(Reference(GAME_PHOTOS, it, false)) }
    }
    playSessionImages.forEach { yield(Reference(SESSION_PHOTOS, it.imageUri, true)) }
}

private data class Reference(val folder: String, val uri: String, val required: Boolean) {
    val entry: String get() = "$folder/${uri.toUri().lastPathSegment}"
}

data class BackupCheck(
    val games: Int,
    val plays: Int,
    val photos: Int,
    val missing: Int,
    val exportedAt: Long,
    val photoArchive: Boolean
)

internal class PhotoArchive(private val context: Context, private val json: Json) {
    private fun files(data: BackupData, strict: Boolean): Map<String, File> = buildMap {
        for (ref in data.photoReferences()) {
            val file = context.managedPhoto(ref.folder, ref.uri)
            if (file == null) {
                require(!strict || !ref.required) {
                    "A photo is missing. Remove its link or export JSON without photos."
                }
                continue
            }
            require(!strict || file.length() <= MAX_PHOTO) { "Photo is too large to back up" }
            put(ref.entry, file)
        }
    }

    fun estimate(data: BackupData): Pair<Long, Int> {
        val photos = files(data, strict = false)
        return json.encodeToString(data).toByteArray().size + photos.values.sumOf { it.length() } to photos.size
    }

    fun write(data: BackupData, output: OutputStream, includePhotos: Boolean, upgrading: Boolean = false) {
        val metadata = json.encodeToString(data).toByteArray()
        require(metadata.size <= MAX_JSON) { "Collection data is too large to back up" }
        if (!includePhotos) {
            output.write(metadata)
            return
        }
        // An already missing photo must not lock an older library out of the app.
        // Very large libraries still get a restorable database-only snapshot.
        val candidates = files(data, strict = !upgrading).filterValues { it.length() <= MAX_PHOTO }
        val fits = candidates.size < MAX_ENTRIES && candidates.values.sumOf { it.length() } + metadata.size <= MAX_TOTAL
        require(upgrading || fits) { "Photo backup exceeds the 2 GB limit" }
        val photos = if (fits) candidates else emptyMap()
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(METADATA))
            zip.write(metadata)
            zip.closeEntry()
            if (upgrading) zip.setLevel(java.util.zip.Deflater.NO_COMPRESSION)
            photos.forEach { (name, file) ->
                zip.putNextEntry(ZipEntry(name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private fun ZipFile.manifest(): BackupData {
        val entry = requireNotNull(getEntry(METADATA))
        require(entry.size in 1..MAX_JSON)
        val metadata = ByteArrayOutputStream()
        extract(entry, metadata)
        return decode(metadata)
    }

    fun checkUpgrade(file: File, expected: BackupData) {
        // Verify CRCs without staging a second copy of all the photos.
        val discard = object : OutputStream() {
            override fun write(b: Int) = Unit
            override fun write(b: ByteArray, off: Int, len: Int) = Unit
        }
        ZipFile(file).use { zip ->
            check(zip.manifest() == expected)
            for (entry in zip.entries()) {
                if (entry.name != METADATA) zip.extract(entry, discard)
            }
        }
    }

    fun upgradeInfo(file: File): BackupCheck = ZipFile(file).use { zip ->
        val data = zip.manifest()
        val missing = data.photoReferences().filter { it.required }.map { it.entry }.distinct()
            .count { zip.getEntry(it) == null }
        BackupCheck(data.games.size, data.playSessions.size, zip.size() - 1, missing, data.exportedAt, true)
    }

    // Parse and stage everything before opening the database transaction. Never extract to
    // paths supplied by an archive. Older exports can contain extra, unreferenced photos.
    fun read(input: InputStream, staging: File): Pair<BackupData, Map<String, File>> {
        val stream = input.buffered()
        stream.mark(2)
        val zipped = stream.read() == 'P'.code && stream.read() == 'K'.code
        stream.reset()
        val metadata = ByteArrayOutputStream()
        if (!zipped) {
            stream.copyBounded(metadata, MAX_JSON)
            return decode(metadata) to emptyMap()
        }
        val archive = File(staging, "input.zip")
        archive.outputStream().use { stream.copyBounded(it, MAX_TOTAL + MAX_JSON) }
        return ZipFile(archive).use { zip ->
            require(zip.size() <= MAX_ENTRIES) { "Too many backup entries" }
            val names = mutableSetOf<String>()
            var remaining = minOf(MAX_TOTAL, (staging.usableSpace - 8L * 1024 * 1024).coerceAtLeast(0))
            for (entry in zip.entries()) {
                val name = entry.name
                val folder = name.substringBefore('/')
                val file = name.substringAfter('/', "")
                require(names.add(name) && (name == METADATA ||
                    ((folder == SESSION_PHOTOS || folder == GAME_PHOTOS) &&
                        file.isNotBlank() && file != "." && file != ".." && '/' !in file && '\\' !in file))) {
                    "Invalid or duplicate backup entry"
                }
                val limit = if (name == METADATA) MAX_JSON else MAX_PHOTO
                require(entry.size in 0..minOf(limit, remaining)) { "Invalid backup size or insufficient space" }
                remaining -= entry.size
            }
            val manifest = requireNotNull(zip.getEntry(METADATA)) { "Missing backup.json" }
            zip.extract(manifest, metadata)
            val data = decode(metadata)
            val photos = mutableMapOf<String, File>()
            for (ref in data.photoReferences()) {
                val entry = zip.getEntry(ref.entry) ?: continue
                if (ref.entry in photos) continue
                val file = File.createTempFile("photo", ".jpg", staging)
                file.outputStream().use { zip.extract(entry, it) }
                photos[ref.entry] = file
            }
            data to photos
        }
    }

    fun inspect(input: InputStream, staging: File): BackupCheck {
        val (data, photos) = read(input, staging)
        val references = data.photoReferences().filter { it.required }.map { it.entry }.toSet()
        val available = photos.filterValues { file ->
            val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(file.absolutePath, bounds)
            bounds.outWidth > 0 && bounds.outHeight > 0
        }
        return BackupCheck(
            games = data.games.size, plays = data.playSessions.size, photos = available.size,
            missing = (references - available.keys).size, exportedAt = data.exportedAt,
            photoArchive = File(staging, "input.zip").exists()
        )
    }

    private fun decode(metadata: ByteArrayOutputStream): BackupData {
        val data = json.decodeFromString<BackupData>(metadata.toString("UTF-8"))
        require(data.version in 1..5) { "Unsupported backup version" }
        val bggIds = data.games.mapNotNull { it.bggId }
        require(bggIds.distinct().size == bggIds.size &&
            data.games.distinctBy { it.id }.size == data.games.size &&
            data.playSessions.distinctBy { it.id }.size == data.playSessions.size &&
            data.playSessionImages.distinctBy { it.id }.size == data.playSessionImages.size &&
            data.tags.distinctBy { it.id }.size == data.tags.size &&
            data.loans.distinctBy { it.id }.size == data.loans.size) { "Duplicate IDs in backup" }
        val games = data.games.mapTo(mutableSetOf()) { it.id }
        val tags = data.tags.mapTo(mutableSetOf()) { it.id }
        val sessions = data.playSessions.mapTo(mutableSetOf()) { it.id }
        require(data.games.all { it.parentGameId == null || (it.parentGameId in games && it.parentGameId != it.id) } &&
            data.gameTags.all { it.tagId in tags && it.gameId in games } &&
            data.playSessions.all { it.gameId in games } &&
            data.playSessionImages.all { it.playSessionId in sessions } &&
            data.loans.all { it.gameId in games }) { "Broken links in backup" }
        return data
    }

    private fun ZipFile.extract(entry: ZipEntry, output: OutputStream) {
        val crc = CRC32()
        val size = getInputStream(entry).use { it.copyBounded(output, entry.size, crc) }
        require(size > 0 && size == entry.size && crc.value == entry.crc) { "Damaged backup entry" }
    }

    private fun InputStream.copyBounded(output: OutputStream, limit: Long, crc: CRC32? = null): Long {
        var size = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = read(buffer)
            if (count == -1) return size
            size += count
            require(size <= limit) { "Backup exceeds size limit" }
            crc?.update(buffer, 0, count)
            output.write(buffer, 0, count)
        }
    }
}

internal class PhotoRestore(private val context: Context, private val staged: Map<String, File>) {
    private val created = mutableMapOf<String, File>()
    var missing = 0
        private set
    val restored get() = created.size

    fun resolve(folder: String, incoming: String?, current: String?, required: Boolean = true): String? {
        context.managedPhoto(folder, current)?.let { return current }
        if (incoming == null) return null
        val ref = Reference(folder, incoming, required)
        val photo = staged[ref.entry]
        if (photo == null) {
            if (context.managedPhoto(folder, incoming) != null) return incoming
            if (required) missing++
            return null
        }
        created[ref.entry]?.let { return Uri.fromFile(it).toString() }
        val dir = File(context.filesDir, folder).apply { mkdirs() }
        val prefix = if (folder == SESSION_PHOTOS) "session_" else if (required) "game_" else "bgg_"
        val dest = File.createTempFile(prefix, ".jpg", dir)
        created[ref.entry] = dest
        if (!photo.renameTo(dest)) photo.copyTo(dest, overwrite = true)
        return Uri.fromFile(dest).toString()
    }

    fun rollback() = created.values.forEach { it.delete() }
}

// A document provider can accept writes but truncate the destination during close.
// Read the new document before allowing the caller to retire the previous copy.
internal suspend fun writeVerifiedBackup(
    source: File,
    openOutput: () -> OutputStream,
    openInput: () -> InputStream
) {
    val expectedSize = source.length()
    suspend fun checksum(input: InputStream, output: OutputStream? = null): Pair<Long, Long> {
        val crc = CRC32()
        val buffer = ByteArray(65536)
        var length = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val count = input.read(buffer)
            if (count == -1) break
            length += count
            check(length <= expectedSize) { "Unexpected backup length" }
            output?.write(buffer, 0, count)
            crc.update(buffer, 0, count)
        }
        return length to crc.value
    }
    val written = openOutput().use { output -> source.inputStream().use { checksum(it, output) } }
    val received = openInput().use { checksum(it) }
    check(written.first == expectedSize && written == received) { "Incomplete backup write" }
}
