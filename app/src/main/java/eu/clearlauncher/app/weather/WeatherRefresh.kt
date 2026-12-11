package eu.clearlauncher.app.weather

import eu.clearlauncher.app.LauncherModel
import eu.clearlauncher.app.model.WeatherPlace
import kotlinx.coroutines.launch

/**
 * Brings the forecasts for [places] up to date. For the device location it first looks for
 * the current position; without permission or fix the last known one stays in use.
 */
fun LauncherModel.refreshWeather(places: Set<WeatherPlace>, force: Boolean = false) {
    for (place in places) when (place) {
        is WeatherPlace.Fixed -> weather.refresh(Coord(place.lat, place.lon), place.name, force)
        WeatherPlace.Device -> scope.launch {
            val known = weather.device.value
            val found = location.current()
            val coord = if (found == null || (known != null && known.isNear(found))) known else found
            coord ?: return@launch
            // The name only when the place is new to us: the Geocoder is a network lookup too.
            val cachedName = weather.entries.value[coord.key()]?.placeName
            val name = cachedName ?: location.nameOf(coord)
            weather.refresh(coord, name, force, asDevice = true)
        }
    }
}
