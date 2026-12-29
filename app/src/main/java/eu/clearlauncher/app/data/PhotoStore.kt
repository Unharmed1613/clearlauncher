package eu.clearlauncher.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import eu.clearlauncher.app.model.MAX_PHOTOS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

private const val PHOTO_PX = 1280
/** Largest side taken from a backup file; clearlauncher itself saves at most [PHOTO_PX]. */
private const val BACKUP_PX = 2560
private const val JPEG_QUALITY = 80
private val PHOTO_NAME = Regex("[A-Za-z0-9-]{1,64}\\.jpg")

/** [width] × [height] scaled down so the longer side is at most [max]. */
fun photoSize(width: Int, height: Int, max: Int = PHOTO_PX): Pair<Int, Int> {
    val longest = max(width, height)
    if (longest <= max) return width to height
    val scale = max.toDouble() / longest
    return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
}

/** Only plain names inside the folder, so a name from a backup file cannot point elsewhere. */
fun isPhotoName(name: String): Boolean = PHOTO_NAME.matches(name)

/**
 * The photo widgets' own copies in filesDir/photos: scaled down and written anew, so they carry
 * neither the place they were taken nor other data of the original.
 */
class PhotoStore(context: Context) {
    private val app = context.applicationContext
    private val dir = File(app.filesDir, "photos")
    /** Held while unused files are deleted, so a file claimed in between is not among them. */
    private val lock = Mutex()

    private val _pending = MutableStateFlow<Set<String>>(emptySet())
    /** Files written, or about to be, that the layout does not know yet: not to be deleted as unused. */
    val pending: StateFlow<Set<String>> = _pending

    /** Copies [uris]; pictures that cannot be read are left out. Call [done] once the layout has the names. */
    suspend fun save(uris: List<Uri>): List<String> {
        val names = uris.take(MAX_PHOTOS).map { it to "${UUID.randomUUID()}.jpg" }
        claim(names.map { it.second })
        return withContext(Dispatchers.IO) {
            names.filter { (uri, name) -> copy(uri, name) }.map { it.second }
        }.also { saved -> done(names.map { it.second } - saved.toSet()) }
    }

    /** Keeps [files] from being deleted until [done]. */
    suspend fun claim(files: Collection<String>) = lock.withLock { _pending.update { it + files } }

    fun done(files: Collection<String>) = _pending.update { it - files.toSet() }

    private fun copy(uri: Uri, name: String): Boolean = try {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, uri)) { decoder, info, _ ->
            val (w, h) = photoSize(info.size.width, info.size.height)
            decoder.setTargetSize(w, h)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        dir.mkdirs()
        File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
    } catch (e: Exception) {
        Log.w(TAG, "Cannot copy a photo", e)
        delete(name)
        false
    }

    /** The photo, sampled down but not below [maxPx] on its shorter side; null if it cannot be read. */
    suspend fun load(file: String, maxPx: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val path = fileOf(file)?.takeIf { it.exists() }?.path ?: return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, maxPx.coerceAtLeast(1))
            }
            BitmapFactory.decodeFile(path, options)
        }.onFailure { Log.w(TAG, "Cannot read $file", it) }.getOrNull()
    }

    fun exists(file: String): Boolean = fileOf(file)?.exists() == true

    fun read(file: String): ByteArray? = fileOf(file)?.takeIf { it.exists() }?.readBytes()

    /** Writes a photo from a backup, if it is a picture of a sensible size; [claim] it first. */
    fun writeChecked(file: String, bytes: ByteArray) {
        val target = fileOf(file) ?: return
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
        if (bounds.outWidth !in 1..BACKUP_PX || bounds.outHeight !in 1..BACKUP_PX) return
        dir.mkdirs()
        runCatching { target.writeBytes(bytes) }.onFailure { Log.w(TAG, "Cannot write $file", it) }
    }

    /** Deletes the files [unused] picks out of all saved ones; it is asked on the caller's thread. */
    suspend fun deleteUnused(unused: (Set<String>) -> Set<String>) = lock.withLock {
        val all = withContext(Dispatchers.IO) { dir.list()?.toSet().orEmpty() }
        if (all.isEmpty()) return@withLock
        val gone = unused(all)
        if (gone.isNotEmpty()) withContext(Dispatchers.IO) { gone.forEach(::delete) }
    }

    private fun delete(file: String) {
        fileOf(file)?.delete()
    }

    private fun fileOf(file: String): File? = file.takeIf(::isPhotoName)?.let { File(dir, it) }

    private companion object {
        const val TAG = "PhotoStore"
    }
}
