/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:13.589425
+ Revised: 	2026/12/11 17:25:33.550444
*/

/*
 * The login form: Cardmarket username (never the e-mail: Cardmarket signs
 * in with the username), password, authenticator key and an optional e-mail
 * kept only for reference (never filled in), each problem under its field,
 * the code the key makes right now (so the person can compare it with their
 * authenticator app before saving), Save, and Cancel when changing a saved
 * login. Keeps only what is typed; Save hands the whole form to
 * AccessController (dispatched by app/AppActions.kt).
 */
package com.breren.mkm.pocket.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.access.Remedy
import com.breren.mkm.pocket.model.access.SetupKind
import com.breren.mkm.pocket.model.otp.SecretReading
import com.breren.mkm.pocket.model.otp.Totp
import com.breren.mkm.pocket.model.otp.TotpSecretReader
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.model.vault.FieldProblem
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.shared.CenteredScreen
import com.breren.mkm.pocket.ui.shared.ProblemCard
import com.breren.mkm.pocket.ui.shared.ProblemNote
import com.breren.mkm.pocket.ui.shared.TestTags
import com.breren.mkm.pocket.ui.shared.fieldText
import kotlinx.coroutines.delay
import java.time.Instant
import java.util.Locale

/** The form for [state]; it starts from the state's draft. */
@Composable
fun SetupScreen(
    state: AccessState.Setup,
    actions: SetupActions,
) {
    val draft = state.draft
    // Plain remember, never rememberSaveable: saved state can reach the disk, and these are secrets.
    var username by remember(draft) { mutableStateOf(draft?.username.orEmpty()) }
    var password by remember(draft) { mutableStateOf(draft?.password.orEmpty()) }
    var secret by remember(draft) { mutableStateOf(draft?.authenticatorSecret.orEmpty()) }
    var email by remember(draft) { mutableStateOf(draft?.email.orEmpty()) }
    val form = { CardmarketLogin(username, password, secret, email) }
    CenteredScreen(TestTags.SETUP) {
        Text(
            stringResource(titleOf(state.kind)),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        state.problem?.let { problem ->
            // The form itself is how to enter it again; only a failed save (a cancelled prompt) has a button: a failed
            // Forget's problem is answered by saving, so it is a note.
            if (problem.remedy == Remedy.RETRY) {
                ProblemCard(problem) { actions.save(form()) }
            } else {
                ProblemNote(problem)
            }
        }
        Text(
            stringResource(R.string.setup_body),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        LoginFields(state.fields, LoginFieldValues(username, password, secret, email)) { values ->
            username = values.username
            password = values.password
            secret = values.secret
            email = values.email
        }
        SecretCheck(secret)
        EmailField(state.fields, email) { email = it }
        Buttons(state.kind, actions, form)
    }
}

/** The form's text. */
private data class LoginFieldValues(
    val username: String,
    val password: String,
    val secret: String,
    val email: String,
)

/** The sign-in fields, each with its problem, and the key's help line; [onChange] gets every edit. */
@Composable
private fun LoginFields(
    problems: List<FieldProblem>,
    values: LoginFieldValues,
    onChange: (LoginFieldValues) -> Unit,
) {
    val usernameSpec =
        FieldSpec(R.string.setup_username, TestTags.USERNAME, problems.problemFor(USERNAME_PROBLEMS))
    Field(usernameSpec, values.username, FieldKind(R.string.setup_username_help, KeyboardType.Text)) {
        onChange(values.copy(username = it))
    }
    val passwordSpec =
        FieldSpec(R.string.setup_password, TestTags.PASSWORD_FIELD, problems.problemFor(PASSWORD_PROBLEMS))
    HiddenField(passwordSpec, values.password) { onChange(values.copy(password = it)) }
    val secretSpec = FieldSpec(R.string.setup_secret, TestTags.SECRET, problems.problemFor(SECRET_PROBLEMS))
    HiddenField(secretSpec, values.secret) { onChange(values.copy(secret = it)) }
    Text(
        stringResource(R.string.setup_secret_help),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The optional e-mail, kept for reference only. */
@Composable
private fun EmailField(
    problems: List<FieldProblem>,
    email: String,
    onChange: (String) -> Unit,
) {
    val spec = FieldSpec(R.string.setup_email, TestTags.EMAIL, problems.problemFor(EMAIL_PROBLEMS))
    Field(spec, email, FieldKind(R.string.setup_email_help, KeyboardType.Email), onChange)
}

@Composable
private fun Buttons(
    kind: SetupKind,
    actions: SetupActions,
    form: () -> CardmarketLogin,
) {
    Button(onClick = { actions.save(form()) }, modifier = Modifier.fillMaxWidth().testTag(TestTags.SAVE)) {
        Text(stringResource(R.string.setup_save))
    }
    if (kind == SetupKind.EDIT) {
        OutlinedButton(
            onClick = actions::cancelEdit,
            modifier = Modifier.fillMaxWidth().testTag(TestTags.CANCEL_EDIT),
        ) {
            Text(stringResource(R.string.setup_cancel))
        }
    }
}

/** A field's label, test tag and current problem. */
private class FieldSpec(
    val label: Int,
    val tag: String,
    val problem: FieldProblem?,
)

/** A plain field's help line (shown while it has no problem) and keyboard. */
private class FieldKind(
    val help: Int,
    val keyboard: KeyboardType,
)

@Composable
private fun Field(
    spec: FieldSpec,
    value: String,
    kind: FieldKind,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(spec.label)) },
        singleLine = true,
        isError = spec.problem != null,
        supportingText = { Text(stringResource(spec.problem?.let(::fieldText) ?: kind.help)) },
        keyboardOptions = KeyboardOptions(keyboardType = kind.keyboard, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().testTag(spec.tag),
    )
}

/** A field shown as dots until Show is pressed. */
@Composable
private fun HiddenField(
    spec: FieldSpec,
    value: String,
    onChange: (String) -> Unit,
) {
    var shown by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(spec.label)) },
        singleLine = true,
        isError = spec.problem != null,
        supportingText = spec.problem?.let { { Text(stringResource(fieldText(it))) } },
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = {
            // Read out with its field ("Show password"): the form has two of these buttons.
            val label = stringResource(spec.label).lowercase(Locale.getDefault())
            val spoken = stringResource(if (shown) R.string.setup_hide_field else R.string.setup_show_field, label)
            TextButton(onClick = { shown = !shown }, modifier = Modifier.semantics { contentDescription = spoken }) {
                Text(stringResource(if (shown) R.string.setup_hide else R.string.setup_show))
            }
        },
        modifier = Modifier.fillMaxWidth().testTag(spec.tag),
    )
}

/** The code [secret] makes now, refreshed every second, when it is a readable key. */
@Composable
private fun SecretCheck(secret: String) {
    val reading = remember(secret) { TotpSecretReader.read(secret) } as? SecretReading.Valid ?: return
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(reading) {
        while (true) {
            delay(TICK_MILLIS)
            now = Instant.now()
        }
    }
    val code = Totp.code(reading.secret, now)
    Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.setup_secret_check, code.grouped),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag(TestTags.SECRET_CHECK),
        )
    }
}

private fun titleOf(kind: SetupKind): Int =
    when (kind) {
        SetupKind.FIRST -> R.string.setup_title_first
        SetupKind.EDIT -> R.string.setup_title_edit
        SetupKind.REENTER -> R.string.setup_title_reenter
    }

private fun List<FieldProblem>.problemFor(kinds: Set<FieldProblem>): FieldProblem? = firstOrNull { it in kinds }

private const val TICK_MILLIS = 1_000L
private val USERNAME_PROBLEMS = setOf(FieldProblem.USERNAME_EMPTY, FieldProblem.USERNAME_IS_EMAIL)
private val EMAIL_PROBLEMS = setOf(FieldProblem.EMAIL_INVALID)
private val PASSWORD_PROBLEMS = setOf(FieldProblem.PASSWORD_EMPTY)
private val SECRET_PROBLEMS =
    setOf(FieldProblem.SECRET_NOT_BASE32, FieldProblem.SECRET_BAD_ADDRESS, FieldProblem.SECRET_MIGRATION_EXPORT)
