package eu.clearlauncher.app.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import eu.clearlauncher.app.BuildConfig
import eu.clearlauncher.app.R
import eu.clearlauncher.app.notify.AccessResult
import eu.clearlauncher.app.notify.NotificationAccess
import eu.clearlauncher.app.notify.accessResult

/** Says what the access to notifications is for, before Android's own page with its general warning. */
@Composable
fun AccessDialog(onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.access_title)) },
        text = { Text(stringResource(R.string.access_text), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onContinue) { Text(stringResource(R.string.access_continue)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.access_later)) } },
    )
}

/** The way past Android's block for apps installed from a file; stays open while the user follows it. */
@Composable
fun RestrictedDialog(onAppInfo: () -> Unit, onRetry: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.restricted_title)) },
        text = { Text(stringResource(R.string.restricted_text), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            FlowRow {
                TextButton(onClick = onAppInfo) { Text(stringResource(R.string.app_info)) }
                TextButton(onClick = onRetry) { Text(stringResource(R.string.try_again)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.access_later)) } },
    )
}

/**
 * Asks for the access to notifications: explanation, Android's page, and help if Android blocked it.
 * Created with the activity, as its result may arrive after the activity was built anew.
 */
class AccessFlow(
    private val activity: ComponentActivity,
    private val access: () -> NotificationAccess,
    /** Android's page opened: a lock must not take it for leaving. */
    private val onExternal: () -> Unit = {},
    private val onGranted: () -> Unit,
) {
    private enum class Step { Explain, Restricted }

    private var step by mutableStateOf<Step?>(null)

    private val page = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        when (accessResult(access().isGranted(), BuildConfig.SIDELOAD_HELP, Build.VERSION.SDK_INT)) {
            AccessResult.Granted -> {
                step = null
                onGranted()
            }
            AccessResult.ExplainRestricted -> step = Step.Restricted
            AccessResult.NotGranted -> step = null
        }
    }

    fun request() {
        if (access().isGranted()) onGranted() else step = Step.Explain
    }

    private fun openPage() {
        try {
            page.launch(access().settingsIntent())
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No page for clearlauncher alone", e)
            try {
                page.launch(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No page for the access to notifications", e)
                return
            }
        }
        onExternal()
    }

    private fun start(intent: Intent): Boolean = try {
        activity.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "Cannot open $intent", e)
        false
    }

    @Composable
    fun Dialogs() {
        when (step) {
            Step.Explain -> AccessDialog(
                onContinue = {
                    step = null
                    openPage()
                },
                onDismiss = { step = null },
            )
            Step.Restricted -> RestrictedDialog(
                onAppInfo = {
                    val page = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}"))
                    if (start(page)) onExternal()
                },
                onRetry = ::openPage,
                onDismiss = { step = null },
            )
            null -> Unit
        }
    }

    private companion object {
        const val TAG = "AccessFlow"
    }
}
