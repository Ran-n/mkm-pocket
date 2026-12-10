/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:13.514526
+ Revised: 	2026/12/10 13:59:13.514526
*/

/*
 * What the login form can do (dispatched by app/AppActions.kt to AccessController).
 */
package com.breren.mkm.pocket.ui.setup

import com.breren.mkm.pocket.model.vault.CardmarketLogin

/** What the form can do. */
interface SetupActions {
    fun save(draft: CardmarketLogin)

    fun cancelEdit()
}
