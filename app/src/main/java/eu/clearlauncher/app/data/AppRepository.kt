package eu.clearlauncher.app.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import eu.clearlauncher.app.model.IconBackground
import eu.clearlauncher.app.model.IconShape
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.iconColorKey
import eu.clearlauncher.app.model.iconMainColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

data class AppInfo(
    val key: AppKey,
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    val isWork: Boolean,
    val isSystem: Boolean,
    /** When the app was first installed (ms since epoch), for the "zuletzt installiert" sort. */
    val installedAt: Long,
    /** The app's own name; [label] is the name chosen under "Bearbeiten", if there is one. */
    val originalLabel: String = label,
)

/** All launchable apps of all profiles, kept current through [LauncherApps.Callback]. */
class AppRepository(private val context: Context, private val scope: CoroutineScope) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    /** Icons by app and shape: homescreen and drawer may use different shapes at the same time. */
    private val iconCache = ConcurrentHashMap<Pair<AppKey, IconShape>, ImageBitmap>()

    val iconPacks = IconPacks(context)
    val customIcons = CustomIconStore(context.filesDir)

    /** Icon pack and edits of single apps, set from the layout by [setIconSettings]. */
    @Volatile
    private var iconSettings = IconSettings(null, true, emptyMap())

    /** Apps with their own names, before the names from [iconSettings] are put in. */
    @Volatile
    private var installedApps: List<AppInfo> = emptyList()

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps

    /** Emits (packageName, userSerial) when a package is uninstalled. */
    private val _removed = MutableSharedFlow<Pair<String, Long>>(extraBufferCapacity = 16)
    val removed: SharedFlow<Pair<String, Long>> = _removed

    /** Bumped whenever icons may have changed, so the UI reloads them. */
    private val _iconVersion = MutableStateFlow(0)
    val iconVersion: StateFlow<Int> = _iconVersion

    /** Counts changes to shortcuts of any app; see [allShortcuts]. */
    private val shortcutVersion = AtomicInteger()

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            _removed.tryEmit(packageName to serialOf(user))
            reload(packageName)
        }
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload(*packageNames)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload(*packageNames)
        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) {
            shortcutVersion.incrementAndGet()
        }
    }

    init {
        launcherApps.registerCallback(callback)
        reload()
    }

    fun reload(vararg changedPackages: String) {
        changedPackages.forEach(iconPacks::invalidate)
        if (changedPackages.any { it in usedPacks() }) {
            // An icon pack in use changed or went: every icon may look different now.
            iconCache.clear()
        } else {
            iconCache.keys.removeAll { it.first.packageName in changedPackages }
        }
        if (changedPackages.isNotEmpty()) _iconVersion.value++
        scope.launch(Dispatchers.Default) {
            val collator = Collator.getInstance()
            val list = launcherApps.profiles.flatMap { user ->
                val serial = serialOf(user)
                val isWork = user != android.os.Process.myUserHandle()
                launcherApps.getActivityList(null, user).map { info ->
                    val component = info.componentName
                    // clearlauncher itself: one key under every app icon (AppIcon), so its place stays.
                    val own = component.packageName == context.packageName && AppIcon.isOwnEntry(component.className)
                    AppInfo(
                        key = AppKey(component.packageName, if (own) OWN_KEY_CLASS else component.className, serial),
                        label = info.label.toString().trim(),
                        component = info.componentName,
                        user = user,
                        isWork = isWork,
                        isSystem = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                            (info.applicationInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0,
                        installedAt = info.firstInstallTime,
                    )
                }
            }
            synchronized(labelLock) {
                installedApps = list
                publishApps()
            }
        }
    }

    /** Guards [installedApps], the names in [iconSettings] and [apps] together, so no update overtakes another. */
    private val labelLock = Any()

    /** Puts the chosen names into the installed apps and sorts them; call with [labelLock] held. */
    private fun publishApps() {
        val edits = iconSettings.edits
        val collator = Collator.getInstance()
        _apps.value = installedApps
            .map { app -> edits[app.key]?.label?.let { app.copy(label = it) } ?: app }
            .sortedWith(compareBy<AppInfo> { it.isWork }.thenBy(collator) { it.label })
    }

    private fun usedPacks(): Set<String> = buildSet {
        iconSettings.pack?.let(::add)
        iconSettings.edits.values.forEach { (it.icon as? eu.clearlauncher.app.model.CustomIcon.Pack)?.let { p -> add(p.pack) } }
    }

    /** Takes over icon pack and edits from the layout; icons and names change everywhere. */
    fun setIconSettings(settings: IconSettings) = synchronized(labelLock) {
        val old = iconSettings
        if (settings == old) return
        iconSettings = settings
        val iconsChanged = settings.pack != old.pack || settings.fallback != old.fallback ||
            settings.background != old.background ||
            settings.edits.mapValues { it.value.icon to it.value.background } != old.edits.mapValues { it.value.icon to it.value.background }
        if (iconsChanged) {
            iconCache.clear()
            _iconVersion.value++
        }
        if (settings.edits.mapValues { it.value.label } != old.edits.mapValues { it.value.label }) publishApps()
    }

    /** Light wallpaper tone the icons were last drawn with. */
    @Volatile
    private var wallpaperTone = readWallpaperTone()

    private fun readWallpaperTone(): Int =
        readWallpaperColor(context)?.let { wallpaperTone(it, dark = false) } ?: context.getColor(android.R.color.system_accent1_100)

    /** Redraws the icons if their background follows the wallpaper and that has changed; called on coming to the front. */
    fun refreshWallpaperTone() {
        val tone = readWallpaperTone()
        if (tone == wallpaperTone) return
        wallpaperTone = tone
        if (iconSettings.usesWallpaperTone()) {
            iconCache.clear()
            _iconVersion.value++
        }
    }

    /** Colour to put behind app logos, or null for each app's own background. */
    private fun backgroundColor(background: IconBackground): Int? = when (background) {
        IconBackground.App -> null
        IconBackground.White -> android.graphics.Color.WHITE
        IconBackground.Black -> android.graphics.Color.BLACK
        IconBackground.Wallpaper -> wallpaperTone
    }

    /** Foreground time per package over the last 30 days; empty without usage access. */
    private val _usage = MutableStateFlow<Map<String, Long>>(emptyMap())
    val usage: StateFlow<Map<String, Long>> = _usage

    private val _usageAccess = MutableStateFlow(false)
    val usageAccess: StateFlow<Boolean> = _usageAccess

    /** Re-reads usage access and statistics; called whenever the launcher comes back to the front. */
    fun refreshUsage() {
        scope.launch(Dispatchers.IO) {
            val allowed = hasUsageAccess()
            _usageAccess.value = allowed
            if (!allowed) {
                _usage.value = emptyMap()
                return@launch
            }
            val stats = context.getSystemService(UsageStatsManager::class.java)
            val end = System.currentTimeMillis()
            _usage.value = runCatching {
                stats.queryAndAggregateUsageStats(end - USAGE_WINDOW_MS, end)
                    .mapValues { it.value.totalTimeInForeground }
            }.getOrDefault(emptyMap())
        }
    }

    fun hasUsageAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        return when (ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), context.packageName)) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_DEFAULT ->
                context.checkSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
            else -> false
        }
    }

    fun openUsageAccessSettings() {
        val forApp = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${context.packageName}"))
        if (!start(forApp)) start(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    /**
     * Opens clearlauncher's settings, on [screen] (SettingsActivity.SCREEN_…) if given, always
     * fresh: settings left with the home button keep their task, and starting into that task
     * would only bring it back on its last page, without the wanted [screen].
     */
    fun openSettings(screen: String? = null) {
        val intent = Intent(context, eu.clearlauncher.app.settings.SettingsActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (screen != null) intent.putExtra(eu.clearlauncher.app.settings.SettingsActivity.EXTRA_SCREEN, screen)
        start(intent)
    }

    fun openSystemSettings() {
        start(Intent(Settings.ACTION_SETTINGS))
    }

    fun openPlayStore(): Boolean =
        context.packageManager.getLaunchIntentForPackage(PLAY_STORE)?.let(::start) ?: false

    /** Opens the Play Store with its results for [query]. */
    fun searchPlayStore(query: String): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=${Uri.encode(query)}&c=apps")).setPackage(PLAY_STORE))

    /** Whether the Play Store installed [key]'s app; false for work apps, which have a store of their own. */
    fun isFromPlayStore(key: AppKey): Boolean {
        if (userOf(key.userSerial) != android.os.Process.myUserHandle()) return false
        val source = runCatching { context.packageManager.getInstallSourceInfo(key.packageName) }.getOrNull()
        return source?.installingPackageName == PLAY_STORE && hasPlayStore()
    }

    /** Opens the app's own page in the Play Store. */
    fun openInPlayStore(key: AppKey): Boolean =
        start(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${key.packageName}")).setPackage(PLAY_STORE))

    fun hasPlayStore(): Boolean = context.packageManager.getLaunchIntentForPackage(PLAY_STORE) != null

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "Cannot open $intent", e)
        false
    }

    fun serialOf(user: UserHandle): Long = userManager.getSerialNumberForUser(user)

    fun userOf(serial: Long): UserHandle? = userManager.getUserForSerialNumber(serial)

    fun find(key: AppKey): AppInfo? = _apps.value.firstOrNull { it.key == key }

    /** Already loaded icon, without waiting; lets the UI skip a blank first frame. */
    fun cachedIcon(key: AppKey, shape: IconShape): ImageBitmap? = iconCache[key to shape]

    /** Colour sort keys ([iconColorKey]) of the icons as shown, filled by [loadColourKeys]. */
    private val _colourKeys = MutableStateFlow<Map<AppKey, Float>>(emptyMap())
    val colourKeys: StateFlow<Map<AppKey, Float>> = _colourKeys
    private val colourCache = ConcurrentHashMap<Pair<AppKey, IconShape>, Float>()
    @Volatile
    private var colourVersion = -1

    /** Works out the colour of every app's icon in [shape] for the drawer's "By colour" order. */
    suspend fun loadColourKeys(apps: List<AppInfo>, shape: IconShape) {
        val version = _iconVersion.value
        if (version != colourVersion) {
            colourCache.clear()
            colourVersion = version
        }
        val keys = withContext(Dispatchers.Default) {
            apps.associate { app ->
                val cacheKey = app.key to shape
                app.key to (colourCache[cacheKey] ?: iconSample(app.key, shape)?.let { pixels ->
                    iconColorKey(pixels).also { colourCache[cacheKey] = it }
                } ?: Float.MAX_VALUE)
            }
        }
        _colourKeys.value = keys
    }

    /** The pixels of an icon as shown, scaled down to work out its colour. */
    private suspend fun iconSample(key: AppKey, shape: IconShape): IntArray? = icon(key, COLOUR_ICON_PX, shape)?.let { bitmap ->
        val small = Bitmap.createScaledBitmap(
            bitmap.asAndroidBitmap().copy(Bitmap.Config.ARGB_8888, false), COLOUR_SAMPLE_PX, COLOUR_SAMPLE_PX, true,
        )
        IntArray(COLOUR_SAMPLE_PX * COLOUR_SAMPLE_PX).also {
            small.getPixels(it, 0, COLOUR_SAMPLE_PX, 0, 0, COLOUR_SAMPLE_PX, COLOUR_SAMPLE_PX)
        }
    }

    /** Main colours per [iconVersion]; an icon without a clear one is kept as [NO_COLOUR]. */
    private val mainColours = ConcurrentHashMap<Triple<AppKey, IconShape, Int>, Int>()

    /** The strongest colour of the app's icon as shown, for its dot; null without a clear one. */
    suspend fun mainColor(key: AppKey, shape: IconShape): Int? {
        val version = _iconVersion.value
        val cacheKey = Triple(key, shape, version)
        mainColours[cacheKey]?.let { return it.takeIf { c -> c != NO_COLOUR } }
        val pixels = withContext(Dispatchers.Default) { iconSample(key, shape) } ?: return null
        val color = iconMainColor(pixels)
        mainColours.keys.removeIf { it.third != version }
        mainColours[cacheKey] = color ?: NO_COLOUR
        return color
    }

    suspend fun icon(key: AppKey, sizePx: Int, shape: IconShape): ImageBitmap? {
        // A cached icon is reused unless it is clearly smaller than asked for.
        iconCache[key to shape]?.let { if (it.width >= sizePx * 0.9f) return it }
        val version = _iconVersion.value
        val settings = iconSettings
        return withContext(Dispatchers.Default) {
            val user = userOf(key.userSerial) ?: return@withContext null
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(componentOf(key))
            val info = runCatching { launcherApps.resolveActivity(intent, user) }.getOrNull()
                ?: return@withContext null
            val density = context.resources.displayMetrics.densityDpi
            val filter = settings.pack?.takeIf(iconPacks::isInstalled)?.let { iconPacks.filter(it) }
            val source = iconSource(
                key, settings,
                isInstalled = iconPacks::isInstalled,
                packEntry = { pack, component -> if (pack == settings.pack) filter?.components?.get(component) else null },
                hasTemplate = { filter?.hasTemplate() == true },
            )
            val fromPack = when (source) {
                is IconSource.Image -> customIcons.load(source.file)?.let { shapedBitmap(it, shape, sizePx) }
                is IconSource.PackDrawable -> iconPacks.loadDrawable(source.pack, source.drawable, sizePx)
                is IconSource.Template -> filter?.let {
                    iconPacks.applyTemplate(info.getIcon(density), it, source.pack, key.packageName, sizePx)
                }
                IconSource.Original -> null
            }
            val ground = if (fromPack == null) backgroundColor(settings.backgroundFor(key)) else null
            // A colour chosen for this one app is kept even if its logo is hard to see on it.
            val always = settings.edits[key]?.background != null
            val bitmap = when {
                fromPack != null -> badged(fromPack, user, sizePx)
                ground != null -> shapedIcon(info.getIcon(density), shape, sizePx, user, ground, always)
                // getBadgedIcon draws adaptive icons in the system's icon shape and adds the work badge.
                shape == IconShape.System -> info.getBadgedIcon(density).toBitmap(sizePx, sizePx)
                else -> shapedIcon(info.getIcon(density), shape, sizePx, user)
            }
            // Settings that changed meanwhile would leave an outdated icon in the cache.
            bitmap.asImageBitmap().also { if (_iconVersion.value == version) {
                    // A small copy, loaded for its colour, must not replace the one on screen.
                    iconCache.merge(key to shape, it) { old, new -> if (old.width > new.width) old else new }
                }
            }
        }
    }

    /** A gallery picture cut to [shape]. */
    private fun shapedBitmap(source: Bitmap, shape: IconShape, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawPath(shape.path(sizePx.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG))
        val inside = Paint(Paint.FILTER_BITMAP_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) }
        canvas.drawBitmap(source, null, Rect(0, 0, sizePx, sizePx), inside)
        return bitmap
    }

    private fun badged(bitmap: Bitmap, user: UserHandle, sizePx: Int): Bitmap {
        if (user == android.os.Process.myUserHandle()) return bitmap
        return context.packageManager.getUserBadgedIcon(BitmapDrawable(context.resources, bitmap), user).toBitmap(sizePx, sizePx)
    }

    /**
     * Adaptive icons cut to [shape]; older icons drawn as they are. Work apps get the badge.
     * With [ground], that colour replaces the app's background, unless the logo would vanish on it ([always] skips that check).
     */
    private fun shapedIcon(icon: Drawable, shape: IconShape, sizePx: Int, user: UserHandle, ground: Int? = null, always: Boolean = false): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        icon.setBounds(0, 0, sizePx, sizePx)
        if (icon is AdaptiveIconDrawable) {
            // Fill the shape (anti-aliased), then draw the layers only where the shape is.
            // The layers are larger than the bounds; whatever lies outside the shape is dropped.
            canvas.drawPath(shape.path(sizePx.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG))
            val inside = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN) }
            canvas.saveLayer(null, inside)
            val replace = ground != null && (always || logoStandsOut(icon.logoPixels(), ground))
            icon.setBounds(0, 0, sizePx, sizePx)
            if (ground != null && replace) canvas.drawColor(ground) else icon.background?.draw(canvas)
            icon.foreground?.draw(canvas)
            canvas.restore()
        } else {
            icon.draw(canvas)
        }
        return badged(bitmap, user, sizePx)
    }

    /** The foreground layer in a small size, to judge its colours. Changes the bounds. */
    private fun AdaptiveIconDrawable.logoPixels(): IntArray {
        val size = 48
        val small = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        setBounds(0, 0, size, size)
        foreground?.draw(Canvas(small))
        return IntArray(size * size).also { small.getPixels(it, 0, size, 0, 0, size, size) }
    }

    /** The activity behind [key]; for clearlauncher itself the entry of the app icon chosen now. */
    private fun componentOf(key: AppKey): ComponentName =
        if (key.packageName == context.packageName && key.className == OWN_KEY_CLASS) {
            AppIcon.current(context).component(context)
        } else {
            ComponentName(key.packageName, key.className)
        }

    fun launch(key: AppKey, bounds: Rect?) {
        if (key.packageName == context.packageName) {
            // clearlauncher in its own drawer opens its settings.
            openSettings()
            return
        }
        val user = userOf(key.userSerial) ?: return
        try {
            launcherApps.startMainActivity(ComponentName(key.packageName, key.className), user, bounds, null)
        } catch (e: Exception) {
            Log.w(TAG, "Cannot launch $key", e)
        }
    }

    fun openAppInfo(key: AppKey, bounds: Rect?) {
        val user = userOf(key.userSerial) ?: return
        runCatching {
            launcherApps.startAppDetailsActivity(componentOf(key), user, bounds, null)
        }
    }

    fun uninstall(key: AppKey) {
        val user = userOf(key.userSerial) ?: return
        val intent = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", key.packageName, null))
            .putExtra(Intent.EXTRA_USER, user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No uninstaller", e)
        }
    }

    /** App shortcuts; empty unless clearlauncher is the default home app. */
    fun shortcuts(key: AppKey): List<ShortcutInfo> {
        val user = userOf(key.userSerial) ?: return emptyList()
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(key.packageName)
            .setActivity(componentOf(key))
            .setQueryFlags(SHORTCUT_FLAGS)
        return runCatching { launcherApps.getShortcuts(query, user).orEmpty() }.getOrDefault(emptyList())
            .filter { it.isOffered }
            .sortedWith(compareBy<ShortcutInfo> { if (it.isDeclaredInManifest) 0 else 1 }.thenBy { it.rank })
            .take(4)
    }

    /** What [allShortcuts] depends on; as long as it stays the same, the shortcuts need not be read again. */
    private data class ShortcutsKey(val apps: List<AppInfo>, val version: Int, val users: List<UserHandle>)

    @Volatile
    private var shortcutCache: Pair<ShortcutsKey, List<Pair<ShortcutEntry, ShortcutInfo>>>? = null

    /**
     * The shortcuts of all apps for the search, empty unless clearlauncher is the default home app.
     * Those of a paused or still locked work profile are left out. Reads from the system, so not on the main thread.
     */
    fun allShortcuts(): List<Pair<ShortcutEntry, ShortcutInfo>> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val users = launcherApps.profiles.filter { !userManager.isQuietModeEnabled(it) && userManager.isUserUnlocked(it) }
        val key = ShortcutsKey(_apps.value, shortcutVersion.get(), users)
        // The same list object, not an equal one: comparing all apps would cost more than it saves.
        shortcutCache?.let { (cached, found) ->
            if (cached.apps === key.apps && cached.version == key.version && cached.users == key.users) return found
        }
        val byPackage = key.apps.groupBy { it.key.packageName to it.user }
        val query = LauncherApps.ShortcutQuery().setQueryFlags(SHORTCUT_FLAGS)
        val found = users.flatMap { user ->
            runCatching { launcherApps.getShortcuts(query, user).orEmpty() }.getOrDefault(emptyList())
                .filter { it.isOffered }
                .sortedWith(compareBy<ShortcutInfo> { if (it.isDeclaredInManifest) 0 else 1 }.thenBy { it.rank })
                .mapNotNull { shortcut ->
                    val apps = byPackage[shortcut.`package` to user] ?: return@mapNotNull null
                    val app = apps.firstOrNull { it.component == shortcut.activity } ?: apps.first()
                    val short = shortcut.shortLabel?.toString() ?: return@mapNotNull null
                    ShortcutEntry(app.key, app.label, short, shortcut.longLabel?.toString(), shortcut.id) to shortcut
                }
        }
        shortcutCache = key to found
        return found
    }

    /** Whether the app offers this shortcut now; a pinned one it has withdrawn does not count. */
    private val ShortcutInfo.isOffered get() = isEnabled && (isDynamic || isDeclaredInManifest)

    suspend fun shortcutIcon(shortcut: ShortcutInfo, sizePx: Int): ImageBitmap? = withContext(Dispatchers.Default) {
        runCatching {
            launcherApps.getShortcutIconDrawable(shortcut, context.resources.displayMetrics.densityDpi)
                ?.toBitmap(sizePx, sizePx)?.asImageBitmap()
        }.getOrNull()
    }

    fun startShortcut(shortcut: ShortcutInfo, bounds: Rect?) {
        runCatching { launcherApps.startShortcut(shortcut, bounds, Bundle.EMPTY) }
            .onFailure { Log.w(TAG, "Cannot start shortcut", it) }
    }

    /** clearlauncher's own entry in the app list; it opens the settings. */
    fun ownApp(): AppKey? =
        _apps.value.firstOrNull { !it.isWork && it.component.packageName == context.packageName }?.key

    /**
     * The device's default apps for a dock of [size] places: phone, messages, browser and
     * camera; the Play Store only from five places on (it is also next to the drawer's search).
     */
    fun defaultDock(size: Int): List<AppKey?> {
        val phone = defaultFor(Intent(Intent.ACTION_DIAL))
        val sms = appFor(Telephony.Sms.getDefaultSmsPackage(context))
            ?: defaultFor(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")))
        val browser = defaultFor(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE))
        val camera = defaultFor(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        val apps = if (size >= 5) listOf(phone, sms, appFor(PLAY_STORE), browser, camera) else listOf(phone, sms, browser, camera)
        return (apps + List(size) { null }).take(size)
    }

    /**
     * Calendar, maps, photos and calculator for the row above the dock. Email and music are left
     * out: Android has no real default for them, so it would often be the wrong app.
     */
    fun defaultHomeApps(): List<AppKey?> = listOf(
        Intent.CATEGORY_APP_CALENDAR,
        Intent.CATEGORY_APP_MAPS,
        Intent.CATEGORY_APP_GALLERY,
        Intent.CATEGORY_APP_CALCULATOR,
    ).map(::defaultForCategory)

    /** Clock, contacts and settings, in this order: they fill the row where one of [defaultHomeApps] is missing. */
    fun spareHomeApps(): List<AppKey?> = listOf(
        defaultFor(Intent(AlarmClock.ACTION_SHOW_ALARMS)),
        defaultForCategory(Intent.CATEGORY_APP_CONTACTS),
        defaultFor(Intent(Settings.ACTION_SETTINGS)),
    )

    private fun defaultForCategory(category: String): AppKey? =
        defaultFor(Intent(Intent.ACTION_MAIN).addCategory(category), flags = 0)

    private fun appFor(packageName: String?): AppKey? =
        packageName?.let { pkg -> _apps.value.firstOrNull { !it.isWork && it.component.packageName == pkg }?.key }

    /** The app Android opens for [intent]. */
    private fun defaultFor(intent: Intent, flags: Int = PackageManager.MATCH_DEFAULT_ONLY): AppKey? {
        val pm = context.packageManager
        appFor(pm.resolveActivity(intent, flags)?.activityInfo?.packageName)?.let { return it }
        // No default chosen yet (resolver dialog): take the first handler.
        return pm.queryIntentActivities(intent, flags).firstNotNullOfOrNull { appFor(it.activityInfo.packageName) }
    }

    companion object {
        private const val SHORTCUT_FLAGS = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
        private const val TAG = "AppRepository"
        /** Key of clearlauncher's own entry whatever its app icon (layouts saved before 2026-12-17 used it too). */
        const val OWN_KEY_CLASS = "eu.clearlauncher.app.MainActivity"
        private const val PLAY_STORE = "com.android.vending"
        private const val COLOUR_ICON_PX = 96
        /** Transparent, which a main colour never is. */
        private const val NO_COLOUR = 0
        private const val COLOUR_SAMPLE_PX = 24
        private const val USAGE_WINDOW_MS = 30L * 24 * 60 * 60 * 1000
    }
}
