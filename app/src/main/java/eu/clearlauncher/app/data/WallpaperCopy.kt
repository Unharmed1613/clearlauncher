package eu.clearlauncher.app.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File

/*
 * clearlauncher's own copy of the homescreen's wallpaper, for glass, the agenda page and the
 * settings preview. Since Android 13 an app cannot read the wallpaper itself without access to
 * all files. Pictures set by clearlauncher are copied on the way; others are captured once from
 * the screen (WallpaperCaptureActivity). Android numbers every wallpaper, and the copy's file
 * name is that number: a copy of an earlier wallpaper never matches.
 */

enum class WallpaperState {
    /** The copy shows the wallpaper that is set. */
    Current,
    /** Set elsewhere: no copy of it yet. */
    Changed,
    /** A live wallpaper, which has no picture. */
    Live,
}

/** [id] is Android's number of the wallpaper, [copyId] that of the stored copy (null: none yet). */
data class WallpaperStatus(val state: WallpaperState, val id: Int, val copyId: Int?)

fun wallpaperState(live: Boolean, id: Int, copyId: Int?): WallpaperState = when {
    live -> WallpaperState.Live
    id > 0 && id == copyId -> WallpaperState.Current
    else -> WallpaperState.Changed
}

/** Whether the homescreen shows its hint: once per change, and only if glass needs the picture. */
fun showWallpaperHint(status: WallpaperStatus?, usesGlass: Boolean, dismissedId: Int): Boolean =
    usesGlass && status?.state == WallpaperState.Changed && status.id != dismissedId

object WallpaperCopy {
    private const val TAG = "WallpaperCopy"

    /** Also held while a wallpaper is being set, so nobody sees the moment between picture and copy. */
    private val lock = Mutex()

    private val _status = MutableStateFlow<WallpaperStatus?>(null)
    /** Null until read for the first time ([refresh]). */
    val status: StateFlow<WallpaperStatus?> = _status

    private fun dir(context: Context) = File(context.filesDir, "wallpaper")

    private fun read(context: Context): WallpaperStatus {
        val manager = WallpaperManager.getInstance(context)
        val id = manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        val copies = dir(context).list().orEmpty().mapNotNull { it.removeSuffix(".jpg").toIntOrNull() }
        val copyId = if (id in copies) id else copies.maxOrNull()
        return WallpaperStatus(wallpaperState(manager.wallpaperInfo != null, id, copyId), id, copyId)
    }

    /** Checks which wallpaper is set now; called on every return and when Android reports a change. */
    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock { _status.value = read(context) }
    }

    /** Number and file of the copy, or null if it does not show the wallpaper set now. */
    fun current(context: Context): Pair<Int, File>? {
        val status = read(context)
        if (status.state != WallpaperState.Current) return null
        return status.id to File(dir(context), "${status.id}.jpg")
    }

    /** Sets the picture in [bytes] as wallpaper, with a copy if it goes on the homescreen. Throws if Android refuses. */
    suspend fun set(context: Context, bytes: ByteArray, flags: Int) = withContext(Dispatchers.IO) {
        lock.withLock {
            val onHome = flags and WallpaperManager.FLAG_SYSTEM != 0
            val pending = if (onHome) prepare(context) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) } else null
            try {
                val id = WallpaperManager.getInstance(context).setStream(ByteArrayInputStream(bytes), null, true, flags)
                if (pending != null && id > 0) keep(context, pending, id)
            } finally {
                pending?.delete()
                _status.value = read(context)
            }
        }
    }

    /** Keeps [screen], a picture of the bare wallpaper numbered [id]; false if another one is set by now. */
    suspend fun store(context: Context, screen: Bitmap, id: Int): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val pending = prepare(context) { screen }
            val same = WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM) == id
            if (same && pending != null) keep(context, pending, id)
            pending?.delete()
            read(context).also { _status.value = it }.state == WallpaperState.Current
        }
    }

    /** Writes the picture, cut to the screen, beside the copy in use; null if that fails. */
    private fun prepare(context: Context, picture: () -> Bitmap?): File? = runCatching {
        val source = picture() ?: return null
        val screen = context.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val file = File(dir(context).apply { mkdirs() }, "pending")
        file.outputStream().use { source.cover(screen.width(), screen.height()).compress(Bitmap.CompressFormat.JPEG, 95, it) }
        file
    }.onFailure { Log.w(TAG, "Cannot copy the wallpaper", it) }.getOrNull()

    private fun keep(context: Context, pending: File, id: Int) {
        val file = File(dir(context), "$id.jpg")
        if (!pending.renameTo(file)) return
        dir(context).listFiles()?.forEach { if (it != file) it.delete() }
    }
}

/** The picture filling [w] × [h] pixels the way Android shows a wallpaper: centred, cut at the edges. */
fun Bitmap.cover(w: Int, h: Int): Bitmap {
    if (width == w && height == h) return this
    val scale = coverScale(width, height, w, h)
    val left = (w - width * scale) / 2
    val top = (h - height * scale) / 2
    val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    Canvas(result).drawBitmap(this, null, RectF(left, top, w - left, h - top), Paint(Paint.FILTER_BITMAP_FLAG))
    return result
}
