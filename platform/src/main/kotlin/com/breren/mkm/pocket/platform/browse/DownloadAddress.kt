/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 16:46:27.399329
+ Revised: 	2026/12/14 22:50:27.046050
*/

/*
 * Where a download really comes from, found before Android's download
 * manager fetches it. The download manager follows every redirect itself,
 * to any host and even to plain http, and sends the request's headers again
 * on each hop: a Cookie header given for a Cardmarket address would reach
 * wherever Cardmarket redirects. So the app follows every redirect first,
 * on any host, with a client that refuses plain http in a release build;
 * it reads each answer's headers and closes it without reading the file,
 * sends the cookie only to Cardmarket over https, and hands the download
 * manager the final address, with the cookie only when that address is
 * Cardmarket's too. A server that answers the download manager differently
 * from the app could still redirect it; that is the one hop not checked.
 */
package com.breren.mkm.pocket.platform.browse

import com.breren.mkm.pocket.platform.network.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** The address to download from, and the cookie to send there (null: none). */
data class ResolvedDownload(
    val url: String,
    val cookie: String?,
)

/** A download address that redirects too often, or to something that isn't a web address. */
class UnresolvedDownload(
    message: String,
) : IOException(message)

/** Follows a download's redirects with [client], which must not follow them itself. */
class DownloadAddress(
    private val client: OkHttpClient,
    private val cookies: (String) -> String?,
    private val trusted: (HttpUrl) -> Boolean,
) {
    /** Resolves [url] for [userAgent]; throws [IOException] when it can't be reached or resolved. */
    suspend fun resolve(
        url: String,
        userAgent: String,
    ): ResolvedDownload =
        withContext(Dispatchers.IO) {
            var current = url.toHttpUrlOrNull() ?: throw UnresolvedDownload("not a web address")
            repeat(MAX_HOPS) {
                val next = redirectOf(current, userAgent) ?: return@withContext found(current)
                current = next
            }
            throw UnresolvedDownload("too many redirects")
        }

    private fun found(url: HttpUrl): ResolvedDownload = ResolvedDownload(url.toString(), cookieFor(url))

    private fun cookieFor(url: HttpUrl): String? = if (trusted(url)) cookies(url.toString()) else null

    // The next address when [url] answers with a redirect, null when it answers with the file.
    private suspend fun redirectOf(
        url: HttpUrl,
        userAgent: String,
    ): HttpUrl? {
        val request = Request.Builder().url(url).header("User-Agent", userAgent)
        cookieFor(url)?.let { request.header("Cookie", it) }
        client.newCall(request.build()).await().use { answer ->
            if (!answer.isRedirect) return null
            val location = answer.header("Location") ?: throw UnresolvedDownload("a redirect without an address")
            return url.resolve(location) ?: throw UnresolvedDownload("a redirect to something else than a web address")
        }
    }

    private companion object {
        const val MAX_HOPS = 5
    }
}
