package eu.clearlauncher.app

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.view.ContextThemeWrapper
import android.widget.Toast

/** Asks for the device lock: fingerprint or face, otherwise the screen-lock PIN, pattern or password. */
object DeviceAuth {
    fun authenticate(activity: Activity, title: String, onSuccess: () -> Unit) {
        val keyguard = activity.getSystemService(KeyguardManager::class.java)
        if (!keyguard.isDeviceSecure) {
            Toast.makeText(activity, R.string.device_lock_needed, Toast.LENGTH_LONG).show()
            return
        }
        prompt(activity, title, onSuccess)
    }

    /**
     * Lifts one of clearlauncher's own locks. Like [authenticate] with a device lock; without one a
     * question with [confirmText] (which tells that a screen lock protects better) instead of a
     * refusal, so nobody locks themselves out.
     */
    fun unlock(activity: Activity, title: String, confirmText: String, onSuccess: () -> Unit) {
        val keyguard = activity.getSystemService(KeyguardManager::class.java)
        if (keyguard.isDeviceSecure) return prompt(activity, title, onSuccess)
        // Light or dark like the system, also over the launcher's always-dark window theme.
        AlertDialog.Builder(ContextThemeWrapper(activity, android.R.style.Theme_DeviceDefault_DayNight))
            .setTitle(title)
            .setMessage(confirmText)
            .setPositiveButton(R.string.unlock) { _, _ -> onSuccess() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun prompt(activity: Activity, title: String, onSuccess: () -> Unit) {
        BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
            .build()
            .authenticate(
                CancellationSignal(),
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
                },
            )
    }
}
