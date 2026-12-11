package eu.clearlauncher.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import eu.clearlauncher.app.model.BuiltinWidgetItem
import kotlinx.coroutines.delay

/*
 * The agenda as a widget on the homescreen: the same month, plus button and list as the agenda
 * page, on the card of the built-in widgets. Calendars and task lists come from the agenda
 * settings, like on the page.
 */

@Composable
fun AgendaWidget(item: BuiltinWidgetItem, ui: LauncherUiState, drag: DragController) {
    val model = LocalLauncherModel.current

    // Shown or back on the homescreen: tasks if older than 5 minutes; while shown, the calendar
    // every minute so events that ended drop out (changes come in through the repository's observer).
    LifecycleResumeEffect(Unit) {
        model.agenda.syncTasks(maxAgeMillis = 5 * 60_000L)
        onPauseOrDispose {}
    }
    LaunchedEffect(Unit) {
        while (true) {
            model.agenda.reload()
            delay(60_000)
        }
    }

    BuiltinWidgetFrame(item, ui, drag, onTap = {}) {
        AgendaWidgetFace()
    }
}

/** The widget's face, also used for its preview in the settings. */
@Composable
fun AgendaWidgetFace() {
    val model = LocalLauncherModel.current
    val context = LocalContext.current
    val snapshot by model.agenda.snapshot.collectAsState()
    val accent = remember(context) { AgendaAccent.of(context) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.agenda.startWatching()
    }
    val layout by model.store.layout.collectAsState()
    val glass = glassActive(layout.appearance.glass.kind)

    BuiltinSurface {
        // On glass the glass decides between dark and light text, without it the card is dark.
        val ink = if (glass) MaterialTheme.colorScheme.onSurface else Color.White
        CompositionLocalProvider(LocalAgendaInk provides ink) {
            AgendaBody(
                snapshot,
                accent,
                compact = true,
                onRequestPermission = { permission.launch(Manifest.permission.READ_CALENDAR) },
                modifier = Modifier.fillMaxSize().padding(start = 8.dp, end = 10.dp, top = 10.dp),
            )
        }
    }
}
