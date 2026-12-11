/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:10.644595
+ Revised: 	2026/12/11 18:00:08.530686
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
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
            // The key goes even when a file stays: without it, nothing left behind can be opened.
            try {
                discardFiles()
            } finally {
                key.delete()
            }
            log.info("vault_forgotten")
        }

    // The vault and any temporary copy a write cut short left beside it (ReplacingFile).
    private fun discardFiles() {
        // The vault file itself always, even when its folder can't be listed; every file is tried.
        val kept = (leftovers() + file).distinct().filter(::stays)
        if (kept.isNotEmpty()) {
            log.error("vault_not_deleted", null)
            throw VaultException(VaultProblem.FAILED, IOException("the vault file couldn't be deleted"))
        }
    }

    // Temporary copies only go as far as they can: a save mustn't fail for one (it never opens them), and each
    // that stays is logged.
    private fun sweepLeftovers() {
        leftovers().filter { it != file && stays(it) }.forEach { log.warn("vault_leftover_kept", "name" to it.name) }
    }

    private fun leftovers(): List<File> =
        file.parentFile
            ?.listFiles { other -> other.name.startsWith(file.name) }
            ?.toList()
            .orEmpty()

    private fun stays(it: File): Boolean = it.exists() && !it.delete()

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
     * A cipher sealing with the key. A key Android invalidated or the keystore can't recover is replaced, and a
     * missing one made; a vault file left from the old key goes too, as nothing can open it (else a cancelled
     * save would leave it looking saved), and only that file or an old key staying fails the save. Temporary
     * copies a cut-short write left go first, as far as they can, whichever key seals.
     */
    private suspend fun encryptingCipher(): Cipher =
        withContext(Dispatchers.IO) {
            // Any other keystore failure is the vault's own, so the save shows it with its form kept.
            runCatching { sealingCipher() }.getOrElse { error -> throw asVaultFailure(error) }
        }

    // The keystore fails with these as well as with GeneralSecurityException (as VaultKey also expects).
    private fun asVaultFailure(error: Throwable): Throwable {
        // Cancellation is an IllegalStateException too, and must stay one.
        if (error is CancellationException) return error
        val keystore = error is GeneralSecurityException || error is ProviderException || error is IllegalStateException
        if (!keystore) return error
        log.error("vault_key_unusable", error)
        return VaultException(VaultProblem.FAILED, error)
    }

    private fun sealingCipher(): Cipher {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val existing = usableKey()
        if (existing != null) sweepLeftovers()
        try {
            cipher.init(Cipher.ENCRYPT_MODE, existing ?: freshKey())
        } catch (error: KeyPermanentlyInvalidatedException) {
            log.warn("vault_key_replaced", "error" to error::class.simpleName)
            key.delete()
            cipher.init(Cipher.ENCRYPT_MODE, freshKey())
        }
        return cipher
    }

    // A key the keystore can't recover is replaced like an invalidated one, or every save would fail the same way.
    private fun usableKey(): SecretKey? =
        try {
            key.existing()
        } catch (error: UnrecoverableKeyException) {
            log.warn("vault_key_replaced", "error" to error::class.simpleName)
            key.delete()
            null
        }

    // The vault file must go (a cancelled save would leave it looking saved); its leftovers as far as they can.
    private fun freshKey(): SecretKey {
        sweepLeftovers()
        if (stays(file)) {
            log.error("vault_not_deleted", null)
            throw VaultException(VaultProblem.FAILED, IOException("the vault file couldn't be deleted"))
        }
        return key.create()
    }

    // A key the keystore can no longer recover is as gone as a missing one: the login is entered again.
    private fun existingKey(): SecretKey {
        val secret =
            try {
                key.existing()
            } catch (error: UnrecoverableKeyException) {
                log.warn("vault_key_unrecoverable")
                throw VaultException(VaultProblem.KEY_INVALIDATED, error)
            }
        return secret ?: throw VaultException(VaultProblem.KEY_INVALIDATED).also { log.warn("vault_key_missing") }
    }

    /** A cipher opening [sealed]; a missing or invalidated key means the login must be entered again. */
    private fun decryptingCipher(sealed: ByteArray): Cipher {
        val secret = existingKey()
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
