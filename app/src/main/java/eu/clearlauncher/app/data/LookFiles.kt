package eu.clearlauncher.app.data

import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/** Largest font file taken: a large Chinese font fits, and a backup with it can still be read. */
const val MAX_FONT_BYTES = 10 * 1024 * 1024
private const val MAX_FONT_NAME = 40
/** Largest side of a picture taken from a backup file. */
private const val MAX_PICTURE_PX = 8192
private val LOOK_FILE_NAME = Regex("[0-9a-f]{32}\\.(ttf|otf|jpg)")
private val FONT_ENDING = Regex("\\.(ttf|otf)$", RegexOption.IGNORE_CASE)

/** "ttf" or "otf" by the first bytes, whatever the file is called; null for anything else, also collections. */
fun fontExtension(bytes: ByteArray): String? {
    if (bytes.size < 4) return null
    return when (String(bytes, 0, 4, Charsets.ISO_8859_1)) {
        "\u0000\u0001\u0000\u0000", "true" -> "ttf"
        "OTTO" -> "otf"
        else -> null
    }
}

/** A name made from the content, so the same file chosen twice is kept once. */
fun lookFileName(bytes: ByteArray, extension: String): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).take(16).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) } + ".$extension"

/** Only names clearlauncher gives itself, so a name from a backup file cannot point elsewhere. */
fun isLookFileName(name: String): Boolean = LOOK_FILE_NAME.matches(name)

/** All of [input], or null if it is longer than [max] bytes; stops reading there. */
fun readLimited(input: InputStream, max: Int): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) return out.toByteArray()
        if (out.size() + n > max) return null
        out.write(buffer, 0, n)
    }
}

/** What to call the font of the file [fileName]. */
fun fontName(fileName: String): String = fileName.replace(FONT_ENDING, "").trim().take(MAX_FONT_NAME)

/** Whether Android can show text in this font. */
fun usableFont(file: File): Boolean = runCatching { Typeface.Builder(file).build() }.getOrNull() != null

/** The user's own font files (and the wallpapers of looks) in filesDir/looks. */
class LookFiles(filesDir: File) {
    private val dir = File(filesDir, "looks")
    /** Held while unused files are deleted, so a file claimed in between is not among them. */
    private val lock = Mutex()

    private val _pending = MutableStateFlow<Set<String>>(emptySet())
    /** Files written, or about to be, that the layout does not know yet: not to be deleted as unused. */
    val pending: StateFlow<Set<String>> = _pending

    /** Saves [bytes] and returns the file's name, or null if it cannot be used. Call [done] once the layout has the name. */
    suspend fun save(bytes: ByteArray, extension: String): String? {
        val name = lookFileName(bytes, extension)
        claim(setOf(name))
        val kept = writeChecked(name, bytes)
        if (!kept) done(setOf(name))
        return name.takeIf { kept }
    }

    /** Keeps [files] from being deleted until [done]. */
    suspend fun claim(files: Collection<String>) = lock.withLock { _pending.update { it + files } }

    fun done(files: Collection<String>) = _pending.update { it - files.toSet() }

    /** The file called [name], if it is there. */
    fun file(name: String): File? = fileOf(name)?.takeIf { it.exists() }

    fun read(name: String): ByteArray? = file(name)?.readBytes()

    /** Writes [bytes] if the name belongs to them and they are a usable font or picture; [claim] it first. */
    suspend fun writeChecked(name: String, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
        val target = fileOf(name) ?: return@withContext false
        val extension = name.substringAfterLast('.')
        if (lookFileName(bytes, extension) != name) return@withContext false
        if (target.exists()) return@withContext true
        val font = extension != "jpg"
        if (font && (bytes.size > MAX_FONT_BYTES || fontExtension(bytes) != extension)) return@withContext false
        if (!font && !isPicture(bytes)) return@withContext false
        // Written beside it first: the app ending in between must not leave half a file under the name.
        val part = File(dir, "$name.part")
        try {
            dir.mkdirs()
            part.writeBytes(bytes)
            (!font || usableFont(part)) && part.renameTo(target)
        } catch (e: Exception) {
            Log.w(TAG, "Cannot write $name", e)
            false
        } finally {
            part.delete()
        }
    }

    private fun isPicture(bytes: ByteArray): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
        return bounds.outWidth in 1..MAX_PICTURE_PX && bounds.outHeight in 1..MAX_PICTURE_PX
    }

    /** Deletes the files [unused] picks out of all saved ones; it is asked on the caller's thread. */
    suspend fun deleteUnused(unused: (Set<String>) -> Set<String>) = lock.withLock {
        val all = withContext(Dispatchers.IO) { dir.list()?.filter(::isLookFileName)?.toSet().orEmpty() }
        if (all.isEmpty()) return@withLock
        val gone = unused(all)
        if (gone.isNotEmpty()) withContext(Dispatchers.IO) { gone.forEach { fileOf(it)?.delete() } }
    }

    private fun fileOf(name: String): File? = name.takeIf(::isLookFileName)?.let { File(dir, it) }

    private companion object {
        const val TAG = "LookFiles"
    }
}
