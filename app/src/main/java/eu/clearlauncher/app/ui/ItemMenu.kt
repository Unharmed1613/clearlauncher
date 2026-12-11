package eu.clearlauncher.app.ui

import eu.clearlauncher.app.model.revealSecret
import eu.clearlauncher.app.model.makeSecret
import eu.clearlauncher.app.model.showInDrawer
import eu.clearlauncher.app.model.hideInDrawer
import androidx.compose.material.icons.outlined.Lock
import eu.clearlauncher.app.model.unpin
import eu.clearlauncher.app.model.pin
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.addPathNodes
import android.appwidget.AppWidgetProviderInfo
import android.content.pm.ShortcutInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Places the popup above the anchor, or below it if there is no room. */
private class AnchorPosition(private val anchor: Rect, private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchor.center.x - popupContentSize.width / 2f).roundToInt()
            .coerceIn(gapPx, (windowSize.width - popupContentSize.width - gapPx).coerceAtLeast(gapPx))
        val above = anchor.top.roundToInt() - popupContentSize.height - gapPx
        val y = if (above > gapPx * 4) above else anchor.bottom.roundToInt() + gapPx
        return IntOffset(x, y.coerceAtMost(windowSize.height - popupContentSize.height))
    }
}

@Composable
fun ItemMenu(request: MenuRequest, ui: LauncherUiState, actions: LauncherActions, drag: DragController) {
    val model = LocalLauncherModel.current
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val dismiss = { ui.menu = null }
    val position = remember(request) { AnchorPosition(request.anchor, gap) }
    val bounds = request.anchor.toAndroidRect()

    Popup(popupPositionProvider = position, onDismissRequest = dismiss, properties = PopupProperties(focusable = false, dismissOnClickOutside = true)) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 6.dp,
            modifier = Modifier.width(IntrinsicSize.Max).widthIn(min = 200.dp, max = 300.dp),
        ) {
            Column(Modifier.padding(vertical = 6.dp)) {
                when (val kind = request.kind) {
                    is MenuKind.App -> {
                        val shortcuts by produceState(emptyList<ShortcutInfo>(), kind.key) {
                            value = withContext(Dispatchers.IO) { model.apps.shortcuts(kind.key) }
                        }
                        shortcuts.forEach { shortcut ->
                            ShortcutRow(shortcut) {
                                dismiss()
                                model.apps.startShortcut(shortcut, bounds)
                            }
                        }
                        if (shortcuts.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        MenuRow(Icons.Outlined.Info, "App-Info") {
                            dismiss()
                            model.apps.openAppInfo(kind.key, bounds)
                        }
                        if (model.apps.find(kind.key)?.isSystem == false) {
                            MenuRow(Icons.Outlined.Delete, "Deinstallieren") {
                                dismiss()
                                model.apps.uninstall(kind.key)
                            }
                        }
                        if (kind.source is DragSource.Drawer) {
                            val layout by model.store.layout.collectAsState()
                            if (kind.key in layout.drawerPinned) {
                                MenuRow(PushPinSymbol, "Lösen") {
                                    dismiss()
                                    model.store.update { it.unpin(kind.key) }
                                }
                            } else {
                                MenuRow(PushPinSymbol, "Oben anheften") {
                                    dismiss()
                                    model.store.update { it.pin(kind.key) }
                                }
                            }
                            if (kind.key in layout.drawerHidden) {
                                MenuRow(ShowSymbol, "Einblenden") {
                                    dismiss()
                                    model.store.update { it.showInDrawer(kind.key) }
                                }
                            } else {
                                MenuRow(HideSymbol, "Ausblenden") {
                                    dismiss()
                                    model.store.update { it.hideInDrawer(kind.key) }
                                }
                            }
                            MenuRow(Icons.Outlined.Lock, "Verstecken") {
                                dismiss()
                                model.store.update { it.makeSecret(kind.key) }
                            }
                        }
                        if (kind.source !is DragSource.Drawer) {
                            MenuRow(Icons.Outlined.Close, "Entfernen") {
                                dismiss()
                                model.store.update { it.drop(kind.source, DropTarget.Remove) }
                            }
                        }
                    }
                    is MenuKind.SecretApp -> {
                        MenuRow(Icons.Outlined.Info, "App-Info") {
                            dismiss()
                            model.apps.openAppInfo(kind.key, bounds)
                        }
                        MenuRow(ShowSymbol, "Nicht mehr verstecken") {
                            dismiss()
                            model.store.update { it.revealSecret(kind.key) }
                        }
                    }
                    is MenuKind.Home -> {
                        MenuRow(Icons.Outlined.Add, "Widgets") {
                            dismiss()
                            ui.widgetPickerOpen = true
                        }
                        MenuRow(Icons.Outlined.Edit, "Hintergrund") {
                            dismiss()
                            actions.openWallpaperPicker()
                        }
                        MenuRow(Icons.Outlined.Settings, "Einstellungen") {
                            dismiss()
                            actions.openSettings()
                        }
                    }
                    is MenuKind.Widget -> {
                        val info = remember(kind.appWidgetId) { model.widgetInfo(kind.appWidgetId) }
                        val reconfigurable = info?.configure != null &&
                            (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE) != 0
                        if (reconfigurable) {
                            MenuRow(Icons.Outlined.Settings, "Einstellungen") {
                                dismiss()
                                ui.resizingWidgetId = null
                                actions.reconfigureWidget(kind.appWidgetId)
                            }
                        }
                        MenuRow(Icons.Outlined.Close, "Entfernen") {
                            dismiss()
                            ui.resizingWidgetId = null
                            model.store.update { it.removeItem(kind.itemId) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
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
