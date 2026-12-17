package eu.clearlauncher.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Remembers when a setting that moves the grid was last touched, so the preview shows its grid
 * lines while a finger is on the setting ([pressed]) and for [holdMillis] after the last touch or
 * change. Compose state: reading [visible] or [stamp] in a composition follows every change.
 */
class GridHint(val holdMillis: Long = 1500) {
    private var last by mutableLongStateOf(NEVER)
    private var down by mutableStateOf(false)

    /** Time of the last touch, press or release ([NEVER] if none yet); changes with every event. */
    val stamp: Long get() = last

    /** A value changed at [now]. */
    fun touched(now: Long) {
        last = now
    }

    /** A finger went down on ([down] true) or lifted from a setting at [now]. */
    fun pressed(down: Boolean, now: Long) {
        this.down = down
        last = now
    }

    fun visible(now: Long): Boolean = down || (last != NEVER && now - last < holdMillis)

    companion object {
        const val NEVER = Long.MIN_VALUE
    }
}
