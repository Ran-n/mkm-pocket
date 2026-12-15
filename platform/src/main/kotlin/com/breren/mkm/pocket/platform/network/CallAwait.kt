/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/14 22:45:42.636118
+ Revised: 	2026/12/14 23:00:39.953004
*/

/*
 * A call that stops when its coroutine does. A blocking execute() ignores
 * cancellation: a Cancel tapped during a stalled connect or header wait would
 * wait out the 10 s connect or 60 s read timeout. Here the call runs on
 * OkHttp's own threads and a cancelled coroutine cancels it at once.
 */
package com.breren.mkm.pocket.platform.network

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The call's answer; throws the call's [IOException], and cancels the call if the coroutine is cancelled. */
suspend fun Call.await(): Response =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onResponse(
                    call: Call,
                    response: Response,
                ) {
                    // A cancel that lands after the answer still closes it, so its connection is freed.
                    continuation.resume(response) { _, unused, _ -> unused.close() }
                }

                override fun onFailure(
                    call: Call,
                    e: IOException,
                ) {
                    continuation.resumeWithException(e)
                }
            },
        )
    }
