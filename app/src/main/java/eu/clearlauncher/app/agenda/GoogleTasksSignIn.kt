package eu.clearlauncher.app.agenda

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability

/** Asking for access to Google Tasks, for the welcome page and the agenda settings. */
object GoogleTasksSignIn {
    /** False on phones without Google Play services, where nobody can sign in. */
    fun isAvailable(context: Context): Boolean =
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS

    /**
     * Calls [onSignedIn] at once if access was given before. Otherwise [onAsk] gets Google's
     * dialog to start; its answer goes to [check].
     */
    fun start(context: Context, onAsk: (IntentSender) -> Unit, onSignedIn: () -> Unit, onError: (String) -> Unit) {
        Identity.getAuthorizationClient(context).authorize(GoogleTasksSource.request())
            .addOnSuccessListener { result ->
                val pending = result.pendingIntent
                if (result.hasResolution() && pending != null) onAsk(pending.intentSender) else onSignedIn()
            }
            .addOnFailureListener { onError(it.message ?: it.javaClass.simpleName) }
    }

    /** The answer of Google's dialog: a failure if it was cancelled or refused. */
    fun check(context: Context, data: Intent?): Result<Unit> =
        runCatching { Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data) }.map { }
}
