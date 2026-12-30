package eu.clearlauncher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.FolderItem
import eu.clearlauncher.app.model.renameFolder
import eu.clearlauncher.app.model.folderLabelStyle

@Composable
fun FolderOverlay(folder: FolderItem, ui: LauncherUiState, drag: DragController) {
    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    val focus = LocalFocusManager.current
    // Hidden, but still composed, while one of its apps is being dragged out.
    val draggingOut = (ui.dragSource as? DragSource.Folder)?.folderId == folder.id
    var name by remember(folder.id) { mutableStateOf(folder.name) }
    // "Umbenennen" from the folder's menu: cursor into the name, keyboard up.
    val nameFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(folder.id) {
        if (ui.renameOpenFolder) {
            ui.renameOpenFolder = false
            runCatching { nameFocus.requestFocus() }
        }
    }
    val columns = LocalFolderStyle.current.columns
    // Narrower columns get smaller icons, so up to six fit next to each other.
    val windowWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val iconSize = minOf(IconSize, (windowWidth * 0.88f - 24.dp) / columns - 10.dp)
    val layout by model.store.layout.collectAsState()
    val folderLabel = layout.appearance.folderLabelStyle().clamped()
    // Locked: the name can be read, not changed.
    val locked by model.locks.homeLocked.collectAsState()

    Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (draggingOut) 0f else 1f }) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.3f))
                .pointerInput(Unit) {
                    detectTapGestures {
                        focus.clearFocus()
                        ui.openFolderId = null
                    }
                },
        )
        FolderBubbleLayout(ui.openFolderAnchor) { tip ->
          val kind = LocalFolderGlass.current
          val glass = glassActive(kind)
          val shape = BubbleShape(FolderCorner, tip)
          Surface(
            shape = shape,
            color = if (glass) Color.Transparent else PixelRole.Folder.color(),
            border = bubbleBorder(),
            shadowElevation = if (glass) 0.dp else 6.dp,
            modifier = Modifier.fillMaxWidth(0.88f).wrapContentHeight().glass(LocalGlass.current, shape, kind),
          ) {
           GlassContent(kind) {
            Column(Modifier.padding(bubblePadding(tip, horizontal = 12.dp, vertical = 20.dp))) {
                BasicTextField(
                    value = name,
                    onValueChange = { text ->
                        if (!locked) {
                            name = text
                            model.homeEdits.edit { it.renameFolder(folder.id, text.trim()) }
                        }
                    },
                    readOnly = locked,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(nameFocus),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center) {
                            if (name.isEmpty()) {
                                Text(
                                    stringResource(R.string.folder_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(16.dp))
                folder.apps.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        row.forEach { app ->
                            val hidden = (ui.dragSource as? DragSource.Folder)?.app == app
                            val label = remember(apps, app) { model.apps.find(app)?.label ?: "" }
                            LabeledIcon(
                                label = label,
                                labelStyle = folderLabel.panelTextStyle(),
                                lines = folderLabel.lines,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 8.dp)
                                    .graphicsLayer { alpha = if (hidden) 0f else 1f }
                                    .itemGestures(
                                        app,
                                        appCallbacks(app, DragSource.Folder(folder.id, app), ui, drag) {
                                            ui.openFolderId = null
                                        },
                                    ),
                            ) { WithDot(app, iconSize) { AppIconImage(app, iconSize) } }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
           }
          }
        }
    }
}

private val FolderCorner = 28.dp

/**
 * Lays out the folder bubble so its tip points at [anchor] (window coordinates). Without an
 * anchor the folder is centred, without a tip.
 */
@Composable
private fun FolderBubbleLayout(anchor: Rect?, content: @Composable (Tip) -> Unit) {
    val density = LocalDensity.current
    var tip by remember(anchor) { mutableStateOf(Tip(0f, true)) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val shownTip = if (anchor == null) Tip(-1f, true) else tip
    Layout(
        content = { content(shownTip) },
        modifier = Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() },
    ) { measurables, constraints ->
        val placeable = measurables.single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val area = IntSize(constraints.maxWidth, constraints.maxHeight)
        val size = IntSize(placeable.width, placeable.height)
        val position = if (anchor == null) {
            IntOffset((area.width - size.width) / 2, (area.height - size.height) / 2)
        } else {
            val (offset, newTip) = placeBubble(
                anchor.translate(-origin.x, -origin.y), size, area,
                with(density) { BubbleGap.roundToPx() }, with(density) { tipInsetPx(FolderCorner) },
            )
            if (newTip != tip) tip = newTip
            offset
        }
        layout(area.width, area.height) { placeable.place(position) }
    }
}
