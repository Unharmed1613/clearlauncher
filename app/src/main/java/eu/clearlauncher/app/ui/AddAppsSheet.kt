package eu.clearlauncher.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.matchesQuery
import eu.clearlauncher.app.data.searchable
import eu.clearlauncher.app.model.AppKey
import java.text.Collator

/**
 * "Apps hinzufügen": the drawer's apps (without secret ones) as a checklist; the button puts all
 * ticked ones on the homescreen at once, in the order of the list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAppsSheet(onConfirm: (List<AppKey>) -> Unit, onDismiss: () -> Unit) {
    val model = LocalLauncherModel.current
    val layout by model.store.layout.collectAsState()
    val apps by model.apps.apps.collectAsState()
    val secret = layout.secretApps
    // Alphabetical like the drawer's default order; the order of adding is this order, not the order of ticking.
    val all = remember(apps, secret) {
        val collator = Collator.getInstance()
        apps.filter { it.key !in secret }.sortedWith(compareBy(collator) { it.label })
    }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(emptySet<AppKey>()) }
    val shown = remember(all, query) {
        if (query.isBlank()) all else {
            val q = query.trim().searchable()
            all.filter { matchesQuery(it.label, it.originalLabel, q) }
        }
    }
    val chosen = remember(all, selected) { all.filter { it.key in selected }.map { it.key } }

    val kind = layout.appearance.glass.kind
    val glass = glassActive(kind)
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = sheetShape,
        containerColor = if (glass) Color.Transparent else PixelRole.Folder.color(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = if (glass) 0.dp else BottomSheetDefaults.Elevation,
        dragHandle = if (glass) null else ({ BottomSheetDefaults.DragHandle() }),
        contentWindowInsets = { if (glass) WindowInsets(0) else BottomSheetDefaults.windowInsets },
    ) {
        GlassContent(kind) {
            // Full height like the widget picker, so title and search stay at the top however short the list gets.
            Column(
                (if (glass) Modifier.fillMaxWidth().glass(LocalGlass.current, sheetShape, kind) else Modifier)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .fillMaxHeight(),
            ) {
                if (glass) BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
                Text(
                    stringResource(R.string.add_apps),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.drawer_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                )
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 8.dp)) {
                    items(shown, key = { "${it.key.packageName}/${it.key.className}/${it.key.userSerial}" }) { app ->
                        val on = app.key in selected
                        val toggle = { selected = if (on) selected - app.key else selected + app.key }
                        Row(
                            Modifier.fillMaxWidth().clickable(onClick = toggle).padding(horizontal = 24.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIconImage(app.key, 40.dp)
                            Spacer(Modifier.width(16.dp))
                            Text(
                                app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Checkbox(checked = on, onCheckedChange = null)
                        }
                    }
                }
                Button(
                    onClick = { onConfirm(chosen) },
                    enabled = chosen.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    Text(pluralStringResource(R.plurals.add_apps_confirm, chosen.size, chosen.size))
                }
            }
        }
    }
}
