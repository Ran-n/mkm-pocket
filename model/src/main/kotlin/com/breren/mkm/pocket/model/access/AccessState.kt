/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:03.580764
+ Revised: 	2026/12/19 23:56:53.612161
*/

/*
 * What the app shows, as one value: the step of getting into Cardmarket.
 * Made by AccessController; drawn by :ui (PocketScreen).
 */
package com.breren.mkm.pocket.model.access

import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.model.vault.FieldProblem

/** Why the login form is open. */
enum class SetupKind {
    /** Nothing saved yet. */
    FIRST,

    /** The person chose to change what is saved; Cancel returns to Cardmarket. */
    EDIT,

    /** What was saved can't be opened any more (a key Android invalidated, a damaged file): enter it again. */
    REENTER,
}

/** The step the app is at. */
sealed interface AccessState {
    /** Reading what is saved. */
    data object Loading : AccessState

    /**
     * The login form: [draft] is what it holds (typed so far, or the saved login when editing),
     * [fields] what is wrong with it, [problem] why the last try failed, if it did.
     */
    data class Setup(
        val kind: SetupKind,
        val draft: CardmarketLogin? = null,
        val fields: List<FieldProblem> = emptyList(),
        val problem: Problem? = null,
    ) : AccessState

    /** Asking the person to unlock to seal and save the login. */
    data object Saving : AccessState

    /** A login is saved but not open: unlock to use it, with why the last try failed, if it did. */
    data class Locked(
        val problem: Problem? = null,
    ) : AccessState

    /** Asking the person to unlock to open the login. */
    data object Unlocking : AccessState

    /**
     * Cardmarket is open at [url]; [visit] grows each time the page must be (re)loaded; [problem] is why the
     * page couldn't load, if it couldn't.
     */
    data class Open(
        val url: String,
        val visit: Int,
        val problem: Problem? = null,
    ) : AccessState
}
