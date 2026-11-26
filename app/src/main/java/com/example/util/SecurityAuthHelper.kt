package com.example.util

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

/**
 * Authenticates the user using native Android BiometricPrompt (API 29+/30+) with automatic
 * device credential (PIN/Pattern/Password) fallback and KeyguardManager fallback on API 26-28.
 */
object SecurityAuthHelper {

  fun isDeviceAuthAvailable(context: Context): Boolean {
    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    if (km?.isDeviceSecure == true) return true
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val bm = context.getSystemService(Context.BIOMETRIC_SERVICE) as? BiometricManager
      val status =
        runCatching {
          bm?.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
              BiometricManager.Authenticators.DEVICE_CREDENTIAL
          )
        }.getOrNull()
      return status == BiometricManager.BIOMETRIC_SUCCESS
    }
    return false
  }

  /**
   * Launches biometric + device credential authentication.
   * Calls [onAuthenticated] on success, [onLegacyIntentFallback] on API 26-28 if KeyguardManager
   * intent is required, or [onUnavailableOrCancelled] if cancelled/error.
   */
  fun authenticate(
    context: Context,
    title: String,
    subtitle: String,
    onAuthenticated: () -> Unit,
    onLegacyIntentFallback: (Intent) -> Unit,
    onUnavailableOrCancelled: () -> Unit = {},
  ) {
    if (!isDeviceAuthAvailable(context)) {
      onAuthenticated()
      return
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val promptResult =
        runCatching {
          val builder =
            BiometricPrompt.Builder(context)
              .setTitle(title)
              .setSubtitle(subtitle)

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
              BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
          } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
          }

          val prompt = builder.build()
          val executor = ContextCompat.getMainExecutor(context)
          val cancellationSignal = CancellationSignal()
          prompt.authenticate(
            cancellationSignal,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
              override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                onAuthenticated()
              }

              override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                onUnavailableOrCancelled()
              }

              override fun onAuthenticationFailed() {
                // System prompt remains open and lets the user retry
              }
            },
          )
        }
      if (promptResult.isSuccess) return
    }

    val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    @Suppress("DEPRECATION")
    val legacyIntent = keyguardManager?.createConfirmDeviceCredentialIntent(title, subtitle)
    if (legacyIntent != null) {
      onLegacyIntentFallback(legacyIntent)
    } else {
      onUnavailableOrCancelled()
    }
  }
}
