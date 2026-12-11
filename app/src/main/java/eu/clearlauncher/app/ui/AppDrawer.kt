package eu.clearlauncher.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.data.AppInfo
import eu.clearlauncher.app.model.DragSource
import java.text.Normalizer

private fun String.searchable(): String =
    Normalizer.normalize(lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

@Composable
fun AppDrawer(ui: LauncherUiState, drag: DragController, heightPx: Float) {
    // The drawer stays composed even when closed (moved off-screen), so opening it
    // costs no composition. drawer.progress is only read in graphicsLayer and effects:
    // reading it here would recompose the whole grid on every animation frame.
    val drawer = ui.drawer

    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val gridState = rememberLazyGridState()

    LaunchedEffect(drawer) {
        snapshotFlow { drawer.progress == 0f }.distinctUntilChanged().filter { it }.collect {
            query = ""
            focus.clearFocus()
            gridState.scrollToItem(0)
        }
    }

    val filtered = remember(apps, query) {
        if (query.isBlank()) apps else {
            val q = query.trim().searchable()
            apps.filter { it.label.searchable().contains(q) }
                .sortedBy { if (it.label.searchable().startsWith(q)) 0 else 1 }
        }
    }
    val personal = filtered.filter { !it.isWork }
    val work = filtered.filter { it.isWork }

    val nested = remember(heightPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && drawer.progress < 1f) {
                    drawer.dragBy(-available.y / heightPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    focus.clearFocus()
                    drawer.dragBy(-available.y / heightPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drawer.progress < 1f) {
                    drawer.settle(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val progress = drawer.progress
                translationY = (1f - progress) * heightPx
                alpha = (progress * 2.5f).coerceAtMost(1f)
            }
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f)),
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // Search field; dragging it down closes the drawer.
            Box(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(heightPx) {
                        val tracker = VelocityTracker()
                        detectVerticalDragGestures(
                            onDragStart = { tracker.resetTracking() },
                            onDragEnd = { drawer.settle(tracker.calculateVelocity().y) },
                        ) { change, dy ->
                            tracker.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                            drawer.dragBy(-dy / heightPx)
                        }
                    }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    onGo = {
                        filtered.firstOrNull()?.let {
                            keyboard?.hide()
                            model.apps.launch(it.key, null)
                        }
                    },
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                state = gridState,
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).fillMaxWidth().nestedScroll(nested),
            ) {
                items(personal, key = { it.key.toString() }) { app -> DrawerApp(app, ui, drag) }
                if (work.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "work-header") {
                        Text(
                            "Arbeit",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 12.dp, top = 24.dp, bottom = 8.dp),
                        )
                    }
                    items(work, key = { it.key.toString() }) { app -> DrawerApp(app, ui, drag) }
                }
                item(span = { GridItemSpan(maxLineSpan) }, key = "bottom") {
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }
}

@Composable
private fun DrawerApp(app: AppInfo, ui: LauncherUiState, drag: DragController) {
    LabeledIcon(
        label = app.label,
        labelStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
        modifier = Modifier
            .padding(vertical = 10.dp)
            .itemGestures(app.key, appCallbacks(app.key, DragSource.Drawer(app.key), ui, drag)),
    ) { AppIconImage(app.key, IconSize) }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onGo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(colors.surfaceContainerHighest)
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Apps durchsuchen", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                    }
                    inner()
                }
            }
        },
    )
}
