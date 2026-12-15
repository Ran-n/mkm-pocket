/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:08.685493
+ Revised: 	2026/12/14 23:00:39.685644
*/

/*
 * Files a page offers for download (invoices, order lists) go to Android's
 * download manager, which shows them in the notification shade and the
 * Downloads app. The request carries the web view's cookies (the
 * Cardmarket session) only when the file is on Cardmarket itself, after
 * following its redirects first (DownloadAddress: the download manager would
 * send the cookie on to wherever they lead). Android 10 and up
 * save to the shared Downloads folder (no permission needed); Android 9
 * saves to the app's own Downloads folder, which needs no permission either.
 * The download manager fetches over plain HTTP whatever the app's network
 * security config says, so the app's transport rule is applied here: a
 * release build downloads over HTTPS only. A refused download is logged by
 * its scheme alone and told to the person in a short message.
 */
package com.breren.mkm.pocket.platform.browse

import android.app.DownloadManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.webkit.URLUtil
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.net.toUri
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.network.TransportPolicy
import com.breren.mkm.pocket.platform.R
import com.breren.mkm.pocket.platform.network.CleartextRefused
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.IOException

/** One download the web view asked for. */
class WebDownload(
    val url: String,
    val userAgent: String,
    val contentDisposition: String?,
    val mimeType: String?,
)

/** Starts downloads with the system's download manager. */
class WebDownloads(
    private val context: Context,
    private val transport: TransportPolicy,
    private val address: DownloadAddress,
    private val scope: CoroutineScope,
    private val log: Logger,
) {
    /** Queues [download] once its address is resolved, or refuses it ([DownloadRules]) with a log and a message. */
    fun start(download: WebDownload) {
        val verdict = DownloadRules.verdictFor(download.url, transport)
        if (verdict != DownloadVerdict.ALLOWED) return refuse(download.url, verdict)
        // A phone with the download manager turned off has none: say so, never report it queued.
        val manager =
            context.getSystemService(DownloadManager::class.java)
                ?: return refuse(download.url, DownloadVerdict.NO_DOWNLOADER)
        scope.launch {
            val resolved =
                try {
                    address.resolve(download.url, download.userAgent)
                } catch (error: CleartextRefused) {
                    // A redirect to plain http: told as such, not as an address that can't be reached.
                    log.warn("download_unresolved", "reason" to error.javaClass.simpleName)
                    return@launch refuse(download.url, DownloadVerdict.NOT_HTTPS)
                } catch (error: IOException) {
                    log.warn("download_unresolved", "reason" to error.javaClass.simpleName)
                    return@launch refuse(download.url, DownloadVerdict.UNREACHABLE)
                }
            enqueue(manager, download, resolved)
        }
    }

    private fun enqueue(
        manager: DownloadManager,
        download: WebDownload,
        resolved: ResolvedDownload,
    ) {
        val verdict = DownloadRules.verdictFor(resolved.url, transport)
        if (verdict != DownloadVerdict.ALLOWED) return refuse(resolved.url, verdict)
        val name = URLUtil.guessFileName(download.url, download.contentDisposition, download.mimeType)
        val request =
            DownloadManager
                .Request(resolved.url.toUri())
                .setMimeType(download.mimeType)
                .addRequestHeader("User-Agent", download.userAgent)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setTitle(name)
        resolved.cookie?.let { request.addRequestHeader("Cookie", it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
        } else {
            request.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, name)
        }
        manager.enqueue(request)
        log.info("download_queued", "mime" to download.mimeType)
    }

    private fun refuse(
        url: String,
        verdict: DownloadVerdict,
    ) {
        log.warn("download_refused", "scheme" to DownloadRules.schemeOf(url), "verdict" to verdict)
        Toast.makeText(context, DownloadRules.messageOf(verdict), Toast.LENGTH_LONG).show()
    }
}

/** Whether a download may go to the download manager. */
enum class DownloadVerdict {
    ALLOWED,

    /** Plain `http:` where only HTTPS is allowed. */
    NOT_HTTPS,

    /** Anything that isn't a web address the download manager can fetch (`blob:`, `data:`, …). */
    UNSUPPORTED,

    /** The phone has no download manager (turned off in its settings). */
    NO_DOWNLOADER,

    /** Where the file comes from couldn't be found (no connection, too many redirects). */
    UNREACHABLE,
}

/** The download rules, apart so they can be tested without Android. */
object DownloadRules {
    private const val MAX_SCHEME = 16

    fun verdictFor(
        url: String,
        transport: TransportPolicy,
    ): DownloadVerdict =
        when (schemeOf(url)) {
            "https" -> DownloadVerdict.ALLOWED
            "http" ->
                if (transport ==
                    TransportPolicy.HTTP_ALLOWED
                ) {
                    DownloadVerdict.ALLOWED
                } else {
                    DownloadVerdict.NOT_HTTPS
                }
            else -> DownloadVerdict.UNSUPPORTED
        }

    /** The sentence telling the person why a download didn't start. */
    @StringRes
    fun messageOf(verdict: DownloadVerdict): Int =
        when (verdict) {
            DownloadVerdict.NOT_HTTPS -> R.string.download_not_https
            DownloadVerdict.UNSUPPORTED -> R.string.download_unsupported
            DownloadVerdict.NO_DOWNLOADER -> R.string.download_no_downloader
            DownloadVerdict.UNREACHABLE -> R.string.download_unreachable
            DownloadVerdict.ALLOWED -> error("an allowed download has no refusal message")
        }

    /** The scheme alone, lower case and short: the only part of a refused address that is logged. */
    fun schemeOf(url: String): String =
        url
            .trim()
            .substringBefore(':', "")
            .lowercase()
            .take(MAX_SCHEME)
}
