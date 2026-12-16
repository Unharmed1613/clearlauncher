package eu.clearlauncher.app.ui

/**
 * Remembers when a setting that moves the grid was last changed, so the preview shows its grid
 * lines while the setting is being adjusted and for [holdMillis] after the last change.
 */
class GridHint(val holdMillis: Long = 1500) {
    private var last: Long? = null

    fun touched(now: Long) {
        last = now
    }

    fun visible(now: Long): Boolean = last?.let { now - it < holdMillis } ?: false
}
