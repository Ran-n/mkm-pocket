/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.018541
+ Revised: 	2026/12/14 23:00:39.835990
*/

/*
 * The commands of mkm-pocket-sign (usage in Main.kt). Signing and checking
 * reuse :model's Minisign and ReleaseKeys, so the tool writes exactly what
 * the app accepts.
 */
package com.breren.mkm.pocket.tools.sign

import com.breren.mkm.pocket.model.update.ReleaseTarget
import com.breren.mkm.pocket.model.update.signature.B3Line
import com.breren.mkm.pocket.model.update.signature.FileHashes
import com.breren.mkm.pocket.model.update.signature.Minisign
import com.breren.mkm.pocket.model.update.signature.ReleaseKey
import com.breren.mkm.pocket.model.update.signature.ReleaseKeys
import com.breren.mkm.pocket.model.update.signature.SignatureException
import com.breren.mkm.pocket.model.update.signature.Statement
import com.breren.mkm.pocket.model.update.signature.toHex
import java.io.File
import java.io.IOException
import java.security.SecureRandom

/** One function per command; each returns the exit code. */
object Commands {
    fun keygen(
        path: String,
        io: ToolIo,
    ): Int {
        val file = File(path)
        file.absoluteFile.parentFile?.mkdirs()
        val secret = ByteArray(ReleaseKey.KEY_BYTES).also(SecureRandom()::nextBytes)
        // Empty and owner-only first, so the secret is never in a file others can read, not even for a moment.
        if (!file.createNewFile()) throw ToolException("$path exists; refusing to overwrite a key")
        var written = false
        try {
            OwnerOnly.restrict(file)
            file.outputStream().use { it.write((secret.toHex() + "\n").toByteArray(Charsets.US_ASCII)) }
            written = true
        } catch (error: IOException) {
            throw ToolException("couldn't write $path owner-only: ${error.message}", error)
        } finally {
            // Whatever failed, no half-made key file is left to block the next try.
            if (!written) file.delete()
        }
        io.err.println("encrypt $path with gpg and delete the plain file once it is backed up")
        printPublic(ReleaseKey.fromSecret(secret), io)
        return 0
    }

    fun public(
        source: String,
        io: ToolIo,
    ): Int {
        printPublic(ReleaseKey.fromSecret(Secrets.read(source, io)), io)
        return 0
    }

    fun sign(
        source: String,
        assets: List<String>,
        io: ToolIo,
    ): Int {
        val version = Checkout.version(io.workingDir)
        val files = assets.map(::File).onEach { checkName(it, version) }
        val secret = Secrets.read(source, io)
        val key = ReleaseKey.fromSecret(secret)
        if (key !in
            ReleaseKeys.BUILT_IN
        ) {
            throw ToolException("this secret key is not one of the app's built-in release keys")
        }
        files.forEach { asset ->
            val digests = FileHashes.of(asset)
            val text =
                Minisign.sign(
                    secret,
                    digests.blake2b512,
                    Minisign.trustedComment(version, asset.name, digests.blake3Hex),
                )
            File(asset.path + ".minisig").writeText(text, Charsets.UTF_8)
            io.out.println("signed ${asset.name}")
        }
        return 0
    }

    fun verify(
        assets: List<String>,
        io: ToolIo,
    ): Int {
        val version = Checkout.version(io.workingDir)
        val failed = assets.map(::File).count { asset -> !verifyOne(asset, version, io) }
        return if (failed == 0) 0 else EXIT_FAILED
    }

    fun keys(io: ToolIo): Int {
        ReleaseKeys.BUILT_IN.forEach { io.out.println(it.minisignForm()) }
        return 0
    }

    fun assetName(
        version: String?,
        io: ToolIo,
    ): Int {
        io.out.println(ReleaseTarget.assetName(version ?: Checkout.version(io.workingDir)))
        return 0
    }

    fun b3(
        files: List<String>,
        io: ToolIo,
    ): Int {
        files.map(::File).forEach { file ->
            if (!file.isFile) throw ToolException("${file.path} is not a file")
            File(file.path + ".b3").writeText(B3Line.line(FileHashes.of(file).blake3Hex, file.name), Charsets.UTF_8)
            io.out.println("wrote ${file.name}.b3")
        }
        return 0
    }

    private fun verifyOne(
        asset: File,
        version: String,
        io: ToolIo,
    ): Boolean =
        try {
            val digests = FileHashes.of(asset)
            // Phones take the hash from the .b3: a stale one would pass here and be refused by every phone.
            val listed = B3Line.hash(File(asset.path + ".b3").readText(Charsets.UTF_8))
            if (listed != digests.blake3Hex) {
                io.out.println("${asset.name}: its .b3 doesn't hold this file's BLAKE3 hash")
                false
            } else {
                val text = File(asset.path + ".minisig").readText(Charsets.UTF_8)
                val (sig, key) =
                    Minisign.checkStatement(
                        text,
                        Statement(version, asset.name, digests.blake3Hex),
                        ReleaseKeys.BUILT_IN,
                    )
                Minisign.checkFile(sig, key, digests.blake2b512)
                io.out.println("${asset.name}: signed by a release key, and its .b3 matches")
                true
            }
        } catch (error: SignatureException) {
            io.out.println("${asset.name}: ${error.message}")
            false
        } catch (error: IOException) {
            io.out.println("${asset.name}: ${error.message}")
            false
        }

    private fun checkName(
        asset: File,
        version: String,
    ) {
        val expected = ReleaseTarget.assetName(version)
        if (asset.name != expected) {
            throw ToolException("${asset.name}: the release of $version is $expected; sign from the release's checkout")
        }
        if (!asset.isFile) throw ToolException("${asset.path} is not a file")
    }

    private fun printPublic(
        key: ReleaseKey,
        io: ToolIo,
    ) {
        io.out.println("public key (hex): ${key.publicHex}")
        io.out.println("key id (hex):     ${key.keyId.toHex()}")
        io.out.println("minisign form:    ${key.minisignForm()}")
    }
}
