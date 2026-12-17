package eu.clearlauncher.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.WeatherPlace
import eu.clearlauncher.app.model.setWeatherPlace
import eu.clearlauncher.app.weather.PlaceHit
import eu.clearlauncher.app.weather.refreshWeather
import kotlinx.coroutines.delay

/** Where a weather widget takes its forecast from: the location or a place picked by search. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherSettingsSheet(item: BuiltinWidgetItem, actions: LauncherActions, onDismiss: () -> Unit) {
    val model = LocalLauncherModel.current
    var permitted by remember { mutableStateOf(model.location.hasPermission()) }
    val device by model.weather.device.collectAsState()
    val entries by model.weather.entries.collectAsState()
    val deviceName = device?.let { entries[it.key()]?.placeName }
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<PlaceHit>?>(null) }
    // Locked: a widget without a place can still get location access, but no other place.
    val locked by model.locks.homeLocked.collectAsState()

    LaunchedEffect(query) {
        if (query.isBlank()) { hits = null; return@LaunchedEffect }
        delay(400)
        hits = model.location.search(query.trim())
    }

    fun choose(place: WeatherPlace) {
        // Locked, only the place it already has can be chosen (allowing location access): no change to the homescreen.
        if (place == item.place || model.homeEdits.edit { it.setWeatherPlace(item.id, place) }) model.refreshWeather(setOf(place))
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                Text(stringResource(R.string.weather), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            }
            item {
                ChoiceLine(
                    selected = item.place == WeatherPlace.Device,
                    title = stringResource(R.string.weather_current_place),
                    detail = when {
                        !permitted -> stringResource(R.string.weather_no_access)
                        else -> deviceName ?: stringResource(R.string.weather_approximate)
                    },
                    action = if (permitted) null else ({
                        TextButton(onClick = { actions.requestLocation(openSettingsIfBlocked = true) { permitted = it; if (it) choose(WeatherPlace.Device) } }) { Text(stringResource(R.string.allow)) }
                    }),
                ) {
                    if (permitted) choose(WeatherPlace.Device) else actions.requestLocation(openSettingsIfBlocked = true) { permitted = it; if (it) choose(WeatherPlace.Device) }
                }
            }
            if (!locked) item {
                val fixed = item.place as? WeatherPlace.Fixed
                ChoiceLine(selected = fixed != null, title = stringResource(R.string.weather_fixed_place), detail = fixed?.name ?: stringResource(R.string.weather_search_below)) {}
            }
            if (!locked) item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.weather_search_place)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            val list = hits.takeUnless { locked }
            if (list != null && list.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.weather_place_not_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                }
            }
            items(list.orEmpty(), key = { "${it.place.lat},${it.place.lon}" }) { hit ->
                Column(
                    Modifier.fillMaxWidth().clickable { choose(hit.place) }.padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    Text(hit.place.name, style = MaterialTheme.typography.bodyLarge)
                    if (hit.detail.isNotEmpty()) {
                        Text(hit.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.weather_source),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun ChoiceLine(
    selected: Boolean,
    title: String,
    detail: String,
    action: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        action?.invoke()
    }
}
