package eu.clearlauncher.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The homescreen and settings locks. Kept apart from the layout, so a backup neither brings
 * nor lifts a lock, and resetting the look or the apps leaves them as they are.
 */
class Locks(context: Context) {
    private val prefs = context.getSharedPreferences("locks", Context.MODE_PRIVATE)

    private val _homeLocked = MutableStateFlow(prefs.getBoolean(HOME, false))
    val homeLocked: StateFlow<Boolean> = _homeLocked

    private val _settingsLocked = MutableStateFlow(prefs.getBoolean(SETTINGS, false))
    val settingsLocked: StateFlow<Boolean> = _settingsLocked

    fun setHomeLocked(on: Boolean) {
        prefs.edit().putBoolean(HOME, on).apply()
        _homeLocked.value = on
    }

    fun setSettingsLocked(on: Boolean) {
        prefs.edit().putBoolean(SETTINGS, on).apply()
        _settingsLocked.value = on
    }

    private companion object {
        const val HOME = "home"
        const val SETTINGS = "settings"
    }
}
