package eu.clearlauncher.app.notify

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import eu.clearlauncher.app.model.Layout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Android's "access to notifications": the dots and the music widget need it. */
class NotificationAccess(private val context: Context) {
    val component = ComponentName(context, DotService::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    private val _dots = MutableStateFlow<Set<DotKey>>(emptySet())
    /** The apps with a notification that counts; empty while the dots are off or Android does not allow them. */
    val dots: StateFlow<Set<DotKey>> = _dots.asStateFlow()

    /** The dots are switched on; a service Android connects while they are off lets go again. */
    var wanted = false
        private set
    private var service: DotService? = null

    fun isGranted(): Boolean = notifications.isNotificationListenerAccessGranted(component)

    /** Android's page with the switch for clearlauncher. */
    fun settingsIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())

    /** Connects to Android's notifications for the dots, or lets go of them. */
    fun setWanted(on: Boolean) {
        wanted = on
        if (on) {
            if (isGranted()) NotificationListenerService.requestRebind(component)
        } else {
            service?.release()
        }
    }

    internal fun connected(service: DotService) {
        this.service = service
    }

    internal fun disconnected() {
        service = null
        _dots.value = emptySet()
    }

    internal fun show(dots: Set<DotKey>) {
        _dots.value = dots
    }
}

/** Dots are shown only if the user wants them and Android allows them. */
fun effectiveDots(setting: Boolean, granted: Boolean): Boolean = setting && granted

/** The wish from a backup counts only if this phone already allows it; restoring never asks for the access. */
fun Layout.restoreNotificationDots(fromBackup: Boolean, granted: Boolean): Layout =
    copy(notificationDots = effectiveDots(fromBackup, granted))

enum class AccessResult { Granted, ExplainRestricted, NotGranted }

/**
 * What to do after coming back from Android's page. From Android 13 on, Android blocks its switch for
 * apps installed from a file until the user allows it in the app info; [sideloadHelp] is on in builds
 * that are installed that way.
 */
fun accessResult(granted: Boolean, sideloadHelp: Boolean, sdk: Int): AccessResult = when {
    granted -> AccessResult.Granted
    sideloadHelp && sdk >= Build.VERSION_CODES.TIRAMISU -> AccessResult.ExplainRestricted
    else -> AccessResult.NotGranted
}
