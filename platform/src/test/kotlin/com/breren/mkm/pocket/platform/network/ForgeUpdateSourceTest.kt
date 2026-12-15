/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/08 19:45:48.065516
+ Revised: 	2026/12/14 23:00:39.795583
*/

/*
 * The update source over a real HTTP server: answers are capped at their
 * limit, a status other than 200 is the server's answer, an address that
 * isn't a web address is a bad answer, plain HTTP is refused when only
 * HTTPS is allowed, the forges' redirects (GitLab's 303, release files sent
 * to storage) are followed, and a cancelled request stops at once instead of
 * waiting out its timeout.
 */
package com.breren.mkm.pocket.platform.network

import com.breren.mkm.pocket.model.network.TransportPolicy
import com.breren.mkm.pocket.model.update.Forge
import com.breren.mkm.pocket.model.update.ForgeFormat
import com.breren.mkm.pocket.model.update.NetworkReason
import com.breren.mkm.pocket.model.update.UpdateException
import com.breren.mkm.pocket.model.update.UpdateFailure
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.TimeUnit

class ForgeUpdateSourceTest {
    private val server = MockWebServer()

    private fun source(transport: TransportPolicy = TransportPolicy.HTTP_ALLOWED): ForgeUpdateSource {
        val http =
            UpdateHttp(
                HttpClients.updateChecks("mkm-pocket-test", transport),
                HttpClients.downloads("mkm-pocket-test", transport),
            )
        return ForgeUpdateSource(http, quietLog)
    }

    @After
    fun stop() = server.shutdown()

    private fun url(path: String = "/file") = server.url(path).toString()

    private fun body(text: String) = server.enqueue(MockResponse().setBody(text))

    private fun failureOf(call: suspend () -> Unit): UpdateFailure {
        try {
            runBlocking { call() }
        } catch (error: UpdateException) {
            return error.failure
        }
        fail("the call succeeded")
        error("unreachable")
    }

    @Test
    fun `a text up to its limit is read whole`() {
        body("x".repeat(LIMIT))
        assertEquals("x".repeat(LIMIT), runBlocking { source().text(url(), LIMIT) })
    }

    @Test
    fun `a text over its limit is too large`() {
        body("x".repeat(LIMIT + 1))
        assertEquals(UpdateFailure.Network(NetworkReason.TooLarge), failureOf { source().text(url(), LIMIT) })
    }

    @Test
    fun `a status other than 200 is the server's answer`() {
        server.enqueue(MockResponse().setResponseCode(NOT_FOUND))
        val failure = failureOf { source().text(url(), LIMIT) }
        assertEquals(UpdateFailure.Network(NetworkReason.ServerAnswered(NOT_FOUND)), failure)
    }

    @Test
    fun `an address that isn't a web address is a bad answer, asking nobody`() {
        assertEquals(UpdateFailure.BadAnswer("not a web address"), failureOf { source().text("ftp://x/y", LIMIT) })
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `the latest release is asked for with the forge's accept header`() {
        body("{}")
        val forge = Forge("GitHub", url("/latest"), ForgeFormat.GITHUB)

        assertEquals("{}", runBlocking { source().latest(forge) })
        assertEquals(forge.accept, server.takeRequest().getHeader("Accept"))
    }

    @Test
    fun `a download streams the body with its length`() {
        val bytes = ByteArray(DOWNLOAD_SIZE) { it.toByte() }
        server.enqueue(MockResponse().setBody(okio.Buffer().write(bytes)))

        runBlocking { source().download(url()) }.use { download ->
            assertEquals(DOWNLOAD_SIZE.toLong(), download.declaredLength)
            assertArrayEquals(bytes, download.stream.readBytes())
        }
    }

    @Test
    fun `a refused download is the server's answer`() {
        server.enqueue(MockResponse().setResponseCode(NOT_FOUND))
        val failure = failureOf { source().download(url()).close() }
        assertEquals(UpdateFailure.Network(NetworkReason.ServerAnswered(NOT_FOUND)), failure)
    }

    @Test
    fun `plain http is refused when only https is allowed`() {
        val failure = failureOf { source(TransportPolicy.HTTPS_ONLY).text(url(), LIMIT) }
        assertEquals(UpdateFailure.Network(NetworkReason.NotHttps), failure)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `a forge's redirect is followed for the release answer`() {
        server.enqueue(MockResponse().setResponseCode(SEE_OTHER).setHeader("Location", "/releases/v1"))
        body("{}")
        val forge = Forge("GitLab", url("/permalink/latest"), ForgeFormat.GITLAB)

        assertEquals("{}", runBlocking { source().latest(forge) })
        assertEquals("/permalink/latest", server.takeRequest().path)
        assertEquals("/releases/v1", server.takeRequest().path)
    }

    @Test
    fun `a download redirected to storage is followed`() {
        server.enqueue(MockResponse().setResponseCode(FOUND).setHeader("Location", "/storage/app.apk"))
        server.enqueue(MockResponse().setBody("apk"))

        runBlocking { source().download(url("/release/app.apk")) }.use { download ->
            assertEquals("apk", download.stream.readBytes().toString(Charsets.UTF_8))
        }
        assertEquals("/release/app.apk", server.takeRequest().path)
        assertEquals("/storage/app.apk", server.takeRequest().path)
    }

    @Test
    fun `aborting a download stalled mid-file fails its read at once`() {
        server.enqueue(
            MockResponse()
                .setBody(okio.Buffer().write(ByteArray(DOWNLOAD_SIZE)))
                .throttleBody(SLOW_BYTES, SLOW_SECONDS, TimeUnit.SECONDS),
        )
        val download = runBlocking { source().download(url()) }
        val started = System.nanoTime()

        download.use {
            Thread {
                Thread.sleep(ABORT_AFTER_MILLIS)
                it.abort()
            }.start()
            val failure = runCatching { it.stream.readBytes() }.exceptionOrNull()

            assertTrue("the read ended without an error", failure is java.io.IOException)
        }
        val waitedMillis = (System.nanoTime() - started) / NANOS_PER_MILLI
        assertTrue("waited $waitedMillis ms", waitedMillis < STOPPED_WITHIN_MILLIS)
    }

    @Test
    fun `a cancelled request stops at once`() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val started = System.nanoTime()

        val result = runBlocking { withTimeoutOrNull(CANCEL_AFTER_MILLIS) { source().text(url(), LIMIT) } }

        assertEquals(null, result)
        val waitedMillis = (System.nanoTime() - started) / NANOS_PER_MILLI
        assertTrue("waited $waitedMillis ms", waitedMillis < STOPPED_WITHIN_MILLIS)
    }

    private companion object {
        const val LIMIT = 1024
        const val NOT_FOUND = 404
        const val DOWNLOAD_SIZE = 5000
        const val FOUND = 302
        const val SEE_OTHER = 303
        const val CANCEL_AFTER_MILLIS = 300L
        const val STOPPED_WITHIN_MILLIS = 5_000L
        const val NANOS_PER_MILLI = 1_000_000L
        const val SLOW_BYTES = 10L
        const val SLOW_SECONDS = 1L
        const val ABORT_AFTER_MILLIS = 300L
    }
}
