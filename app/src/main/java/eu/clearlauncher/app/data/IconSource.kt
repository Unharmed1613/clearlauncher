package eu.clearlauncher.app.data

import eu.clearlauncher.app.model.AppEdit
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.CustomIcon
import eu.clearlauncher.app.model.IconBackground
import eu.clearlauncher.app.model.Layout
import java.text.Normalizer

/** Everything that decides which icon and name an app gets, taken from the layout. */
data class IconSettings(
    val pack: String?,
    val fallback: Boolean,
    val edits: Map<AppKey, AppEdit>,
    val background: IconBackground = IconBackground.App,
)

/** The background of [app]'s normal icon: its own choice, or else the one for all apps. */
fun IconSettings.backgroundFor(app: AppKey): IconBackground = edits[app]?.background ?: background

/** Whether any icon has to be redrawn when the wallpaper's colours change. */
fun IconSettings.usesWallpaperTone(): Boolean =
    background == IconBackground.Wallpaper || edits.values.any { it.background == IconBackground.Wallpaper }

fun Layout.iconSettings(): IconSettings =
    IconSettings(appearance.iconPack, appearance.iconPackFallback, appEdits.associateBy { it.app }, appearance.iconBackground)

/** Where an app's icon comes from. */
sealed interface IconSource {
    data class Image(val file: String) : IconSource
    data class PackDrawable(val pack: String, val drawable: String) : IconSource
    data class Template(val pack: String) : IconSource
    data object Original : IconSource
}

/**
 * The icon [app] gets: its own picture, its own pack icon, the global pack's icon, the global
 * pack's template (if [IconSettings.fallback] and the pack has one) or its own. Packs that are
 * not installed are skipped.
 */
fun iconSource(
    app: AppKey,
    settings: IconSettings,
    isInstalled: (String) -> Boolean,
    packEntry: (String, ComponentKey) -> String?,
    hasTemplate: (String) -> Boolean,
): IconSource {
    when (val own = settings.edits[app]?.icon) {
        is CustomIcon.Image -> return IconSource.Image(own.file)
        is CustomIcon.Pack -> if (isInstalled(own.pack)) return IconSource.PackDrawable(own.pack, own.drawable)
        null -> Unit
    }
    val pack = settings.pack?.takeIf(isInstalled) ?: return IconSource.Original
    packEntry(pack, ComponentKey(app.packageName, app.className))?.let { return IconSource.PackDrawable(pack, it) }
    return if (settings.fallback && hasTemplate(pack)) IconSource.Template(pack) else IconSource.Original
}

/** Lower case without accents, for searching. */
fun String.searchable(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/** Whether an app shown as [label] (its own name [originalLabel]) matches the search [query]. */
fun matchesQuery(label: String, originalLabel: String, query: String): Boolean {
    val q = query.trim().searchable()
    return label.searchable().contains(q) || originalLabel.searchable().contains(q)
}
