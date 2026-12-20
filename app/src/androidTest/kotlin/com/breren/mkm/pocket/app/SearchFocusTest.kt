/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/19 23:54:00.076084
+ Revised: 	2026/12/20 00:14:46.808596
*/

/*
 * A new Cardmarket page never pulls the person into its search box, in the
 * real web view on a stand-in page: not by its autofocus, its script or the
 * web view getting the focus. A real touch on the box does focus it, also
 * after the page tried, and another field a page focuses keeps its focus.
 */
package com.breren.mkm.pocket.app

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SearchFocusTest {
    @get:Rule
    val harness = AppHarness()

    @Test
    fun aNewPageInAFocusedWebViewNeverFocusesItsSearchBox() {
        harness.setUpAndOpen()
        focusTheWebView()

        harness.showPage(FakeCardmarket.LOGIN_URL, SEARCH_PAGE)

        assertTheSearchBoxWasLeftAlone()
    }

    @Test
    fun aWebViewGettingTheFocusDoesntHandItToTheSearchBox() {
        harness.setUpAndOpen()
        harness.scenario.onActivity { activity ->
            activity.webViews.current!!
                .view
                .clearFocus()
        }
        harness.showPage(FakeCardmarket.LOGIN_URL, SEARCH_PAGE)
        Thread.sleep(AFTER_LATE_SCRIPT_MILLIS)

        focusTheWebView()

        assertTheSearchBoxWasLeftAlone()
    }

    @Test
    fun aTouchFocusesTheSearchBoxAndThenItStaysThePersons() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, SEARCH_PAGE)
        Thread.sleep(AFTER_LATE_SCRIPT_MILLIS)

        touch("search-box")

        val end = SystemClock.uptimeMillis() + TIMEOUT
        while (focused() != "\"search-box\"" && SystemClock.uptimeMillis() < end) Thread.sleep(POLL)
        assertEquals("\"search-box\"", focused())
    }

    @Test
    fun anotherFieldThePageFocusesKeepsItsFocus() {
        harness.setUpAndOpen()
        harness.showPage(FakeCardmarket.LOGIN_URL, SEARCH_PAGE)

        harness.runScript("document.getElementById('amount').focus()")

        assertEquals("\"amount\"", focused())
    }

    private fun focusTheWebView() {
        harness.scenario.onActivity { activity ->
            activity.webViews.current!!
                .view
                .requestFocus(View.FOCUS_DOWN)
        }
    }

    private fun assertTheSearchBoxWasLeftAlone() {
        // The page's own late script has run by then.
        Thread.sleep(AFTER_LATE_SCRIPT_MILLIS)
        assertEquals("the page did try", "true", harness.runScript("window.tried"))
        assertEquals("the page has the focus", "true", harness.runScript("document.hasFocus()"))
        assertEquals("\"\"", focused())
    }

    private fun focused(): String = harness.runScript("document.activeElement ? document.activeElement.id : ''")

    /** A real touch in the middle of the field with [id], through Android's own input path. */
    private fun touch(id: String) {
        val middle = { side: String, size: String ->
            harness
                .runScript(
                    "(function () { var r = document.getElementById('$id').getBoundingClientRect(); " +
                        "return (r.$side + r.$size / 2) * window.devicePixelRatio; })()",
                ).toFloat()
        }
        val corner = IntArray(2)
        harness.scenario.onActivity {
            it.webViews.current!!
                .view
                .getLocationOnScreen(corner)
        }
        val x = corner[0] + middle("left", "width")
        val y = corner[1] + middle("top", "height")
        val down = SystemClock.uptimeMillis()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
            instrumentation.sendPointerSync(event)
            event.recycle()
        }
    }

    private companion object {
        const val POLL = 200L
        const val TIMEOUT = 5_000L
        const val AFTER_LATE_SCRIPT_MILLIS = 1_500L

        /** A page whose search box takes the focus by autofocus, by script at once and by script a second later. */
        val SEARCH_PAGE =
            """
            <html><head><meta name="viewport" content="width=device-width"></head><body>
            <form><input type="text" name="searchString" id="search-box" placeholder="Search Cardmarket" autofocus></form>
            <p>Cards</p>
            <form><input type="text" name="amount" id="amount"></form>
            <script>
              var box = document.getElementById('search-box');
              box.focus();
              setTimeout(function () { box.focus(); window.tried = true; }, 800);
            </script>
            </body></html>
            """.trimIndent()
    }
}
