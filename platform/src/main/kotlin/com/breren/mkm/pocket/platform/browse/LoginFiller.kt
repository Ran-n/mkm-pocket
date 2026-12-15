/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:09.599920
+ Revised: 	2026/12/15 10:16:43.285461
*/

/*
 * Types the saved login into Cardmarket's sign-in forms, then presses Log in
 * (and the code step's button) once, when SignInPresses allows it
 * (docs/design-decisions.md, "Filling, then pressing Log in once"). Which
 * fields and buttons count is FillScripts'. A press waits while a robot
 * check is unsolved (up to about half a minute), and is dropped when the
 * page changes; a code with less than a few seconds left isn't pressed (the
 * next one is, once it is put in). The last re-check of a page that holds
 * no sign-in form and no code field tells SignInPresses the sign-in got
 * through.
 *
 * Runs when a page finishes loading, when its address changes without a
 * load (a page that swaps its own content), and again a few times shortly
 * after, for forms a page draws late. Each run says whether the page asks
 * for a code ([CodeField]), so the bar shows Enter code only then; a sure
 * code field keeps getting the new code each time the old one expires, for
 * about five minutes (then Enter code puts in a fresh one), until the
 * person types in it or leaves the page. A code the app put in is replaced
 * after a page changed its address too, never one the person typed.
 *
 * Only ever run on Cardmarket over https: the caller checks the page's URL
 * (CardmarketSite) and the scripts check location themselves, so a
 * navigation in between can't hand the login to another site.
 */
package com.breren.mkm.pocket.platform.browse

import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import com.breren.mkm.pocket.model.browse.CardmarketSite
import com.breren.mkm.pocket.model.browse.FillValues
import com.breren.mkm.pocket.model.browse.SignInPresses
import com.breren.mkm.pocket.model.browse.SignInStep
import com.breren.mkm.pocket.model.logging.Logger
import org.json.JSONException
import org.json.JSONObject

/** The values to fill now, or null while the app is locked. */
fun interface FillSource {
    fun values(): FillValues?
}

/** Whether the page shown asks for an authenticator code. */
enum class CodeField { ASKED, NOT_ASKED }

/** What one run of the fill script did. */
enum class FillResult { NOTHING, LOGIN, CODE }

/** Fills sign-in forms in one web view and presses them as [presses] allows; [codeField] hears about code fields. */
class LoginFiller(
    private val source: FillSource,
    private val presses: SignInPresses,
    private val codeField: (CodeField) -> Unit,
    private val log: Logger,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var refreshes = 0
    private var pressing = false

    // Bumped by stop(): a script answer that arrives later belongs to a page or view that is gone.
    private var generation = 0

    /** Fills what the page at [url] shows, when it is Cardmarket and the app is unlocked; checks again shortly. */
    fun fill(
        view: WebView,
        url: String,
    ) {
        // The bar keeps its Enter code until this run answers, so it doesn't blink on every address change.
        halt()
        val values =
            source.values()?.takeIf { CardmarketSite.isCardmarket(url) }
                ?: return codeField(CodeField.NOT_ASKED)
        run(view, values) { answer -> afterFill(view, url, values, answer) }
        RECHECK_MILLIS.dropLast(1).forEach { delay -> handler.postDelayed({ recheck(view, url) }, delay) }
        // Seconds after the page loaded, no form drawn late either: the sign-in got through, or this is browsing.
        handler.postDelayed(
            { recheck(view, url) { answer -> if (!answer.asks) presses.noSignInShown() } },
            RECHECK_MILLIS.last(),
        )
    }

    /** The person asked for the fill: the form gets its press again, then is filled. */
    fun fillAsked(
        view: WebView,
        url: String,
    ) {
        presses.allowAgain()
        fill(view, url)
    }

    /** Types the current code into the field the person is in, or the page's code field; [done] says if it did. */
    fun enterCode(
        view: WebView,
        done: (Boolean) -> Unit,
    ) {
        val code = source.values()?.code
        if (code == null || !CardmarketSite.isCardmarket(view.url.orEmpty())) return done(false)
        val payload = JSONObject().put("c", code.digits)
        val started = generation
        view.evaluateJavascript("${FillScripts.ENTER_CODE}($payload)") { answer ->
            val entered = answer == "true"
            val pageChanged = started != generation
            log.info("code_entered", "entered" to entered, "page_changed" to pageChanged)
            // Always answered, even when the page changed meanwhile: a tap is never left without a reply.
            done(entered)
        }
    }

    /** Stops refreshing a code and re-checking (the page changed or the web view is going away); no code is asked. */
    fun stop() {
        halt()
        codeField(CodeField.NOT_ASKED)
    }

    private fun halt() {
        handler.removeCallbacksAndMessages(null)
        refreshes = 0
        pressing = false
        generation++
    }

    private fun recheck(
        view: WebView,
        url: String,
        settled: (Answer) -> Unit = {},
    ) {
        val values = source.values() ?: return
        if (view.url != url) return
        run(view, values) { answer ->
            // Both ways: a code field drawn late brings Enter code, one taken away removes it.
            codeField(answer.codeField)
            if (answer.filled == FillResult.CODE && refreshes == 0) keepCodeFresh(view, url, values)
            answer.ready?.let { pressLater(view, url, values, it) }
            settled(answer)
        }
    }

    private fun afterFill(
        view: WebView,
        url: String,
        values: FillValues,
        answer: Answer,
    ) {
        codeField(answer.codeField)
        if (answer.filled == FillResult.CODE) keepCodeFresh(view, url, values)
        answer.ready?.let { pressLater(view, url, values, it) }
    }

    // One press at a time, after a short pause (the page's own scripts react to the fill first).
    private fun pressLater(
        view: WebView,
        url: String,
        values: FillValues,
        step: SignInStep,
    ) {
        if (pressing || !presses.mayPress(step)) return
        val secondsLeft = values.code?.secondsLeft ?: 0L
        if (step == SignInStep.CODE && secondsLeft < MIN_CODE_SECONDS) return
        pressing = true
        val job = Press(view, url, values, step)
        handler.postDelayed({ press(job, waited = 0) }, PRESS_DELAY_MILLIS)
    }

    private fun press(
        job: Press,
        waited: Int,
    ) {
        if (job.view.url != job.url || !CardmarketSite.isCardmarket(job.url)) return run { pressing = false }
        val started = generation
        job.view.evaluateJavascript("${FillScripts.PRESS}(${job.payload()})") { text ->
            if (started != generation) return@evaluateJavascript
            val answer = text?.trim('"')
            when {
                answer == "pressed" -> presses.pressed(job.step).also { pressing = false }
                answer == "waiting" && waited < MAX_WAITS ->
                    handler.postDelayed({ press(job, waited + 1) }, WAIT_MILLIS)
                else -> {
                    pressing = false
                    log.info("sign_in_not_pressed", "step" to job.step, "reason" to (answer ?: "no_answer"))
                }
            }
        }
    }

    /** One press: the page it is for, the values that must still be in its fields, and the step. */
    private class Press(
        val view: WebView,
        val url: String,
        val values: FillValues,
        val step: SignInStep,
    ) {
        fun payload(): JSONObject =
            JSONObject()
                .put("u", values.username)
                .put("p", values.password)
                .put("c", values.code?.digits ?: JSONObject.NULL)
                .put("step", if (step == SignInStep.LOGIN) "login" else "code")
    }

    private fun keepCodeFresh(
        view: WebView,
        url: String,
        filled: FillValues,
    ) {
        val code = filled.code ?: return
        if (++refreshes > MAX_REFRESHES) return log.info("code_refresh_ended", "refreshes" to MAX_REFRESHES)
        handler.postDelayed({
            val next = source.values()
            if (next != null && view.url == url && CardmarketSite.isCardmarket(url)) {
                run(view, next, previousCode = code.digits) { answer ->
                    codeField(answer.codeField)
                    if (answer.filled == FillResult.CODE) keepCodeFresh(view, url, next)
                    // A code too close to its end wasn't pressed: the fresh one is.
                    answer.ready?.let { pressLater(view, url, next, it) }
                }
            }
        }, (code.secondsLeft + 1) * MILLIS)
    }

    private fun run(
        view: WebView,
        values: FillValues,
        previousCode: String? = null,
        done: (Answer) -> Unit,
    ) {
        val started = generation
        val payload =
            JSONObject()
                .put("u", values.username)
                .put("p", values.password)
                .put("c", values.code?.digits ?: JSONObject.NULL)
                .put("prev", previousCode ?: JSONObject.NULL)
        view.evaluateJavascript("${FillScripts.FILL}($payload)") { text ->
            if (started != generation) return@evaluateJavascript
            val answer = answerOf(text)
            if (answer.filled != FillResult.NOTHING) log.info("form_filled", "what" to answer.filled)
            done(answer)
        }
    }

    /** What the fill script answered. */
    private class Answer(
        val filled: FillResult,
        val codeField: CodeField,
        val asks: Boolean,
        val ready: SignInStep? = null,
    )

    // A page that broke the script answers null: nothing filled, no code asked.
    private fun answerOf(text: String?): Answer =
        try {
            val json = JSONObject(text.orEmpty())
            val filled =
                when (json.optString("filled")) {
                    "login" -> FillResult.LOGIN
                    "code" -> FillResult.CODE
                    else -> FillResult.NOTHING
                }
            val ready =
                when (json.optString("ready")) {
                    "login" -> SignInStep.LOGIN
                    "code" -> SignInStep.CODE
                    else -> null
                }
            Answer(
                filled,
                if (json.optBoolean("codeField")) CodeField.ASKED else CodeField.NOT_ASKED,
                // A page whose answer can't be read is taken as asking: it never clears a pending press.
                json.optBoolean("asks", true),
                ready,
            )
        } catch (_: JSONException) {
            log.warn("fill_unanswered")
            Answer(FillResult.NOTHING, CodeField.NOT_ASKED, asks = true)
        }

    private companion object {
        const val MAX_REFRESHES = 10
        const val MILLIS = 1_000L
        const val PRESS_DELAY_MILLIS = 700L

        // A robot check is waited for about half a minute, then left to the person.
        const val MAX_WAITS = 30
        const val WAIT_MILLIS = 1_000L

        // A code pressed this close to its end could expire on the way to Cardmarket.
        const val MIN_CODE_SECONDS = 5L

        // Forms some pages draw after they say they've loaded.
        val RECHECK_MILLIS = listOf(1_000L, 3_000L)
    }
}
