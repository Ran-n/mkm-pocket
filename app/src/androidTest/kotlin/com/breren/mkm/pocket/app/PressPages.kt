/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/15 13:42:37.985638
+ Revised: 	2026/12/19 23:56:51.128319
*/

/*
 * Stand-in pages for pressing Log in (PressLogInTest), beside
 * FakeCardmarket's: forms the app must press only once a robot check is
 * solved, or never (two buttons, a hidden one, someone else's username),
 * and a hidden trap field. Each stops and counts every submit like
 * FakeCardmarket's.
 */
package com.breren.mkm.pocket.app

/** Pages for pressing Log in. */
object PressPages {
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
        ${FakeCardmarket.SUBMIT_GUARD}
        </body></html>
        """.trimIndent()

    /** The sign-in form with a robot check (Turnstile), solved when the test calls `solveCheck()`. */
    val LOGIN_WITH_CHECK =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
          <input type="hidden" name="cf-turnstile-response" id="check" value="">
          <button type="submit">Log in</button>
        </form>
        <script>window.solveCheck = function () { document.getElementById('check').value = 'solved'; };</script>
        ${FakeCardmarket.SUBMIT_GUARD}
        </body></html>
        """.trimIndent()

    /** A hidden trap field between the username and the password: the shown username gets the login. */
    val LOGIN_WITH_TRAP =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="text" name="website" id="trap" style="display:none">
          <input type="password" name="userPassword" id="password">
          <button type="submit">Log in</button>
        </form>
        ${FakeCardmarket.SUBMIT_GUARD}
        </body></html>
        """.trimIndent()

    /** A robot check still loading: its widget is drawn, its answer field comes, solved, on `solveCheck()`. */
    val LOGIN_CHECK_LOADING =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
          <div class="cf-turnstile" data-sitekey="test" id="widget"></div>
          <button type="submit">Log in</button>
        </form>
        <script>
          window.solveCheck = function () {
            var answer = document.createElement('input');
            answer.type = 'hidden'; answer.name = 'cf-turnstile-response'; answer.value = 'solved';
            document.getElementById('widget').appendChild(answer);
          };
        </script>
        ${FakeCardmarket.SUBMIT_GUARD}
        </body></html>
        """.trimIndent()

    /** A sign-in form and, in its own form, a code field: either may be the one to press. */
    val LOGIN_AND_CODE =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
          <button type="submit">Log in</button>
        </form>
        <form id="otp" method="post">
          <input type="text" name="twoFactorCode" id="code" inputmode="numeric" autocomplete="one-time-code">
          <button type="submit">Confirm</button>
        </form>
        ${FakeCardmarket.SUBMIT_GUARD}
        </body></html>
        """.trimIndent()

    /** The sign-in form whose only submit button is hidden: the page signs in some other way. */
    val LOGIN_HIDDEN_BUTTON =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
          <button type="submit" style="display:none">Log in</button>
        </form>
        ${FakeCardmarket.SUBMIT_GUARD}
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
        ${FakeCardmarket.SUBMIT_GUARD}
        </body></html>
        """.trimIndent()

    /** The sign-in form with "stay signed in" boxes known only by their labels, and a newsletter's box. */
    val LOGIN_STAY_LABELLED =
        """
        <html><body>
        <form id="login" method="post" action="/en/OnePiece/PostGetAction/User_Login">
          <input type="text" name="username" id="username">
          <input type="password" name="userPassword" id="password">
          <input type="checkbox" name="x1" id="c1"><label for="c1">Keep me logged in</label>
          <label><input type="checkbox" name="x2" id="c2"> Mantener la sesión iniciada</label>
          <label><input type="checkbox" name="x3" id="c3"> Send me news by e-mail</label>
          <button type="submit">Log in</button>
        </form>
        ${FakeCardmarket.SUBMIT_GUARD}
        </body></html>
        """.trimIndent()
}
