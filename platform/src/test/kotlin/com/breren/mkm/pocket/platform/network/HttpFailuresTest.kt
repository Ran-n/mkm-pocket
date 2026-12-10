/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/08 19:45:48.099008
+ Revised: 	2026/12/10 13:59:11.747385
*/

/*
 * Request failures sorted for the updater's messages: a certificate problem
 * is one whatever wraps it, the rest by the kind of error.
 */
package com.breren.mkm.pocket.platform.network

import com.breren.mkm.pocket.model.update.NetworkReason
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLPeerUnverifiedException

class HttpFailuresTest {
    @Test
    fun `a certificate problem is named as one`() {
        listOf(
            SSLHandshakeException("bad"),
            SSLPeerUnverifiedException("bad"),
            IOException("wrapped", CertificateException("expired")),
        ).forEach {
            assertEquals(NetworkReason.SecureConnectionFailed, HttpFailures.updateReason(it))
        }
    }

    @Test
    fun `the updater names each kind of error`() {
        assertEquals(NetworkReason.NotHttps, HttpFailures.updateReason(CleartextRefused()))
        assertEquals(NetworkReason.NotFound, HttpFailures.updateReason(UnknownHostException("x")))
        assertEquals(NetworkReason.TimedOut, HttpFailures.updateReason(SocketTimeoutException()))
        assertEquals(NetworkReason.SecureConnectionFailed, HttpFailures.updateReason(SSLException("reset")))
        assertEquals(NetworkReason.ConnectionFailed, HttpFailures.updateReason(IOException("reset")))
    }
}
