/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:08.856891
+ Revised: 	2026/12/10 13:59:08.856891
*/

/*
 * The login form's checks, what is saved, the vault's JSON both ways, and
 * that a login never prints its password or key.
 */
package com.breren.mkm.pocket.model.vault

import com.breren.mkm.pocket.model.Samples
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class LoginTest {
    @Test
    fun `a complete form has no problems`() {
        assertTrue(LoginForm.problems(Samples.login).isEmpty())
    }

    @Test
    fun `an empty username and password are both named`() {
        val problems = LoginForm.problems(CardmarketLogin("  ", "", ""))

        assertEquals(listOf(FieldProblem.USERNAME_EMPTY, FieldProblem.PASSWORD_EMPTY), problems)
    }

    @Test
    fun `an empty key is allowed, for accounts without codes`() {
        val login = Samples.login.copy(authenticatorSecret = "")

        assertTrue(LoginForm.problems(login).isEmpty())
        assertNull(login.totp)
    }

    @Test
    fun `each kind of bad key gets its own problem`() {
        assertEquals(
            listOf(FieldProblem.SECRET_NOT_BASE32),
            LoginForm.problems(Samples.login.copy(authenticatorSecret = "nope 1")),
        )
        assertEquals(
            listOf(FieldProblem.SECRET_BAD_ADDRESS),
            LoginForm.problems(
                Samples.login.copy(authenticatorSecret = "otpauth://hotp/x?secret=${Samples.RFC_SECRET}"),
            ),
        )
        assertEquals(
            listOf(FieldProblem.SECRET_MIGRATION_EXPORT),
            LoginForm.problems(Samples.login.copy(authenticatorSecret = "otpauth-migration://offline?data=x")),
        )
    }

    @Test
    fun `saving trims the username and key but never the password`() {
        val cleaned = LoginForm.cleaned(CardmarketLogin("  buyer ", " pass word ", " ${Samples.RFC_SECRET}\n"))

        assertEquals(CardmarketLogin("buyer", " pass word ", Samples.RFC_SECRET), cleaned)
    }

    @Test
    fun `the vault's JSON reads back the same login`() {
        assertEquals(Samples.login, LoginCodec.decode(LoginCodec.encode(Samples.login)))
        assertNotNull(LoginCodec.decode(LoginCodec.encode(Samples.login)).totp)
    }

    @Test
    fun `a login saved by a newer app is unreadable, not misread`() {
        val newer = LoginCodec.encode(Samples.login).replace("\"v\":1", "\"v\":2")

        assertEquals(VaultProblem.UNREADABLE, assertThrows<VaultException> { LoginCodec.decode(newer) }.problem)
    }

    @Test
    fun `text that isn't a saved login is unreadable`() {
        assertEquals(VaultProblem.UNREADABLE, assertThrows<VaultException> { LoginCodec.decode("{\"v\":1}") }.problem)
        assertEquals(VaultProblem.UNREADABLE, assertThrows<VaultException> { LoginCodec.decode("not json") }.problem)
    }

    @Test
    fun `a login never prints its password or key`() {
        val text = Samples.login.toString()

        assertTrue(text.contains(Samples.login.username))
        assertFalse(text.contains(Samples.login.password))
        assertFalse(text.contains(Samples.RFC_SECRET))
    }
}
