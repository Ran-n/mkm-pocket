/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:08.426247
+ Revised: 	2026/12/10 13:59:10.052908
*/

/*
 * Shows the system's unlock prompt (fingerprint, face, or on Android 11 and
 * up the phone's screen lock) bound to one cipher operation, and hands the
 * unlocked cipher back once the person unlocks: the vault's key refuses any
 * use the prompt didn't authorise, so a passed prompt is what opens the
 * login, not a flag in the app. The prompt needs the activity on screen,
 * which the app keeps in ActivityHolder. Used by KeystoreLoginVault.
 */
package com.breren.mkm.pocket.platform.keys

import android.os.Build
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.vault.VaultException
import com.breren.mkm.pocket.model.vault.VaultProblem
import com.breren.mkm.pocket.platform.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.crypto.Cipher
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The activity on screen, set by the app's activity while it lives. */
class ActivityHolder {
    @Volatile
    var current: FragmentActivity? = null

    /** The activity while it is in front (resumed), for screens that must be seen. */
    val front = ResumedGate<FragmentActivity>()
}

/** What the prompt says: why the person is asked to unlock. */
enum class UnlockReason { OPEN, SAVE }

/** Unlocks a cipher whose key needs the person, with the system prompt. */
class BiometricUnlock(
    private val host: ActivityHolder,
    private val log: Logger,
) {
    /** Shows the prompt for [cipher] (already initialised); returns it unlocked, or throws [VaultException]. */
    suspend fun unlock(
        cipher: Cipher,
        reason: UnlockReason,
    ): Cipher =
        withContext(Dispatchers.Main) {
            val activity =
                host.current ?: throw VaultException(VaultProblem.FAILED, IllegalStateException("no activity"))
            authenticate(activity, cipher, reason)
        }

    private suspend fun authenticate(
        activity: FragmentActivity,
        cipher: Cipher,
        reason: UnlockReason,
    ): Cipher =
        suspendCancellableCoroutine { continuation ->
            val callback =
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        val unlocked = result.cryptoObject?.cipher
                        if (unlocked == null) {
                            continuation.resumeWithException(VaultException(VaultProblem.FAILED))
                        } else {
                            log.info("unlock_passed", "reason" to reason)
                            continuation.resume(unlocked)
                        }
                    }

                    override fun onAuthenticationError(
                        errorCode: Int,
                        errString: CharSequence,
                    ) {
                        val problem = PromptErrors.problemOf(errorCode)
                        log.warn("unlock_refused", "code" to errorCode, "problem" to problem)
                        continuation.resumeWithException(VaultException(problem))
                    }

                    override fun onAuthenticationFailed() {
                        log.debug("unlock_attempt_not_recognised")
                    }
                }
            val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
            prompt.authenticate(promptInfo(activity, reason), BiometricPrompt.CryptoObject(cipher))
            continuation.invokeOnCancellation { prompt.cancelAuthentication() }
        }

    private fun promptInfo(
        activity: FragmentActivity,
        reason: UnlockReason,
    ): BiometricPrompt.PromptInfo {
        val subtitle = if (reason == UnlockReason.SAVE) R.string.unlock_subtitle_save else R.string.unlock_subtitle
        val builder =
            BiometricPrompt.PromptInfo
                .Builder()
                .setTitle(activity.getString(R.string.unlock_title))
                .setSubtitle(activity.getString(subtitle))
        // Android 11 added per-use keys the screen lock may open; before it, a crypto-bound prompt is biometric only.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
        } else {
            builder
                .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG)
                .setNegativeButtonText(activity.getString(R.string.unlock_cancel))
        }
        return builder.build()
    }
}

/** The prompt's error codes as vault problems. */
object PromptErrors {
    fun problemOf(errorCode: Int): VaultProblem =
        when (errorCode) {
            BiometricPrompt.ERROR_USER_CANCELED,
            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
            BiometricPrompt.ERROR_CANCELED,
            BiometricPrompt.ERROR_TIMEOUT,
            -> VaultProblem.CANCELLED
            BiometricPrompt.ERROR_LOCKOUT, BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> VaultProblem.LOCKED_OUT
            BiometricPrompt.ERROR_NO_BIOMETRICS,
            BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL,
            BiometricPrompt.ERROR_HW_NOT_PRESENT,
            -> VaultProblem.NO_SCREEN_LOCK
            BiometricPrompt.ERROR_HW_UNAVAILABLE -> VaultProblem.SENSOR_UNAVAILABLE
            else -> VaultProblem.FAILED
        }
}
