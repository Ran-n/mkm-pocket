/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:07.329361
+ Revised: 	2026/12/14 22:50:26.138081
*/

/*
 * The trusted release keys' type and what a signature must state. The keys
 * built into the app are in ReleaseKeys.kt; checking is Minisign.kt.
 */
package com.breren.mkm.pocket.model.update.signature

import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import java.util.Base64

/** What a signature must state: the offered version, the asset's name and its BLAKE3 hash from the `.b3`. */
data class Statement(
    val version: String,
    val fileName: String,
    val blake3Hex: String,
)

/**
 * A trusted Ed25519 public key. Its key id is the first 8 bytes of its BLAKE3 hash: this project's own rule
 * (tools/sign makes and signs with keys that way), where minisign itself picks a random id: a file signed by a
 * key minisign made carries that random id and is refused, so releases are signed with tools/sign.
 */
class ReleaseKey(
    val publicKey: ByteArray,
) {
    val keyId: ByteArray = FileHashes.blake3(publicKey).copyOf(KEY_ID_BYTES)

    val publicHex: String
        get() = publicKey.toHex()

    /** The key as minisign prints it: base64 of "Ed" + key id + key (56 characters, starts with `RW`). */
    fun minisignForm(): String =
        Base64.getEncoder().encodeToString(byteArrayOf('E'.code.toByte(), 'd'.code.toByte()) + keyId + publicKey)

    /** Bouncy Castle's form, or null when Bouncy Castle refuses the bytes. A key that isn't a real point is not
     * refused here: it simply never verifies a signature, so it trusts nothing either. */
    internal fun parameters(): Ed25519PublicKeyParameters? =
        try {
            Ed25519PublicKeyParameters(publicKey, 0)
        } catch (_: IllegalArgumentException) {
            null
        }

    override fun equals(other: Any?): Boolean = other is ReleaseKey && other.publicKey.contentEquals(publicKey)

    override fun hashCode(): Int = publicKey.contentHashCode()

    override fun toString(): String = "ReleaseKey(${minisignForm()})"

    companion object {
        const val KEY_ID_BYTES = 8
        const val KEY_BYTES = 32

        /** The key in 64 hex characters; [IllegalArgumentException] otherwise. */
        fun fromHex(hex: String): ReleaseKey {
            val bytes = hexBytes(hex, KEY_BYTES)
            requireNotNull(bytes) { "a public key is $KEY_BYTES bytes of hex" }
            return ReleaseKey(bytes)
        }

        /** The public key of a 32-byte secret seed. */
        fun fromSecret(secret: ByteArray): ReleaseKey {
            require(secret.size == KEY_BYTES) { "a secret key is $KEY_BYTES bytes" }
            return ReleaseKey(Ed25519PrivateKeyParameters(secret, 0).generatePublicKey().encoded)
        }
    }
}
