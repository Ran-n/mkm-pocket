/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:08.569776
+ Revised: 	2026/12/10 16:53:58.429132
*/

/*
 * The updater's HTTP clients and their settings: 10 s to connect, 30 s for
 * a whole call, 60 s without data on a download, no cookie jar (Cardmarket's
 * session lives in the web view, never here), and requests that carry only
 * the URL, Accept and `User-Agent: mkm-pocket/<version>`. Plain http is
 * refused unless the build allows it (debug builds, for the tests' fake
 * forges). The forges redirect (GitLab's permalink answers 303, release
 * files redirect to storage), so the clients follow redirects, but never
 * from https to http. The download probe follows none (DownloadAddress does,
 * hop by hop) and keeps the web view's User-Agent.
 */
package com.breren.mkm.pocket.platform.network

import com.breren.mkm.pocket.model.network.TransportPolicy
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Builds the app's HTTP clients. */
object HttpClients {
    private const val CONNECT_SECONDS = 10L
    private const val CALL_SECONDS = 30L
    private const val READ_SECONDS = 60L

    /** For the update check and its small files. */
    fun updateChecks(
        userAgent: String,
        transport: TransportPolicy,
    ): OkHttpClient = base(userAgent, transport).callTimeout(CALL_SECONDS, TimeUnit.SECONDS).build()

    /** For downloads: no total limit here (the download enforces 30 minutes), 60 s without data. */
    fun downloads(
        userAgent: String,
        transport: TransportPolicy,
    ): OkHttpClient = base(userAgent, transport).readTimeout(READ_SECONDS, TimeUnit.SECONDS).build()

    /** For finding where a web page's download really comes from: follows no redirect. */
    fun downloadProbes(transport: TransportPolicy): OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(CONNECT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(CALL_SECONDS, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .addInterceptor(HttpsOnly(transport))
            .build()

    private fun base(
        userAgent: String,
        transport: TransportPolicy,
    ): OkHttpClient.Builder =
        OkHttpClient
            .Builder()
            .connectTimeout(CONNECT_SECONDS, TimeUnit.SECONDS)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .addInterceptor(Identify(userAgent, transport))
}

/** A request to a plain http URL when only https is allowed. */
class CleartextRefused : IOException("the server didn't use HTTPS")

private class HttpsOnly(
    private val transport: TransportPolicy,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (!chain.request().isHttps && transport == TransportPolicy.HTTPS_ONLY) throw CleartextRefused()
        return chain.proceed(chain.request())
    }
}

private class Identify(
    private val userAgent: String,
    private val transport: TransportPolicy,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (!request.isHttps && transport == TransportPolicy.HTTPS_ONLY) throw CleartextRefused()
        return chain.proceed(request.newBuilder().header("User-Agent", userAgent).build())
    }
}
