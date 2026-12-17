package eu.clearlauncher.app.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.StringRes
import eu.clearlauncher.app.MainActivity
import eu.clearlauncher.app.R

/**
 * clearlauncher's own app icon, chosen in the settings (2026-12-17). Each variant is one
 * activity-alias of [MainActivity] with the launcher category (AndroidManifest.xml); exactly one
 * of them is enabled. Other home apps show clearlauncher with that alias's icon.
 */
enum class AppIcon(private val alias: String, @param:StringRes val label: Int, val icon: Int) {
    Original("LauncherOriginal", R.string.app_icon_original, R.mipmap.ic_launcher),
    OriginalDark("LauncherOriginalDark", R.string.app_icon_original_dark, R.mipmap.ic_launcher_original_dark),
    Minimal("LauncherMinimal", R.string.app_icon_minimal, R.mipmap.ic_launcher_minimal),
    MinimalDark("LauncherMinimalDark", R.string.app_icon_minimal_dark, R.mipmap.ic_launcher_minimal_dark);

    /** The class name is the same in every build; the package name is not (".playtest"). */
    val className: String get() = "eu.clearlauncher.app.$alias"

    fun component(context: Context) = ComponentName(context.packageName, className)

    companion object {
        /** The enabled variant; the manifest enables [Original] until another is chosen. */
        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            return entries.firstOrNull { variant ->
                when (pm.getComponentEnabledSetting(variant.component(context))) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> variant == Original
                    else -> false
                }
            } ?: Original
        }

        /**
         * Enables [chosen] and disables the others, without restarting clearlauncher. The new entry
         * comes first, so there is never a moment without one.
         */
        fun choose(context: Context, chosen: AppIcon) {
            val pm = context.packageManager
            val flags = PackageManager.DONT_KILL_APP
            pm.setComponentEnabledSetting(chosen.component(context), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, flags)
            entries.filter { it != chosen }.forEach {
                pm.setComponentEnabledSetting(it.component(context), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, flags)
            }
        }

        /**
         * Whether [className] is clearlauncher's own drawer entry under any icon. Such entries share
         * one key ([MainActivity]), so clearlauncher on the home screen or in the dock keeps its
         * place when the icon changes.
         */
        fun isOwnEntry(className: String) = className == MainActivity::class.java.name || entries.any { it.className == className }
    }
}
