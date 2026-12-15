/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.419874
+ Revised: 	2026/12/15 10:16:43.208040
*/

/*
 * The tags the rendered tests find controls by (app/src/androidTest).
 */
package com.breren.mkm.pocket.ui.shared

/** Tags the rendered tests find controls by. */
object TestTags {
    const val SETUP = "setup"
    const val USERNAME = "username"
    const val EMAIL = "email"
    const val PASSWORD_FIELD = "password_field"
    const val SECRET = "secret"
    const val SECRET_CHECK = "secret_check"
    const val SAVE = "save"
    const val CANCEL_EDIT = "cancel_edit"
    const val LOCKED = "locked"
    const val UNLOCK = "unlock"
    const val BUSY = "busy"
    const val PROBLEM = "problem"
    const val REMEDY = "remedy"
    const val BROWSER = "browser"
    const val BROWSER_BAR = "browser_bar"
    const val ENTER_CODE = "enter_code"
    const val DESKTOP = "desktop"
    const val MENU = "menu"
    const val FORGET_DIALOG = "forget_dialog"
    const val UPDATE_BANNER = "update_banner"
    const val ABOUT = "about"
    const val SETTINGS = "settings"
    const val SETTINGS_GAME = "settings_game"
    const val SETTINGS_DESKTOP = "settings_desktop"
    const val SETTINGS_PRESS = "settings_press"
    const val GAMES = "games"
    const val GAME_OTHER = "game_other"

    /** The picker's button for the game at [slug]. */
    fun game(slug: String): String = "game_$slug"

    const val LICENSE = "license"
    const val CLOSE_DIALOG = "close_dialog"
}
