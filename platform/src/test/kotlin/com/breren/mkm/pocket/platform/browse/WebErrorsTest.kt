/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/08 19:45:48.133066
+ Revised: 	2026/12/10 13:59:11.119242
*/

/*
 * The web view's load errors as the model's problems: a failed TLS
 * handshake is a certificate problem, anything else a site that's down
 * or no network, by whether the phone is online.
 */
package com.breren.mkm.pocket.platform.browse

import android.webkit.WebViewClient
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.platform.network.NetworkStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class WebErrorsTest {
    private val online = NetworkStatus { true }
    private val offline = NetworkStatus { false }

    @Test
    fun `a failed handshake is a certificate problem even offline`() {
        assertEquals(Problem.CERTIFICATE, WebErrors.problemOf(WebViewClient.ERROR_FAILED_SSL_HANDSHAKE, offline))
    }

    @Test
    fun `any other error is the site down online and no network offline`() {
        listOf(WebViewClient.ERROR_HOST_LOOKUP, WebViewClient.ERROR_TIMEOUT, WebViewClient.ERROR_CONNECT).forEach {
            assertEquals(Problem.SITE_DOWN, WebErrors.problemOf(it, online))
            assertEquals(Problem.NO_NETWORK, WebErrors.problemOf(it, offline))
        }
    }
}
