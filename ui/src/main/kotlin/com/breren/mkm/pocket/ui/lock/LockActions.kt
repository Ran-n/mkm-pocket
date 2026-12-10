/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.266768
+ Revised: 	2026/12/10 13:59:13.365626
*/

/*
 * What the locked screen can do (dispatched by app/AppActions.kt to AccessController).
 */
package com.breren.mkm.pocket.ui.lock

/** What the locked screen can do. */
interface LockActions {
    fun unlock()
}
