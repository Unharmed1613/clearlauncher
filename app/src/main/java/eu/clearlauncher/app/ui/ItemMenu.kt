package eu.clearlauncher.app.ui

import androidx.compose.ui.res.stringResource
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.model.revealSecret
import eu.clearlauncher.app.model.makeSecret
import eu.clearlauncher.app.model.showInDrawer
import eu.clearlauncher.app.model.hideInDrawer
import androidx.compose.material.icons.outlined.Lock
import eu.clearlauncher.app.model.unpin
import eu.clearlauncher.app.model.addPage
import eu.clearlauncher.app.model.itemsOnPage
import eu.clearlauncher.app.model.removePage
import eu.clearlauncher.app.model.pin
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.addPathNodes
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.pm.ShortcutInfo
import eu.clearlauncher.app.settings.SettingsActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAndroidRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.DropTarget
import eu.clearlauncher.app.model.drop
import eu.clearlauncher.app.model.removeItem
import eu.clearlauncher.app.model.UndoKind
import eu.clearlauncher.app.model.item
import eu.clearlauncher.app.model.folder
import androidx.compose.runtime.SideEffect
import eu.clearlauncher.app.model.BuiltinKind
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.setBuiltinOnGlass
import eu.clearlauncher.app.model.setClockShowsAlarm
import androidx.compose.material3.Switch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp

private val BubbleCorner = 22.dp

/** What an app's menu can offer beyond its fixed rows; looked up off the main thread, all at once. */
private data class AppExtras(
    val shortcuts: List<ShortcutInfo> = emptyList(),
    val hasWidgets: Boolean = false,
    val inPlayStore: Boolean = false,
)

private fun LauncherModel.appExtras(key: AppKey, ownPackage: String) = AppExtras(
    shortcuts = apps.shortcuts(key),
    hasWidgets = key.packageName == ownPackage || widgetsOf(key).isNotEmpty(),
    inPlayStore = apps.isFromPlayStore(key),
)

@Composable
fun ItemMenu(request: MenuRequest, ui: LauncherUiState, actions: LauncherActions, drag: DragController) {
    val model = LocalLauncherModel.current
    val density = LocalDensity.current
    val gap = with(density) { BubbleGap.roundToPx() }
    val tipInset = with(density) { tipInsetPx(BubbleCorner) }
    val dismiss = { ui.menu = null }
    var tip by remember(request) { mutableStateOf(Tip(0f, true)) }
    val position = remember(request) { BubblePosition(request.anchor, gap, tipInset) { if (it != tip) tip = it } }
    val bounds = request.anchor.toAndroidRect()
    val context = LocalContext.current
    val shape = BubbleShape(BubbleCorner, tip)
    val locked by model.locks.homeLocked.collectAsState()
    // Locked: only "Entsperren" (and what does not change the homescreen) is offered.
    val unlockTitle = stringResource(R.string.unlock_home)
    val unlockText = stringResource(R.string.unlock_home_confirm)
    val unlockRow: @Composable () -> Unit = {
        MenuRow(LockOpenSymbol, stringResource(R.string.unlock)) {
            dismiss()
            actions.unlock(unlockTitle, unlockText) { model.locks.setHomeLocked(false) }
        }
    }

    Popup(popupPositionProvider = position, onDismissRequest = dismiss, properties = PopupProperties(focusable = false, dismissOnClickOutside = true)) {
        val kind = model.store.layout.collectAsState().value.appearance.glass.kind
        val glass = glassActive(kind)
        Surface(
            shape = shape,
            color = if (glass) Color.Transparent else PixelRole.Menu.color(),
            border = bubbleBorder(),
            shadowElevation = if (glass) 0.dp else 6.dp,
            modifier = Modifier.width(IntrinsicSize.Max).widthIn(min = 220.dp, max = 300.dp).glass(LocalGlass.current, shape, kind),
        ) {
          GlassContent(kind) {
            Column(Modifier.padding(bubblePadding(tip, horizontal = 0.dp, vertical = 6.dp))) {
                when (val kind = request.kind) {
                    is MenuKind.App -> {
                        val extras by produceState(AppExtras(), kind.key) {
                            value = withContext(Dispatchers.IO) { model.appExtras(kind.key, ownPackage = context.packageName) }
                        }
                        val shortcuts = extras.shortcuts
                        val storeRow: @Composable () -> Unit = {
                            if (extras.inPlayStore) MenuRow(PlayStoreSymbol, stringResource(R.string.open_in_store)) {
                                dismiss()
                                model.apps.openInPlayStore(kind.key)
                            }
                        }
                        val widgetsRow: @Composable () -> Unit = {
                            if (extras.hasWidgets) MenuRow(WidgetsSymbol, stringResource(R.string.widgets)) {
                                dismiss()
                                // The widget goes onto the homescreen: what covers it closes.
                                ui.openFolderId = null
                                ui.drawer.close()
                                ui.openWidgetPicker(kind.key)
                            }
                        }
                        MenuHeader(model.apps.find(kind.key)?.label ?: "") {
                            if (!locked) {
                                HeaderButton(Icons.Outlined.Edit, stringResource(R.string.edit)) {
                                    dismiss()
                                    ui.editAppFor = kind.key
                                }
                            }
                            HeaderButton(Icons.Outlined.Info, stringResource(R.string.app_info)) {
                                dismiss()
                                model.apps.openAppInfo(kind.key, bounds)
                            }
                        }
                        shortcuts.forEach { shortcut ->
                            ShortcutRow(shortcut) {
                                dismiss()
                                model.apps.startShortcut(shortcut, bounds)
                            }
                        }
                        if (shortcuts.isNotEmpty() && kind.source is DragSource.Drawer) {
                            HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        }
                        if (kind.source is DragSource.Drawer) {
                            val layout by model.store.layout.collectAsState()
                            // The drawer's own actions stay open while the homescreen is locked.
                            if (!locked) {
                                MenuRow(Icons.Outlined.Home, stringResource(R.string.add_to_home)) {
                                    dismiss()
                                    drag.addToHome(kind.key)
                                }
                                widgetsRow()
                            }
                            if (kind.key in layout.drawerPinned) {
                                MenuRow(PushPinSymbol, stringResource(R.string.unpin)) {
                                    dismiss()
                                    model.store.update { it.unpin(kind.key) }
                                }
                            } else {
                                MenuRow(PushPinSymbol, stringResource(R.string.pin)) {
                                    dismiss()
                                    model.store.update { it.pin(kind.key) }
                                }
                            }
                            if (kind.key in layout.drawerHidden) {
                                MenuRow(ShowSymbol, stringResource(R.string.show_in_drawer)) {
                                    dismiss()
                                    model.store.update { it.showInDrawer(kind.key) }
                                }
                            } else {
                                MenuRow(HideSymbol, stringResource(R.string.hide_in_drawer)) {
                                    dismiss()
                                    model.store.updateUndoable(UndoKind.Hidden, model.appName(kind.key)) { it.hideInDrawer(kind.key) }
                                }
                            }
                            MenuRow(Icons.Outlined.Lock, stringResource(R.string.make_private)) {
                                dismiss()
                                model.store.updateUndoable(UndoKind.Secret, null) { it.makeSecret(kind.key) }
                            }
                            storeRow()
                            if (locked) unlockRow()
                            if (model.apps.find(kind.key)?.isSystem == false) {
                                DangerSection {
                                    MenuRow(Icons.Outlined.Delete, stringResource(R.string.uninstall), danger = true) {
                                        dismiss()
                                        model.apps.uninstall(kind.key)
                                    }
                                }
                            }
                        } else if (locked) {
                            if (shortcuts.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            storeRow()
                            unlockRow()
                        } else {
                            if (shortcuts.isNotEmpty() && (extras.hasWidgets || extras.inPlayStore)) {
                                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                            }
                            widgetsRow()
                            storeRow()
                            DangerSection {
                                MenuRow(RemoveSymbol, stringResource(R.string.remove), danger = true) {
                                    dismiss()
                                    val layout = model.store.layout.value
                                    model.homeEdits.editUndoable(UndoKind.Removed, model.removedName(context, layout, kind.source)) {
                                        it.drop(kind.source, DropTarget.Remove)
                                    }
                                }
                            }
                        }
                    }
                    is MenuKind.SecretApp -> {
                        // Like the drawer's menu, minus pinning and hiding: secret apps show up nowhere else.
                        val extras by produceState(AppExtras(), kind.key) {
                            value = withContext(Dispatchers.IO) { model.appExtras(kind.key, ownPackage = context.packageName) }
                        }
                        val shortcuts = extras.shortcuts
                        val storeRow: @Composable () -> Unit = {
                            if (extras.inPlayStore) MenuRow(PlayStoreSymbol, stringResource(R.string.open_in_store)) {
                                dismiss()
                                model.apps.openInPlayStore(kind.key)
                            }
                        }
                        MenuHeader(model.apps.find(kind.key)?.label ?: "") {
                            if (!locked) {
                                HeaderButton(Icons.Outlined.Edit, stringResource(R.string.edit)) {
                                    dismiss()
                                    ui.editAppFor = kind.key
                                }
                            }
                            HeaderButton(Icons.Outlined.Info, stringResource(R.string.app_info)) {
                                dismiss()
                                model.apps.openAppInfo(kind.key, bounds)
                            }
                        }
                        shortcuts.forEach { shortcut ->
                            ShortcutRow(shortcut) {
                                dismiss()
                                model.apps.startShortcut(shortcut, bounds)
                                ui.lockSecret()
                            }
                        }
                        if (shortcuts.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        MenuRow(ShowSymbol, stringResource(R.string.remove_private)) {
                            dismiss()
                            model.store.update { it.revealSecret(kind.key) }
                        }
                        storeRow()
                        if (model.apps.find(kind.key)?.isSystem == false) {
                            DangerSection {
                                MenuRow(Icons.Outlined.Delete, stringResource(R.string.uninstall), danger = true) {
                                    dismiss()
                                    model.apps.uninstall(kind.key)
                                }
                            }
                        }
                    }
                    is MenuKind.Folder -> {
                        // Like an app's menu on the homescreen: rename and look up top, "Entfernen" in red.
                        val layout by model.store.layout.collectAsState()
                        val folder = layout.folder(kind.folderId)
                        if (folder == null) {
                            SideEffect { dismiss() }
                        } else if (locked) {
                            unlockRow()
                        } else {
                            MenuHeader(folder.displayName()) {}
                            MenuRow(Icons.Outlined.Edit, stringResource(R.string.rename)) {
                                dismiss()
                                ui.openFolderAnchor = request.anchor
                                ui.renameOpenFolder = true
                                ui.openFolderId = folder.id
                            }
                            MenuRow(Icons.Outlined.Settings, stringResource(R.string.folder_look)) {
                                dismiss()
                                context.startActivity(
                                    Intent(context, SettingsActivity::class.java)
                                        .putExtra(SettingsActivity.EXTRA_SCREEN, SettingsActivity.SCREEN_FOLDER_LOOK),
                                )
                            }
                            DangerSection {
                                MenuRow(RemoveSymbol, stringResource(R.string.remove), danger = true) {
                                    dismiss()
                                    val current = model.store.layout.value
                                    model.homeEdits.editUndoable(UndoKind.Removed, model.removedName(context, current, kind.source)) {
                                        it.drop(kind.source, DropTarget.Remove)
                                    }
                                }
                            }
                        }
                    }
                    // Neither menu changes the homescreen, so the lock does not touch them.
                    is MenuKind.Drawer -> {
                        MenuRow(SortSymbol, stringResource(R.string.sort)) {
                            dismiss()
                            ui.drawerSortRequest = true
                        }
                        MenuRow(Icons.Outlined.Info, stringResource(R.string.hidden_apps)) {
                            dismiss()
                            context.startActivity(
                                Intent(context, SettingsActivity::class.java)
                                    .putExtra(SettingsActivity.EXTRA_SCREEN, SettingsActivity.SCREEN_HIDDEN_APPS),
                            )
                        }
                        MenuRow(Icons.Outlined.Settings, stringResource(R.string.drawer_settings)) {
                            dismiss()
                            context.startActivity(
                                Intent(context, SettingsActivity::class.java)
                                    .putExtra(SettingsActivity.EXTRA_SCREEN, SettingsActivity.SCREEN_DRAWER_LOOK),
                            )
                        }
                    }
                    is MenuKind.Agenda -> {
                        MenuRow(Icons.Outlined.Add, stringResource(R.string.agenda_add_event)) {
                            dismiss()
                            context.startSafely(Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI))
                        }
                        MenuRow(Icons.Outlined.DateRange, stringResource(R.string.agenda_choose_calendars)) {
                            dismiss()
                            context.startActivity(
                                Intent(context, SettingsActivity::class.java)
                                    .putExtra(SettingsActivity.EXTRA_SETTING, eu.clearlauncher.app.settings.SettingId.Calendars.name),
                            )
                        }
                        MenuRow(Icons.Outlined.Settings, stringResource(R.string.agenda_settings)) {
                            dismiss()
                            context.startActivity(
                                Intent(context, SettingsActivity::class.java)
                                    .putExtra(SettingsActivity.EXTRA_SCREEN, SettingsActivity.SCREEN_AGENDA),
                            )
                        }
                    }
                    is MenuKind.Home -> if (locked) {
                        unlockRow()
                        MenuRow(Icons.Outlined.Settings, stringResource(R.string.settings)) {
                            dismiss()
                            actions.openSettings()
                        }
                    } else {
                        val layout by model.store.layout.collectAsState()
                        MenuRow(Icons.Outlined.Add, stringResource(R.string.widgets)) {
                            dismiss()
                            ui.openWidgetPicker()
                        }
                        MenuRow(Icons.Outlined.Home, stringResource(R.string.add_apps)) {
                            dismiss()
                            ui.addAppsPage = kind.page
                            ui.addAppsOpen = true
                        }
                        MenuRow(AddPageSymbol, stringResource(R.string.page_add)) {
                            dismiss()
                            var page = kind.page + 1
                            if (model.homeEdits.edit { current -> current.addPage(kind.page).let { (added, at) -> page = at; added } }) {
                                ui.pageRequest = page
                            }
                        }
                        // An empty page goes at once; one with items on it asks first.
                        if (layout.pageCount > 1) {
                            MenuRow(RemoveSymbol, stringResource(R.string.page_remove)) {
                                dismiss()
                                if (layout.itemsOnPage(kind.page).isEmpty()) {
                                    if (model.homeEdits.editUndoable(UndoKind.PageRemoved, null, page = kind.page) { it.removePage(kind.page) }) {
                                        ui.pageRequest = (kind.page - 1).coerceAtLeast(0)
                                    }
                                } else {
                                    ui.confirmRemovePage = kind.page
                                }
                            }
                        }
                        MenuRow(Icons.Outlined.Edit, stringResource(R.string.wallpaper)) {
                            dismiss()
                            actions.openWallpaperPicker()
                        }
                        MenuRow(Icons.Outlined.Lock, stringResource(R.string.lock_home)) {
                            dismiss()
                            model.lockHome()
                        }
                        MenuRow(Icons.Outlined.Settings, stringResource(R.string.settings)) {
                            dismiss()
                            actions.openSettings()
                        }
                    }
                    is MenuKind.Widget -> if (locked) {
                        unlockRow()
                    } else {
                        val info = remember(kind.appWidgetId) { model.widgetInfo(kind.appWidgetId) }
                        val pm = LocalContext.current.packageManager
                        val appName = remember(info) {
                            val pkg = info?.provider?.packageName
                            pkg?.let { runCatching { pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString() }.getOrNull() }
                                ?: info?.loadLabel(pm)
                                ?: ""
                        }
                        if (appName.isNotEmpty()) MenuHeader(appName) {}
                        val reconfigurable = info?.configure != null &&
                            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0
                        if (reconfigurable) {
                            MenuRow(Icons.Outlined.Settings, stringResource(R.string.settings)) {
                                dismiss()
                                ui.resizingWidgetId = null
                                actions.reconfigureWidget(kind.appWidgetId)
                            }
                        }
                        DangerSection(divider = reconfigurable) {
                            MenuRow(RemoveSymbol, stringResource(R.string.remove), danger = true) {
                                dismiss()
                                ui.resizingWidgetId = null
                                val name = appName.ifEmpty { model.store.layout.value.item(kind.itemId)?.let { model.itemName(context, it) } }
                                model.homeEdits.editUndoable(UndoKind.Removed, name) { it.removeItem(kind.itemId) }
                            }
                        }
                    }
                    is MenuKind.Builtin -> if (locked) {
                        unlockRow()
                    } else {
                        val layout by model.store.layout.collectAsState()
                        val builtin = layout.item(kind.itemId) as? BuiltinWidgetItem
                        MenuHeader(stringResource((builtin?.kind ?: BuiltinKind.Weather).nameId())) {}
                        val glassRow: @Composable () -> Unit = {
                            // Stays open, so the change shows behind the menu.
                            ToggleRow(stringResource(R.string.on_glass), checked = builtin?.onGlass == true) { on ->
                                model.homeEdits.edit { it.setBuiltinOnGlass(kind.itemId, on) }
                            }
                        }
                        when (builtin?.kind) {
                            // Calendars and lists are the same for the page and every agenda widget.
                            BuiltinKind.Agenda -> MenuRow(Icons.Outlined.Settings, stringResource(R.string.settings)) {
                                dismiss()
                                ui.resizingWidgetId = null
                                context.startActivity(
                                    Intent(context, SettingsActivity::class.java)
                                        .putExtra(SettingsActivity.EXTRA_SCREEN, SettingsActivity.SCREEN_AGENDA),
                                )
                            }
                            BuiltinKind.Clock -> {
                                glassRow()
                                ToggleRow(stringResource(R.string.alarm_show), checked = builtin.showAlarm) { on ->
                                    model.homeEdits.edit { it.setClockShowsAlarm(kind.itemId, on) }
                                }
                            }
                            BuiltinKind.Search, BuiltinKind.Battery, BuiltinKind.Music -> glassRow()
                            BuiltinKind.Photo -> MenuRow(WallpaperSymbol, stringResource(R.string.photo_choose)) {
                                dismiss()
                                ui.resizingWidgetId = null
                                actions.pickPhotos(kind.itemId)
                            }
                            BuiltinKind.Weather, null -> MenuRow(Icons.Outlined.Settings, stringResource(R.string.settings)) {
                                dismiss()
                                ui.resizingWidgetId = null
                                ui.weatherSettingsFor = kind.itemId
                            }
                        }
                        DangerSection(divider = true) {
                            MenuRow(RemoveSymbol, stringResource(R.string.remove), danger = true) {
                                dismiss()
                                ui.resizingWidgetId = null
                                val name = builtin?.let { model.itemName(context, it) }
                                model.homeEdits.editUndoable(UndoKind.Removed, name) { it.removeItem(kind.itemId) }
                            }
                        }
                        if (builtin?.kind == BuiltinKind.Weather) {
                            Text(
                                stringResource(R.string.weather_source_short),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 8.dp),
                            )
                        }
                    }
                }
            }
          }
        }
    }
}

/** The app's name on the left, small round buttons for quick actions on the right. */
@Composable
private fun MenuHeader(title: String, buttons: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(start = 18.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), content = buttons)
    }
}

/** A round icon-only button for the header. Long press shows [label] as a tooltip; TalkBack reads it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeaderButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(PixelRole.MenuRow.color())
                .clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
        }
    }
}

/** The destructive action sits alone at the bottom, under a divider. */
@Composable
private fun DangerSection(divider: Boolean = true, content: @Composable () -> Unit) {
    if (divider) HorizontalDivider(Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    content()
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, danger: Boolean = false, onClick: () -> Unit) {
    val iconTint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    val textColor = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = iconTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = textColor)
    }
}

/** A menu row with a switch on the right; the whole row toggles it. */
@Composable
private fun ToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(start = 18.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
private fun ShortcutRow(shortcut: ShortcutInfo, onClick: () -> Unit) {
    val model = LocalLauncherModel.current
    val px = with(LocalDensity.current) { 28.dp.roundToPx() }
    val icon by produceState<ImageBitmap?>(null, shortcut.id) { value = model.apps.shortcutIcon(shortcut, px) }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(28.dp)) { icon?.let { Image(it, null, Modifier.size(28.dp)) } }
        Spacer(Modifier.width(12.dp))
        Text(
            (shortcut.shortLabel ?: shortcut.longLabel ?: "").toString(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
