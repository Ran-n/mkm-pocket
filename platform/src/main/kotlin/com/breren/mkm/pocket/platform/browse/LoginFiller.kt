/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:09.599920
+ Revised: 	2026/12/11 15:32:51.651549
*/

/*
 * Types the saved login into Cardmarket's sign-in forms, never pressing the
 * button: the person taps Log in themselves (docs/design-decisions.md,
 * "Filling, never submitting"). Which fields count is FillScripts'.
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

/** Fills sign-in forms in one web view; [codeField] hears whether each page asks for a code. */
class LoginFiller(
    private val source: FillSource,
    private val codeField: (CodeField) -> Unit,
    private val log: Logger,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var refreshes = 0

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
        RECHECK_MILLIS.forEach { delay -> handler.postDelayed({ recheck(view, url) }, delay) }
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
        generation++
    }

    private fun recheck(
        view: WebView,
        url: String,
    ) {
        val values = source.values() ?: return
        if (view.url != url) return
        run(view, values) { answer ->
            // Both ways: a code field drawn late brings Enter code, one taken away removes it.
            codeField(answer.codeField)
            if (answer.filled == FillResult.CODE && refreshes == 0) keepCodeFresh(view, url, values)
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
            Answer(filled, if (json.optBoolean("codeField")) CodeField.ASKED else CodeField.NOT_ASKED)
        } catch (_: JSONException) {
            log.warn("fill_unanswered")
            Answer(FillResult.NOTHING, CodeField.NOT_ASKED)
        }

    private companion object {
        const val MAX_REFRESHES = 10
        const val MILLIS = 1_000L

        // Forms some pages draw after they say they've loaded.
        val RECHECK_MILLIS = listOf(1_000L, 3_000L)
    }
}
