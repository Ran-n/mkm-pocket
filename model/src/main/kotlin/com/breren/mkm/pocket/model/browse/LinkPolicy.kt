/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:03.841888
+ Revised: 	2026/12/11 19:06:44.828465
*/

/*
 * Which URLs the web view opens, and on which pages the app may fill in the
 * saved login. Every https page opens inside, so payment pages a checkout
 * passes through (and their return to Cardmarket) stay in the app; mail and
 * phone links (`mailto:`, `tel:`) go to the phone; every other scheme
 * (`intent:`, `sms:`, `geo:`, `javascript:`, `file:`, plain http) opens
 * nowhere. The login is only ever handed to
 * pages of Cardmarket itself, over https. Applied by :platform's
 * CardmarketWebViewClient.
 */
package com.breren.mkm.pocket.model.browse

import java.net.URI
import java.net.URISyntaxException

/** Where a navigation should go. */
enum class LinkTarget {
    /** An https page: open it in the app. */
    INSIDE,

    /** A mail or phone link: hand it to the app that handles it. */
    OUTSIDE,

    /** Not a URL the app opens (`javascript:`, `file:`, `intent:`, http, unreadable): ignore it. */
    BLOCKED,
}

/** Cardmarket's addresses. */
object CardmarketSite {
    /** Where the app opens; Cardmarket sends it on to the person's language. */
    const val HOME = "https://www.cardmarket.com/"
    private const val DOMAIN = "cardmarket.com"

    /** Whether [url] is a page of Cardmarket itself over https: the only pages the login is filled into. */
    fun isCardmarket(url: String): Boolean {
        val uri = LinkPolicy.parse(url) ?: return false
        val host = uri.host?.lowercase() ?: return false
        val port = uri.port
        return uri.scheme.equals("https", ignoreCase = true) &&
            (host == DOMAIN || host.endsWith(".$DOMAIN")) &&
            (port == -1 || port == HTTPS_PORT)
    }

    private const val HTTPS_PORT = 443
}

/** The link rules. */
object LinkPolicy {
    private val OUTSIDE_SCHEMES = setOf("mailto", "tel")

    /** Where [url] belongs. */
    fun target(url: String): LinkTarget {
        val scheme = parse(url)?.scheme?.lowercase() ?: return LinkTarget.BLOCKED
        return when {
            scheme == "https" -> LinkTarget.INSIDE
            scheme in OUTSIDE_SCHEMES -> LinkTarget.OUTSIDE
            else -> LinkTarget.BLOCKED
        }
    }

    // The web view passes some characters on unescaped (`|`, `[` and `]` in a query) that java.net.URI refuses:
    // those are escaped after the host before a second try, so such a Cardmarket address still opens.
    internal fun parse(url: String): URI? = strict(url) ?: strict(escapedAfterHost(url))

    private fun strict(url: String): URI? =
        try {
            URI(url)
        } catch (_: URISyntaxException) {
            null
        }

    private fun escapedAfterHost(url: String): String {
        val authority = url.indexOf("//")
        val pathStart = if (authority < 0) 0 else url.indexOf('/', authority + 2).takeIf { it >= 0 } ?: url.length
        val rest =
            url.substring(pathStart).fold(StringBuilder()) { out, char ->
                if (char in LOOSE) out.append("%%%02X".format(char.code)) else out.append(char)
            }
        return url.substring(0, pathStart) + rest
    }

    private const val LOOSE = "|[]{}^`\\\" <>"
}
