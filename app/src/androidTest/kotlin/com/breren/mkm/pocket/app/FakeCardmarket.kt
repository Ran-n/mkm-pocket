/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:58.428071
+ Revised: 	2026/12/15 10:16:42.973235
*/

/*
 * Stand-ins for Cardmarket's sign-in pages, loaded into the app's web view
 * with loadDataWithBaseURL: the page believes it is at the address given
 * (so the filler's checks see Cardmarket, or not), and nothing is fetched,
 * so no test ever reaches the real site. Each page stops every submit and
 * records it in `window.submitted` and counts it in `window.submits`, so a
 * test can prove the app pressed Log in once, or never. The
 * forms copy what sign-in forms commonly hold; Cardmarket's own markup may
 * differ, which is why the filler matches field kinds, not names.
 */
package com.breren.mkm.pocket.app

/** Fake pages and the addresses they claim. */
object FakeCardmarket {
    const val LOGIN_URL = "https://www.cardmarket.com/en/OnePiece/Login"
    const val CODE_URL = "https://www.cardmarket.com/en/OnePiece/TwoFactor"
    const val OTHER_SITE_URL = "https://phishing.example/en/OnePiece/Login"

    private const val SUBMIT_GUARD =
        "<script>document.addEventListener('submit', function (e) {" +
            " e.preventDefault(); window.submitted = true; window.submits++; });" +
            "window.submitted = false; window.submits = 0;</script>"

    /** A page with a search box, then the sign-in form with a "stay signed in" box. */
    val LOGIN =
        """
        <html><body>
        <form id="search"><input type="text" name="searchString" id="search-box"></form>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
          <input type="checkbox" name="rememberMe" id="remember">
          <button type="submit">Log in</button>
        </form>
        <form id="address"><input type="text" name="postcode" id="postcode"></form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** The sign-in form, drawn by the page's script two seconds after it loaded: a re-check fills it. */
    val LOGIN_DRAWN_LATE =
        """
        <html><body>
        <div id="slot"></div>
        <script>
          setTimeout(function () {
            document.getElementById('slot').innerHTML =
              '<form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">' +
              '<input type="text" name="username" id="username">' +
              '<input type="password" name="userPassword" id="password"></form>';
          }, 2000);
        </script>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    private const val SIGN_IN_FORM =
        """<form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
        </form>"""

    /** The sign-in form next to a change-password form, which must stay empty. */
    val CHANGE_PASSWORD =
        """
        <html><body>
        $SIGN_IN_FORM
        <form id="change" method="post" action="/en/OnePiece/Account/Password">
          <input type="text" name="accountName" id="account-name">
          <input type="password" name="oldPassword" id="old-password">
          <input type="password" name="newPassword" id="new-password">
        </form>
        <form id="signup" method="post" action="/en/OnePiece/Register">
          <input type="email" name="email" id="signup-email">
          <input type="password" name="password" id="signup-password" autocomplete="new-password">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** The sign-in form next to a form that posts to another site, which must stay empty. */
    val OFF_SITE_FORM =
        """
        <html><body>
        $SIGN_IN_FORM
        <form id="elsewhere" method="post" action="https://phishing.example/collect">
          <input type="text" name="user" id="elsewhere-user">
          <input type="password" name="pass" id="elsewhere-password">
        </form>
        <form id="clobbered" method="post" action="https://phishing.example/collect">
          <input type="hidden" name="action" value="/en/OnePiece/Login">
          <input type="text" name="user" id="clobbered-user">
          <input type="password" name="pass" id="clobbered-password">
        </form>
        <form id="plain" method="post" action="http://www.cardmarket.com/en/OnePiece/Login">
          <input type="text" name="user" id="plain-user">
          <input type="password" name="pass" id="plain-password">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** The second step: one code field. */
    val CODE =
        """
        <html><body>
        <form id="otp" method="post">
          <input type="text" name="twoFactorCode" id="code" inputmode="numeric" autocomplete="one-time-code">
          <button type="submit">Confirm</button>
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A code field known only by its label (no autocomplete, a name that says nothing): filled by itself. */
    val CODE_LABELLED =
        """
        <html><body>
        <form id="otp" method="post">
          <label for="code">Authenticator app code</label>
          <input type="text" name="c1" id="code">
          <button type="submit">Confirm</button>
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A code step nothing marks as one for sure (named only by its id "code"): only Enter code types into it. */
    val CODE_LIKELY =
        """
        <html><body>
        <form id="otp" method="post">
          <input type="text" name="token" id="code" maxlength="6">
          <button type="submit">Confirm</button>
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** Two such fields: Enter code types into the one the person is in. */
    val TWO_CODE_FIELDS =
        """
        <html><body>
        <form id="otp" method="post">
          <input type="text" name="token" id="first" maxlength="6" inputmode="numeric">
          <input type="text" name="token2" id="second" maxlength="6" inputmode="numeric">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A code field named in camelCase (phoneOtp, read "phone Otp"): a sure one, filled by itself. */
    val CODE_CAMEL =
        """
        <html><body>
        <form id="otp" method="post">
          <input type="text" name="phoneOtp" id="c1">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A code field labelled in Spanish ("Código de verificación"): a sure one, filled by itself. */
    val CODE_SPANISH =
        """
        <html><body>
        <form id="otp" method="post">
          <label for="code">Código de verificación</label>
          <input type="text" name="c1" id="code">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A card's security code: never filled with the code nor offered as a code field. */
    val CARD_SECURITY_CODE =
        """
        <html><body>
        <form id="pay" method="post">
          <label for="f1">Card security code</label>
          <input type="text" name="f1" id="f1">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A one-time code sent to the person's card (a bank's wording): filled like any code. */
    val CODE_SENT_TO_CARD =
        """
        <html><body>
        <form id="otp" method="post">
          <label for="code">Verification code sent to your card</label>
          <input type="text" name="c1" id="code">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A payment form's CVV named only "Security code": never filled with the code. */
    val BARE_SECURITY_CODE =
        """
        <html><body>
        <form id="pay" method="post">
          <label for="sec">Security code *</label>
          <input type="text" name="sec" id="sec">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A code field whose aria-label says "Card": the label's "Verification code" still names a one-time code. */
    val CODE_CARD_PLACEHOLDER =
        """
        <html><body>
        <form id="otp" method="post">
          <label for="code">Verification code</label>
          <input type="text" name="c1" id="code" aria-label="Card">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A card's CVV in English, German, Spanish, Italian and French, a few with words around: no code field. */
    val FOREIGN_SECURITY_CODES =
        """
        <html><body>
        <form id="pay" method="post">
          <label for="en">Security code on the back of your card</label>
          <input type="text" name="en" id="en">
          <label for="de">Sicherheitscode auf der Karte:</label>
          <input type="text" name="de" id="de">
          <label for="es">Código de seguridad</label>
          <input type="text" name="es" id="es">
          <label for="it">Codice di sicurezza (3 cifre)</label>
          <input type="text" name="it" id="it">
          <label for="fr">Code de sécurité</label>
          <input type="text" name="fr" id="fr">
          <label for="frcard">Code de vérification de la carte</label>
          <input type="text" name="frcard" id="frcard">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** One-time codes labelled in French, three ways: each filled. */
    val CODE_FRENCH =
        """
        <html><body>
        <form id="otp" method="post">
          <label for="code">Code de vérification</label>
          <input type="text" name="c1" id="code">
          <label for="auth">Code d'authentification</label>
          <input type="text" name="c2" id="auth">
          <label for="once">Code à usage unique</label>
          <input type="text" name="c3" id="once">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** One-time code fields not shown yet (display:none, visibility:hidden): filled, but Enter code isn't offered. */
    val HIDDEN_CODE =
        """
        <html><body>
        <form id="otp" method="post">
          <label for="code">One-time code</label>
          <input type="text" name="c1" id="code" style="display:none">
          <label for="kept">One-time code</label>
          <input type="text" name="c2" id="kept" style="visibility:hidden">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A field named nothing like a code but 6 long and numeric: a likely code field. */
    val CODE_BY_LENGTH =
        """
        <html><body>
        <form id="otp" method="post">
          <input type="text" name="t1" id="t1" maxlength="6" inputmode="numeric">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A field 6 long but not numeric and named nothing like a code: no code field. */
    val SIX_LETTERS =
        """
        <html><body>
        <form id="otp" method="post">
          <input type="text" name="t1" id="t1" maxlength="6">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** One-time codes labelled in German, Italian and by SMS (English, Spanish, Italian): each filled. */
    val CODE_OTHER_LANGUAGES =
        """
        <html><body>
        <form id="otp" method="post">
          <label for="de">Bestätigungscode</label>
          <input type="text" name="f1" id="de">
          <label for="it">Codice di verifica</label>
          <input type="text" name="f2" id="it">
          <label for="sms">Enter SMS code</label>
          <input type="text" name="f3" id="sms">
          <label for="smses">Código enviado por SMS</label>
          <input type="text" name="f4" id="smses">
          <label for="smsit">Codice SMS</label>
          <input type="text" name="f5" id="smsit">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** Card fields in Spanish, Italian and with a CVC label, plus a phone number for SMS: none gets the code. */
    val CARD_CODES_AND_SMS_PHONE =
        """
        <html><body>
        <form id="pay" method="post">
          <label for="es">Código de verificación de la tarjeta</label>
          <input type="text" name="f1" id="es">
          <label for="it">Verifica della carta</label>
          <input type="text" name="f2" id="it">
          <label for="cv">CVC</label>
          <input type="text" name="f3" id="cv">
          <label for="tel">Mobile number (SMS)</label>
          <input type="text" name="f4" id="tel">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A code field marked only by autocomplete="one-time-code" (no "code" in its name, id or label): sure. */
    val CODE_AUTOCOMPLETE_ONLY =
        """
        <html><body>
        <form id="otp" method="post">
          <input type="text" name="c1" id="c1" autocomplete="one-time-code">
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A quantity box (numeric, no length) on a page without a password: not a code field. */
    val QUANTITY =
        """
        <html><body>
        <form id="cart" method="post"><input type="number" name="amount" id="amount" inputmode="numeric"></form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** The sign-in form whose Log in button, outside it but bound by form="login", sends elsewhere: left empty. */
    val FORMACTION_ELSEWHERE =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
        </form>
        <button form="login" type="submit" formaction="https://phishing.example/collect">Log in</button>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /**
     * A password field outside any form, after a form that sends elsewhere with a text field in it, and its own
     * text field outside any form: the password and the form-less field get the login, the other form's field nothing.
     */
    val PASSWORD_WITHOUT_FORM =
        """
        <html><body>
        <form action="https://phishing.example/collect"><input type="text" name="name" id="foreign-user"></form>
        <input type="text" name="username" id="username">
        <input type="password" name="userPassword" id="password">
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A password field outside any form whose only text field before it belongs to a form sending elsewhere. */
    val PASSWORD_AFTER_FOREIGN_FORM =
        """
        <html><body>
        <form action="https://phishing.example/collect"><input type="text" name="name" id="foreign-user"></form>
        <input type="password" name="userPassword" id="password">
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /**
     * The sign-in fields outside their form, bound to it with form="login", after a search form whose last field
     * comes just before them: the bound fields get the login, the search box nothing.
     */
    val FIELDS_BOUND_TO_THE_FORM =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login"></form>
        <form id="search"><input type="text" name="searchString" id="search-box"></form>
        <input form="login" type="text" name="username" id="username">
        <input form="login" type="password" name="userPassword" id="password">
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** A page with no field to type a code into. */
    val NO_FIELDS = "<html><body><p>Nothing to fill.</p>$SUBMIT_GUARD</body></html>"

    /** The sign-in form with two submit buttons: which one signs in is a guess, so it is never pressed. */
    val LOGIN_TWO_BUTTONS =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
          <button type="submit" name="login">Log in</button>
          <button type="submit" name="register">Create an account</button>
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** The sign-in form with a robot check (Turnstile) that solves itself after two seconds. */
    val LOGIN_WITH_CHECK =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
          <input type="hidden" name="cf-turnstile-response" id="check" value="">
          <button type="submit">Log in</button>
        </form>
        <script>setTimeout(function () { document.getElementById('check').value = 'solved'; }, 2000);</script>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()

    /** The sign-in form with another username already typed in: the app's password goes in, nothing is pressed. */
    val LOGIN_SOMEONE_ELSE =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username" value="someone-else">
          <input type="password" name="userPassword" id="password">
          <button type="submit">Log in</button>
        </form>
        $SUBMIT_GUARD
        </body></html>
        """.trimIndent()
}
