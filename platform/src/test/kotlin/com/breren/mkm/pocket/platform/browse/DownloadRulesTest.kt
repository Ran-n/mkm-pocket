/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/08 19:54:30.046508
+ Revised: 	2026/12/10 16:53:58.554898
*/

/*
 * Which downloads reach Android's download manager: HTTPS always, plain
 * HTTP only where the build allows it (debug, for the dev backend), and
 * never page-made or local addresses. Only the scheme of a refused
 * address is logged.
 */
package com.breren.mkm.pocket.platform.browse

import com.breren.mkm.pocket.model.network.TransportPolicy
import com.breren.mkm.pocket.platform.R
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadRulesTest {
    private val release = TransportPolicy.HTTPS_ONLY
    private val debug = TransportPolicy.HTTP_ALLOWED

    @Test
    fun `https is accepted in every build`() {
        listOf(release, debug).forEach {
            assertEquals(
                DownloadVerdict.ALLOWED,
                DownloadRules.verdictFor("https://www.example.org/invoices/f.pdf", it),
            )
            assertEquals(DownloadVerdict.ALLOWED, DownloadRules.verdictFor("HTTPS://www.example.org/f", it))
        }
    }

    @Test
    fun `plain http is refused where only https is allowed`() {
        assertEquals(DownloadVerdict.NOT_HTTPS, DownloadRules.verdictFor("http://www.example.org/f.csv", release))
        assertEquals(DownloadVerdict.ALLOWED, DownloadRules.verdictFor("http://10.0.2.2:8000/invoices/f.pdf", debug))
    }

    @Test
    fun `data, blob and other schemes are refused in every build`() {
        listOf(
            "data:text/csv;base64,YQ==",
            "blob:https://www.example.org/1",
            "file:///sdcard/x",
            "ftp://x/y",
            "nothing",
        ).forEach { url ->
            listOf(
                release,
                debug,
            ).forEach { assertEquals(DownloadVerdict.UNSUPPORTED, DownloadRules.verdictFor(url, it)) }
        }
    }

    @Test
    fun `each refusal has its own message, a missing download manager included`() {
        val refusals = DownloadVerdict.entries - DownloadVerdict.ALLOWED
        val messages = refusals.map(DownloadRules::messageOf)
        assertEquals(refusals.size, messages.toSet().size)
        assertEquals(R.string.download_no_downloader, DownloadRules.messageOf(DownloadVerdict.NO_DOWNLOADER))
    }

    @Test
    fun `only a short scheme of a refused address is logged`() {
        assertEquals("data", DownloadRules.schemeOf("data:text/csv;base64,c2VjcmV0"))
        assertEquals("http", DownloadRules.schemeOf("HTTP://www.example.org/secret?token=1"))
        assertEquals("", DownloadRules.schemeOf("no scheme here"))
        assertEquals(16, DownloadRules.schemeOf("x".repeat(40) + ":y").length)
    }
}
