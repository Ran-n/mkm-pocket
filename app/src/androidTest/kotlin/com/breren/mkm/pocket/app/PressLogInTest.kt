/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 10:16:42.885363
+ Revised: 	2026/12/15 11:52:29.948360
*/

/*
 * Pressing Log in after the fill, in the real web view on stand-in pages
 * (FakeCardmarket.kt, where every submit is stopped and counted): the
 * sign-in form is pressed once; the same form back (a failed sign-in) is
 * filled but left to the person, until a page without a sign-in shows or
 * the person asks for the fill; the code step after it is pressed; a robot
 * check is waited for; a form with two buttons, loose fields without a
 * form, or a username the app didn't put in are never pressed.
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
    fun aPageWithoutASignInLetsTheNextFormBePressed() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        waitForSubmits("Log in pressed", 1)

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.NO_FIELDS)
        // The last re-check, three seconds after the load, finds no sign-in.
        Thread.sleep(RECHECKS_OVER_MILLIS)
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)

        waitForSubmits("Log in pressed again", 1)
    }

    @Test
    fun askingForTheFillPressesTheFormAgain() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        waitForSubmits("Log in pressed", 1)
        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN)
        harness.waitForField("password") { it == "\"${TEST_LOGIN.password}\"" }

        harness.scenario.onActivity { activity ->
            val browser = activity.webViews.current!!
            browser.filler.fillAsked(browser.view, browser.view.url.orEmpty())
        }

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

        harness.showPage(FakeCardmarket.LOGIN_URL, FakeCardmarket.LOGIN_WITH_CHECK)

        harness.waitForField("password") { it == "\"${TEST_LOGIN.password}\"" }
        assertEquals("not before the check is solved", 0, submits())
        waitForSubmits("Log in pressed once the check is solved", 1)
    }

    @Test
    fun formsThatCantBePressedSafelyAreLeftToThePerson() {
        harness.setUpAndOpen()

        listOf(
            FakeCardmarket.LOGIN_TWO_BUTTONS,
            FakeCardmarket.PASSWORD_WITHOUT_FORM,
            FakeCardmarket.LOGIN_SOMEONE_ELSE,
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
        const val MIN_SECONDS_LEFT = 10L
        const val POLL = 200L

        // The robot check solves itself after 2 s, then the next wait round (1 s) presses.
        const val PRESS_TIMEOUT_MILLIS = 10_000L
    }
}
