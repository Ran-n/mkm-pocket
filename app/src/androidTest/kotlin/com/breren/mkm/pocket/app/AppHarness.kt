/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:58.239139
+ Revised: 	2026/12/10 17:21:45.898457
*/

/*
 * What the instrumented flows share: the app launched on its real activity,
 * the model's state, a saved login, fake Cardmarket pages in the web view,
 * running page scripts, waiting for a condition, and running on the main
 * thread. Each test runs in a fresh process (Test Orchestrator,
 * clearPackageData); the in-memory vault is emptied before each.
 */
package com.breren.mkm.pocket.app

import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import org.junit.rules.ExternalResource
import java.util.concurrent.atomic.AtomicReference

/** The sign-in every flow uses: the RFC 6238 test key, so codes can be checked. */
val TEST_LOGIN = CardmarketLogin("card-buyer", "correct horse battery staple", "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ")

/**
 * The app, for one test. With a Compose test rule, [settle] lets it recompose while waiting (the rule holds the
 * app's frames until the test syncs).
 */
class AppHarness(
    private val settle: () -> Unit = {},
) : ExternalResource() {
    lateinit var scenario: ActivityScenario<MainActivity>

    val app: TestPocketApplication get() = ApplicationProvider.getApplicationContext()
    val container: PocketContainer get() = app.container
    val state: AccessState get() = container.access.view.value

    override fun before() {
        MemoryLoginVault.reset()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    override fun after() {
        scenario.close()
        MemoryLoginVault.reset()
    }

    /** Saves [TEST_LOGIN] through the form's action and waits for the web view to be on screen and idle. */
    fun setUpAndOpen() {
        waitFor("the form") { state is AccessState.Setup }
        onMain { container.access.save(TEST_LOGIN) }
        waitUntilHomeFailed()
    }

    /** Waits for Cardmarket open on the test home, and for that home's load to fail. */
    fun waitUntilHomeFailed() {
        waitFor("Cardmarket open") { state is AccessState.Open }
        waitForWebView()
        // The test home never resolves: once it has failed the web view is idle, and a page a test shows next
        // can't be replaced by that failure arriving late.
        waitFor("the test home's failure") { (state as? AccessState.Open)?.problem != null }
    }

    /** Shows [html] in the web view as if it had been loaded from [url]; nothing is fetched. */
    fun showPage(
        url: String,
        html: String,
    ) {
        // The web view's own error page for the unreachable test home can still land after this load and replace
        // it (seen now and then in full runs): the load is issued again until the page is there.
        repeat(LOAD_ATTEMPTS) {
            scenario.onActivity {
                it.webViews.current!!
                    .view
                    .loadDataWithBaseURL(url, html, "text/html", "utf-8", url)
            }
            if (pageShows(url, TIMEOUT / LOAD_ATTEMPTS)) return
        }
        throw AssertionError("timed out waiting for the page at $url")
    }

    // Polled from the test thread: a page script answers on the main thread, which waitFor would be holding.
    private fun pageShows(
        url: String,
        timeout: Long,
    ): Boolean {
        val end = SystemClock.uptimeMillis() + timeout
        while (SystemClock.uptimeMillis() < end) {
            settle()
            if (webViewUrl() == url && runScript("document.readyState") == "\"complete\"") return true
            SystemClock.sleep(POLL)
        }
        return false
    }

    /** Runs [script] in the page and returns its answer as JSON text (`"null"` for none). */
    fun runScript(script: String): String {
        val answer = AtomicReference<String?>(null)
        scenario.onActivity { activity ->
            activity.webViews.current!!
                .view
                .evaluateJavascript(script) { answer.set(it) }
        }
        val end = SystemClock.uptimeMillis() + TIMEOUT
        while (answer.get() == null && SystemClock.uptimeMillis() < end) SystemClock.sleep(POLL)
        return answer.get() ?: throw AssertionError("the page didn't answer $script")
    }

    /** The value of the field with [id], as JSON text. */
    fun field(id: String): String = runScript("document.getElementById('$id').value")

    /** The Back button. */
    fun pressBack() {
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    }

    /** The web view's current address. */
    fun webViewUrl(): String? {
        var url: String? = null
        scenario.onActivity {
            url =
                it.webViews.current
                    ?.view
                    ?.url
        }
        return url
    }

    /** Waits until the web view is on screen. */
    fun waitForWebView() {
        waitFor("the web view") {
            var exists = false
            scenario.onActivity {
                exists = it.webViews.current
                    ?.view
                    ?.isAttachedToWindow == true
            }
            exists
        }
    }

    fun waitFor(
        what: String,
        timeoutMillis: Long = TIMEOUT,
        condition: () -> Boolean,
    ) {
        val end = SystemClock.uptimeMillis() + timeoutMillis
        while (SystemClock.uptimeMillis() < end) {
            settle()
            var met = false
            onMain { met = condition() }
            if (met) return
            SystemClock.sleep(POLL)
        }
        throw AssertionError("timed out waiting for $what; the app is at $state")
    }

    companion object {
        private const val TIMEOUT = 15_000L
        private const val POLL = 100L
        private const val LOAD_ATTEMPTS = 3

        fun onMain(block: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(block)
    }
}
