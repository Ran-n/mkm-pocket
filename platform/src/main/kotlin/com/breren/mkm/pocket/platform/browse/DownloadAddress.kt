/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 16:46:27.399329
+ Revised: 	2026/12/10 16:53:59.051223
*/

/*
 * Where a download really comes from, found before Android's download
 * manager fetches it. The download manager follows every redirect itself,
 * to any host and even to plain http, and sends the request's headers again
 * on each hop: a Cookie header given for a Cardmarket address would reach
 * wherever Cardmarket redirects. So the app follows the redirects first,
 * reading only the answers' headers and sending the cookie only to
 * Cardmarket over https, and hands the download manager the final address,
 * with the cookie only when that address is Cardmarket's too.
 */
package com.breren.mkm.pocket.platform.browse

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
                if (!trusted(current)) return@withContext ResolvedDownload(current.toString(), null)
                val next = redirectOf(current, userAgent) ?: return@withContext found(current)
                current = next
            }
            throw UnresolvedDownload("too many redirects")
        }

    private fun found(url: HttpUrl): ResolvedDownload = ResolvedDownload(url.toString(), cookies(url.toString()))

    // The next address when [url] answers with a redirect, null when it answers with the file.
    private fun redirectOf(
        url: HttpUrl,
        userAgent: String,
    ): HttpUrl? {
        val request = Request.Builder().url(url).header("User-Agent", userAgent)
        cookies(url.toString())?.let { request.header("Cookie", it) }
        client.newCall(request.build()).execute().use { answer ->
            if (!answer.isRedirect) return null
            val location = answer.header("Location") ?: throw UnresolvedDownload("a redirect without an address")
            return url.resolve(location) ?: throw UnresolvedDownload("a redirect to something else than a web address")
        }
    }

    private companion object {
        const val MAX_HOPS = 5
    }
}
