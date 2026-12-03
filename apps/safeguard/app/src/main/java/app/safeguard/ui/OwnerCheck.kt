package app.safeguard.ui

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Asks whoever holds the phone to prove it is theirs, the way the phone itself does: by
 * fingerprint or face where one is set up, or by its PIN, pattern or password. The check
 * is Android's own; the app never sees what is entered. [onPassed] runs once it is passed.
 * A phone with no screen lock has nothing to ask for, and passes.
 */
@Composable
internal fun rememberOwnerCheck(title: String, onPassed: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val passed by rememberUpdatedState(onPassed)
    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) passed()
    }
    return remember(title) {
        {
            val keyguard = context.getSystemService(KeyguardManager::class.java)
            try {
                when {
                    keyguard == null || !keyguard.isDeviceSecure -> passed()
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                        BiometricPrompt.Builder(context)
                            .setTitle(title)
                            .setAllowedAuthenticators(
                                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                            )
                            .build()
                            .authenticate(
                                CancellationSignal(),
                                context.mainExecutor,
                                object : BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = passed()
                                },
                            )
                    else -> {
                        // Before Android 11 the phone's lock is asked for on a screen of its own.
                        @Suppress("DEPRECATION")
                        val ask = keyguard.createConfirmDeviceCredentialIntent(title, null)
                        if (ask != null) confirm.launch(ask) else passed()
                    }
                }
            } catch (_: Exception) {
                // The phone couldn't ask, so what is hidden stays hidden.
            }
        }
    }
}
