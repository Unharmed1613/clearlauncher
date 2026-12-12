package eu.clearlauncher.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Drawable
import android.util.Log
import android.util.Xml
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap

data class IconPackInfo(val packageName: String, val label: String)

/** Installed icon packs (ADW/Nova format): which there are, their appfilter.xml and their pictures. */
class IconPacks(private val context: Context) {
    private val pm = context.packageManager
    /** Each pack's files are read once, however many icons ask for them at the same time. */
    private val filters = LoadOnce<String, AppFilter> { pack -> withContext(Dispatchers.IO) { readFilter(pack) } }
    private val drawableLists = LoadOnce<String, List<String>> { pack -> withContext(Dispatchers.IO) { readDrawableNames(pack) } }
    private val resourcesCache = ConcurrentHashMap<String, Resources>()

    /**
     * Installed packs that assign icons to apps. Icon editors such as Icon Pack Studio answer
     * to the same actions but have no appfilter.xml; only the packs exported from them do.
     */
    fun installed(): List<IconPackInfo> {
        val collator = Collator.getInstance()
        return ACTIONS.flatMap { action ->
            runCatching { pm.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA) }.getOrDefault(emptyList())
        }
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName && hasAppFilter(it.packageName) }
            .map { IconPackInfo(it.packageName, pm.getApplicationLabel(it).toString()) }
            .sortedWith(compareBy(collator) { it.label })
    }

    private fun hasAppFilter(pack: String): Boolean {
        val res = resources(pack) ?: return false
        return res.getIdentifier("appfilter", "xml", pack) != 0 ||
            runCatching { res.assets.open("appfilter.xml").close() }.isSuccess
    }

    fun isInstalled(pack: String): Boolean = resources(pack) != null

    /** The pack's appfilter.xml, or null if the pack is not installed. Read once per pack. */
    suspend fun filter(pack: String): AppFilter? = if (isInstalled(pack)) filters.get(pack) else null

    /** Names of all pictures of the pack, for choosing one by hand. */
    suspend fun drawableNames(pack: String): List<String> = if (isInstalled(pack)) drawableLists.get(pack) else emptyList()

    private fun readFilter(pack: String): AppFilter {
        val empty = AppFilter(emptyMap(), emptyList(), null, null, 1f)
        val res = resources(pack) ?: return empty
        return withXml(res, pack, "appfilter") { parseAppFilter(it) } ?: empty
    }

    private suspend fun readDrawableNames(pack: String): List<String> {
        val res = resources(pack) ?: return emptyList()
        val listed = withXml(res, pack, "drawable") { parseDrawableList(it) }.orEmpty()
        return listed.ifEmpty { filter(pack)?.components?.values?.distinct().orEmpty() }
            .filter { res.getIdentifier(it, "drawable", pack) != 0 }
    }

    /** Picture [name] of [pack] in [sizePx], or null if it does not exist. */
    fun loadDrawable(pack: String, name: String, sizePx: Int): Bitmap? = runCatching {
        drawable(pack, name)?.toBitmap(sizePx, sizePx)
    }.onFailure { Log.w(TAG, "Cannot load $name of $pack", it) }.getOrNull()

    /**
     * [original] put onto the pack's template, like Nova and ADW do: background, the icon scaled
     * down in the middle with the mask cut out of it, the overlay on top. Null without template.
     */
    fun applyTemplate(original: Drawable, filter: AppFilter, pack: String, packageName: String, sizePx: Int): Bitmap? {
        if (!filter.hasTemplate()) return null
        return runCatching {
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            filter.backFor(packageName)?.let { drawable(pack, it) }?.let { it.setBounds(0, 0, sizePx, sizePx); it.draw(canvas) }
            canvas.saveLayer(null, null)
            val inner = (sizePx * filter.scale).toInt().coerceIn(1, sizePx)
            val offset = (sizePx - inner) / 2
            original.setBounds(offset, offset, offset + inner, offset + inner)
            original.draw(canvas)
            filter.mask?.let { drawable(pack, it) }?.let { mask ->
                mask.toBitmap(sizePx, sizePx).let { m ->
                    canvas.drawBitmap(m, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) })
                }
            }
            canvas.restore()
            filter.upon?.let { drawable(pack, it) }?.let { it.setBounds(0, 0, sizePx, sizePx); it.draw(canvas) }
            bitmap
        }.onFailure { Log.w(TAG, "Template of $pack failed", it) }.getOrNull()
    }

    /** Forgets what was read from [pack], after it was updated or removed. */
    fun invalidate(pack: String) {
        resourcesCache.remove(pack)
        filters.invalidate(pack)
        drawableLists.invalidate(pack)
    }

    private fun resources(pack: String): Resources? = resourcesCache[pack] ?: try {
        pm.getResourcesForApplication(pack).also { resourcesCache[pack] = it }
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private fun drawable(pack: String, name: String): Drawable? {
        val res = resources(pack) ?: return null
        val id = res.getIdentifier(name, "drawable", pack).takeIf { it != 0 } ?: return null
        return res.getDrawableForDensity(id, context.resources.displayMetrics.densityDpi, null)
    }

    /** Runs [read] on res/xml/[name] of the pack, or else on assets/[name].xml; null if neither is there. */
    private fun <T> withXml(res: Resources, pack: String, name: String, read: (XmlPullParser) -> T): T? {
        val id = res.getIdentifier(name, "xml", pack)
        if (id != 0) {
            return runCatching { res.getXml(id).use(read) }.onFailure { Log.w(TAG, "$name of $pack", it) }.getOrNull()
        }
        return runCatching {
            res.assets.open("$name.xml").use { stream ->
                val parser = Xml.newPullParser().apply { setInput(stream, null) }
                read(parser)
            }
        }.getOrNull()
    }

    companion object {
        private const val TAG = "IconPacks"
        private val ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme",
            "org.adw.launcher.icons.ACTION_PICK_ICON",
        )
    }
}
