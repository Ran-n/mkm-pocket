/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:32:54.345928
+ Revised: 	2026/12/11 09:32:54.345928
*/

/*
 * The scripts LoginFiller runs in Cardmarket's pages, in plain ES5 so every
 * web view runs them. Neither ever calls submit() or click(), and both stop
 * unless the page is Cardmarket over https and the field's form sends to
 * Cardmarket over https (the action attribute, not form.action, which an
 * input named "action" would stand in for).
 *
 * Fields, the way a password manager finds them:
 * - sign-in: the password field of a form with one password field and no
 *   "new-password" one, the text or e-mail field before it, and a "stay
 *   signed in" box;
 * - code, sure: autocomplete="one-time-code", or a name, id, placeholder,
 *   aria-label or label naming a one-time code (otp, 2fa, authenticator…),
 *   never a post, promo or search code. Filled when the page loads;
 * - code, likely: on a page with no password field, a short text field
 *   (6 to 8 characters, numeric keyboard, a digits pattern) or one named a
 *   "code". Only reported, so the bar offers Enter code; the person taps it.
 */
package com.breren.mkm.pocket.platform.browse

/** The fill and Enter code scripts. Each is a function expression the caller calls with a JSON payload. */
internal object FillScripts {
    private val COMMON =
        """
        var site = /(^|\.)cardmarket\.com$/i;
        function onCardmarket() { return location.protocol === 'https:' && site.test(location.hostname); }
        function sendsToCardmarket(form) {
          if (!form) return true;
          var target = document.createElement('a');
          target.href = form.getAttribute('action') || location.href;
          return target.protocol === 'https:' && site.test(target.hostname);
        }
        var setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
        function put(input, value) {
          setter.call(input, value);
          input.dispatchEvent(new Event('input', { bubbles: true }));
          input.dispatchEvent(new Event('change', { bubbles: true }));
        }
        function inputsOf(scope) { return Array.prototype.slice.call(scope.querySelectorAll('input')); }
        function lower(text) { return String(text || '').toLowerCase(); }
        function visible(i) { return !!(i.offsetWidth || i.offsetHeight || i.getClientRects().length); }
        function textual(i) { var t = lower(i.type); return t === 'text' || t === 'tel' || t === 'number'; }
        function usable(i) { return textual(i) && !i.disabled && !i.readOnly && sendsToCardmarket(i.form); }
        function labelOf(i) {
          var parts = [i.name, i.id, i.placeholder, i.getAttribute('aria-label')];
          Array.prototype.forEach.call(i.labels || [], function (l) { parts.push(l.textContent); });
          return parts.join(' ');
        }
        var otp = /(^|[^a-z])otp|totp|2fa|tfa|mfa|two.?factor|authenticat|one.?time|verification.?code|auth.?code|security.?code/i;
        var notOtp = /post|zip|promo|coupon|voucher|search|gift|discount|referr/i;
        function sureCode(i) {
          var label = labelOf(i);
          return usable(i) && (lower(i.autocomplete) === 'one-time-code' || (otp.test(label) && !notOtp.test(label)));
        }
        function hasPassword() {
          return inputsOf(document).some(function (i) { return lower(i.type) === 'password' && visible(i); });
        }
        function likelyCode(i) {
          var label = labelOf(i);
          if (!usable(i) || !visible(i) || notOtp.test(label) || hasPassword()) return false;
          var max = parseInt(i.getAttribute('maxlength'), 10);
          return /code|c[oó]digo|codice/i.test(label) || (max >= 6 && max <= 8) ||
            // A digits pattern is written \d or [0-9] in the page's HTML: the regex matches those characters.
            lower(i.inputMode) === 'numeric' || /\\d|\[0-9\]/.test(i.getAttribute('pattern') || '');
        }
        function codeFields(test) { return inputsOf(document).filter(test); }
        """.trimIndent()

    /** Fills the sign-in and sure code fields; answers `{"filled": "login"|"code"|"none", "codeField": bool}`. */
    val FILL =
        """
        (function (v) {
          if (location.protocol !== 'https:' || !/(^|\.)cardmarket\.com$/i.test(location.hostname)) {
            return { filled: 'none', codeField: false };
          }
          $COMMON
          var filled = 'none';
          inputsOf(document).forEach(function (field) {
            if (lower(field.type) !== 'password' || lower(field.autocomplete) === 'new-password') return;
            if (!sendsToCardmarket(field.form)) return;
            var inputs = inputsOf(field.form || document);
            if (inputs.filter(function (i) { return lower(i.type) === 'password'; }).length > 1) return;
            var before = inputs.slice(0, inputs.indexOf(field)).filter(function (i) {
              var t = lower(i.type);
              return t === 'text' || t === 'email';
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
          var sure = codeFields(sureCode);
          if (v.c !== null) {
            sure.forEach(function (field) {
              if (field.value === '' || field.value === v.prev) { put(field, v.c); filled = 'code'; }
            });
          }
          return { filled: filled, codeField: sure.length > 0 || codeFields(likelyCode).length > 0 };
        })
        """.trimIndent()

    /** Types the code into the field the person is in, else the surest code field; answers true when it did. */
    val ENTER_CODE =
        """
        (function (v) {
          if (location.protocol !== 'https:' || !/(^|\.)cardmarket\.com$/i.test(location.hostname)) return false;
          $COMMON
          var focused = document.activeElement;
          var target = focused && focused.tagName === 'INPUT' && usable(focused) ? focused : null;
          target = target || codeFields(sureCode)[0] || codeFields(likelyCode)[0];
          if (!target) return false;
          put(target, v.c);
          return true;
        })
        """.trimIndent()
}
