/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:04.279400
+ Revised: 	2026/12/14 22:50:25.529249
*/

/*
 * Base32 (RFC 4648, the alphabet authenticator apps show secrets in) to
 * bytes. Lenient the way people paste secrets: case (of ASCII letters
 * only), spaces, dashes and trailing `=` padding are ignored. Used by TotpSecret.
 */
package com.breren.mkm.pocket.model.otp

/** Decodes RFC 4648 base32 text. */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val BITS_PER_CHAR = 5
    private const val BITS_PER_BYTE = 8
    private const val BYTE_MASK = 0xFF

    /** The bytes [text] encodes, or null when it holds a character outside the alphabet. */
    fun decode(text: String): ByteArray? {
        // ASCII letters only: uppercase() would turn a pasted "ı" or "ſ" into I or S and decode a wrong key silently.
        val cleaned =
            text
                .map { if (it in 'a'..'z') it.uppercaseChar() else it }
                .filterNot { it.isWhitespace() || it == '-' }
                .joinToString("")
                .trimEnd('=')
        val out = ArrayList<Byte>(cleaned.length * BITS_PER_CHAR / BITS_PER_BYTE)
        var buffer = 0
        var bits = 0
        for (char in cleaned) {
            val value = ALPHABET.indexOf(char)
            if (value < 0) return null
            buffer = (buffer shl BITS_PER_CHAR) or value
            bits += BITS_PER_CHAR
            if (bits >= BITS_PER_BYTE) {
                bits -= BITS_PER_BYTE
                out += ((buffer shr bits) and BYTE_MASK).toByte()
            }
        }
        return out.toByteArray()
    }
}
