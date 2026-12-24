package com.mowtiie.spinebound.ui.security

import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.fragment.app.FragmentActivity

// Asks for the device's own unlock: a fingerprint or face, or else its PIN, pattern or password.
@Composable
internal fun rememberDeviceUnlock(
    title: String,
    onSuccess: () -> Unit,
    onClosed: (bySystem: Boolean) -> Unit = {}
): () -> Unit {
    val activity = LocalActivity.current as? FragmentActivity ?: return {}
    val succeeded by rememberUpdatedState(onSuccess)
    val closed by rememberUpdatedState(onClosed)
    val callback = remember {
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = succeeded()

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) =
                closed(errorCode == BiometricPrompt.ERROR_CANCELED)
        }
    }
    // A prompt that was open when the screen turned reports to the callback given here.
    remember(activity) { BiometricPrompt(activity, callback) }
    return {
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
        // Made anew, since the activity keeps only the latest callback.
        BiometricPrompt(activity, callback).authenticate(info)
    }
}
