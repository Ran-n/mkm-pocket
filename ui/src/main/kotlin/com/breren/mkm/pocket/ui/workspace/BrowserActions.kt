/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:14.158823
+ Revised: 	2026/12/10 13:59:14.158823
*/

/*
 * What the bar above Cardmarket can do (dispatched by app/AppActions.kt).
 */
package com.breren.mkm.pocket.ui.workspace

/** What the bar's code and menu do. */
interface BrowserActions {
    fun fillSignIn()

    fun copyCode()

    fun reload()

    fun editLogin()

    fun lock()

    fun askToForget()

    fun showAbout()
}
