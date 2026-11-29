package de.abokiller.security

import android.app.KeyguardManager
import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Verfügbarkeitsstatus der Android-Systemauthentifizierung (Biometrie oder Displaysperre).
 */
enum class DeviceAuthAvailability {
    AVAILABLE,
    NOT_ENROLLED,
    HW_UNAVAILABLE,
    UNSUPPORTED,
}

/**
 * Ergebnis einer Android-Systemabfrage über [BiometricPrompt].
 */
sealed interface AuthResult {
    data object Success : AuthResult
    data object Cancelled : AuthResult
    data object Lockout : AuthResult
    data object LockoutPermanent : AuthResult
    data object Error : AuthResult
}

/**
 * Kapselt die offizielle AndroidX-[BiometricPrompt]- und [BiometricManager]-API.
 *
 * Verwendet [ALLOWED_AUTHENTICATORS] (`BIOMETRIC_WEAK or DEVICE_CREDENTIAL`), sodass
 * Fingerabdruck (inkl. Class 3), Gesichtserkennung und Geräte-PIN/-Muster über API 26–35
 * stabil ohne die API-28/29-Inkompatibilität von `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`
 * funktionieren. Es werden keinerlei biometrische Daten oder PINs von AboCheck verarbeitet
 * oder geloggt.
 */
@Singleton
class BiometricAuthManager @Inject constructor() {

    @Volatile
    var isPromptActive: Boolean = false
        private set

    fun checkAvailability(context: Context): DeviceAuthAvailability {
        val status = try {
            BiometricManager.from(context).canAuthenticate(ALLOWED_AUTHENTICATORS)
        } catch (_: Exception) {
            return DeviceAuthAvailability.UNSUPPORTED
        }
        return when (status) {
            BiometricManager.BIOMETRIC_SUCCESS -> DeviceAuthAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> DeviceAuthAvailability.NOT_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
            -> DeviceAuthAvailability.HW_UNAVAILABLE

            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED,
            BiometricManager.BIOMETRIC_STATUS_UNKNOWN,
            -> DeviceAuthAvailability.UNSUPPORTED

            else -> DeviceAuthAvailability.UNSUPPORTED
        }
    }

    /**
     * Prüft über [KeyguardManager.isDeviceSecure], ob eine Displaysperre (PIN, Muster, Passwort)
     * eingerichtet ist. Fail-Closed: gibt nur `false` zurück, wenn [KeyguardManager] eindeutig
     * `false` meldet; bei fehlendem Dienst oder unerwarteter Exception wird `true` zurückgegeben.
     */
    fun isDeviceSecure(context: Context): Boolean = try {
        val keyguardManager = context.getSystemService(KeyguardManager::class.java)
        keyguardManager?.isDeviceSecure ?: true
    } catch (_: Exception) {
        true
    }

    fun resetPromptState() {
        isPromptActive = false
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onResult: (AuthResult) -> Unit,
    ) {
        if (isPromptActive) return
        if (activity.isFinishing || activity.isDestroyed) {
            isPromptActive = false
            onResult(AuthResult.Error)
            return
        }

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                isPromptActive = false
                onResult(AuthResult.Success)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                isPromptActive = false
                val mapped = when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_CANCELED,
                    -> AuthResult.Cancelled

                    BiometricPrompt.ERROR_LOCKOUT -> AuthResult.Lockout
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> AuthResult.LockoutPermanent
                    else -> AuthResult.Error
                }
                onResult(mapped)
            }

            override fun onAuthenticationFailed() {
                // Systemdialog bleibt offen und gibt dem Nutzer direktes Feedback für einen neuen Versuch.
            }
        }

        try {
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
                .build()

            val biometricPrompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                callback,
            )
            isPromptActive = true
            biometricPrompt.authenticate(promptInfo)
        } catch (_: Exception) {
            isPromptActive = false
            onResult(AuthResult.Error)
        }
    }

    companion object {
        const val ALLOWED_AUTHENTICATORS: Int =
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
    }
}
