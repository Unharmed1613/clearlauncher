package eu.clearlauncher.app.settings

import android.Manifest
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.identity.Identity
import eu.clearlauncher.app.agenda.GoogleTasksSource
import eu.clearlauncher.app.ui.LocalLauncherModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Settings of the agenda page: the page itself, which calendars it shows, and the connection
 * to Google Tasks with the lists to show. [resumed] changes on every return to the settings.
 */
@Composable
internal fun AgendaSettings(padding: PaddingValues, resumed: Int) {
    val model = LocalLauncherModel.current
    val agenda = model.agenda
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    val pageEnabled by agenda.pageEnabled.collectAsState()
    val syncing by agenda.syncing.collectAsState()

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        agenda.startWatching()
        version++
    }
    val permitted = remember(version, resumed) { agenda.hasCalendarPermission() }
    val calendars = remember(version, resumed, permitted) { agenda.calendars() }

    // Google Tasks
    val lists = remember(version, syncing) { agenda.tasks.cachedLists() }
    val hiddenLists = remember(version) { agenda.taskSettings.hiddenGoogleLists }
    val lastSync = remember(version, syncing) { agenda.taskSettings.lastSync }
    val lastError = remember(version, syncing) { agenda.taskSettings.lastError }
    var signInError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(syncing) { if (!syncing) version++ }

    val authLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        runCatching { Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(result.data) }
            .onSuccess { signInError = null; agenda.syncTasks() }
            .onFailure { signInError = it.message ?: "abgebrochen" }
    }
    fun signIn() {
        Identity.getAuthorizationClient(context).authorize(GoogleTasksSource.request())
            .addOnSuccessListener { r ->
                val pending = r.pendingIntent
                if (r.hasResolution() && pending != null) {
                    authLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                } else {
                    signInError = null
                    agenda.syncTasks()
                }
            }
            .addOnFailureListener { signInError = it.message ?: it.javaClass.simpleName }
    }
    val needsSignIn = lastSync == 0L || lastError == GoogleTasksSource.SIGN_IN_NEEDED
    val status = when {
        syncing -> "Gleiche mit Google ab …"
        signInError != null -> "Anmeldung fehlgeschlagen: $signInError"
        lastSync == 0L -> "Nicht verbunden. Nach der Anmeldung erscheinen Aufgaben mit Datum auf der Agenda-Seite."
        lastError != null -> "Letzter Abgleich fehlgeschlagen: $lastError"
        else -> "Abgeglichen um " + Instant.ofEpochMilli(lastSync).atZone(ZoneId.systemDefault()).toLocalTime()
            .format(DateTimeFormatter.ofPattern("HH:mm")) + " Uhr. Neuer Abgleich beim Öffnen der Agenda, höchstens alle 5 Minuten."
    }

    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
        SwitchRow(
            "Agenda-Seite",
            "Termine und Aufgaben links vom Homescreen; auf der ersten Seite nach rechts wischen",
            pageEnabled,
        ) { agenda.setPageEnabled(it) }

        SectionDivider()
        SectionHeader("Kalender")
        if (!permitted) {
            ActionRow(
                "clearlauncher braucht Zugriff auf deine Kalender, um Termine zu zeigen.",
                "Kalender erlauben",
            ) { permission.launch(Manifest.permission.READ_CALENDAR) }
        } else {
            Hint("Nur Kalender, die in Google Kalender sichtbar sind, und hier eingeschaltet.")
            calendars.forEach { cal ->
                ColorSwitchRow(cal.name, cal.account, Color(cal.color), cal.visible) { on ->
                    agenda.calendarSelection.setShown(cal.id, on)
                    agenda.reload()
                    version++
                }
            }
        }

        SectionDivider()
        SectionHeader("Google Tasks")
        Hint(status)
        Row(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
            if (needsSignIn) {
                FilledTonalButton(onClick = ::signIn, enabled = !syncing) { Text("Mit Google anmelden") }
            } else {
                FilledTonalButton(onClick = { agenda.syncTasks() }, enabled = !syncing) { Text("Jetzt abgleichen") }
            }
        }
        if (!needsSignIn) {
            lists.forEach { list ->
                ColorSwitchRow(list.title, "Aufgabenliste", null, list.id !in hiddenLists) { on ->
                    agenda.taskSettings.setGoogleListShown(list.id, on)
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
private fun ActionRow(text: String, action: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(8.dp))
        FilledTonalButton(onClick = onClick) { Text(action) }
    }
}

/** A switch with a colour dot in front, like the calendar list in Google Calendar. */
@Composable
private fun ColorSwitchRow(title: String, summary: String, color: Color?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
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
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
