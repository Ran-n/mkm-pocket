/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.483461
+ Revised: 	2026/12/10 16:53:58.854340
*/

/*
 * What the update controls do (dispatched by UpdateDispatch in app/AppActions.kt to UpdateController).
 */
package com.breren.mkm.pocket.ui.update

/** What the update controls do (UpdateController). */
interface UpdateActions {
    fun update()

    fun cancel()

    fun skip()

    fun hideBanner()

    fun checkNow()

    fun stopSkipping()

    fun checkAutomatically()

    fun checkOnlyByHand()
}
