package eu.clearlauncher.app.settings

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.searchable
import eu.clearlauncher.app.model.GlassKind
import eu.clearlauncher.app.model.Layout
import eu.clearlauncher.app.model.drawerGlass
import eu.clearlauncher.app.model.usesGlass
import eu.clearlauncher.app.ui.BackupSymbol
import eu.clearlauncher.app.ui.FontSymbol
import eu.clearlauncher.app.ui.PhoneSymbol
import eu.clearlauncher.app.ui.WallpaperSymbol
import kotlinx.coroutines.delay

/**
 * One row of the settings that the search can find: its page ([screen], and [area] on the
 * appearance page), its name and the words people may search it by (`search_<name>`, comma-separated).
 * [page] rows are the main page's entries: they open their page instead of pointing at a row.
 */
internal enum class SettingId(
    val screen: Screen,
    val area: Area?,
    @param:StringRes val title: Int,
    @param:StringRes val keywords: Int,
    val page: Boolean = false,
) {
    // Entries of the main page
    Wallpaper(Screen.Wallpaper, null, R.string.wallpaper, R.string.search_wallpaper, page = true),
    Agenda(Screen.Agenda, null, R.string.agenda, R.string.search_agenda, page = true),
    Font(Screen.Font, null, R.string.font, R.string.search_font, page = true),
    Icons(Screen.Look, Area.Icons, R.string.icons, R.string.search_icons, page = true),
    Homescreen(Screen.Look, Area.Home, R.string.homescreen, R.string.search_homescreen, page = true),
    Dock(Screen.Look, Area.Dock, R.string.dock, R.string.search_dock, page = true),
    Folders(Screen.Look, Area.Folder, R.string.folders, R.string.search_folders, page = true),
    Drawer(Screen.Look, Area.Drawer, R.string.app_drawer, R.string.search_drawer, page = true),
    Glass(Screen.Look, Area.Glass, R.string.glass, R.string.search_glass, page = true),
    // Not a page: a row of the main page itself, which asks before it resets.
    ResetAppearance(Screen.Main, null, R.string.reset_look, R.string.search_reset_appearance),
    // Section "Sperren" of the main page, above "Sichern & Wiederherstellen".
    LockHome(Screen.Main, null, R.string.lock_home, R.string.search_lock_home),
    LockSettings(Screen.Main, null, R.string.lock_settings, R.string.search_lock_settings),
    Backup(Screen.Backup, null, R.string.backup, R.string.search_backup, page = true),
    AppIcon(Screen.AppIcon, null, R.string.app_icon, R.string.search_app_icon, page = true),
    UpdateCheck(Screen.Main, null, R.string.update_check, R.string.search_update_check),
    // The page behind the (i) at the top right: version, developer, website, privacy, licenses.
    Info(Screen.Info, null, R.string.info_page_title, R.string.search_info, page = true),

    // Icons
    IconPack(Screen.Look, Area.Icons, R.string.icon_pack, R.string.search_icon_pack),
    IconPackFallback(Screen.Look, Area.Icons, R.string.icon_pack_fallback, R.string.search_icon_pack_fallback),
    IconBackground(Screen.Look, Area.Icons, R.string.background, R.string.search_icon_background),
    IconSize(Screen.Look, Area.Icons, R.string.icon_size, R.string.search_icon_size),
    IconShape(Screen.Look, Area.Icons, R.string.icon_shape, R.string.search_icon_shape),
    IconLabels(Screen.Look, Area.Icons, R.string.labels, R.string.search_icon_labels),
    NotificationDots(Screen.Look, Area.Icons, R.string.notification_dots, R.string.search_notification_dots),
    IconsApply(Screen.Look, Area.Icons, R.string.icons_apply, R.string.search_icons_apply),

    // Homescreen
    HomeColumns(Screen.Look, Area.Home, R.string.columns, R.string.search_home_columns),
    HomeRows(Screen.Look, Area.Home, R.string.rows, R.string.search_home_rows),
    HomeIconSize(Screen.Look, Area.Home, R.string.icon_size, R.string.search_home_icon_size),
    HomeIconShape(Screen.Look, Area.Home, R.string.icon_shape, R.string.search_home_icon_shape),
    HomeLabels(Screen.Look, Area.Home, R.string.labels, R.string.search_home_labels),
    HomeMarginH(Screen.Look, Area.Home, R.string.margin_horizontal, R.string.search_home_margin_h),
    HomeMarginV(Screen.Look, Area.Home, R.string.margin_top, R.string.search_home_margin_v),
    CornerRadius(Screen.Look, Area.Home, R.string.corner_radius, R.string.search_corner_radius),
    PageIndicator(Screen.Look, Area.Home, R.string.page_indicator, R.string.search_page_indicator),

    // Dock
    DockShow(Screen.Look, Area.Dock, R.string.dock_show, R.string.search_dock_show),
    DockFollowGrid(Screen.Look, Area.Dock, R.string.dock_follow_grid, R.string.search_dock_follow_grid),
    DockSlots(Screen.Look, Area.Dock, R.string.slots, R.string.search_dock_slots),
    DockMarginH(Screen.Look, Area.Dock, R.string.margin_horizontal, R.string.search_dock_margin_h),
    DockMarginV(Screen.Look, Area.Dock, R.string.margin_vertical, R.string.search_dock_margin_v),
    DockIconSizeLikeHome(Screen.Look, Area.Dock, R.string.dock_icon_size, R.string.search_dock_icon_size_like_home),
    DockIconSize(Screen.Look, Area.Dock, R.string.icon_size, R.string.search_dock_icon_size),
    DockBackground(Screen.Look, Area.Dock, R.string.background, R.string.search_dock_background),
    DockColor(Screen.Look, Area.Dock, R.string.color, R.string.search_dock_color),
    DockOpacity(Screen.Look, Area.Dock, R.string.opacity, R.string.search_dock_opacity),

    // Folders
    FolderPreview(Screen.Look, Area.Folder, R.string.preview, R.string.search_folder_preview),
    FolderBackground(Screen.Look, Area.Folder, R.string.background, R.string.search_folder_background),
    FolderOpacity(Screen.Look, Area.Folder, R.string.opacity, R.string.search_folder_opacity),
    FolderColumns(Screen.Look, Area.Folder, R.string.columns, R.string.search_folder_columns),

    // App drawer
    DrawerBackground(Screen.Look, Area.Drawer, R.string.background, R.string.search_drawer_background),
    DrawerDim(Screen.Look, Area.Drawer, R.string.drawer_dim, R.string.search_drawer_dim),
    DrawerColor(Screen.Look, Area.Drawer, R.string.color, R.string.search_drawer_color),
    DrawerOpacity(Screen.Look, Area.Drawer, R.string.opacity, R.string.search_drawer_opacity),
    DrawerLikeHome(Screen.Look, Area.Drawer, R.string.like_homescreen, R.string.search_drawer_like_home),
    DrawerColumns(Screen.Look, Area.Drawer, R.string.columns, R.string.search_drawer_columns),
    DrawerMarginH(Screen.Look, Area.Drawer, R.string.margin_horizontal, R.string.search_drawer_margin_h),
    DrawerMarginV(Screen.Look, Area.Drawer, R.string.margin_vertical, R.string.search_drawer_margin_v),
    DrawerIconSize(Screen.Look, Area.Drawer, R.string.icon_size, R.string.search_drawer_icon_size),
    DrawerIconShape(Screen.Look, Area.Drawer, R.string.icon_shape, R.string.search_drawer_icon_shape),
    DrawerLabels(Screen.Look, Area.Drawer, R.string.labels, R.string.search_drawer_labels),
    DrawerLabelDetails(Screen.Look, Area.Drawer, R.string.label_details, R.string.search_drawer_label_details),
    DrawerScrollbar(Screen.Look, Area.Drawer, R.string.drawer_scrollbar, R.string.search_drawer_scrollbar),
    DrawerFromBottom(Screen.Look, Area.Drawer, R.string.drawer_from_bottom, R.string.search_drawer_from_bottom),
    DrawerKeyboard(Screen.Look, Area.Drawer, R.string.drawer_keyboard, R.string.search_drawer_keyboard),
    SearchContacts(Screen.Look, Area.Drawer, R.string.search_contacts, R.string.search_search_contacts),
    AppsHide(Screen.Look, Area.Drawer, R.string.apps_hide, R.string.search_apps_hide),
    AppsHideHome(Screen.Look, Area.Drawer, R.string.apps_hide_home, R.string.search_apps_hide_home),
    AppsPrivate(Screen.Look, Area.Drawer, R.string.apps_private, R.string.search_apps_private),
    AppsReset(Screen.Look, Area.Drawer, R.string.apps_reset, R.string.search_apps_reset),

    // Glass
    GlassKind(Screen.Look, Area.Glass, R.string.glass_kind, R.string.search_glass_kind),
    GlassBlur(Screen.Look, Area.Glass, R.string.blur, R.string.search_glass_blur),
    GlassTint(Screen.Look, Area.Glass, R.string.tint, R.string.search_glass_tint),
    GlassOpacity(Screen.Look, Area.Glass, R.string.opacity, R.string.search_glass_opacity),

    // Font, wallpaper, agenda, backup
    FontOwn(Screen.Font, null, R.string.font_own, R.string.search_font_own),
    WallpaperOther(Screen.Wallpaper, null, R.string.wallpaper_other, R.string.search_wallpaper_other),
    AgendaPage(Screen.Agenda, null, R.string.agenda_page, R.string.search_agenda_page),
    LockAgenda(Screen.Agenda, null, R.string.lock_agenda, R.string.search_lock_agenda),
    Cleartasks(Screen.Agenda, null, R.string.cleartasks, R.string.search_cleartasks),
    GoogleTasks(Screen.Agenda, null, R.string.google_tasks, R.string.search_google_tasks),
    Calendars(Screen.Agenda, null, R.string.calendars, R.string.search_calendars),
    BackupSave(Screen.Backup, null, R.string.backup_save, R.string.search_backup_save),
    BackupRestore(Screen.Backup, null, R.string.restore, R.string.search_backup_restore),
    AppIconChoice(Screen.AppIcon, null, R.string.app_icon_variants, R.string.search_app_icon_choice),
}

/** Whether the row is on its page now: the same conditions as in the page itself. */
internal fun SettingId.visible(layout: Layout, glassShown: Boolean): Boolean {
    val a = layout.appearance
    val dock = a.dock
    return when (this) {
        SettingId.IconPackFallback -> a.iconPack != null
        SettingId.DockFollowGrid, SettingId.DockIconSizeLikeHome, SettingId.DockBackground, SettingId.DockMarginH -> dock.enabled
        // Above and below the dock's background only; without it the slider would do nothing.
        SettingId.DockMarginV -> dock.enabled && dock.background
        SettingId.DockSlots -> dock.enabled && !dock.followGrid
        SettingId.DockIconSize -> dock.enabled && dock.iconPercent != null
        // On glass the dock has the glass's tint.
        SettingId.DockColor, SettingId.DockOpacity -> dock.enabled && dock.background && !glassShown
        SettingId.DrawerDim -> a.drawerGlass() != GlassKind.Off
        SettingId.DrawerColor, SettingId.DrawerOpacity -> a.drawerGlass() == GlassKind.Off
        SettingId.DrawerColumns, SettingId.DrawerIconSize, SettingId.DrawerIconShape, SettingId.DrawerLabels -> !a.drawerSameAsHome
        SettingId.DrawerLabelDetails -> a.drawerSameAsHome && a.home.labels
        SettingId.GlassBlur, SettingId.GlassTint, SettingId.GlassOpacity -> a.usesGlass()
        else -> true
    }
}

/** Name of the place a row is in, as on the main page; the pages themselves are in the settings. */
@get:StringRes
internal val SettingId.place: Int
    get() = if (page) R.string.settings else when (area) {
        Area.Icons -> R.string.icons
        Area.Home -> R.string.homescreen
        Area.Dock -> R.string.dock
        Area.Folder -> R.string.folders
        Area.Drawer -> R.string.app_drawer
        Area.Glass -> R.string.glass
        null -> when {
            this == SettingId.ResetAppearance || this == SettingId.UpdateCheck -> R.string.settings
            this == SettingId.LockHome || this == SettingId.LockSettings -> R.string.locks
            else -> screen.title
        }
    }

internal data class SettingEntry(val id: SettingId, val title: String, val area: String, val keywords: List<String>)

/** The rows shown right now with their texts; [text] reads a string resource. */
internal fun settingEntries(layout: Layout, glassShown: Boolean, updateCheck: Boolean, text: (Int) -> String): List<SettingEntry> =
    SettingId.entries
        .filter { it.visible(layout, glassShown) && (updateCheck || it != SettingId.UpdateCheck) }
        .map { id ->
            SettingEntry(id, text(id.title), text(id.place), text(id.keywords).split(",").map { it.trim() }.filter { it.isNotEmpty() })
        }

/** Like the drawer's search, and "ß" counts as "ss", so "Größe" and "GRÖSSE" find the same. */
private fun String.settingSearchable(): String = searchable().replace("ß", "ss")

/**
 * Rows in which every word of [query] is part of the name, a search word or the area's name.
 * Names starting with the search come first, then names containing it, then the rest; otherwise
 * the order of the pages stays.
 */
internal fun searchSettings(entries: List<SettingEntry>, query: String): List<SettingEntry> {
    val words = query.settingSearchable().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return entries.mapNotNull { entry ->
        val title = entry.title.settingSearchable()
        val keywords = entry.keywords.map { it.settingSearchable() }
        val area = entry.area.settingSearchable()
        val found = words.all { word -> word in title || word in area || keywords.any { word in it } }
        if (!found) return@mapNotNull null
        val rank = when {
            title.startsWith(words.first()) && words.all { it in title } -> 0
            words.all { it in title } -> 1
            else -> 2
        }
        rank to entry
    }.sortedBy { it.first }.map { it.second }
}

/** The row a search result leads to; its [settingAnchor] scrolls it into view and lights it up. */
@Stable
internal class SettingJump {
    var target by mutableStateOf<SettingId?>(null)
    /** Height of the scrolling part of the page shown now ([settingViewport]), 0 if unknown. */
    var viewport = 0
}

/** Marks the scrolling part of a page, so a jump knows how much room there is around the row. */
internal fun Modifier.settingViewport(): Modifier = composed {
    val jump = LocalSettingJump.current
    onSizeChanged { jump.viewport = it.height }
}

internal val LocalSettingJump = staticCompositionLocalOf { SettingJump() }

private class AnchorSize(var size: IntSize = IntSize.Zero)

/**
 * Marks the row of [id]: when a search result leads to it, the page scrolls to it and it lights
 * up briefly. The row itself always comes fully into view; below it some room for what belongs
 * to it, but only as much as fits in the page's scrolling part ([settingViewport]).
 */
internal fun Modifier.settingAnchor(id: SettingId): Modifier = composed {
    val jump = LocalSettingJump.current
    val requester = remember { BringIntoViewRequester() }
    val glow = remember { Animatable(0f) }
    val measured = remember { AnchorSize() }
    val below = LocalWindowInfo.current.containerSize.height / 4f
    val color = MaterialTheme.colorScheme.primary
    LaunchedEffect(jump, id) {
        snapshotFlow { jump.target == id }.collect { isTarget ->
            if (!isTarget) return@collect
            jump.target = null
            // Wait for the page to be laid out.
            withFrameNanos {}
            val size = measured.size
            requester.bringIntoView()
            val room = below.coerceAtMost((jump.viewport - size.height).toFloat()).coerceAtLeast(0f)
            if (room > 0f) requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + room))
            glow.animateTo(1f, tween(200))
            delay(800)
            glow.animateTo(0f, tween(1000))
        }
    }
    onSizeChanged { measured.size = it }
        .bringIntoViewRequester(requester)
        .drawBehind { if (glow.value > 0f) drawRect(color.copy(alpha = 0.16f * glow.value)) }
}

/** The search field below the main page's title; the keyboard opens only on tapping it. */
@Composable
internal fun SettingSearchField(query: String, onQuery: (String) -> Unit) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(stringResource(R.string.settings_search)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Symbol and colour of the place a row is in, as on the main page. */
private val SettingId.symbol: ImageVector
    get() = area?.symbol ?: if (this == SettingId.ResetAppearance) EraserSymbol else if (this == SettingId.LockHome || this == SettingId.LockSettings) Icons.Outlined.Lock else when (screen) {
        Screen.Wallpaper -> WallpaperSymbol
        Screen.Agenda -> Icons.Outlined.DateRange
        Screen.Font -> FontSymbol
        Screen.Backup -> BackupSymbol
        Screen.AppIcon -> PhoneSymbol
        else -> Icons.Outlined.Info
    }

private val SettingId.accent: Accent?
    get() = area?.accent ?: if (this == SettingId.ResetAppearance) Accent.Orange else when (screen) {
        Screen.Wallpaper -> Accent.Green
        Screen.Agenda -> Accent.Red
        Screen.Font, Screen.Backup -> Accent.Pink
        Screen.AppIcon -> Accent.Blue
        else -> null
    }

/** The rows found for the search, each with its name and place; tapping one leads to it. */
@Composable
internal fun SettingResults(results: List<SettingEntry>, onOpen: (SettingId) -> Unit) {
    val colors = MaterialTheme.colorScheme
    if (results.isEmpty()) {
        Text(
            stringResource(R.string.settings_search_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
        )
        return
    }
    results.forEach { entry ->
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onOpen(entry.id) }
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                entry.id.symbol,
                contentDescription = null,
                tint = entry.id.accent?.color() ?: colors.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(24.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(entry.area, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}
