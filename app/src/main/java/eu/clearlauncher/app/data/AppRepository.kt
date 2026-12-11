package eu.clearlauncher.app.data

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
import android.provider.MediaStore
import android.provider.Telephony
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import eu.clearlauncher.app.model.AppKey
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

data class AppInfo(
    val key: AppKey,
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    val isWork: Boolean,
    val isSystem: Boolean,
)

/** All launchable apps of all profiles, kept current through [LauncherApps.Callback]. */
class AppRepository(private val context: Context, private val scope: CoroutineScope) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val iconCache = ConcurrentHashMap<AppKey, ImageBitmap>()

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps

    /** Emits (packageName, userSerial) when a package is uninstalled. */
    private val _removed = MutableSharedFlow<Pair<String, Long>>(extraBufferCapacity = 16)
    val removed: SharedFlow<Pair<String, Long>> = _removed

    /** Bumped whenever icons may have changed, so the UI reloads them. */
    private val _iconVersion = MutableStateFlow(0)
    val iconVersion: StateFlow<Int> = _iconVersion

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            _removed.tryEmit(packageName to serialOf(user))
            reload(packageName)
        }
        override fun onPackageAdded(packageName: String, user: UserHandle) = reload(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = reload(packageName)
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload(*packageNames)
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = reload(*packageNames)
    }

    init {
        launcherApps.registerCallback(callback)
        reload()
    }

    fun reload(vararg changedPackages: String) {
        iconCache.keys.removeAll { it.packageName in changedPackages }
        if (changedPackages.isNotEmpty()) _iconVersion.value++
        scope.launch(Dispatchers.Default) {
            val collator = Collator.getInstance()
            val list = launcherApps.profiles.flatMap { user ->
                val serial = serialOf(user)
                val isWork = user != android.os.Process.myUserHandle()
                launcherApps.getActivityList(null, user).map { info ->
                    AppInfo(
                        key = AppKey(info.componentName.packageName, info.componentName.className, serial),
                        label = info.label.toString().trim(),
                        component = info.componentName,
                        user = user,
                        isWork = isWork,
                        isSystem = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                            (info.applicationInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0,
                    )
                }
            }.filter { it.component.packageName != context.packageName }
                .sortedWith(compareBy<AppInfo> { it.isWork }.thenBy(collator) { it.label })
            _apps.value = list
        }
    }

    fun serialOf(user: UserHandle): Long = userManager.getSerialNumberForUser(user)

    fun userOf(serial: Long): UserHandle? = userManager.getUserForSerialNumber(serial)

    fun find(key: AppKey): AppInfo? = _apps.value.firstOrNull { it.key == key }

    /** Already loaded icon, without waiting; lets the UI skip a blank first frame. */
    fun cachedIcon(key: AppKey): ImageBitmap? = iconCache[key]

    suspend fun icon(key: AppKey, sizePx: Int): ImageBitmap? {
        iconCache[key]?.let { return it }
        return withContext(Dispatchers.Default) {
            val user = userOf(key.userSerial) ?: return@withContext null
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(ComponentName(key.packageName, key.className))
            val info = runCatching { launcherApps.resolveActivity(intent, user) }.getOrNull()
                ?: return@withContext null
            // getBadgedIcon draws adaptive icons in the system's icon shape and adds the work badge.
            val drawable = info.getBadgedIcon(context.resources.displayMetrics.densityDpi)
            drawable.toBitmap(sizePx, sizePx).asImageBitmap().also { iconCache[key] = it }
        }
    }

    fun launch(key: AppKey, bounds: Rect?) {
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
            launcherApps.startAppDetailsActivity(ComponentName(key.packageName, key.className), user, bounds, null)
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
            .setActivity(ComponentName(key.packageName, key.className))
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
            )
        return runCatching { launcherApps.getShortcuts(query, user).orEmpty() }.getOrDefault(emptyList())
            .filter { it.isEnabled && (it.isDynamic || it.isDeclaredInManifest) }
            .sortedWith(compareBy<ShortcutInfo> { if (it.isDeclaredInManifest) 0 else 1 }.thenBy { it.rank })
            .take(4)
    }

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

    /** Default dock on first start: phone, SMS, Play Store, browser, camera. */
    fun defaultDock(): List<AppKey?> {
        val pm = context.packageManager
        val personal = _apps.value.filter { !it.isWork }
        fun appFor(packageName: String?): AppKey? =
            packageName?.let { pkg -> personal.firstOrNull { it.component.packageName == pkg }?.key }
        fun defaultFor(intent: Intent): AppKey? {
            val resolved = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            appFor(resolved)?.let { return it }
            // No default chosen yet (resolver dialog): take the first handler.
            return pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .firstNotNullOfOrNull { appFor(it.activityInfo.packageName) }
        }
        return listOf(
            defaultFor(Intent(Intent.ACTION_DIAL)),
            appFor(Telephony.Sms.getDefaultSmsPackage(context))
                ?: defaultFor(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))),
            appFor("com.android.vending"),
            defaultFor(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)),
            defaultFor(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        )
    }

    companion object {
        private const val TAG = "AppRepository"
    }
}
