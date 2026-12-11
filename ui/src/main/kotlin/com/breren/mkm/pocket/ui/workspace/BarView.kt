/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 12:26:09.552625
+ Revised: 	2026/12/11 12:26:09.552625
*/

/*
 * What the bar above Cardmarket shows (BrowserBar.kt), built by the app
 * from the open login, the page's code step and the browser settings.
 */
package com.breren.mkm.pocket.ui.workspace

import com.breren.mkm.pocket.model.browse.SiteView

/** What the bar shows: whether the account has codes, whether the page asks for one, which site is shown. */
class BarView(
    val hasCode: Boolean,
    val codeAsked: Boolean,
    val site: SiteView,
)
