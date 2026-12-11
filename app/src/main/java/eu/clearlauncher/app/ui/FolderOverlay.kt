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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.model.DragSource
import eu.clearlauncher.app.model.FolderItem
import eu.clearlauncher.app.model.renameFolder

private const val FOLDER_COLUMNS = 4

@Composable
fun FolderOverlay(folder: FolderItem, ui: LauncherUiState, drag: DragController) {
    val model = LocalLauncherModel.current
    val apps by model.apps.apps.collectAsState()
    val focus = LocalFocusManager.current
    // Hidden, but still composed, while one of its apps is being dragged out.
    val draggingOut = (ui.dragSource as? DragSource.Folder)?.folderId == folder.id
    var name by remember(folder.id) { mutableStateOf(folder.name) }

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
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.88f)
                .wrapContentHeight(),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 20.dp)) {
                BasicTextField(
                    value = name,
                    onValueChange = { text ->
                        name = text
                        model.store.update { it.renameFolder(folder.id, text.trim()) }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center) {
                            if (name.isEmpty()) {
                                Text(
                                    "Ordner benennen",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(16.dp))
                folder.apps.chunked(FOLDER_COLUMNS).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        row.forEach { app ->
                            val hidden = (ui.dragSource as? DragSource.Folder)?.app == app
                            val label = remember(apps, app) { model.apps.find(app)?.label ?: "" }
                            LabeledIcon(
                                label = label,
                                labelStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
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
                            ) { AppIconImage(app, IconSize) }
                        }
                        repeat(FOLDER_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
