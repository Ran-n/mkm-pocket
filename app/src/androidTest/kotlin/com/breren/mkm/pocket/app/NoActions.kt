/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:58.897025
+ Revised: 	2026/12/15 10:16:43.013754
*/

/*
 * Screen actions that do nothing, for drawing screens alone (ScreenshotTest).
 */
package com.breren.mkm.pocket.app

import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.ui.workspace.PocketActions

/** Every action a drawn-alone screen may take, ignored. */
object NoActions : PocketActions {
    override fun save(draft: CardmarketLogin) = Unit

    override fun cancelEdit() = Unit

    override fun unlock() = Unit

    override fun fillSignIn() = Unit

    override fun enterCode() = Unit

    override fun copyCode() = Unit

    override fun reload() = Unit

    override fun editLogin() = Unit

    override fun lock() = Unit

    override fun askToForget() = Unit

    override fun showSettings() = Unit

    override fun desktopSite() = Unit

    override fun mobileSite() = Unit

    override fun pressLogIn() = Unit

    override fun leaveLogInToMe() = Unit

    override fun chooseGame(choice: GameChoice) = Unit

    override fun changeGame() = Unit

    override fun openLink(url: String) = Unit

    override fun readLicense() = Unit

    override fun back() = Unit

    override fun update() = Unit

    override fun cancel() = Unit

    override fun skip() = Unit

    override fun hideBanner() = Unit

    override fun checkNow() = Unit

    override fun stopSkipping() = Unit

    override fun checkAutomatically() = Unit

    override fun checkOnlyByHand() = Unit

    override fun confirmClose() = Unit

    override fun confirmForget() = Unit

    override fun dismissQuestion() = Unit
}
