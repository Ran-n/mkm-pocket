/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 16:46:28.203414
+ Revised: 	2026/12/10 16:53:59.083763
*/

/*
 * Following a download's redirects before the download manager does: the
 * cookie goes only to trusted addresses, an untrusted one is never contacted
 * and gets no cookie, and loops, empty redirects and plain http end in an
 * error instead of a download.
 */
package com.breren.mkm.pocket.platform.browse

import com.breren.mkm.pocket.model.network.TransportPolicy
import com.breren.mkm.pocket.platform.network.CleartextRefused
import com.breren.mkm.pocket.platform.network.HttpClients
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class DownloadAddressTest {
    private val site = MockWebServer()
    private val elsewhere = MockWebServer()

    private fun address(transport: TransportPolicy = TransportPolicy.HTTP_ALLOWED) =
        DownloadAddress(
            HttpClients.downloadProbes(transport),
            { COOKIE },
            { url -> url.port == site.port },
        )

    private fun resolve(
        url: String,
        transport: TransportPolicy = TransportPolicy.HTTP_ALLOWED,
    ) = runBlocking { address(transport).resolve(url, AGENT) }

    private fun redirectTo(url: String) = MockResponse().setResponseCode(FOUND).setHeader("Location", url)

    private fun failureOf(call: () -> Unit): IOException =
        try {
            call()
            error("it resolved")
        } catch (failure: IOException) {
            failure
        }

    @After
    fun stop() {
        site.shutdown()
        elsewhere.shutdown()
    }

    @Test
    fun `a file on the site keeps its address and gets the cookie`() {
        site.enqueue(MockResponse().setBody("pdf"))
        val url = site.url("/invoice").toString()

        assertEquals(ResolvedDownload(url, COOKIE), resolve(url))
        val asked = site.takeRequest()
        assertEquals(COOKIE, asked.getHeader("Cookie"))
        assertEquals(AGENT, asked.getHeader("User-Agent"))
    }

    @Test
    fun `a redirect within the site is followed with the cookie`() {
        site.enqueue(redirectTo("/files/invoice.pdf"))
        site.enqueue(MockResponse().setBody("pdf"))

        val resolved = resolve(site.url("/invoice").toString())

        assertEquals(ResolvedDownload(site.url("/files/invoice.pdf").toString(), COOKIE), resolved)
        assertEquals(COOKIE, site.takeRequest().getHeader("Cookie"))
        assertEquals(COOKIE, site.takeRequest().getHeader("Cookie"))
    }

    @Test
    fun `a redirect to another host gets no cookie and that host isn't contacted`() {
        val target = elsewhere.url("/storage/invoice.pdf").toString()
        site.enqueue(redirectTo(target))

        val resolved = resolve(site.url("/invoice").toString())

        assertEquals(ResolvedDownload(target, null), resolved)
        assertEquals(0, elsewhere.requestCount)
    }

    @Test
    fun `an untrusted address is passed on untouched, without a cookie`() {
        val url = elsewhere.url("/file").toString()

        assertEquals(ResolvedDownload(url, null), resolve(url))
        assertEquals(0, elsewhere.requestCount)
    }

    @Test
    fun `a redirect loop ends in an error`() {
        repeat(LOOP) { site.enqueue(redirectTo("/again")) }

        val failure = failureOf { resolve(site.url("/again").toString()) }

        assertEquals(UnresolvedDownload::class.java, failure.javaClass)
    }

    @Test
    fun `a redirect without an address ends in an error`() {
        site.enqueue(MockResponse().setResponseCode(FOUND))

        val failure = failureOf { resolve(site.url("/invoice").toString()) }

        assertEquals(UnresolvedDownload::class.java, failure.javaClass)
    }

    @Test
    fun `plain http is refused when only https is allowed`() {
        val failure = failureOf { resolve(site.url("/invoice").toString(), TransportPolicy.HTTPS_ONLY) }

        assertEquals(CleartextRefused::class.java, failure.javaClass)
        assertEquals(0, site.requestCount)
    }

    @Test
    fun `something that isn't a web address ends in an error`() {
        val failure = failureOf { resolve("blob:https://www.cardmarket.com/1") }

        assertEquals(UnresolvedDownload::class.java, failure.javaClass)
    }

    private companion object {
        const val COOKIE = "PHPSESSID=test"
        const val AGENT = "test-agent"
        const val FOUND = 302
        const val LOOP = 6
    }
}
