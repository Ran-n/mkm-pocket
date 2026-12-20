/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:16:42.885363
+ Revised: 	2026/12/19 23:56:50.731010
*/

/*
 * Pressing Log in after the fill, in the real web view on stand-in pages
 * (FakeCardmarket.kt, PressPages.kt; every submit is stopped and counted):
 * the sign-in form is pressed once; the same form back (a failed sign-in)
 * is filled but left to the person (Log in by itself never twice in half an hour);
 * the person asking for the fill from the menu presses at once; the code
 * step after it is pressed, a code page reached any other way never is; a
 * robot check is waited for (also one still loading, without its answer
 * field), and turning the switch off during the wait gives the press back;
 * a hidden trap field never gets the username; a form with two buttons or
 * a hidden one, loose fields without a form (even with a button), or a
 * username the app didn't put in are never pressed.
 */
package com.breren.mkm.pocket.app

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.breren.mkm.pocket.model.browse.SignInStep
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class PressLogInTest {
    @get:Rule
    val harness = AppHarness()

    @Test
    fun theSignInFormIsPressedOnce() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)

        waitForSubmits("Log in pressed", 1)
        // The re-checks a second and three seconds later find the form again: still pressed only once.
        Thread.sleep(RECHECKS_OVER_MILLIS)
        assertEquals(1, submits())
    }

    @Test
    fun theSameFormBackAfterItsPressIsLeftToThePerson() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        waitForSubmits("Log in pressed", 1)

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)

        harness.waitForField("password") { it == "\"${TEST_LOGIN.password}\"" }
        Thread.sleep(RECHECKS_OVER_MILLIS)
        assertEquals(0, submits())
    }

    @Test
    fun askingForTheFillPressesTheFormAgain() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        waitForSubmits("Log in pressed", 1)
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        harness.waitForField("password") { it == "\"${TEST_LOGIN.password}\"" }

        // The menu's own action, as the person taps it.
        harness.scenario.onActivity { activity -> AppActions(activity, harness.container).fillSignIn() }

        waitForSubmits("Log in pressed on request", 1)
    }

    @Test
    fun theCodeStepAfterAPressedLogInIsPressed() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        waitForSubmits("Log in pressed", 1)
        // A code this close to its end isn't pressed (the next one is): start with time to spare.
        waitForSecondsLeft(MIN_SECONDS_LEFT)

        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)

        waitForSubmits("the code pressed", 1)
        assertEquals(SignInStep.CODE, PressedSteps.of())
    }

    @Test
    fun aRobotCheckIsWaitedFor() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, PressPages.LOGIN_WITH_CHECK)

        harness.waitForField("password") { it == "\"${TEST_LOGIN.password}\"" }
        // Well past the press's own pause (0.7 s): it waits for the check.
        Thread.sleep(BEFORE_CHECK_SOLVED_MILLIS)
        assertEquals("not before the check is solved", 0, submits())
        harness.runScript("solveCheck()")
        waitForSubmits("Log in pressed once the check is solved", 1)
    }

    @Test
    fun aRobotCheckStillLoadingIsWaitedFor() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, PressPages.LOGIN_CHECK_LOADING)

        harness.waitForField("password") { it == "\"${TEST_LOGIN.password}\"" }
        Thread.sleep(BEFORE_CHECK_SOLVED_MILLIS)
        assertEquals("not while the check has no answer yet", 0, submits())
        harness.runScript("solveCheck()")
        waitForSubmits("Log in pressed once the check answered", 1)
    }

    @Test
    fun aPageWithBothGetsItsCodePressedWhenLogInWasJustPressed() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        waitForSubmits("Log in pressed", 1)
        waitForSecondsLeft(MIN_SECONDS_LEFT)

        harness.showPage(FakeCardmarket.CODE_URL, PressPages.LOGIN_AND_CODE)

        // Log in waits out its half hour; the code step right after it is pressed.
        waitForSubmits("the code pressed", 1)
        assertEquals(SignInStep.CODE, PressedSteps.of())
    }

    @Test
    fun aHiddenTrapFieldNeverGetsTheUsername() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, PressPages.LOGIN_WITH_TRAP)

        waitForSubmits("Log in pressed", 1)
        assertEquals("\"${TEST_LOGIN.username}\"", harness.field("username"))
        assertEquals("\"\"", harness.field("trap"))
    }

    @Test
    fun aCodePageNotRightAfterAPressedLogInIsLeftToThePerson() {
        harness.setUpAndOpen()
        waitForSecondsLeft(MIN_SECONDS_LEFT)

        // A payout or a 2FA change asking to confirm with a code, or a sign-in the person pressed themselves.
        harness.showPage(FakeCardmarket.CODE_URL, FakeCardmarket.CODE)

        harness.waitForField("code") { it.trim('"').length == CODE_DIGITS }
        Thread.sleep(RECHECKS_OVER_MILLIS)
        assertEquals(0, submits())
    }

    @Test
    fun turningPressingOffWhileARobotCheckWaitsStopsThePress() {
        harness.setUpAndOpen()

        harness.showPage(FakeCardmarket.LOGIN_URL, PressPages.LOGIN_WITH_CHECK)
        // The press has claimed Log in and waits for the check.
        waitForStep(SignInStep.LOGIN)
        AppHarness.onMain { harness.container.browserSettings.leaveLogInToMe() }
        harness.runScript("solveCheck()")

        Thread.sleep(RECHECKS_OVER_MILLIS)
        assertEquals(0, submits())
        assertEquals("the waiting claim was given back", null, PressedSteps.of())
    }

    @Test
    fun formsThatCantBePressedSafelyAreLeftToThePerson() {
        harness.setUpAndOpen()

        listOf(
            PressPages.LOGIN_TWO_BUTTONS,
            FakeCardmarket.PASSWORD_WITHOUT_FORM,
            PressPages.LOGIN_SOMEONE_ELSE,
            PressPages.LOGIN_HIDDEN_BUTTON,
        ).forEach { page ->
            harness.showPage(FakeCardmarket.LOGIN_URL, page)

            harness.waitForField("password") { it == "\"${TEST_LOGIN.password}\"" }
            Thread.sleep(PRESS_WAIT_MILLIS)
            assertEquals(page, 0, submits())
        }
    }

    @Test
    fun nothingIsPressedWithTheSwitchOff() {
        harness.setUpAndOpen()
        AppHarness.onMain { harness.container.browserSettings.leaveLogInToMe() }

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)

        harness.waitForField("password") { it == "\"${TEST_LOGIN.password}\"" }
        Thread.sleep(RECHECKS_OVER_MILLIS)
        assertEquals(0, submits())
    }

    private fun submits(): Int = harness.runScript("window.submits").toInt()

    // Polled from the test thread: the page answers a script on the main thread, which harness.waitFor would hold.
    private fun waitForSubmits(
        what: String,
        count: Int,
    ) {
        val end = System.currentTimeMillis() + PRESS_TIMEOUT_MILLIS
        while (System.currentTimeMillis() < end) {
            if (submits() == count) return
            Thread.sleep(POLL)
        }
        throw AssertionError("timed out waiting for $what: ${submits()} submits")
    }

    private fun waitForStep(step: SignInStep) {
        val end = System.currentTimeMillis() + PRESS_TIMEOUT_MILLIS
        while (PressedSteps.of() != step && System.currentTimeMillis() < end) Thread.sleep(POLL)
        assertEquals(step, PressedSteps.of())
    }

    private fun waitForSecondsLeft(seconds: Long) {
        val period = TEST_LOGIN.totp!!.periodSeconds
        while (period - Instant.now().epochSecond % period < seconds) Thread.sleep(POLL)
    }

    /** The step the app remembers pressing, read where it is kept. */
    private object PressedSteps {
        fun of(): SignInStep? {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            return context
                .getSharedPreferences("browser", Context.MODE_PRIVATE)
                .getString("sign_in_pressed", null)
                ?.let(SignInStep::valueOf)
        }
    }

    private companion object {
        const val RECHECKS_OVER_MILLIS = 4_000L
        const val PRESS_WAIT_MILLIS = 2_000L
        const val BEFORE_CHECK_SOLVED_MILLIS = 1_500L
        const val CODE_DIGITS = 6
        const val MIN_SECONDS_LEFT = 10L
        const val POLL = 200L

        // A press waits 0.7 s, then a robot check's round of 1 s.
        const val PRESS_TIMEOUT_MILLIS = 10_000L
    }
}
