/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/19 23:54:00.129263
+ Revised: 	2026/12/19 23:54:00.129263
*/

/*
 * Cardmarket's own pages as the web view's origin rules name them, for the
 * scripts run at the start of a page (DesktopLayout, SearchFocus).
 */
package com.breren.mkm.pocket.platform.browse

/** The origins document-start scripts run on. */
internal object CardmarketOrigins {
    /** The site and every subdomain (www): *. covers only subdomains. */
    val ALL = setOf("https://cardmarket.com", "https://*.cardmarket.com")
}
