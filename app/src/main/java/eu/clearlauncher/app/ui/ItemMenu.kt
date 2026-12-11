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

/** Where the bubble's tip sits: [x] from the popup's left edge, pointing down (popup above the anchor) or up. */
private data class Tip(val x: Float, val pointsDown: Boolean)

/**
 * Places the popup above the anchor, or below it if there is no room, and reports where the tip
 * must sit so it points at the anchor's centre. The popup's size already includes the tip.
 */
private class AnchorPosition(
    private val anchor: Rect,
    private val gapPx: Int,
    private val tipInsetPx: Float,
    private val onTip: (Tip) -> Unit,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchor.center.x - popupContentSize.width / 2f).roundToInt()
            .coerceIn(gapPx, (windowSize.width - popupContentSize.width - gapPx).coerceAtLeast(gapPx))
        val above = anchor.top.roundToInt() - popupContentSize.height - gapPx
        val pointsDown = above > gapPx * 4
        val y = if (pointsDown) above else anchor.bottom.roundToInt() + gapPx
        val maxTip = (popupContentSize.width - tipInsetPx).coerceAtLeast(tipInsetPx)
        onTip(Tip((anchor.center.x - x).coerceIn(tipInsetPx, maxTip), pointsDown))
        return IntOffset(x, y.coerceAtMost(windowSize.height - popupContentSize.height))
    }
}

/** A rounded rectangle with a small triangular tip on its top or bottom edge, for a speech-bubble popup. */
private class BubbleShape(
    private val corner: Dp,
    private val tipWidth: Dp,
    private val tipHeight: Dp,
    private val tip: Tip,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { corner.toPx() }
        val tw = with(density) { tipWidth.toPx() }
        val th = with(density) { tipHeight.toPx() }
        val top = if (tip.pointsDown) 0f else th
        val bottom = if (tip.pointsDown) size.height - th else size.height
        val body = Path().apply {
            addRoundRect(RoundRect(0f, top, size.width, bottom, CornerRadius(r)))
        }
        val cx = tip.x.coerceIn(r + tw / 2, (size.width - r - tw / 2).coerceAtLeast(r + tw / 2))
        val triangle = Path().apply {
            if (tip.pointsDown) {
                moveTo(cx - tw / 2, bottom - 1f)
                lineTo(cx, size.height)
                lineTo(cx + tw / 2, bottom - 1f)
            } else {
                moveTo(cx - tw / 2, top + 1f)
                lineTo(cx, 0f)
                lineTo(cx + tw / 2, top + 1f)
            }
            close()
        }
        return Outline.Generic(Path.combine(PathOperation.Union, body, triangle))
    }
}

private val TipWidth = 18.dp
private val TipHeight = 9.dp
private val BubbleCorner = 22.dp

@Composable
fun ItemMenu(request: MenuRequest, ui: LauncherUiState, actions: LauncherActions, drag: DragController) {
    val model = LocalLauncherModel.current
    val density = LocalDensity.current
    val gap = with(density) { 6.dp.roundToPx() }
    val tipInset = with(density) { (BubbleCorner + TipWidth / 2).toPx() }
    val dismiss = { ui.menu = null }
    var tip by remember(request) { mutableStateOf(Tip(0f, true)) }
    val position = remember(request) { AnchorPosition(request.anchor, gap, tipInset) { if (it != tip) tip = it } }
    val bounds = request.anchor.toAndroidRect()
    val shape = BubbleShape(BubbleCorner, TipWidth, TipHeight, tip)

    Popup(popupPositionProvider = position, onDismissRequest = dismiss, properties = PopupProperties(focusable = false, dismissOnClickOutside = true)) {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)),
            shadowElevation = 6.dp,
            modifier = Modifier.width(IntrinsicSize.Max).widthIn(min = 220.dp, max = 300.dp),
        ) {
            // The tip is part of the popup; keep its height free on the side it is drawn on.
            // Both sides together always add up to TipHeight, so the popup's size never changes.
            Column(
                Modifier.padding(
                    top = if (tip.pointsDown) 6.dp else TipHeight + 6.dp,
                    bottom = if (tip.pointsDown) TipHeight + 6.dp else 6.dp,
                ),
            ) {
                when (val kind = request.kind) {
                    is MenuKind.App -> {
                        val shortcuts by produceState(emptyList<ShortcutInfo>(), kind.key) {
                            value = withContext(Dispatchers.IO) { model.apps.shortcuts(kind.key) }
                        }
                        MenuHeader(model.apps.find(kind.key)?.label ?: "") {
                            HeaderButton(Icons.Outlined.Info, "App-Info") {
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
                            if (model.apps.find(kind.key)?.isSystem == false) {
                                DangerSection {
                                    MenuRow(Icons.Outlined.Delete, "Deinstallieren", danger = true) {
                                        dismiss()
                                        model.apps.uninstall(kind.key)
                                    }
                                }
                            }
                        } else {
                            DangerSection {
                                MenuRow(RemoveSymbol, "Entfernen", danger = true) {
                                    dismiss()
                                    model.store.update { it.drop(kind.source, DropTarget.Remove) }
                                }
                            }
                        }
                    }
                    is MenuKind.SecretApp -> {
                        // Like the drawer's menu, minus pinning and hiding: secret apps show up nowhere else.
                        val shortcuts by produceState(emptyList<ShortcutInfo>(), kind.key) {
                            value = withContext(Dispatchers.IO) { model.apps.shortcuts(kind.key) }
                        }
                        MenuHeader(model.apps.find(kind.key)?.label ?: "") {
                            HeaderButton(Icons.Outlined.Info, "App-Info") {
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
                        MenuRow(ShowSymbol, "Nicht mehr verstecken") {
                            dismiss()
                            model.store.update { it.revealSecret(kind.key) }
                        }
                        if (model.apps.find(kind.key)?.isSystem == false) {
                            DangerSection {
                                MenuRow(Icons.Outlined.Delete, "Deinstallieren", danger = true) {
                                    dismiss()
                                    model.apps.uninstall(kind.key)
                                }
                            }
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
                        DangerSection(divider = reconfigurable) {
                            MenuRow(RemoveSymbol, "Entfernen", danger = true) {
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
}

/** The app's name on the left, small round buttons for quick actions on the right. */
@Composable
private fun MenuHeader(title: String, buttons: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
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
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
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
