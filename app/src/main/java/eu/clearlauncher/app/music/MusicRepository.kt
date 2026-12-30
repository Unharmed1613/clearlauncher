package eu.clearlauncher.app.music

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Process
import android.os.UserManager
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import eu.clearlauncher.app.data.AppRepository
import eu.clearlauncher.app.data.LayoutStore
import eu.clearlauncher.app.notify.NotificationAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * The song for the music widget. Watches the phone's players only while the homescreen is visible,
 * holds a music widget and Android allows it. Everything runs on the main thread, files on [io].
 */
class MusicRepository(
    private val context: Context,
    private val scope: CoroutineScope,
    private val apps: AppRepository,
    private val access: NotificationAccess,
    private val store: LayoutStore,
) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val lastSong = LastSongStore(context.filesDir.resolve("music"))

    /** One at a time, so saving and clearing happen in the order they were asked for. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val io = Dispatchers.IO.limitedParallelism(1)

    private val _song = MutableStateFlow<Song?>(null)
    val song: StateFlow<Song?> = _song.asStateFlow()
    private val _cover = MutableStateFlow<ImageBitmap?>(null)
    val cover: StateFlow<ImageBitmap?> = _cover.asStateFlow()
    private val _allowed = MutableStateFlow(access.isGranted())
    /** Whether Android allows it, as of the last look. */
    val allowed: StateFlow<Boolean> = _allowed.asStateFlow()

    private var loaded = false
    private var visible = false
    private var attached = false
    private var last: LastSong? = null
    private var watches = emptyList<Watch>()
    private var current: MediaController? = null
    private var coverOf: LastSong? = null
    private var coverJob: Job? = null
    /** The picture saved last, so a player repeating itself writes nothing; only used on [io]. */
    private var savedCover: Bitmap? = null
    private val ownSerial = context.getSystemService(UserManager::class.java).getSerialNumberForUser(Process.myUserHandle())

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { watch(it.orEmpty()) }
    private inner class Watch(val controller: MediaController) : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh(changed = controller)
        override fun onSessionDestroyed() = readSessions()
    }

    init {
        scope.launch {
            last = withContext(io) { lastSong.load() }
            loaded = true
            combine(
                store.layout.map { it.hasMusic() to secretPackages() }.distinctUntilChanged(),
                store.undo.map { it?.before?.hasMusic() == true }.distinctUntilChanged(),
            ) { _, _ -> }.collect { update() }
        }
        scope.launch {
            apps.removed.collect { (pkg, serial) ->
                if (serial == ownSerial && last?.packageName == pkg) forget()
            }
        }
    }

    /** The homescreen is visible. */
    fun start() {
        visible = true
        update()
    }

    fun stop() {
        visible = false
        detach()
    }

    fun previous() = control { skipToPrevious() }
    fun next() = control { skipToNext() }

    fun playPause() {
        val playing = _song.value?.playing == true
        if (current == null) open() else control { if (playing) pause() else play() }
    }

    /** Opens the app at the song, else the app, else the phone's music app. */
    fun open() {
        val page = current?.sessionActivity
        if (page != null && send(page)) return
        val pkg = _song.value?.packageName
        val app = apps.apps.value.firstOrNull { it.key.packageName == pkg }
        if (app != null) return apps.launch(app.key, null)
        val player = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(player) }.onFailure { Log.w(TAG, "No music app", it) }
    }

    private fun send(page: PendingIntent): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            page.send(options.toBundle())
        } else {
            page.send()
        }
        true
    } catch (e: PendingIntent.CanceledException) {
        Log.w(TAG, "The player's page is gone", e)
        false
    }

    private fun control(action: MediaController.TransportControls.() -> Unit) {
        current?.transportControls?.action()
    }

    private fun secretPackages(): Set<String> = store.layout.value.secretPackages(ownSerial)

    /** Watches or stops watching, and forgets the last song once nothing may show it any more. */
    private fun update() {
        if (!loaded) return
        val granted = access.isGranted()
        _allowed.value = granted
        val hasWidget = store.layout.value.hasMusic()
        val held = hasWidget || store.undo.value?.before?.hasMusic() == true
        if (!held || !granted || last?.packageName in secretPackages()) forget()
        if (visible && hasWidget && granted) attach() else detach()
    }

    private fun attach() {
        if (attached) return refresh()
        try {
            manager.addOnActiveSessionsChangedListener(sessionsChanged, access.component)
            attached = true
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to see the players", e)
            _allowed.value = false
            return
        }
        readSessions()
    }

    private fun detach() {
        if (!attached) return
        attached = false
        manager.removeOnActiveSessionsChangedListener(sessionsChanged)
        watches.forEach { it.controller.unregisterCallback(it) }
        watches = emptyList()
        current = null
    }

    private fun readSessions() {
        if (!attached) return
        val sessions = try {
            manager.getActiveSessions(access.component)
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to see the players", e)
            emptyList()
        }
        watch(sessions)
    }

    private fun watch(sessions: List<MediaController>) {
        if (!attached) return
        watches.forEach { it.controller.unregisterCallback(it) }
        watches = sessions.map(::Watch)
        watches.forEach { it.controller.registerCallback(it) }
        refresh()
    }

    /** [changed] is the player that sent a new title or picture. */
    private fun refresh(changed: MediaController? = null) {
        if (!attached) return
        val secret = secretPackages()
        val infos = watches.map { it.controller.info() }
        val index = pickSession(infos, secret)
        current = index?.let { watches[it].controller }
        val song = shownSong(index?.let(infos::get), last, secret)
        _song.value = song
        val shown = song?.let { LastSong(it.packageName, it.title, it.artist) }
        if (song?.live == true) last = shown
        if ((changed != null && changed === current) || shown != coverOf) loadCover(shown, current?.metadata)
    }

    /** Takes the picture the player sends along, never one from an address, and keeps it with the song. */
    private fun loadCover(song: LastSong?, metadata: MediaMetadata?) {
        coverOf = song
        coverJob?.cancel()
        coverJob = scope.launch {
            _cover.value = withContext(io) {
                val sent = metadata?.picture()
                val newSong = song != null && metadata != null && lastSong.load() != song
                if (newSong || (song != null && sent != null && savedCover?.sameAs(sent) != true)) {
                    lastSong.save(song, sent?.jpeg())
                    savedCover = sent
                }
                // Some players send the picture only once: the kept one belongs to the same song.
                sent ?: if (song == null) null else lastSong.cover()?.let { BitmapFactory.decodeFile(it.path) }
            }?.asImageBitmap()
        }
    }

    private fun forget() {
        if (last == null && _song.value == null) return
        last = null
        coverOf = null
        coverJob?.cancel()
        _song.value = null
        _cover.value = null
        scope.launch(io) {
            lastSong.clear()
            savedCover = null
        }
    }

    private fun MediaController.info(): SessionInfo {
        val data = metadata
        val state = playbackState
        return SessionInfo(
            packageName = packageName,
            title = data?.text(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = data?.text(MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE),
            playing = state?.isActive == true,
            actions = state?.actions ?: 0L,
        )
    }

    private fun MediaMetadata.text(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> getString(key)?.takeIf { it.isNotBlank() } }

    private fun MediaMetadata.picture(): Bitmap? = runCatching {
        val bitmap = listOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON,
        ).firstNotNullOfOrNull(::getBitmap) ?: return null
        val soft = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
        val scale = COVER_PX.toFloat() / maxOf(soft.width, soft.height)
        if (scale >= 1f) soft
        else Bitmap.createScaledBitmap(
            soft, (soft.width * scale).toInt().coerceAtLeast(1), (soft.height * scale).toInt().coerceAtLeast(1), true,
        )
    }.onFailure { Log.w(TAG, "Unusable picture", it) }.getOrNull()

    private fun Bitmap.jpeg(): ByteArray =
        ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()

    private companion object {
        const val TAG = "MusicRepository"
        const val COVER_PX = 512
    }
}
