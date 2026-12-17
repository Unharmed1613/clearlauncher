package eu.clearlauncher.app.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R

/**
 * Whether the settings are locked right now, and how to ask for unlocking. [externalStarted] is called
 * right before the settings open another app's or Android's screen (see [SettingsRelock]).
 */
class SettingsLockState(val locked: Boolean, val externalStarted: () -> Unit = {}, val requestUnlock: () -> Unit)

/** The settings' lock for every building block; outside the settings nothing is locked. */
val LocalSettingsLock = staticCompositionLocalOf { SettingsLockState(false) {} }

/** Alpha of a locked control, as Material draws disabled content. */
private const val LOCKED_ALPHA = 0.38f

/**
 * Marks a control that changes something. While the settings are locked it is grey, TalkBack reads it
 * as "locked", and a tap, a click key or TalkBack's double tap on it asks for unlocking instead. The
 * control itself must also do nothing but ask for unlocking meanwhile (its building block checks
 * [LocalSettingsLock]): this modifier only takes the tap's lift, it leaves the finger's movement alone
 * so the page still scrolls. Not `disabled()`: TalkBack could not ask for unlocking on a disabled node.
 */
fun Modifier.lockable(): Modifier = composed {
    val lock = LocalSettingsLock.current
    if (!lock.locked) return@composed Modifier
    val text = stringResource(R.string.locked)
    val unlockLabel = stringResource(R.string.unlock)
    val unlock by rememberUpdatedState(lock.requestUnlock)
    Modifier
        .alpha(LOCKED_ALPHA)
        .semantics {
            stateDescription = text
            onClick(unlockLabel) { unlock(); true }
        }
        .onPreviewKeyEvent { event ->
            val isClickKey = event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.DirectionCenter
            if (isClickKey && event.type == KeyEventType.KeyUp) unlock()
            isClickKey
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                // The initial pass sees the touch before the control inside does.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var tap = true
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    // A finger that moved is scrolling the page, not tapping.
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) tap = false
                    if (!change.pressed) {
                        if (tap) {
                            change.consume()
                            unlock()
                        }
                        break
                    }
                }
            }
        }
}

/** Only the semantics of [lockable], for a control inside a locked row that TalkBack reaches on its own. */
internal fun Modifier.lockedState(): Modifier = composed {
    val lock = LocalSettingsLock.current
    if (!lock.locked) return@composed Modifier
    val text = stringResource(R.string.locked)
    val unlockLabel = stringResource(R.string.unlock)
    val unlock by rememberUpdatedState(lock.requestUnlock)
    Modifier.semantics {
        stateDescription = text
        onClick(unlockLabel) { unlock(); true }
    }
}

/** "Einstellungen gesperrt · Entsperren" at the top of a page while locked; a tap asks for unlocking. */
@Composable
internal fun SettingsLockedBanner(modifier: Modifier = Modifier) {
    val lock = LocalSettingsLock.current
    if (!lock.locked) return
    val colors = MaterialTheme.colorScheme
    val unlock = stringResource(R.string.unlock)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.secondaryContainer)
            .clickable(onClickLabel = unlock) { lock.requestUnlock() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.onSecondaryContainer, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.settings_locked_banner) + " · " + unlock,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSecondaryContainer,
        )
    }
}

/** What the settings save about their unlock: taken over only from the same process ([token]) with no screen off since. */
data class SavedUnlock(val unlocked: Boolean, val external: Boolean, val token: Long, val screenOffs: Int)

/**
 * The saved unlock if it may be taken over: saved in this process ([token]) and no screen off since
 * ([screenOffs]). Otherwise null: the settings start locked (screen off, or Android ended the app).
 */
fun trustedUnlock(saved: SavedUnlock?, token: Long, screenOffs: Int): SavedUnlock? =
    saved?.takeIf { it.token == token && it.screenOffs == screenOffs }

/** Whether recreated settings start unlocked; see [trustedUnlock]. */
fun restoredUnlocked(saved: SavedUnlock?, token: Long, screenOffs: Int): Boolean =
    trustedUnlock(saved, token, screenOffs)?.unlocked == true

/**
 * Decides whether the unlocked settings lock again when they stop. Leaving on one's own (Home, another
 * app, screen off) locks them; a screen the settings open themselves (a file picker, Android's settings,
 * the wallpaper picker, the unlock itself) does not, so its result is taken over on coming back.
 */
class SettingsRelock {
    private var external = false

    /** Call once the settings have opened another app's or Android's screen (not when opening it failed). */
    fun externalStarted() {
        external = true
    }

    /** Whether a screen the settings opened lies over them; kept across a recreation of the settings. */
    val externalPending: Boolean get() = external

    /** True: lock again. False: the settings themselves opened what covers them now. */
    fun onStop(): Boolean = !external

    /** Back in the settings (or their window has the focus again): the next stop locks again. */
    fun onResume() {
        external = false
    }

    /** The screen went off: lock now, also under a screen the settings opened themselves. */
    fun screenOff() {
        external = false
    }
}
