/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/02 21:24:50.045831
+ Revised: 	2026/12/10 14:12:28.448382
*/

/*
 * The release workflows take a release's notes from CHANGELOG.md with the
 * awk program in packaging/ci/release-build.sh and stop when it finds
 * nothing. This test runs that same program on a sample changelog, and on
 * the real one for the version in gradle.properties: until that version is
 * released (no section for it yet), the [Unreleased] section must hold its
 * notes, ready to be promoted when it is tagged.
 * It needs awk on the PATH: CI has it, and so does Git Bash on Windows.
 */
package com.breren.mkm.pocket.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Properties
import java.util.concurrent.TimeUnit

class ReleaseNotesTest {
    private val root = File(System.getProperty(REPO_ROOT) ?: error("$REPO_ROOT isn't set (app/build.gradle.kts)"))

    @Test
    fun theCurrentVersionHasNotes() {
        val version =
            Properties()
                .apply { File(root, "gradle.properties").inputStream().use { load(it) } }
                .getProperty("mkmPocketVersion")
        val changelog = File(root, "CHANGELOG.md")
        val released = changelog.readLines().any { it.startsWith("## [$version]") }
        val notes = notesFor(if (released) version else UNRELEASED, changelog)
        assertTrue("no notes for $version", notes.isNotBlank())
        assertFalse("the notes run into the next section", notes.contains("## ["))
    }

    @Test
    fun aVersionGetsOnlyItsOwnSection() {
        assertEquals(listOf("### Added", "- first"), notesFor("0.1.0", sample()).lines().filter { it.isNotBlank() })
    }

    @Test
    fun aVersionIsNotMistakenForALongerOne() {
        assertEquals(listOf("### Fixed", "- tenth"), notesFor("0.1.10", sample()).lines().filter { it.isNotBlank() })
        assertEquals(listOf("### Fixed", "- second"), notesFor("0.1.1", sample()).lines().filter { it.isNotBlank() })
    }

    @Test
    fun anUnknownVersionHasNone() {
        assertEquals("", notesFor("9.9.9", sample()).trim())
    }

    private fun sample(): File =
        File.createTempFile("changelog", ".md").apply {
            deleteOnExit()
            writeText(
                listOf(
                    "# Changelog",
                    "## [Unreleased]",
                    "- later",
                    "## [0.1.10] - 2026-12-30",
                    "### Fixed",
                    "- tenth",
                    "## [0.1.1] - 2026-12-20",
                    "### Fixed",
                    "- second",
                    "## [0.1.0] - 2026-12-10",
                    "### Added",
                    "- first",
                ).joinToString("\n", postfix = "\n"),
            )
        }

    private fun notesFor(
        version: String,
        changelog: File,
    ): String {
        assumeTrue("awk isn't on the PATH", awkFound())
        // A file, not an argument: Windows re-quotes the program's double quotes.
        val program = File.createTempFile("release-notes", ".awk").apply { writeText(awkProgram()) }
        val process =
            ProcessBuilder("awk", "-v", "version=$version", "-f", program.absolutePath, changelog.absolutePath)
                .directory(root)
                .start()
        val output = process.inputStream.bufferedReader().readText()
        val errors = process.errorStream.bufferedReader().readText()
        val finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        assertTrue("could not delete $program", program.delete())
        assertTrue("awk didn't finish", finished)
        assertEquals("awk failed: $errors", 0, process.exitValue())
        assertEquals("awk warned: $errors", "", errors)
        return output
    }

    // The single-quoted program after `awk -v version="$version"` in the script.
    private fun awkProgram(): String {
        val script = File(root, "packaging/ci/release-build.sh").readText().replace("\r\n", "\n")
        val start = script.indexOf("awk -v version=\"\$version\" '")
        assertTrue("release-build.sh no longer extracts notes with awk", start >= 0)
        val open = script.indexOf('\'', start) + 1
        return script.substring(open, script.indexOf('\'', open))
    }

    private fun awkFound(): Boolean =
        runCatching {
            ProcessBuilder("awk", "--version").redirectErrorStream(true).start().also {
                it.inputStream.readAllBytes()
                it.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            }
        }.isSuccess

    private companion object {
        const val REPO_ROOT = "mkmPocket.repoRoot"
        const val UNRELEASED = "Unreleased"
        const val TIMEOUT_SECONDS = 30L
    }
}
