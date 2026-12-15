/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:08.537996
+ Revised: 	2026/12/14 23:00:39.758946
*/

/*
 * Where the app's updates come from: the public forges (GitHub and GitLab,
 * model/update/ReleaseOffer.kt). Requests carry only the URL, Accept and
 * `User-Agent: mkm-pocket/<version>`: no cookie and no identifier. A
 * cancelled check or download stops its request at once (CallAwait). Answers
 * are capped: 1 MiB for the release JSON, 1 KiB for `.b3` and `.minisig`.
 * The files are trusted for their signature, not for the host they come
 * from.
 */
package com.breren.mkm.pocket.platform.network

import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.update.DownloadBody
import com.breren.mkm.pocket.model.update.Forge
import com.breren.mkm.pocket.model.update.NetworkReason
import com.breren.mkm.pocket.model.update.UpdateException
import com.breren.mkm.pocket.model.update.UpdateFailure
import com.breren.mkm.pocket.model.update.UpdateSource
import com.breren.mkm.pocket.model.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InputStream

/** The clients a [ForgeUpdateSource] uses. */
class UpdateHttp(
    val checks: OkHttpClient,
    val downloads: OkHttpClient,
)

/** [UpdateSource] over the forges' public APIs. */
class ForgeUpdateSource(
    private val http: UpdateHttp,
    private val log: Logger,
) : UpdateSource {
    override suspend fun latest(forge: Forge): String =
        withContext(Dispatchers.IO) {
            execute(request(forge.latestUrl, forge.accept)) { response ->
                if (response.code == HTTP_OK) capped(response, Updater.ANSWER_LIMIT) else refused(response, forge.name)
            }
        }

    override suspend fun text(
        url: String,
        limit: Int,
    ): String =
        withContext(Dispatchers.IO) {
            execute(request(url, ACCEPT_ANY)) { response ->
                if (response.code == HTTP_OK) capped(response, limit) else refused(response, "file")
            }
        }

    override suspend fun download(url: String): DownloadBody =
        withContext(Dispatchers.IO) {
            val call = http.downloads.newCall(request(url, ACCEPT_BINARY))
            val response =
                try {
                    call.await()
                } catch (error: IOException) {
                    throw networkFailure(error)
                }
            if (response.code != HTTP_OK) response.use { refused(it, "download") }
            val body = response.body ?: response.use { refused(it, "download") }
            // Cancelling the call closes its socket: a read blocked on it fails at once.
            DownloadBody(body.byteStream(), body.contentLength().takeIf { it >= 0 }, call::cancel) { response.close() }
        }

    private fun request(
        url: String,
        accept: String,
    ): Request {
        // The address comes from a release answer: a malformed one is a bad answer, never a crash.
        val address = url.toHttpUrlOrNull() ?: throw UpdateException(UpdateFailure.BadAnswer("not a web address"))
        return Request
            .Builder()
            .url(address)
            .header("Accept", accept)
            .build()
    }

    private suspend fun <T> execute(
        request: Request,
        read: (Response) -> T,
    ): T {
        val response =
            try {
                http.checks.newCall(request).await()
            } catch (error: IOException) {
                throw networkFailure(error)
            }
        return try {
            response.use(read)
        } catch (error: IOException) {
            throw networkFailure(error)
        }
    }

    private fun capped(
        response: Response,
        limit: Int,
    ): String {
        val body = response.body ?: return ""
        val bytes = body.byteStream().use { readAtMost(it, limit + 1) }
        if (bytes.size > limit) throw UpdateException(UpdateFailure.Network(NetworkReason.TooLarge))
        return bytes.toString(Charsets.UTF_8)
    }

    /** Up to [count] bytes (InputStream.readNBytes needs Android 13). */
    private fun readAtMost(
        input: InputStream,
        count: Int,
    ): ByteArray {
        val buffer = ByteArray(count)
        var filled = 0
        while (filled < count) {
            val read = input.read(buffer, filled, count - filled)
            if (read < 0) break
            filled += read
        }
        return buffer.copyOf(filled)
    }

    private fun refused(
        response: Response,
        what: String,
    ): Nothing {
        log.warn("update_source_answered", "what" to what, "status" to response.code)
        throw UpdateException(UpdateFailure.Network(NetworkReason.ServerAnswered(response.code)))
    }

    private fun networkFailure(error: IOException): UpdateException {
        val reason = HttpFailures.updateReason(error)
        log.warn("update_request_failed", "reason" to reason)
        return UpdateException(UpdateFailure.Network(reason), error)
    }

    private companion object {
        const val HTTP_OK = 200
        const val ACCEPT_ANY = "*/*"
        const val ACCEPT_BINARY = "application/octet-stream"
    }
}
