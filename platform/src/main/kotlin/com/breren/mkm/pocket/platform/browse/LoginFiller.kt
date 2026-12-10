/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:09.599920
+ Revised: 	2026/12/10 16:53:58.301728
*/

/*
 * Types the saved login into Cardmarket's sign-in forms, never pressing the
 * button: the person taps Log in themselves (docs/design-decisions.md,
 * "Fill, never submit"). Finds fields the way a password manager does, so a
 * Cardmarket redesign rarely breaks it: the password field of a sign-in form
 * gets the password, the text or e-mail field before it the username, a
 * "stay signed in" box in that form is ticked, and a one-time-code field
 * (autocomplete="one-time-code", or a name like otp/2fa/totp) the current
 * authenticator code. A form with two password fields or a "new-password"
 * field (changing the password, signing up) is left alone, and so is a form
 * that would send its fields anywhere but Cardmarket over https. The
 * selectors live only in FILL_SCRIPT below.
 *
 * Only ever run on Cardmarket over https: the caller checks the page's URL
 * (CardmarketSite) and the script checks location itself before touching
 * anything, so a navigation in between can't hand the login to another site.
 * A code field keeps getting the new code each time the old one expires,
 * until the person types in it or leaves the page.
 */
package com.breren.mkm.pocket.platform.browse

import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import com.breren.mkm.pocket.model.browse.CardmarketSite
import com.breren.mkm.pocket.model.browse.FillValues
import com.breren.mkm.pocket.model.logging.Logger
import org.json.JSONObject

/** The values to fill now, or null while the app is locked. */
fun interface FillSource {
    fun values(): FillValues?
}

/** What one run of the script filled. */
enum class FillResult { NOTHING, LOGIN, CODE }

/** Fills sign-in forms in one web view. */
class LoginFiller(
    private val source: FillSource,
    private val log: Logger,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var refreshes = 0

    // Bumped by stop(): a script answer that arrives later belongs to a page or view that is gone.
    private var generation = 0

    /** Fills what the page at [url] shows, when it is Cardmarket and the app is unlocked. */
    fun fill(
        view: WebView,
        url: String,
    ) {
        stop()
        if (!CardmarketSite.isCardmarket(url)) return
        val values = source.values() ?: return
        run(view, values) { result -> if (result == FillResult.CODE) keepCodeFresh(view, url, values) }
    }

    /** Stops refreshing a code (the page changed or the web view is going away). */
    fun stop() {
        handler.removeCallbacksAndMessages(null)
        refreshes = 0
        generation++
    }

    private fun keepCodeFresh(
        view: WebView,
        url: String,
        filled: FillValues,
    ) {
        val code = filled.code ?: return
        if (++refreshes > MAX_REFRESHES) return
        handler.postDelayed({
            val next = source.values()
            if (next != null && view.url == url && CardmarketSite.isCardmarket(url)) {
                run(view, next, previousCode = code.digits) { result ->
                    if (result == FillResult.CODE) keepCodeFresh(view, url, next)
                }
            }
        }, (code.secondsLeft + 1) * MILLIS)
    }

    private fun run(
        view: WebView,
        values: FillValues,
        previousCode: String? = null,
        done: (FillResult) -> Unit,
    ) {
        val started = generation
        val payload =
            JSONObject()
                .put("u", values.username)
                .put("p", values.password)
                .put("c", values.code?.digits ?: JSONObject.NULL)
                .put("prev", previousCode ?: JSONObject.NULL)
        view.evaluateJavascript("$FILL_SCRIPT($payload)") { answer ->
            if (started != generation) return@evaluateJavascript
            val result = resultOf(answer)
            if (result != FillResult.NOTHING) log.info("form_filled", "what" to result)
            done(result)
        }
    }

    private fun resultOf(answer: String?): FillResult =
        when (answer?.trim('"')) {
            "login" -> FillResult.LOGIN
            "code" -> FillResult.CODE
            else -> FillResult.NOTHING
        }

    private companion object {
        const val MAX_REFRESHES = 10
        const val MILLIS = 1_000L

        // Plain ES5 so every WebView runs it. Returns "login", "code" or "none". Never calls submit() or click().
        val FILL_SCRIPT =
            """
            (function (v) {
              var site = /(^|\.)cardmarket\.com$/i;
              if (location.protocol !== 'https:' || !site.test(location.hostname)) return 'none';
              function sendsToCardmarket(form) {
                if (!form) return true;
                // The attribute, not form.action: an input named "action" would stand in for that property.
                var target = document.createElement('a');
                target.href = form.getAttribute('action') || location.href;
                return target.protocol === 'https:' && site.test(target.hostname);
              }
              var setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
              function put(input, value) {
                if (!input || input.value === value) return false;
                setter.call(input, value);
                input.dispatchEvent(new Event('input', { bubbles: true }));
                input.dispatchEvent(new Event('change', { bubbles: true }));
                return true;
              }
              function inputsOf(scope) { return Array.prototype.slice.call(scope.querySelectorAll('input')); }
              var filled = 'none';
              inputsOf(document).forEach(function (field) {
                if (field.type !== 'password' || String(field.autocomplete).toLowerCase() === 'new-password') return;
                if (!sendsToCardmarket(field.form)) return;
                var inputs = inputsOf(field.form || document);
                if (inputs.filter(function (i) { return i.type === 'password'; }).length > 1) return;
                var before = inputs.slice(0, inputs.indexOf(field)).filter(function (i) {
                  return i.type === 'text' || i.type === 'email';
                });
                var user = before[before.length - 1];
                if (user && user.value === '') put(user, v.u);
                if (field.value === '') put(field, v.p);
                inputs.forEach(function (i) {
                  if (i.type !== 'checkbox' || i.checked || !/remember|stay|keep|persist/i.test(i.name + ' ' + i.id)) return;
                  i.checked = true;
                  i.dispatchEvent(new Event('change', { bubbles: true }));
                });
                filled = 'login';
              });
              if (v.c === null) return filled;
              var otp = /(^|[^a-z])otp|totp|2fa|two_?factor|auth_?code|verification_?code|tfa|mfa/i;
              var notOtp = /post|zip|promo|coupon|voucher|search/i;
              inputsOf(document).forEach(function (field) {
                var label = field.name + ' ' + field.id;
                var isCode = field.autocomplete === 'one-time-code' || (otp.test(label) && !notOtp.test(label));
                if (!isCode || field.type === 'password' || field.type === 'hidden') return;
                if (field.value === '' || field.value === v.prev) { put(field, v.c); filled = 'code'; }
              });
              return filled;
            })
            """.trimIndent()
    }
}
