package eu.clearlauncher.app.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import eu.clearlauncher.app.R
import eu.clearlauncher.app.data.ComponentKey
import eu.clearlauncher.app.data.IconPackInfo
import eu.clearlauncher.app.data.searchable
import eu.clearlauncher.app.model.AppKey
import eu.clearlauncher.app.model.CustomIcon
import eu.clearlauncher.app.model.IconBackground
import eu.clearlauncher.app.model.appEdit
import eu.clearlauncher.app.model.resetAppEdit
import eu.clearlauncher.app.model.setAppBackground
import eu.clearlauncher.app.model.setAppIcon
import eu.clearlauncher.app.model.setAppLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import eu.clearlauncher.app.ui.theme.clearChipColors

/** "Bearbeiten" of one app: own name, a picture of an icon pack, a gallery picture, or back to its own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppEditSheet(app: AppKey, onDismiss: () -> Unit) {
    val model = LocalLauncherModel.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val layout by model.store.layout.collectAsState()
    val apps by model.apps.apps.collectAsState()
    val info = apps.firstOrNull { it.key == app }
    val edit = layout.appEdit(app)
    var name by rememberSaveable(app) { mutableStateOf(edit?.label ?: "") }
    var pickingFrom by remember(app) { mutableStateOf<IconPackInfo?>(null) }

    fun saveName() {
        if ((edit?.label ?: "") != name.trim()) model.homeEdits.edit { it.setAppLabel(app, name) }
    }

    /** Sets [icon] and deletes the gallery picture it replaces. */
    fun setIcon(icon: CustomIcon?) {
        val old = (model.store.layout.value.appEdit(app)?.icon as? CustomIcon.Image)?.file
        val new = (icon as? CustomIcon.Image)?.file
        if (!model.homeEdits.edit { it.setAppIcon(app, icon) }) {
            // Homescreen locked: a picture saved for this is not kept, the old one stays in use.
            if (new != null && new != old) model.apps.customIcons.delete(new)
            return
        }
        if (old != null && old != new) model.apps.customIcons.delete(old)
    }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val file = withContext(Dispatchers.IO) {
                // A full disk must not take the launcher down.
                runCatching { decode(context, uri)?.let(model.apps.customIcons::save) }
                    .onFailure { Log.w("AppEditSheet", "Cannot save picture", it) }.getOrNull()
            }
            if (file != null) setIcon(CustomIcon.Image(file))
        }
    }

    val dismiss = {
        saveName()
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        val pack = pickingFrom
        if (pack != null) {
            PackIconPicker(app, info?.originalLabel ?: "", pack, onBack = { pickingFrom = null }) { drawable ->
                setIcon(CustomIcon.Pack(pack.packageName, drawable))
                pickingFrom = null
            }
            return@ModalBottomSheet
        }
        val packs by produceState(emptyList<IconPackInfo>()) {
            value = withContext(Dispatchers.IO) { model.apps.iconPacks.installed() }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIconImage(app, 56.dp)
                    Spacer(Modifier.width(16.dp))
                    Text(info?.label ?: "", style = MaterialTheme.typography.headlineSmall)
                }
            }
            item { SheetSection(stringResource(R.string.edit_name)) }
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(info?.originalLabel ?: "") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { saveName() }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                )
            }
            item { SheetSection(stringResource(R.string.edit_pack_icon)) }
            if (packs.isEmpty()) {
                item { SheetHint(stringResource(R.string.edit_no_pack)) }
            }
            items(packs, key = { it.packageName }) { p ->
                SheetRow(p.label) {
                    saveName()
                    pickingFrom = p
                }
            }
            item { SheetSection(stringResource(R.string.edit_own_image)) }
            item {
                SheetRow(stringResource(R.string.edit_pick_image)) {
                    // The launcher may be recreated while the picker is open; the name must not be lost.
                    saveName()
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            }
            item { SheetSection(stringResource(R.string.background)) }
            item {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Null is the setting for all apps.
                    (listOf<IconBackground?>(null) + IconBackground.entries).forEach { option ->
                        FilterChip(
                            selected = edit?.background == option,
                            onClick = { model.homeEdits.edit { it.setAppBackground(app, option) } },
                            label = { Text(stringResource(option?.label ?: R.string.edit_background_default)) },
                            colors = clearChipColors(),
                        )
                    }
                }
            }
            item { SheetHint(stringResource(R.string.edit_background_hint)) }
            if (edit != null || name.isNotBlank()) {
                item { HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) }
                item {
                    OutlinedButton(
                        onClick = {
                            // The gallery picture goes only once the layout no longer uses it (not while locked).
                            val picture = (edit?.icon as? CustomIcon.Image)?.file
                            if (model.homeEdits.edit { it.resetAppEdit(app) }) picture?.let(model.apps.customIcons::delete)
                            name = ""
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    ) { Text(stringResource(R.string.reset)) }
                }
                item { SheetHint(stringResource(R.string.edit_reset_hint)) }
            }
        }
    }
}

/** All pictures of [pack] with a search field; pictures that fit the app come first. */
@Composable
private fun PackIconPicker(app: AppKey, appLabel: String, pack: IconPackInfo, onBack: () -> Unit, onPick: (String) -> Unit) {
    val model = LocalLauncherModel.current
    var query by remember { mutableStateOf("") }
    val names by produceState<List<String>?>(null, pack) { value = model.apps.iconPacks.drawableNames(pack.packageName) }
    val suggested by produceState(emptyList<String>(), pack, names) {
        val all = names ?: return@produceState
        val own = model.apps.iconPacks.filter(pack.packageName)?.components?.get(ComponentKey(app.packageName, app.className))
        value = (listOfNotNull(own) + suggestionsFor(appLabel, app.packageName, all)).distinct().take(12)
    }
    val shown = remember(names, query) {
        val q = query.trim().searchable().filter { it.isLetterOrDigit() }
        names.orEmpty().filter { q.isEmpty() || it.searchable().filter(Char::isLetterOrDigit).contains(q) }
    }
    Column(Modifier.heightIn(max = 640.dp)) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(pack.label, style = MaterialTheme.typography.titleLarge)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.icon_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        )
        if (names == null) {
            SheetHint(stringResource(R.string.icons_loading))
            return@Column
        }
        if (names.isNullOrEmpty()) SheetHint(stringResource(R.string.icons_none))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(64.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (query.isBlank() && suggested.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { GridLabel(stringResource(R.string.icons_suggested)) }
                items(suggested, key = { "s:$it" }) { PackIconCell(pack.packageName, it, onPick) }
                item(span = { GridItemSpan(maxLineSpan) }) { GridLabel(stringResource(R.string.icons_all)) }
            }
            items(shown, key = { it }) { PackIconCell(pack.packageName, it, onPick) }
        }
    }
}

/** Pictures whose names contain the app's name or the last part of its package. */
private fun suggestionsFor(label: String, packageName: String, names: List<String>): List<String> {
    val keys = listOf(label.searchable(), packageName.substringAfterLast('.').lowercase())
        .map { key -> key.filter { it.isLetterOrDigit() } }
        .filter { it.length >= 3 }
    if (keys.isEmpty()) return emptyList()
    return names.filter { name ->
        val n = name.lowercase().filter { it.isLetterOrDigit() }
        keys.any { n.contains(it) }
    }
}

@Composable
private fun PackIconCell(pack: String, name: String, onPick: (String) -> Unit) {
    val model = LocalLauncherModel.current
    val px = with(LocalDensity.current) { 48.dp.roundToPx() }
    val image by produceState<ImageBitmap?>(null, pack, name) {
        value = withContext(Dispatchers.IO) { model.apps.iconPacks.loadDrawable(pack, name, px)?.asImageBitmap() }
    }
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).clickable { onPick(name) }.padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        image?.let { Image(it, contentDescription = name, modifier = Modifier.size(48.dp)) }
    }
}

@Composable
private fun GridLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

@Composable
private fun SheetSection(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun SheetRow(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
    )
}

@Composable
private fun SheetHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}

/** The picture at [uri], scaled down to at most 1024 px on its longer side. */
private fun decode(context: android.content.Context, uri: Uri): Bitmap? = runCatching {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        val longer = maxOf(info.size.width, info.size.height)
        if (longer > 1024) {
            val f = 1024f / longer
            decoder.setTargetSize((info.size.width * f).toInt().coerceAtLeast(1), (info.size.height * f).toInt().coerceAtLeast(1))
        }
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
}.onFailure { Log.w("AppEditSheet", "Cannot read picture", it) }.getOrNull()
