/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.210556
+ Revised: 	2026/12/10 13:59:13.215872
*/

/*
 * What About can do besides updates (dispatched by app/AppActions.kt).
 */
package com.breren.mkm.pocket.ui.about

/** What About can do besides updates. */
interface AboutActions {
    fun openLink(url: String)

    fun readLicense()

    fun back()
}
