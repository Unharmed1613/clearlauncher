package eu.clearlauncher.app.widget

/**
 * Runs [start] when the first screen starts and [stop] when the last started one stops.
 *
 * Also tells a starting screen whether another screen started since it last did: widget
 * updates only reach the views made last, so that screen has to make its views again.
 */
class ListeningGate(private val start: () -> Unit, private val stop: () -> Unit) {
    private val screens = mutableSetOf<Any>()
    private var lastStarted: Any? = null

    /** Returns true if the screen's widget views are out of date and must be made again. */
    fun started(screen: Any): Boolean {
        if (screens.add(screen) && screens.size == 1) start()
        val stale = lastStarted != null && lastStarted !== screen
        lastStarted = screen
        return stale
    }

    fun stopped(screen: Any) {
        if (screens.remove(screen) && screens.isEmpty()) stop()
    }

    /** A destroyed screen can no longer hold the views made last. */
    fun destroyed(screen: Any) {
        stopped(screen)
        if (lastStarted === screen) lastStarted = null
    }
}
