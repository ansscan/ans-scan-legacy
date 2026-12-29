package com.example.data

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

/**
 * Local preference controlling whether enrolled device biometrics may unlock locked documents.
 * Defaults to true when a biometric is enrolled.
 */
class BiometricPreferences(context: Context) {
  private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

  fun setEnabled(enabled: Boolean) {
    prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
  }

  companion object {
    private const val PREFS_NAME = "ans_scan_biometric_prefs"
    private const val KEY_ENABLED = "biometric_unlock_enabled"
  }
}

/**
 * Zero-dependency wrapper over the Android framework BiometricPrompt (API 28+).
 * When no biometric is enrolled or on older OS versions, silently reports unavailable.
 */
object BiometricUnlockHelper {
  @Suppress("DEPRECATION")
  fun isBiometricEnrolled(context: Context): Boolean {
    return try {
      when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
          val manager = context.getSystemService(BiometricManager::class.java) ?: return false
          manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
              BiometricManager.Authenticators.BIOMETRIC_WEAK
          ) == BiometricManager.BIOMETRIC_SUCCESS
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
          val manager = context.getSystemService(BiometricManager::class.java) ?: return false
          manager.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
          val fp = androidx.core.hardware.fingerprint.FingerprintManagerCompat.from(context)
          fp.isHardwareDetected && fp.hasEnrolledFingerprints()
        }
        else -> false
      }
    } catch (_: Exception) {
      false
    }
  }

  fun authenticate(
    context: Context,
    title: String,
    subtitle: String,
    negativeButtonText: String,
    onSuccess: () -> Unit,
    onFailure: (message: String?) -> Unit,
  ) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !isBiometricEnrolled(context)) {
      return
    }
    try {
      val executor = ContextCompat.getMainExecutor(context)
      val cancellationSignal = CancellationSignal()
      val builder =
        BiometricPrompt.Builder(context)
          .setTitle(title)
          .setSubtitle(subtitle)
          .setNegativeButton(negativeButtonText, executor) { _, _ ->
            // User chose password fallback — stay on dialog without error.
          }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        builder.setAllowedAuthenticators(
          BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
      }

      val prompt = builder.build()
      prompt.authenticate(
        cancellationSignal,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
          override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
            onSuccess()
          }

          override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
            // Suppress cancellation errors so user falls back to password smoothly.
            if (
              errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
            ) {
              onFailure(errString?.toString())
            }
          }
        },
      )
    } catch (_: Exception) {
      // Silently keep password fallback available.
    }
  }
}
