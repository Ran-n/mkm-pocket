/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:10.236598
+ Revised: 	2026/12/19 23:56:54.793349
*/

/*
 * The vault's AES-256 key in the Android Keystore: asked for in StrongBox
 * when the phone has it and otherwise in the trusted execution environment
 * (where a phone has neither, Android keeps it in software; the app doesn't
 * refuse such phones), usable only right after the person unlocks with a
 * fingerprint, face or (Android 11 and up) the phone's screen lock, and
 * invalidated by Android when the screen lock is removed (before Android 11
 * also when a fingerprint is enrolled; from then on that changes nothing for
 * a key the screen lock opens too). Used by
 * storage/KeystoreLoginVault.kt.
 */
package com.breren.mkm.pocket.platform.keys

import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.vault.VaultException
import com.breren.mkm.pocket.model.vault.VaultProblem
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** Where a key is made: StrongBox, or the phone's trusted execution environment. */
private enum class KeyHardware { STRONGBOX, TRUSTED_ENVIRONMENT }

/** The one vault key under [alias]. */
class VaultKey(
    private val packageManager: PackageManager,
    private val log: Logger,
    private val alias: String = ALIAS,
) {
    /** The key, or null when there is none. */
    fun existing(): SecretKey? = keyStore().getKey(alias, null) as? SecretKey

    /** Makes a new key (replacing one there); [VaultException] when the phone can't protect it. */
    fun create(): SecretKey {
        val hasStrongBox = packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)
        val hardware =
            if (hasStrongBox) KeyHardware.STRONGBOX else KeyHardware.TRUSTED_ENVIRONMENT
        val (key, used) =
            try {
                generate(hardware) to hardware
            } catch (error: StrongBoxUnavailableException) {
                log.warn("strongbox_unavailable", "error" to error.message)
                generate(KeyHardware.TRUSTED_ENVIRONMENT) to KeyHardware.TRUSTED_ENVIRONMENT
            }
        // The hardware the key was made on: StrongBox only when the request there succeeded, not when the phone
        // merely has one (a fallback to the trusted environment logs false).
        log.info("vault_key_created", "strongbox" to (used == KeyHardware.STRONGBOX))
        return key
    }

    /** Deletes the key; nothing happens when there is none. A key that stays throws [VaultException] (FAILED). */
    fun delete() {
        try {
            keyStore().deleteEntry(alias)
        } catch (error: GeneralSecurityException) {
            log.error("vault_key_not_deleted", error)
            throw VaultException(VaultProblem.FAILED, error)
        }
    }

    private fun generate(hardware: KeyHardware): SecretKey {
        val spec =
            KeyGenParameterSpec
                .Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
                .setIsStrongBoxBacked(hardware == KeyHardware.STRONGBOX)
                .also(::requireUnlockForEachUse)
                .build()
        return try {
            KeyGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                .apply { init(spec) }
                .generateKey()
        } catch (error: GeneralSecurityException) {
            creationFailed(error)
        } catch (error: ProviderException) {
            creationFailed(error)
        } catch (error: IllegalStateException) {
            creationFailed(error)
        }
    }

    /**
     * Android refuses a key that needs an unlock on a phone with no screen lock (or, before Android 11, no
     * fingerprint); StrongBox refusing is passed on so the key is made without it; anything else is a failure.
     */
    private fun creationFailed(error: Exception): Nothing {
        if (error is StrongBoxUnavailableException) throw error
        val messages = generateSequence<Throwable>(error) { it.cause }.map { it.message.orEmpty().lowercase() }
        val noLock = messages.any { message -> NO_LOCK_HINTS.any { it in message } }
        if (!noLock) log.error("vault_key_not_created", error)
        throw VaultException(if (noLock) VaultProblem.NO_SCREEN_LOCK else VaultProblem.FAILED, error)
    }

    private fun requireUnlockForEachUse(builder: KeyGenParameterSpec.Builder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
            )
        } else {
            requireBiometricForEachUse(builder)
        }
    }

    // Android 9 and 10 have no per-use key bound to the screen lock: -1 means a
    // biometric for every use (the only form those versions offer).
    @Suppress("DEPRECATION") // the only per-use form before Android 11
    private fun requireBiometricForEachUse(builder: KeyGenParameterSpec.Builder) {
        builder.setUserAuthenticationValidityDurationSeconds(-1)
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    companion object {
        const val ALIAS = "mkm-pocket-vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_BITS = 256
        private val NO_LOCK_HINTS = listOf("secure lock screen", "biometric must be enrolled")
    }
}
