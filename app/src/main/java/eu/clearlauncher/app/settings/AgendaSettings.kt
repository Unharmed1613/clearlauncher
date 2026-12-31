package eu.clearlauncher.app.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import eu.clearlauncher.app.R
import eu.clearlauncher.app.agenda.CleartasksList
import eu.clearlauncher.app.agenda.GoogleTasksSignIn
import eu.clearlauncher.app.agenda.GoogleTasksSource
import eu.clearlauncher.app.text.rememberAppText
import eu.clearlauncher.app.text.time
import eu.clearlauncher.app.ui.LocalLauncherModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import eu.clearlauncher.app.ui.theme.quietSwitchColors

/**
 * Settings of the agenda page: the page itself, the tasks from cleartasks and Google Tasks with
 * the lists to show, and which calendars it shows. [resumed] changes on every return to the settings.
 */
@Composable
internal fun AgendaSettings(padding: PaddingValues, resumed: Int) {
    val model = LocalLauncherModel.current
    val agenda = model.agenda
    val context = LocalContext.current
    val lock = LocalSettingsLock.current
    var version by remember { mutableIntStateOf(0) }
    val pageEnabled by agenda.pageEnabled.collectAsState()
    val syncing by agenda.syncing.collectAsState()

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        agenda.startWatching()
        version++
    }
    val permitted = remember(version, resumed) { agenda.hasCalendarPermission() }
    val calendars = remember(version, resumed, permitted) { agenda.calendars() }

    // Lock screen
    val lockOn = remember(version, resumed) { model.lockAgenda.isOn() }
    // Switched on, but a right is missing.
    var lockBlocked by remember { mutableStateOf(false) }
    fun canLock() = agenda.hasCalendarPermission() && model.lockAgenda.canNotify()
    fun setLock(on: Boolean) {
        model.lockAgenda.setOn(on)
        lockBlocked = false
        version++
    }
    fun turnOnLock() {
        if (canLock()) setLock(true) else lockBlocked = true
    }
    val askForLock = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        agenda.reload() // Calendar access may be new.
        version++
        turnOnLock()
    }
    val lockNeeds = remember(version, resumed) {
        listOfNotNull(
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.POST_NOTIFICATIONS.takeIf { Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU },
        ).filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
    }
    // Back from Android's settings with the rights granted.
    // Not when the settings came back locked (left with Home meanwhile).
    LaunchedEffect(resumed) { if (lockBlocked && canLock() && !lock.locked) setLock(true) }

    // cleartasks
    val cleartasks = agenda.cleartasks
    val cleartasksApp = remember(version, resumed) { cleartasks.app() }
    val cleartasksOn = remember(version, resumed) { cleartasks.isOn() }
    val cleartasksLists by produceState(emptyList<CleartasksList>(), cleartasksOn, version, resumed) {
        value = withContext(Dispatchers.IO) { cleartasks.lists() }
    }
    val cleartasksHidden = remember(version) { cleartasks.hiddenLists }
    // Switched on, but the permission was refused.
    var cleartasksRefused by remember { mutableStateOf(false) }
    fun setCleartasks(on: Boolean) {
        cleartasks.setOn(on)
        cleartasksRefused = false
        agenda.reload()
        version++
    }
    val askForCleartasks = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (cleartasks.app()?.let(cleartasks::allowed) == true) setCleartasks(true) else cleartasksRefused = true
    }
    // Back from Android's settings with the permission granted.
    LaunchedEffect(resumed) {
        if (cleartasksRefused && cleartasksApp != null && cleartasks.allowed(cleartasksApp) && !lock.locked) setCleartasks(true)
    }

    // Google Tasks
    val lists = remember(version, syncing) { agenda.tasks.cachedLists() }
    val hiddenLists = remember(version) { agenda.taskSettings.hiddenGoogleLists }
    val lastSync = remember(version, syncing) { agenda.taskSettings.lastSync }
    val lastError = remember(version, syncing) { agenda.taskSettings.lastError }
    var signInError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(syncing) { if (!syncing) version++ }

    val cancelled = stringResource(R.string.tasks_cancelled)
    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        GoogleTasksSignIn.check(context, result.data)
            .onSuccess { signInError = null; agenda.syncTasks() }
            .onFailure { signInError = it.message ?: cancelled }
    }
    fun signIn() {
        GoogleTasksSignIn.start(
            context,
            onAsk = {
                authLauncher.launch(IntentSenderRequest.Builder(it).build())
                lock.externalStarted()
            },
            onSignedIn = { signInError = null; agenda.syncTasks() },
            onError = { signInError = it },
        )
    }
    val needsSignIn = lastSync == 0L || lastError == GoogleTasksSource.SIGN_IN_NEEDED
    val status = when {
        syncing -> stringResource(R.string.tasks_syncing)
        signInError != null -> stringResource(R.string.tasks_sign_in_failed, signInError.orEmpty())
        lastSync == 0L -> stringResource(R.string.tasks_not_connected)
        lastError == GoogleTasksSource.SIGN_IN_NEEDED ->
            stringResource(R.string.tasks_sync_failed, stringResource(R.string.tasks_sign_in_needed))
        lastError != null -> stringResource(R.string.tasks_sync_failed, lastError)
        else -> stringResource(
            R.string.tasks_synced,
            rememberAppText().time(Instant.ofEpochMilli(lastSync).atZone(ZoneId.systemDefault()).toLocalTime()),
        )
    }

    Column(Modifier.fillMaxSize().padding(padding).settingViewport().verticalScroll(rememberScrollState())) {
        SwitchRow(
            stringResource(R.string.agenda_page),
            stringResource(R.string.agenda_page_summary),
            pageEnabled,
            modifier = Modifier.settingAnchor(SettingId.AgendaPage),
        ) { if (!lock.locked) agenda.setPageEnabled(it) }

        SwitchRow(
            stringResource(R.string.lock_agenda), stringResource(R.string.lock_agenda_summary), lockOn,
            modifier = Modifier.settingAnchor(SettingId.LockAgenda),
        ) { on ->
            when {
                lock.locked -> Unit
                !on -> setLock(false)
                lockNeeds.isEmpty() -> turnOnLock()
                else -> {
                    askForLock.launch(lockNeeds.toTypedArray())
                    lock.externalStarted()
                }
            }
        }
        if (lockBlocked && !permitted) {
            ActionRow(stringResource(R.string.lock_agenda_no_calendar), stringResource(R.string.lock_agenda_open_app_info)) {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
                lock.externalStarted()
            }
        } else if (lockBlocked) {
            ActionRow(stringResource(R.string.lock_agenda_blocked), stringResource(R.string.lock_agenda_open_settings)) {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                )
                lock.externalStarted()
            }
        } else if (lockOn) {
            Hint(stringResource(R.string.lock_agenda_hint))
        }

        SectionDivider()
        // Above the calendars: their list can be long, and "show tasks" on the agenda page leads here.
        Column(Modifier.settingAnchor(SettingId.Cleartasks)) {
            SectionHeader(stringResource(R.string.cleartasks))
            if (cleartasksApp == null) {
                Hint(stringResource(R.string.cleartasks_missing))
            } else {
                SwitchRow(stringResource(R.string.cleartasks_show), stringResource(R.string.cleartasks_show_summary), cleartasksOn) { on ->
                    when {
                        lock.locked -> Unit
                        !on || cleartasks.allowed(cleartasksApp) -> setCleartasks(on)
                        else -> {
                            askForCleartasks.launch(cleartasks.permissions(cleartasksApp))
                            lock.externalStarted()
                        }
                    }
                }
            }
            if (cleartasksRefused) {
                ActionRow(stringResource(R.string.cleartasks_refused), stringResource(R.string.lock_agenda_open_app_info)) {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                    lock.externalStarted()
                }
            }
        }
        if (cleartasksOn) {
            cleartasksLists.forEach { list ->
                ColorSwitchRow(list.name, stringResource(R.string.tasks_list), Color(list.color), list.uid !in cleartasksHidden) { on ->
                    if (lock.locked) return@ColorSwitchRow
                    cleartasks.setListShown(list.uid, on)
                    agenda.reload()
                    version++
                }
            }
        }

        SectionDivider()
        Column(Modifier.settingAnchor(SettingId.GoogleTasks)) {
            SectionHeader(stringResource(R.string.google_tasks))
            Hint(status)
            Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                if (needsSignIn) {
                    // Connecting an account changes what the agenda shows.
                    FilledTonalButton(onClick = { if (lock.locked) lock.requestUnlock() else signIn() }, enabled = !syncing, modifier = Modifier.lockable()) {
                        Text(stringResource(R.string.tasks_sign_in))
                    }
                } else {
                    FilledTonalButton(onClick = { agenda.syncTasks() }, enabled = !syncing) { Text(stringResource(R.string.tasks_sync_now)) }
                }
            }
        }
        if (!needsSignIn) {
            lists.forEach { list ->
                ColorSwitchRow(list.title, stringResource(R.string.tasks_list), null, list.id !in hiddenLists) { on ->
                    if (lock.locked) return@ColorSwitchRow
                    agenda.taskSettings.setGoogleListShown(list.id, on)
                    agenda.reload()
                    version++
                }
            }
        }

        SectionDivider()
        Column(Modifier.settingAnchor(SettingId.Calendars)) {
            SectionHeader(stringResource(R.string.calendars))
            if (!permitted) {
                ActionRow(
                    stringResource(R.string.calendar_access_needed),
                    stringResource(R.string.calendar_allow),
                    Modifier.lockable(),
                ) {
                    if (lock.locked) {
                        lock.requestUnlock()
                    } else {
                        permission.launch(Manifest.permission.READ_CALENDAR)
                        lock.externalStarted()
                    }
                }
            } else {
                Hint(stringResource(R.string.calendars_hint))
            }
        }
        if (permitted) {
            calendars.forEach { cal ->
                ColorSwitchRow(cal.name, cal.account, Color(cal.color), cal.visible) { on ->
                    if (lock.locked) return@ColorSwitchRow
                    agenda.calendarSelection.setShown(cal.id, on)
                    agenda.reload()
                    version++
                }
            }
        }
        Spacer(Modifier.size(24.dp))
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
    )
}

@Composable
private fun ActionRow(text: String, action: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(8.dp))
        FilledTonalButton(onClick = onClick) { Text(action) }
    }
}

/** A switch with a colour dot in front, like the calendar list in Google Calendar. */
@Composable
private fun ColorSwitchRow(title: String, summary: String, color: Color?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val lock = LocalSettingsLock.current
    val locked = lock.locked
    Row(
        Modifier
            .lockable()
            .fillMaxWidth()
            .clickable { if (locked) lock.requestUnlock() else onChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (color != null) {
            Box(Modifier.size(16.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = if (locked) null else onChange, colors = quietSwitchColors())
    }
}
