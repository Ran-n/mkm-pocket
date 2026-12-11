/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:14.158823
+ Revised: 	2026/12/11 12:23:37.788905
*/

/*
 * What the bar above Cardmarket can do (dispatched by app/AppActions.kt).
 */
package com.breren.mkm.pocket.ui.workspace

/** What the bar's buttons and menu do. */
interface BrowserActions {
    fun fillSignIn()

    /** Types the code of this moment into the page's code field (the focused field first). */
    fun enterCode()

    fun copyCode()

    fun reload()

    fun editLogin()

    fun lock()

    fun askToForget()

    fun showSettings()

    /** Cardmarket's desktop site from now on. */
    fun desktopSite()

    /** Cardmarket's phone site from now on. */
    fun mobileSite()
}
