/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.084832
+ Revised: 	2026/12/10 16:53:58.686389
*/

/*
 * Where mkm-pocket-sign reads and writes: standard streams, the console
 * (for a pasted key that isn't echoed) and the folder it runs in. Tests
 * pass their own. Also how a secret key and the checkout's version are read.
 */
package com.breren.mkm.pocket.tools.sign

import com.breren.mkm.pocket.model.update.Version
import com.breren.mkm.pocket.model.update.signature.ReleaseKey
import com.breren.mkm.pocket.model.update.signature.hexBytes
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.PrintStream
import java.util.Properties

/** The tool's streams and folder. */
class ToolIo(
    val input: InputStream,
    val out: PrintStream,
    val err: PrintStream,
    val workingDir: File,
    val readHidden: (() -> String?)? = null,
) {
    companion object {
        fun system(): ToolIo {
            val console = System.console()
            return ToolIo(
                input = System.`in`,
                out = System.out,
                err = System.err,
                workingDir = File(".").absoluteFile,
                readHidden = console?.let { { it.readPassword("secret key: ")?.let(::String) } },
            )
        }
    }
}

/** Reads a secret key: 32 bytes as one line of hex, from a file or (for `-`) standard input or a hidden prompt. */
object Secrets {
    private const val MAX_INPUT = 4096

    fun read(
        source: String,
        io: ToolIo,
    ): ByteArray {
        val text = if (source == "-") fromInput(io) else File(source).takeIf(File::isFile)?.readText(Charsets.US_ASCII)
        return parse(text ?: throw ToolException("no secret key at $source"))
    }

    /** The key in [text], whitespace around it ignored. */
    fun parse(text: String): ByteArray =
        hexBytes(text.trim(), ReleaseKey.KEY_BYTES)
            ?: throw ToolException("the secret key must be ${ReleaseKey.KEY_BYTES} bytes as one line of hex")

    private fun fromInput(io: ToolIo): String {
        io.readHidden?.let { prompt -> return prompt() ?: throw ToolException("no key was entered") }
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(MAX_INPUT)
        while (buffer.size() <= MAX_INPUT) {
            val read = io.input.read(chunk)
            if (read < 0) break
            buffer.write(chunk, 0, read)
        }
        return buffer.toString(Charsets.US_ASCII)
    }
}

/**
 * The version of the checkout the tool runs in, from gradle.properties: plain SemVer as the app writes it
 * (no `v`, no build metadata), or the signed statement would name a version the app never matches.
 */
object Checkout {
    const val VERSION_PROPERTY = "mkmPocketVersion"

    fun version(root: File): String {
        val text = propertiesOf(root).getProperty(VERSION_PROPERTY)?.trim()
        val version = text?.let(Version::parse) ?: throw ToolException("gradle.properties has no $VERSION_PROPERTY")
        if (version.toString() != text) throw ToolException("$VERSION_PROPERTY must be plain, like $version")
        return text
    }

    private fun propertiesOf(root: File): Properties {
        val file = File(root, "gradle.properties")
        if (!file.isFile) throw ToolException("no gradle.properties in ${root.path}; run from the repository root")
        return try {
            Properties().apply { file.reader(Charsets.UTF_8).use(::load) }
        } catch (error: IOException) {
            throw ToolException("couldn't read ${file.path}: ${error.message}", error)
        }
    }
}
