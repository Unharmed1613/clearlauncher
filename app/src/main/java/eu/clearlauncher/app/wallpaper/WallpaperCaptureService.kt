package eu.clearlauncher.app.wallpaper

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import androidx.core.content.IntentCompat
import eu.clearlauncher.app.R

/** What [WallpaperCaptureActivity] and [WallpaperCaptureService] share while a capture runs; main thread only. */
internal object WallpaperCapture {
    /** Whether the screen shows nothing but the wallpaper at this moment. */
    var isBare: () -> Boolean = { false }
    var onResult: ((Bitmap?) -> Unit)? = null
}

/** Takes a single picture of the screen and ends the capture at once. Android demands a service for it. */
class WallpaperCaptureService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var done = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.wallpaper_take), NotificationManager.IMPORTANCE_LOW),
            )
            val notification = Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_gallery)
                .setContentTitle(getString(R.string.wallpaper_take))
                .build()
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            start(checkNotNull(intent?.let { IntentCompat.getParcelableExtra(it, CONSENT, Intent::class.java) }))
        } catch (e: Exception) {
            Log.w(TAG, "Cannot capture the wallpaper", e)
            end(null)
        }
        return START_NOT_STICKY
    }

    private fun start(consent: Intent) {
        val projection = checkNotNull(getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK, consent))
        this.projection = projection
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() = end(null)
        }, handler)
        val size = getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
        val reader = ImageReader.newInstance(size.width(), size.height(), PixelFormat.RGBA_8888, 2)
        this.reader = reader
        reader.setOnImageAvailableListener({ r ->
            if (done) return@setOnImageAvailableListener
            val picture = runCatching {
                r.acquireLatestImage()?.use { if (WallpaperCapture.isBare()) it.toBitmap() else null }
            }.onFailure { Log.w(TAG, "Cannot read the capture", it) }.getOrNull()
            end(picture)
        }, handler)
        handler.postDelayed({ end(null) }, TIMEOUT_MS)
        display = projection.createVirtualDisplay(
            TAG, size.width(), size.height(), resources.configuration.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.surface, null, handler,
        )
    }

    private fun Image.toBitmap(): Bitmap {
        val plane = planes[0]
        val rowPixels = plane.rowStride / plane.pixelStride
        val padded = Bitmap.createBitmap(rowPixels, height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(plane.buffer)
        return if (rowPixels == width) padded else Bitmap.createBitmap(padded, 0, 0, width, height)
    }

    private fun end(picture: Bitmap?) {
        if (done) return
        release()
        WallpaperCapture.onResult?.invoke(picture)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun release() {
        done = true
        handler.removeCallbacksAndMessages(null)
        display?.release()
        reader?.close()
        projection?.stop()
        display = null
        reader = null
        projection = null
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    companion object {
        const val CONSENT = "consent"
        private const val TAG = "WallpaperCapture"
        private const val CHANNEL = "wallpaper"
        private const val TIMEOUT_MS = 4000L
    }
}
