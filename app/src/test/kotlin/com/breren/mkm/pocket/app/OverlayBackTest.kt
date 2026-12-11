/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 13:32:53.067614
+ Revised: 	2026/12/11 15:23:51.073621
*/

/*
 * Back between the pages over Cardmarket (Overlay.back, AppActions.kt):
 * the license and the game picker go back to Settings, Settings to
 * Cardmarket.
 */
package com.breren.mkm.pocket.app

import com.breren.mkm.pocket.ui.workspace.Overlay
import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayBackTest {
    @Test
    fun theLicenseAndThePickerGoBackToSettings() {
        assertEquals(Overlay.SETTINGS, Overlay.LICENSE.back())
        assertEquals(Overlay.SETTINGS, Overlay.GAMES.back())
    }

    @Test
    fun settingsGoesBackToCardmarket() {
        assertEquals(Overlay.NONE, Overlay.SETTINGS.back())
        assertEquals(Overlay.NONE, Overlay.NONE.back())
    }
}
