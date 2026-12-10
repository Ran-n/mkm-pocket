/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:04.197759
+ Revised: 	2026/12/10 13:59:04.197759
*/

/*
 * Whether the app may use plain http: never in a release build; debug builds
 * allow it so the instrumented tests can use local stand-in servers (the
 * updater's fake forges, the fake sign-in page). Chosen once in
 * app/PocketContainer.kt and applied by :platform's HTTP clients and
 * downloads.
 */
package com.breren.mkm.pocket.model.network

/** The transport rule. */
enum class TransportPolicy { HTTPS_ONLY, HTTP_ALLOWED }
