package com.geolock.ai.utils

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

// ==================== ENCRYPTED PREFERENCES ====================

/**
 * Manages encrypted SharedPreferences for sensitive data like PIN hash.
 */
@Singleton
class SecurePreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val masterKey: MasterKey by lazy {
        MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    private val encryptedPrefs: SharedPreferences by lazy {
        EncryptedSharedPreferences.create(
            context,
            "geolock_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun savePinHash(hash: String) = encryptedPrefs.edit().putString(KEY_PIN_HASH, hash).apply()

    fun getPinHash(): String? = encryptedPrefs.getString(KEY_PIN_HASH, null)

    fun hasPinSet(): Boolean = getPinHash() != null

    fun clearPin() = encryptedPrefs.edit().remove(KEY_PIN_HASH).apply()

    fun saveBoolean(key: String, value: Boolean) =
        encryptedPrefs.edit().putBoolean(key, value).apply()

    fun getBoolean(key: String, default: Boolean = false): Boolean =
        encryptedPrefs.getBoolean(key, default)

    fun saveString(key: String, value: String) =
        encryptedPrefs.edit().putString(key, value).apply()

    fun getString(key: String, default: String? = null): String? =
        encryptedPrefs.getString(key, default)

    companion object {
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        const val KEY_USER_ID = "user_id"
        const val KEY_FOCUS_MODE = "focus_mode"
        const val KEY_INTRUDER_DETECTION = "intruder_detection"
    }
}

// ==================== PIN MANAGER ====================

/**
 * Handles PIN creation, hashing, and verification.
 */
@Singleton
class PinManager @Inject constructor(
    private val securePrefs: SecurePreferences
) {

    /**
     * Hash PIN using SHA-256.
     */
    private fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(pin.toByteArray())
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun setPin(pin: String) {
        securePrefs.savePinHash(hashPin(pin))
    }

    fun verifyPin(pin: String): Boolean {
        val stored = securePrefs.getPinHash() ?: return false
        return stored == hashPin(pin)
    }

    fun hasPinSet(): Boolean = securePrefs.hasPinSet()

    fun clearPin() = securePrefs.clearPin()
}

// ==================== BIOMETRIC MANAGER ====================

/**
 * Handles biometric authentication (fingerprint/face).
 */
class BiometricAuthManager(
    private val activity: FragmentActivity,
    private val onSuccess: () -> Unit,
    private val onError: (String) -> Unit
) {

    fun isBiometricAvailable(): Boolean {
        val manager = BiometricManager.from(activity)
        return manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate() {
        val executor = ContextCompat.getMainExecutor(activity)

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                onError(errString.toString())
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Authentication failed. Try again.")
            }
        }

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("GeoLock AI - Biometric Unlock")
            .setSubtitle("Authenticate to unlock")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .build()

        BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
    }
}

// ==================== APP USAGE STATS ====================

/**
 * Utility to check which apps are currently in foreground using UsageStatsManager.
 */
object AppUsageUtils {

    fun getCurrentForegroundApp(context: Context): String? {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE)
            as? android.app.usage.UsageStatsManager ?: return null

        val currentTime = System.currentTimeMillis()
        val stats = usageStatsManager.queryUsageStats(
            android.app.usage.UsageStatsManager.INTERVAL_DAILY,
            currentTime - 10_000,
            currentTime
        )

        return stats?.maxByOrNull { it.lastTimeUsed }?.packageName
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE)
            as? android.app.usage.UsageStatsManager ?: return false
        val currentTime = System.currentTimeMillis()
        val stats = usageStatsManager.queryUsageStats(
            android.app.usage.UsageStatsManager.INTERVAL_DAILY,
            currentTime - 10_000,
            currentTime
        )
        return stats != null && stats.isNotEmpty()
    }
}
