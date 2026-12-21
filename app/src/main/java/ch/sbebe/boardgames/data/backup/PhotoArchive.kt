package ch.sbebe.boardgames.data.backup

import android.content.Context
import android.net.Uri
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
    val uri = Uri.parse(value ?: return null)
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
    val entry: String get() = "$folder/${Uri.parse(uri).lastPathSegment}"
}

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

    fun write(data: BackupData, output: OutputStream, includePhotos: Boolean) {
        val metadata = json.encodeToString(data).toByteArray()
        require(metadata.size <= MAX_JSON) { "Collection data is too large to back up" }
        if (!includePhotos) {
            output.write(metadata)
            return
        }
        val photos = files(data, strict = true)
        require(photos.size < MAX_ENTRIES && photos.values.sumOf { it.length() } + metadata.size <= MAX_TOTAL) {
            "Photo backup exceeds the 2 GB limit"
        }
        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(METADATA))
            zip.write(metadata)
            zip.closeEntry()
            photos.forEach { (name, file) ->
                zip.putNextEntry(ZipEntry(name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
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
            var remaining = MAX_TOTAL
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
                require(entry.size in 0..minOf(limit, remaining)) { "Invalid backup size" }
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

    private fun decode(metadata: ByteArrayOutputStream): BackupData {
        val data = json.decodeFromString<BackupData>(metadata.toString("UTF-8"))
        require(data.version in 1..4) { "Unsupported backup version" }
        val bggIds = data.games.mapNotNull { it.bggId }
        require(bggIds.distinct().size == bggIds.size &&
            data.games.distinctBy { it.id }.size == data.games.size &&
            data.playSessions.distinctBy { it.id }.size == data.playSessions.size &&
            data.playSessionImages.distinctBy { it.id }.size == data.playSessionImages.size &&
            data.tags.distinctBy { it.id }.size == data.tags.size &&
            data.loans.distinctBy { it.id }.size == data.loans.size) { "Duplicate IDs in backup" }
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
