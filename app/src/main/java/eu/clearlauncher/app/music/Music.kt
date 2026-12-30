package eu.clearlauncher.app.music

import eu.clearlauncher.app.model.BuiltinKind
import eu.clearlauncher.app.model.BuiltinWidgetItem
import eu.clearlauncher.app.model.Layout
import kotlinx.serialization.Serializable

/** What an app reports about its player. */
data class SessionInfo(
    val packageName: String,
    val title: String?,
    val artist: String?,
    val playing: Boolean,
    /** The actions it offers, as in android.media.session.PlaybackState. */
    val actions: Long,
)

/** The song shown while no app plays any more. */
@Serializable
data class LastSong(val packageName: String, val title: String, val artist: String?)

/** The song in the widget; [live] while its app still has a player. */
data class Song(
    val packageName: String,
    val title: String,
    val artist: String?,
    val playing: Boolean,
    val live: Boolean,
    val actions: Long,
)

data class MusicControls(val previous: Boolean, val playPause: Boolean, val next: Boolean)

/** The session to show: the first one playing, else the first in Android's order; hidden apps and untitled ones never. */
fun pickSession(sessions: List<SessionInfo>, secret: Set<String>): Int? {
    val usable = sessions.indices.filter { !sessions[it].title.isNullOrBlank() && sessions[it].packageName !in secret }
    return usable.firstOrNull { sessions[it].playing } ?: usable.firstOrNull()
}

/** The song of [session], or without one the [last] song; never one of a hidden app. */
fun shownSong(session: SessionInfo?, last: LastSong?, secret: Set<String>): Song? {
    if (session != null && !session.title.isNullOrBlank() && session.packageName !in secret) {
        return Song(
            session.packageName, session.title, session.artist?.takeIf { it.isNotBlank() },
            session.playing, live = true, session.actions,
        )
    }
    return last?.takeIf { it.packageName !in secret }
        ?.let { Song(it.packageName, it.title, it.artist, playing = false, live = false, actions = 0) }
}

/** Which buttons do something. Without a player "play" opens the app. */
fun Song.controls(): MusicControls {
    fun can(actions: Long) = live && this.actions and actions != 0L
    return MusicControls(
        previous = can(SKIP_TO_PREVIOUS),
        playPause = !live || can(PLAY_PAUSE or if (playing) PAUSE else PLAY),
        next = can(SKIP_TO_NEXT),
    )
}

/** Packages of the hidden apps in the user's own profile, the only one whose players are shown. */
fun Layout.secretPackages(ownSerial: Long): Set<String> = 
    secretApps.filter { it.userSerial == ownSerial }.mapTo(HashSet()) { it.packageName }

fun Layout.hasMusic(): Boolean = items.any { it is BuiltinWidgetItem && it.kind == BuiltinKind.Music }

/** How much the widget shows: picture and play; with the title; with all buttons. */
enum class MusicShape { Mini, Row, Full }

fun musicShape(widthDp: Float, heightDp: Float): MusicShape = when {
    widthDp < 220f -> MusicShape.Mini
    heightDp >= 120f -> MusicShape.Full
    else -> MusicShape.Row
}

// Values of PlaybackState.ACTION_….
private const val PAUSE = 2L
private const val PLAY = 4L
private const val SKIP_TO_PREVIOUS = 16L
private const val SKIP_TO_NEXT = 32L
private const val PLAY_PAUSE = 512L
