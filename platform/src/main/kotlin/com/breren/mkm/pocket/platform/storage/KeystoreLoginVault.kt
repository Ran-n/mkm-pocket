/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:10.644595
+ Revised: 	2026/12/10 16:53:58.460620
*/

/*
 * The saved login as the model's LoginVault: AES-256-GCM with the vault key
 * (keys/VaultKey.kt), which works only right after the person unlocks
 * (keys/BiometricUnlock.kt). The sealed bytes (IV then ciphertext) live in
 * the app's no-backup folder, written whole or not at all (ReplacingFile);
 * the manifest turns backups off, so the file never leaves the phone, and
 * without the key it is useless anyway. The JSON inside is LoginCodec's.
 */
package com.breren.mkm.pocket.platform.storage

import android.security.keystore.KeyPermanentlyInvalidatedException
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.model.vault.LoginCodec
import com.breren.mkm.pocket.model.vault.LoginVault
import com.breren.mkm.pocket.model.vault.VaultException
import com.breren.mkm.pocket.model.vault.VaultProblem
import com.breren.mkm.pocket.platform.keys.BiometricUnlock
import com.breren.mkm.pocket.platform.keys.UnlockReason
import com.breren.mkm.pocket.platform.keys.VaultKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** [LoginVault] in one encrypted file. */
class KeystoreLoginVault(
    private val file: File,
    private val key: VaultKey,
    private val unlock: BiometricUnlock,
    private val log: Logger,
) : LoginVault {
    private val saved = ReplacingFile(file, log)

    override fun hasLogin(): Boolean = file.isFile

    override suspend fun save(login: CardmarketLogin) {
        val unlocked = unlock.unlock(encryptingCipher(), UnlockReason.SAVE)
        val sealed = crypto { unlocked.iv + unlocked.doFinal(LoginCodec.encode(login).toByteArray(Charsets.UTF_8)) }
        try {
            saved.write { sealed }
        } catch (error: IOException) {
            log.error("vault_not_written", error)
            throw VaultException(VaultProblem.FAILED, error)
        }
        log.info("vault_saved")
    }

    override suspend fun open(): CardmarketLogin {
        val sealed = withContext(Dispatchers.IO) { readSealed() }
        val unlocked = unlock.unlock(decryptingCipher(sealed), UnlockReason.OPEN)
        val plain = crypto { unlocked.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES) }
        return LoginCodec.decode(plain.toString(Charsets.UTF_8))
    }

    override suspend fun forget() =
        withContext(Dispatchers.IO) {
            discardFiles()
            key.delete()
            log.info("vault_forgotten")
        }

    // The vault and any temporary copy a write cut short left beside it (ReplacingFile).
    private fun discardFiles() {
        val leftovers = file.parentFile?.listFiles { other -> other.name.startsWith(file.name) }.orEmpty()
        if (leftovers.any { it.exists() && !it.delete() }) {
            log.error("vault_not_deleted", null)
            throw VaultException(VaultProblem.FAILED, IOException("the vault file couldn't be deleted"))
        }
    }

    private fun readSealed(): ByteArray {
        val bytes =
            try {
                file.readBytes()
            } catch (error: IOException) {
                log.error("vault_unreadable", error)
                throw VaultException(VaultProblem.UNREADABLE, error)
            }
        if (bytes.size <= IV_BYTES) throw VaultException(VaultProblem.UNREADABLE).also { log.warn("vault_cut_short") }
        return bytes
    }

    /**
     * A cipher sealing with the key. A key Android invalidated is replaced, and a missing one made; a vault file
     * left from the old key goes too, as nothing can open it (else a cancelled save would leave it looking saved).
     */
    private suspend fun encryptingCipher(): Cipher =
        withContext(Dispatchers.IO) {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val existing = key.existing()
            try {
                cipher.init(Cipher.ENCRYPT_MODE, existing ?: freshKey())
            } catch (error: KeyPermanentlyInvalidatedException) {
                log.warn("vault_key_replaced", "error" to error::class.simpleName)
                key.delete()
                cipher.init(Cipher.ENCRYPT_MODE, freshKey())
            }
            cipher
        }

    private fun freshKey(): SecretKey {
        discardFiles()
        return key.create()
    }

    /** A cipher opening [sealed]; a missing or invalidated key means the login must be entered again. */
    private fun decryptingCipher(sealed: ByteArray): Cipher {
        val secret =
            key.existing() ?: throw VaultException(VaultProblem.KEY_INVALIDATED).also { log.warn("vault_key_missing") }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        try {
            cipher.init(Cipher.DECRYPT_MODE, secret, GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
        } catch (error: KeyPermanentlyInvalidatedException) {
            log.warn("vault_key_invalidated")
            throw VaultException(VaultProblem.KEY_INVALIDATED, error)
        } catch (error: GeneralSecurityException) {
            log.error("vault_key_unusable", error)
            throw VaultException(VaultProblem.FAILED, error)
        }
        return cipher
    }

    /** Runs a cipher step; a tag that doesn't match means the file isn't what this key sealed. */
    private fun <T> crypto(block: () -> T): T =
        try {
            block()
        } catch (error: AEADBadTagException) {
            log.warn("vault_tag_mismatch")
            throw VaultException(VaultProblem.UNREADABLE, error)
        } catch (error: GeneralSecurityException) {
            log.error("vault_cipher_failed", error)
            throw VaultException(VaultProblem.FAILED, error)
        }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
