/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:09:50.181581
+ Revised: 	2026/12/15 10:09:50.181581
*/

/*
 * Pressing Log in for the person (docs/design-decisions.md, "Filling, then
 * pressing Log in once"): once a sign-in form holds the saved username and
 * password, the app presses its button; once a code page holds the code the
 * app put in, it presses that one. Each step is pressed at most once until
 * a sign-in is seen to work, so a wrong password or code never loops into a
 * locked account: a failed try brings the same form back, and the person
 * presses it from then on.
 *
 * The step last pressed is kept between runs (a restart doesn't buy another
 * try). It is cleared when a Cardmarket page shows no sign-in form and no
 * code field (the sign-in got through, or the person is simply browsing),
 * when the person saves a sign-in (a corrected password gets its try) and
 * when they ask for the fill from the menu (they want it pressed now). The
 * Settings switch turns pressing off altogether.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.logging.Logger

/** A step of Cardmarket's sign-in whose button the app may press. */
enum class SignInStep { LOGIN, CODE }

/** Where the step last pressed is kept between runs. */
interface PressedStepStore {
    fun load(): SignInStep?

    fun save(step: SignInStep?)
}

/** Decides whether the app presses a sign-in step's button, and remembers what it pressed. */
class SignInPresses(
    private val store: PressedStepStore,
    private val enabled: () -> Boolean,
    private val log: Logger,
) {
    private var pressed: SignInStep? = store.load()

    /** Whether [step]'s button may be pressed now: pressing is on and that step wasn't tried without success. */
    fun mayPress(step: SignInStep): Boolean {
        if (!enabled()) return false
        val tried = pressed
        return when (step) {
            // Any step tried since the last sign-in that worked means a form came back: the person goes on.
            SignInStep.LOGIN -> tried == null
            // The code step follows a pressed Log in; a code pressed once and asked again failed.
            SignInStep.CODE -> tried != SignInStep.CODE
        }
    }

    /** [step]'s button was pressed. */
    fun pressed(step: SignInStep) {
        remember(step)
        log.info("sign_in_pressed", "step" to step)
    }

    /** A Cardmarket page showed no sign-in form and no code field: a try may be made again. */
    fun noSignInShown() {
        if (pressed == null) return
        remember(null)
        log.info("sign_in_passed")
    }

    /** The person saved a sign-in or asked for the fill: the next form gets its try. */
    fun allowAgain() {
        if (pressed == null) return
        remember(null)
        log.info("sign_in_try_allowed")
    }

    private fun remember(step: SignInStep?) {
        pressed = step
        store.save(step)
    }
}
