package com.example.data

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricAvailability(
    val label: String,
    val detail: String
) {
    AVAILABLE(
        label = "Biometric Ready",
        detail = "Fingerprint, Face, or Device Credential authentication is active on this device."
    ),
    NONE_ENROLLED(
        label = "Not Enrolled",
        detail = "No fingerprint, face, or screen lock credential is enrolled on this device yet."
    ),
    NO_HARDWARE(
        label = "No Biometric Sensor",
        detail = "This device does not report biometric hardware support."
    ),
    HARDWARE_UNAVAILABLE(
        label = "Sensor Unavailable",
        detail = "Biometric hardware is currently busy or temporarily unavailable."
    ),
    SECURITY_UPDATE_REQUIRED(
        label = "Security Update Needed",
        detail = "A system security update is required before biometric authentication can be used."
    ),
    UNSUPPORTED(
        label = "Unsupported",
        detail = "Biometric authentication is not supported on this Android configuration."
    );

    val canPromptNow: Boolean
        get() = this == AVAILABLE
}

data class BiometricSecurityState(
    val requireBiometricLock: Boolean = true,
    val requirePerTransactionPrompt: Boolean = true,
    val isSessionUnlocked: Boolean = false,
    val unlockedAtEpochMs: Long? = null,
    val sessionTimeoutMs: Long = BiometricSessionGuard.DEFAULT_SESSION_TIMEOUT_MS,
    val lastAuthFeedback: String? = null,
    val lastAuthIsError: Boolean = false
)

object BiometricSessionGuard {
    const val DEFAULT_SESSION_TIMEOUT_MS: Long = 5L * 60L * 1000L // 5 minutes

    fun isScreenUnlocked(
        state: BiometricSecurityState,
        availability: BiometricAvailability,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!state.requireBiometricLock) return true
        if (availability != BiometricAvailability.AVAILABLE) return false
        val unlockedAt = state.unlockedAtEpochMs ?: return false
        if (!state.isSessionUnlocked) return false
        val elapsed = nowEpochMs - unlockedAt
        return elapsed in 0L..state.sessionTimeoutMs
    }

    fun shouldPromptForTransaction(
        state: BiometricSecurityState,
        availability: BiometricAvailability
    ): Boolean {
        return state.requireBiometricLock &&
            state.requirePerTransactionPrompt &&
            availability == BiometricAvailability.AVAILABLE
    }

    fun markUnlocked(
        state: BiometricSecurityState,
        nowEpochMs: Long = System.currentTimeMillis()
    ): BiometricSecurityState = state.copy(
        isSessionUnlocked = true,
        unlockedAtEpochMs = nowEpochMs,
        lastAuthFeedback = "Identity verified via Android BiometricPrompt.",
        lastAuthIsError = false
    )

    fun lock(
        state: BiometricSecurityState,
        reason: String? = null
    ): BiometricSecurityState = state.copy(
        isSessionUnlocked = false,
        unlockedAtEpochMs = null,
        lastAuthFeedback = reason,
        lastAuthIsError = false
    )

    fun recordAuthError(
        state: BiometricSecurityState,
        message: String
    ): BiometricSecurityState = state.copy(
        lastAuthFeedback = message,
        lastAuthIsError = true
    )
}

object BiometricAuthManager {

    /**
     * Returns an API-safe authenticator combination for Android 7–16 (API 24–36).
     * API 30+: BIOMETRIC_STRONG | DEVICE_CREDENTIAL
     * API 28-29: BIOMETRIC_WEAK | DEVICE_CREDENTIAL (avoids IllegalArgumentException on API 28-29)
     * API 24-27: BIOMETRIC_WEAK (paired with negative Cancel button)
     */
    fun allowedAuthenticators(sdkInt: Int = Build.VERSION.SDK_INT): Int {
        return when {
            sdkInt >= Build.VERSION_CODES.R ->
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            sdkInt >= Build.VERSION_CODES.P ->
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            else ->
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
    }

    fun includesDeviceCredential(authenticators: Int): Boolean {
        return (authenticators and BiometricManager.Authenticators.DEVICE_CREDENTIAL) != 0
    }

    fun checkAvailability(context: Context): BiometricAvailability {
        val biometricManager = BiometricManager.from(context)
        return when (biometricManager.canAuthenticate(allowedAuthenticators())) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricAvailability.NO_HARDWARE
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricAvailability.HARDWARE_UNAVAILABLE
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricAvailability.SECURITY_UPDATE_REQUIRED
            else -> BiometricAvailability.UNSUPPORTED
        }
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        description: String,
        negativeButtonText: String = "Cancel",
        onSuccess: () -> Unit,
        onError: (errorCode: Int, message: String) -> Unit,
        onFailed: () -> Unit = {}
    ) {
        val availability = checkAvailability(activity)
        if (!availability.canPromptNow) {
            onError(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED, availability.detail)
            return
        }

        val authenticators = allowedAuthenticators()
        val promptInfoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription(description)
            .setAllowedAuthenticators(authenticators)
            .setConfirmationRequired(true)

        if (!includesDeviceCredential(authenticators)) {
            promptInfoBuilder.setNegativeButtonText(negativeButtonText)
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    val friendly = when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_CANCELED ->
                            "Verification cancelled. Authenticate to proceed."
                        BiometricPrompt.ERROR_LOCKOUT ->
                            "Too many attempts. Biometric sensor temporarily locked — try again shortly."
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                            "Biometric sensor locked. Unlock with your device PIN/pattern/password."
                        else -> errString.toString().ifBlank { "Biometric authentication failed." }
                    }
                    onError(errorCode, friendly)
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onFailed()
                }
            }
        )

        biometricPrompt.authenticate(promptInfoBuilder.build())
    }

    fun openBiometricEnrollmentSettings(context: Context): Boolean {
        val enrollIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    allowedAuthenticators()
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(enrollIntent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                true
            }.getOrDefault(false)
        }
    }
}

tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
