package eu.clearlauncher.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.File
import java.util.UUID
import kotlin.math.min

/** Pictures from the gallery used as app icons, as square PNG files in filesDir/icons. */
class CustomIconStore(filesDir: File) {
    private val dir = File(filesDir, "icons")

    /** Saves [bitmap] cut to a square in the middle and scaled to [SIZE] px; returns the file name. */
    fun save(bitmap: Bitmap): String {
        val side = min(bitmap.width, bitmap.height)
        val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, SIZE, SIZE, true)
        val name = "${UUID.randomUUID()}.png"
        dir.mkdirs()
        File(dir, name).outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return name
    }

    fun load(file: String): Bitmap? = fileOf(file)?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    fun exists(file: String): Boolean = fileOf(file)?.exists() == true

    fun delete(file: String) {
        fileOf(file)?.delete()
    }

    fun read(file: String): ByteArray? = fileOf(file)?.takeIf { it.exists() }?.readBytes()

    fun write(file: String, bytes: ByteArray) {
        val target = fileOf(file) ?: return
        dir.mkdirs()
        runCatching { target.writeBytes(bytes) }.onFailure { Log.w(TAG, "Cannot write $file", it) }
    }

    /** All saved files; used to delete those no app refers to any more. */
    fun all(): List<String> = dir.list()?.toList().orEmpty()

    /** Only plain names inside the folder, so a name from a backup file cannot point elsewhere. */
    private fun fileOf(file: String): File? =
        file.takeIf { NAME.matches(it) }?.let { File(dir, it) }

    companion object {
        private const val TAG = "CustomIconStore"
        const val SIZE = 256
        private val NAME = Regex("[A-Za-z0-9-]{1,64}\\.png")
    }
}
