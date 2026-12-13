package eu.clearlauncher.app.agenda

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.ClearTokenRequest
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
        val client = Identity.getAuthorizationClient(context)
        signIn(
            authorize = { answer ->
                client.authorize(GoogleTasksSource.request())
                    .addOnSuccessListener { answer(Access(it.pendingIntent?.intentSender, it.accessToken)) }
                    .addOnFailureListener { onError(it.message ?: it.javaClass.simpleName) }
            },
            clearToken = { token, done ->
                client.clearToken(ClearTokenRequest.builder().setToken(token).build()).addOnCompleteListener { done() }
            },
            onAsk = onAsk,
            onSignedIn = onSignedIn,
        )
    }

    /** The answer of Google's dialog: a failure if it was cancelled or refused. */
    fun check(context: Context, data: Intent?): Result<Unit> =
        runCatching { Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data) }.map { }
}

/** Google's answer to a request for access: either a question to show first, or a token. */
internal class Access<A>(val question: A?, val token: String?)

/**
 * Play services keep handing out a cached token after access was removed in the Google account.
 * So the cached one is dropped and asked for again: only a fresh token proves there is access.
 */
internal fun <A> signIn(
    authorize: (answer: (Access<A>) -> Unit) -> Unit,
    clearToken: (token: String, done: () -> Unit) -> Unit,
    onAsk: (A) -> Unit,
    onSignedIn: () -> Unit,
) {
    fun answer(access: Access<A>) = if (access.question != null) onAsk(access.question) else onSignedIn()
    authorize { first ->
        if (first.question == null && first.token != null) clearToken(first.token) { authorize(::answer) } else answer(first)
    }
}
