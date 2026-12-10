/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:58.428071
+ Revised: 	2026/12/10 16:53:57.250027
*/

/*
 * Stand-ins for Cardmarket's sign-in pages, loaded into the app's web view
 * with loadDataWithBaseURL: the page believes it is at the address given
 * (so the filler's checks see Cardmarket, or not), and nothing is fetched,
 * so no test ever reaches the real site. Each page records a submit in
 * `window.submitted`, so a test can prove the app never presses Log in. The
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
        "<script>document.addEventListener('submit', function (e) { e.preventDefault(); window.submitted = true; });" +
            "window.submitted = false;</script>"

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
}
