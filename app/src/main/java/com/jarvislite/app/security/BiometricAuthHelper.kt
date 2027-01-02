package com.jarvislite.app.security

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.provider.Settings

enum class BiometricHardwareStatus {
    READY,
    NOT_ENROLLED,
    UNAVAILABLE
}

/**
 * Zero-dependency wrapper around native Android framework BiometricPrompt & BiometricManager.
 * Safe across minSdk 26 .. compileSdk 34:
 * - API 30+: BIOMETRIC_STRONG or BIOMETRIC_WEAK (never combined with DEVICE_CREDENTIAL when setNegativeButton is used).
 * - API 29:  BiometricManager.canAuthenticate()
 * - API 28:  PackageManager.FEATURE_FINGERPRINT + BiometricPrompt
 * - API 26-27: gracefully returns UNAVAILABLE (Passcode-only fallback).
 */
object BiometricAuthHelper {

    fun checkStatus(context: Context): BiometricHardwareStatus {
        return runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    val bm = context.getSystemService(BiometricManager::class.java)
                        ?: return@runCatching BiometricHardwareStatus.UNAVAILABLE
                    val auth = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                    when (bm.canAuthenticate(auth)) {
                        BiometricManager.BIOMETRIC_SUCCESS -> BiometricHardwareStatus.READY
                        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
                        else -> BiometricHardwareStatus.UNAVAILABLE
                    }
                }
                Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                    val bm = context.getSystemService(BiometricManager::class.java)
                        ?: return@runCatching BiometricHardwareStatus.UNAVAILABLE
                    @Suppress("DEPRECATION")
                    when (bm.canAuthenticate()) {
                        BiometricManager.BIOMETRIC_SUCCESS -> BiometricHardwareStatus.READY
                        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricHardwareStatus.NOT_ENROLLED
                        else -> BiometricHardwareStatus.UNAVAILABLE
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                    if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)) {
                        BiometricHardwareStatus.READY
                    } else {
                        BiometricHardwareStatus.UNAVAILABLE
                    }
                }
                else -> BiometricHardwareStatus.UNAVAILABLE
            }
        }.getOrDefault(BiometricHardwareStatus.UNAVAILABLE)
    }

    fun authenticate(
        activity: Activity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFallbackToPasscode: () -> Unit,
        onError: (String) -> Unit
    ): CancellationSignal? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Fingerprint unlock requires Android 9+. Use Passcode.")
            return null
        }

        val cancellationSignal = CancellationSignal()
        val executor = activity.mainExecutor

        val builder = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButton("Use Passcode", executor) { _, _ ->
                onFallbackToPasscode()
            }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setConfirmationRequired(false)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Do NOT include DEVICE_CREDENTIAL alongside setNegativeButton (throws IllegalArgumentException).
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
        }

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                // Code 13 = BIOMETRIC_ERROR_NEGATIVE_BUTTON (not always exposed as public constant across SDKs).
                if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED || errorCode == 13) {
                    onFallbackToPasscode()
                } else {
                    onError(errString?.toString()?.takeIf { it.isNotBlank() } ?: "Biometric auth unavailable.")
                }
            }

            override fun onAuthenticationFailed() {
                // System prompt stays visible with "Try again".
            }
        }

        return runCatching {
            builder.build().authenticate(cancellationSignal, executor, callback)
            cancellationSignal
        }.getOrElse { e ->
            onError(e.message ?: "Could not launch fingerprint prompt.")
            null
        }
    }

    fun openBiometricEnrollSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val enrollIntent = Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(enrollIntent) }.isSuccess) {
                return
            }
        }
        val securityIntent = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(securityIntent) }
    }
}
