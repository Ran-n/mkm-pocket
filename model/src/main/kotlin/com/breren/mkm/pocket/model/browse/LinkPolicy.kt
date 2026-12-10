/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:03.841888
+ Revised: 	2026/12/10 13:59:03.841888
*/

/*
 * Which URLs the web view opens, and on which pages the app may fill in the
 * saved login. Every https page opens inside, so payment pages a checkout
 * passes through (and their return to Cardmarket) stay in the app; mail,
 * phone and other app links go to the phone; `javascript:`, `file:`,
 * `intent:` and plain http open nowhere. The login is only ever handed to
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

    internal fun parse(url: String): URI? =
        try {
            URI(url)
        } catch (_: URISyntaxException) {
            null
        }
}
