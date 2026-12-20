/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:09:50.181581
+ Revised: 	2026/12/19 23:56:53.779660
*/

/*
 * Pressing Log in for the person (docs/design-decisions.md, "Filling, then
 * pressing Log in once"): once a sign-in form holds the saved username and
 * password, the app presses its button; once the code page right after it
 * holds the code the app put in, it presses that one.
 *
 * Two rules, needing no guess about what Cardmarket's pages mean (they
 * can't be checked from here):
 * - Log in is pressed by itself at most LOGINS_A_DAY times in 24 hours, and
 *   never twice within LOGIN_SPACING. A wrong password brings the form back
 *   at once, so the person presses it; left alone it gets a few tries a
 *   day, never a stream of them that could lock the account. Cardmarket
 *   ends a session after some hours or days, so its real re-sign-ins fit.
 * - The code step is pressed once, and only within a few minutes of a Log
 *   in the app pressed (CODE_WINDOW): a code page reached any other way (a
 *   payout or a 2FA change asking to confirm) is the person's.
 * Saving a sign-in (a corrected password) or asking for the fill from the
 * menu lets Log in be pressed at once (and so its code step after it).
 *
 * A press is recorded before the button is clicked (claim), so a click
 * whose answer is lost to the navigation it starts still counts; a page
 * that turns out not to be pressable gives that claim back (release), and
 * only that claim: a later one stays. The record is kept between runs, so
 * a restart buys no try. A press time ahead of the clock (the clock set
 * back) is moved to now: the wait counts from there, and its code step
 * counts as done, so no code page is pressed on a guessed time. The Settings switch
 * turns pressing off altogether.
 */
package com.breren.mkm.pocket.model.browse

import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.time.Clock
import java.time.Duration
import java.time.Instant

/** A step of Cardmarket's sign-in whose button the app may press. */
enum class SignInStep { LOGIN, CODE }

/** What is kept between runs: the step pressed last, and when Log in was pressed (the last day's, oldest first). */
data class PressRecord(
    val step: SignInStep?,
    val logins: List<Instant>,
)

/** Where the [PressRecord] is kept between runs. */
interface PressedStepStore {
    fun load(): PressRecord

    fun save(record: PressRecord)
}

/** A press the app is about to make: [SignInPresses.release] it when the page wasn't pressed after all. */
class PressClaim internal constructor(
    val step: SignInStep,
    internal val before: PressRecord,
)

/** What [SignInPresses] reads: the pressing switch, and the clock spacing the presses. */
class PressRules(
    val enabled: () -> Boolean,
    val clock: Clock,
)

/**
 * Decides whether the app presses a sign-in step's button, and remembers what it pressed. Main thread only: the
 * web view's callbacks all arrive there.
 */
class SignInPresses(
    private val store: PressedStepStore,
    private val rules: PressRules,
    private val log: Logger,
) {
    private var record: PressRecord = store.load()

    // The claim not yet answered for: only it can be given back.
    private var open: PressClaim? = null

    /** Whether pressing is switched on. */
    val switchedOn: Boolean get() = rules.enabled()

    /** Whether [step]'s button may be pressed now. */
    fun mayPress(step: SignInStep): Boolean {
        if (!rules.enabled()) return false
        val sinceLogin = sinceLogin()
        return when (step) {
            SignInStep.LOGIN -> sinceLogin == null || (sinceLogin >= LOGIN_SPACING && lastDay().size < LOGINS_A_DAY)
            SignInStep.CODE -> record.step == SignInStep.LOGIN && sinceLogin != null && sinceLogin < CODE_WINDOW
        }
    }

    /**
     * Checks and records a press of [step] in one go, before the button is clicked: a click whose answer never
     * arrives (the page navigated first, the app was killed) still counts as made. Null when it may not be pressed.
     */
    fun claim(step: SignInStep): PressClaim? {
        if (!mayPress(step)) return null
        val claim = PressClaim(step, record)
        val logins = if (step == SignInStep.LOGIN) lastDay() + rules.clock.now() else record.logins
        remember(PressRecord(step, logins))
        open = claim
        return claim
    }

    /** Whether a [claim] held while its press waits may still be clicked: the switch is on and its time not past. */
    fun stillMay(claim: PressClaim): Boolean {
        if (!rules.enabled()) return false
        if (claim.step == SignInStep.LOGIN) return true
        val since = sinceLogin()
        return since != null && since < CODE_WINDOW
    }

    /** The page said it pressed [claim]'s button. */
    fun pressed(claim: PressClaim) {
        if (open === claim) open = null
        log.info("sign_in_pressed", "step" to claim.step)
    }

    /** The page wasn't pressed after all (the form changed, no single button): as before [claim], if still open. */
    fun release(claim: PressClaim) {
        if (open !== claim) return
        open = null
        remember(claim.before)
    }

    /** The person saved a sign-in or asked for the fill: the next form gets its press at once. */
    fun allowAgain() {
        if (record == NOTHING) return
        open = null
        remember(NOTHING)
        log.info("sign_in_try_allowed")
    }

    // Since the last Log in press; times ahead of the clock (set back) are moved to now and count from there.
    private fun sinceLogin(): Duration? {
        val now = rules.clock.now()
        if (record.logins.any { it.isAfter(now) }) {
            // A guessed time: the code step counts as done too, so no code page is pressed on it.
            val step = if (record.step == null) null else SignInStep.CODE
            remember(PressRecord(step, record.logins.map { minOf(it, now) }))
        }
        return record.logins.lastOrNull()?.let { Duration.between(it, now) }
    }

    private fun lastDay(): List<Instant> {
        val dayAgo = rules.clock.now().minus(DAY)
        return record.logins.filter { it.isAfter(dayAgo) }
    }

    private fun remember(next: PressRecord) {
        record = next
        store.save(next)
    }

    companion object {
        /** The least time between two Log in presses the app makes by itself. */
        val LOGIN_SPACING: Duration = Duration.ofMinutes(30)

        /** The most Log in presses the app makes by itself in 24 hours. */
        const val LOGINS_A_DAY = 4

        private val DAY: Duration = Duration.ofDays(1)

        /** How long after a pressed Log in its code step may be pressed. */
        val CODE_WINDOW: Duration = Duration.ofMinutes(5)

        /** Nothing pressed, ever. */
        val NOTHING = PressRecord(null, emptyList())
    }
}
