/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 16:46:28.203414
+ Revised: 	2026/12/14 22:50:27.461137
*/

/*
 * Following a download's redirects before the download manager does: the
 * cookie goes only to trusted addresses, an untrusted one is followed too
 * but never gets it, and loops, empty redirects and plain http (on any
 * host) end in an error instead of a download.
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
    fun `a redirect to another host is followed there without the cookie`() {
        val target = elsewhere.url("/storage/invoice.pdf").toString()
        site.enqueue(redirectTo(target))
        elsewhere.enqueue(MockResponse().setBody("pdf"))

        val resolved = resolve(site.url("/invoice").toString())

        assertEquals(ResolvedDownload(target, null), resolved)
        assertEquals(null, elsewhere.takeRequest().getHeader("Cookie"))
    }

    @Test
    fun `another host's own redirects are followed too, without the cookie`() {
        val target = elsewhere.url("/storage/invoice.pdf").toString()
        elsewhere.enqueue(redirectTo("/storage/invoice.pdf"))
        elsewhere.enqueue(MockResponse().setBody("pdf"))

        val resolved = resolve(elsewhere.url("/invoice").toString())

        assertEquals(ResolvedDownload(target, null), resolved)
        assertEquals(null, elsewhere.takeRequest().getHeader("Cookie"))
        assertEquals(null, elsewhere.takeRequest().getHeader("Cookie"))
    }

    @Test
    fun `an untrusted address is checked without a cookie`() {
        elsewhere.enqueue(MockResponse().setBody("pdf"))
        val url = elsewhere.url("/file").toString()

        assertEquals(ResolvedDownload(url, null), resolve(url))
        assertEquals(null, elsewhere.takeRequest().getHeader("Cookie"))
    }

    @Test
    fun `plain http on another host is refused when only https is allowed`() {
        val failure = failureOf { resolve(elsewhere.url("/file").toString(), TransportPolicy.HTTPS_ONLY) }

        assertEquals(CleartextRefused::class.java, failure.javaClass)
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
