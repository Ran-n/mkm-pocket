/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 09:32:54.345928
+ Revised: 	2026/12/19 23:56:54.525252
*/

/*
 * The scripts LoginFiller runs in Cardmarket's pages, in plain ES5 so every
 * web view runs them. Each stops unless the page is Cardmarket over https
 * and the field's form sends to Cardmarket over https (the action
 * attribute, not form.action, which an input named "action" would stand in
 * for). Only PRESS ever clicks a button, and only:
 * - a sign-in form (a real form, not loose fields) whose username and
 *   password fields hold the saved ones, or a shown code field holding the
 *   code the app put in;
 * - whose only submit button it is (two buttons: which one signs in is a
 *   guess, so the person presses);
 * - that is shown;
 * - once no robot check (Cloudflare Turnstile, reCAPTCHA, hCaptcha) anywhere
 *   on the page waits unsolved, a drawn check without its answer field yet
 *   included, and the button is enabled: until then it answers "waiting".
 * A username or password the app put in is remembered on its field, so a
 * corrected saved sign-in replaces it; what the person typed never is. A
 * hidden text field before the password (a trap for robots) never gets the
 * username while a shown one is there.
 * It clicks rather than submits, so the page's own button handlers run as
 * on a tap.
 *
 * Fields, the way a password manager finds them:
 * - sign-in: the password field of a form with one password field and no
 *   "new-password" one, the text or e-mail field before it, and a "stay
 *   signed in" box (known by its name or its visible label), all of that
 *   same form (or all of none: a field of
 *   another form never gets the username);
 * - code, sure: a field with autocomplete="one-time-code", or a name
 *   (camelCase split), id, placeholder, aria-label or label naming a
 *   one-time code (otp, 2fa, authenticator, an SMS code…), never a post,
 *   promo, search or card code. Filled when the page loads, even while
 *   hidden; only a shown one makes the bar offer Enter code;
 * - code, likely: on a page with no password field, a visible text field
 *   named a "code", or 6 to 8 characters long and numeric (keyboard or
 *   digits pattern) together. Only reported, so the bar offers Enter code;
 *   the person taps it.
 * A form counts as sending to Cardmarket when its action and every
 * button's formaction do.
 */
package com.breren.mkm.pocket.platform.browse

/** The fill and Enter code scripts. Each is a function expression the caller calls with a JSON payload. */
internal object FillScripts {
    private val COMMON =
        """
        var site = /(^|\.)cardmarket\.com$/i;
        function toCardmarket(address) {
          var target = document.createElement('a');
          target.href = address || location.href;
          return target.protocol === 'https:' && site.test(target.hostname);
        }
        // The form's action and every button's own formaction: a Log in button may send elsewhere.
        function sendsToCardmarket(form) {
          if (!form) return true;
          // Buttons anywhere on the page count when they belong to the form (form="…" binds them from outside).
          var buttons = Array.prototype.slice.call(document.querySelectorAll('[formaction]')).filter(function (b) {
            return b.form === form;
          });
          return toCardmarket(form.getAttribute('action')) && buttons.every(function (b) {
            return toCardmarket(b.getAttribute('formaction'));
          });
        }
        var setter = Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set;
        function put(input, value) {
          setter.call(input, value);
          input.dispatchEvent(new Event('input', { bubbles: true }));
          input.dispatchEvent(new Event('change', { bubbles: true }));
        }
        function inputsOf(scope) { return Array.prototype.slice.call(scope.querySelectorAll('input')); }
        function lower(text) { return String(text || '').toLowerCase(); }
        function visible(i) {
          var laidOut = !!(i.offsetWidth || i.offsetHeight || i.getClientRects().length);
          return laidOut && getComputedStyle(i).visibility !== 'hidden';
        }
        function textual(i) { var t = lower(i.type); return t === 'text' || t === 'tel' || t === 'number'; }
        function usable(i) { return textual(i) && !i.disabled && !i.readOnly && sendsToCardmarket(i.form); }
        function labelOf(i) {
          var parts = [i.name, i.id, i.placeholder, i.getAttribute('aria-label')];
          Array.prototype.forEach.call(i.labels || [], function (l) { parts.push(l.textContent); });
          // smsOtp reads as "sms Otp": a name written in camelCase still names a one-time code. One part per line,
          // so a pattern's "." never joins the end of one part to the start of the next.
          return parts.map(function (p) { return String(p || '').replace(/([a-z])([A-Z])/g, '$1 $2'); }).join('\n');
        }
        // A bare "security code" is how payment forms name a card's CVV: it is no one-time code by itself.
        var otp = /(^|[^a-z])otp|sms.{0,20}(code|c.digo|codice|otp|\bpin\b)|(code|c.digo|codice|otp|\bpin\b).{0,20}sms|totp|2fa|tfa|mfa|two.?factor|authenticat|one.?time|verification.?code|auth.?code|best.?tigungs.?code|verifizierungs.?code|einmal.?code|c.digo de verificaci.n|codice.{0,6}verifica|code de v.rification|authentification|usage.?unique/i;
        var notOtp = /post|zip|promo|coupon|voucher|search|gift|discount|referr|product|bar.?code|article|cvv|cvc|csc|card.?(number|holder|security|verif|code)|credit.?card|debit.?card|kreditkarte|karten.?(nummer|pr.f)|tarjeta de (cr.dito|d.bito)|n.mero de tarjeta|(verificaci.n|seguridad) de (la )?tarjeta|carta di credito|numero.{0,4}carta|(sicurezza|verifica) della carta|(v.rification|s.curit.) de (la )?carte/i;
        // A field naming a security code, in any language, and no one-time code is a card's CVV.
        var securityCode = /security.?code|sicherheits.?code|c.digo de seguridad|codice di sicurezza|code de s.curit./i;
        function sureCode(i) {
          var label = labelOf(i);
          // Filled even while hidden, as a page may show its code box later; only a shown one asks for Enter code.
          if (!usable(i)) return false;
          return lower(i.autocomplete) === 'one-time-code' || (otp.test(label) && !notOtp.test(label));
        }
        function hasPassword() {
          return inputsOf(document).some(function (i) { return lower(i.type) === 'password' && visible(i); });
        }
        function likelyCode(i) {
          var label = labelOf(i);
          if (!usable(i) || !visible(i) || notOtp.test(label) || hasPassword()) return false;
          if (securityCode.test(label) && !otp.test(label)) return false;
          var max = parseInt(i.getAttribute('maxlength'), 10);
          // A digits pattern is written \d or [0-9] in the page's HTML: the regex matches those characters.
          var digits = lower(i.inputMode) === 'numeric' || /\\d|\[0-9\]/.test(i.getAttribute('pattern') || '');
          // Named a code, or short and numeric together: a quantity box (numeric, no length) isn't one.
          return /code|c[oó]digo|codice/i.test(label) || (max >= 6 && max <= 8 && digits);
        }
        function codeFields(test) { return inputsOf(document).filter(test); }
        // A sign-in form: the password field, the text or e-mail field before it and the inputs of its own form
        // (inside it, or bound to it with form="…"), or of no form when it has none: a field of another form would
        // send what it gets wherever that form sends. Null for a form with two password fields (a change of
        // password) or one sending elsewhere.
        function signInOf(field) {
          if (lower(field.type) !== 'password' || lower(field.autocomplete) === 'new-password') return null;
          if (!sendsToCardmarket(field.form)) return null;
          var inputs = inputsOf(document).filter(function (i) { return i.form === field.form; });
          if (inputs.filter(function (i) { return lower(i.type) === 'password'; }).length > 1) return null;
          var before = inputs.slice(0, inputs.indexOf(field)).filter(function (i) {
            var t = lower(i.type);
            return t === 'text' || t === 'email';
          });
          // A shown field first: a hidden one before it (a trap for robots) never gets the username.
          var shown = before.filter(visible);
          var user = shown[shown.length - 1] || before[before.length - 1];
          return { form: field.form, user: user, password: field, inputs: inputs };
        }
        // "Stay signed in", by its name or its label in the languages Cardmarket has; never a newsletter's box.
        var stayName = /remember|stay|keep|persist/i;
        var stayLabel = new RegExp('remember me|(stay|keep me|remain).{0,12}(signed|logged).?in|' +
          '(angemeldet|eingeloggt).{0,3}bleiben|(mantener|permanecer|seguir).{0,20}(sesi|conectad)|recu.rdame|' +
          'recordarme|rest(er|ez).{0,3}connect|se souvenir de moi|ricordami|(resta|rimani).{0,3}(conness|collegat)', 'i');
        function staysSignedIn(i) {
          return i.type === 'checkbox' && (stayName.test(i.name + ' ' + i.id) || stayLabel.test(labelOf(i)));
        }
        function signIns() { return inputsOf(document).map(signInOf).filter(Boolean); }
        // A robot check on the page (Cloudflare's challenge page or Turnstile, reCAPTCHA, hCaptcha).
        var robotCheck = '#challenge-form, #challenge-stage, .cf-turnstile, [name="cf-turnstile-response"], ' +
          '.g-recaptcha, [name="g-recaptcha-response"], .h-captcha, [name="h-captcha-response"], ' +
          '[data-sitekey]';
        var checkAnswers = '[name="cf-turnstile-response"], [name="g-recaptcha-response"], [name="h-captcha-response"]';
        // Unsolved while any check's answer is empty, or a check is drawn and no answer exists yet (its widget
        // adds the answer field only once it has loaded), wherever on the page it sits.
        function checkUnsolved() {
          var answers = Array.prototype.slice.call(document.querySelectorAll(checkAnswers));
          if (answers.some(function (a) { return a.value === ''; })) return true;
          return answers.length === 0 && document.querySelector(robotCheck) !== null;
        }
        // A value the app put in is remembered on the field, so a corrected saved value replaces it.
        function putOwn(input, value) {
          put(input, value);
          input.mkmValue = value;
        }
        function replaceable(input, value) {
          // Emptied by the person, who is in it: they are typing.
          if (input.value === '') return document.activeElement !== input || input.mkmValue === undefined;
          return input.mkmValue !== undefined && input.value === input.mkmValue && input.value !== value;
        }
        // What could be pressed now: a shown sign-in form holding the saved login, or a shown code field holding
        // the code the app put in, each in a real form.
        function loginReady(v) {
          return signIns().filter(function (s) {
            return s.form && s.user && visible(s.user) && visible(s.password) &&
              s.user.value === v.u && s.password.value === v.p;
          })[0] || null;
        }
        function codeReady(v) {
          if (v.c === null) return null;
          return codeFields(sureCode).filter(function (i) {
            return i.form && visible(i) && i.value === v.c && i.mkmCode === v.c;
          })[0] || null;
        }
        """.trimIndent()

    /**
     * Fills the sign-in and sure code fields; answers `{"filled": "login"|"code"|"none", "codeField": bool,
     * "ready": ["login", "code"], "stay": "ticked"|"none"}`: [ready] lists what PRESS could press now (none,
     * either or both), [stay] whether the form has a "stay signed in" box (ticked by now).
     */
    val FILL =
        """
        (function (v) {
          if (location.protocol !== 'https:' || !/(^|\.)cardmarket\.com$/i.test(location.hostname)) {
            return { filled: 'none', codeField: false };
          }
          $COMMON
          var filled = 'none';
          var stay = 'none';
          var forms = signIns();
          forms.forEach(function (s) {
            if (s.user && replaceable(s.user, v.u)) { putOwn(s.user, v.u); filled = 'login'; }
            if (replaceable(s.password, v.p)) { putOwn(s.password, v.p); filled = 'login'; }
            s.inputs.forEach(function (i) {
              if (!staysSignedIn(i)) return;
              stay = 'ticked';
              if (i.checked) return;
              i.checked = true;
              i.dispatchEvent(new Event('change', { bubbles: true }));
            });
          });
          var sure = codeFields(sureCode);
          if (v.c !== null) {
            // A code the app put in earlier (remembered on the field itself) is replaced too, once it changed:
            // the person's own typing never is.
            sure.forEach(function (field) {
              // Emptied by the person after the app had put a code in, and they're in it: they are typing.
              if (field.value === '' && field.mkmCode !== undefined && document.activeElement === field) return;
              var ours = field.value === v.prev || (field.mkmCode !== undefined && field.value === field.mkmCode);
              if ((field.value === '' || ours) && field.value !== v.c) {
                put(field, v.c);
                field.mkmCode = v.c;
                filled = 'code';
              } else if (field.mkmCode === v.c && field.value === v.c) {
                // Already holds the code the app put in: say so, so its refresh carries on after a new run.
                filled = 'code';
              }
            });
          }
          // Both when the page holds both: the app presses the first one its rules allow.
          var ready = [];
          if (loginReady(v)) ready.push('login');
          if (codeReady(v)) ready.push('code');
          return {
            filled: filled,
            codeField: sure.some(visible) || codeFields(likelyCode).length > 0,
            ready: ready,
            stay: stay
          };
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
          // A hidden field is never the target: the person would see nothing happen.
          target = target || codeFields(sureCode).filter(visible)[0] || codeFields(likelyCode)[0];
          if (!target) return false;
          put(target, v.c);
          target.mkmCode = v.c;
          return true;
        })
        """.trimIndent()

    /**
     * Presses the button of the step named in `v.step` ("login" or "code") when it is ready; answers "pressed",
     * "waiting" (a robot check unsolved, or the button still disabled), "changed" (the fields no longer hold the
     * app's values, or the page went elsewhere) or "unsure" (not exactly one submit button).
     */
    val PRESS =
        """
        (function (v) {
          if (location.protocol !== 'https:' || !/(^|\.)cardmarket\.com$/i.test(location.hostname)) return 'changed';
          $COMMON
          var target = v.step === 'login' ? loginReady(v) : codeReady(v);
          if (!target) return 'changed';
          var form = target.form;
          if (checkUnsolved()) return 'waiting';
          var buttons = Array.prototype.slice.call(document.querySelectorAll('button, input')).filter(function (b) {
            if (b.form !== form) return false;
            var t = lower(b.type);
            return b.tagName === 'BUTTON' ? t === 'submit' : t === 'submit' || t === 'image';
          });
          // A hidden button is no Log in the person could see: the page signs in some other way.
          if (buttons.length !== 1 || !visible(buttons[0])) return 'unsure';
          if (buttons[0].disabled) return 'waiting';
          buttons[0].click();
          return 'pressed';
        })
        """.trimIndent()
}
