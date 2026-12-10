/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:14.248385
+ Revised: 	2026/12/10 13:59:14.248385
*/

/*
 * The slim bar above Cardmarket: the authenticator code of this moment with
 * the seconds it has left (tap to copy, for a code field the filler didn't
 * recognise), and the menu: fill in the sign-in now, copy the code, reload,
 * change the saved sign-in, lock, forget, About. Actions go to the app
 * (dispatched by app/AppActions.kt).
 */
package com.breren.mkm.pocket.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.breren.mkm.pocket.model.otp.Totp
import com.breren.mkm.pocket.model.otp.TotpSecret
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.shared.TestTags
import kotlinx.coroutines.delay
import java.time.Instant

/** The bar; [secret] is the open login's authenticator secret (null: the account has none). */
@Composable
fun BrowserBar(
    secret: TotpSecret?,
    actions: BrowserActions,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 8.dp)
                .testTag(TestTags.BROWSER_BAR),
    ) {
        if (secret != null) CodeButton(secret, actions::copyCode)
        Spacer(Modifier.weight(1f))
        Box {
            TextButton(onClick = { open = true }, modifier = Modifier.testTag(TestTags.MENU)) {
                Text(stringResource(R.string.bar_menu), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                BrowserMenu(actions, copyCode = if (secret != null) actions::copyCode else null) { open = false }
            }
        }
    }
}

/** The code now and its seconds left, refreshed every second; a tap copies it. */
@Composable
private fun CodeButton(
    secret: TotpSecret,
    onCopy: () -> Unit,
) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(secret) {
        while (true) {
            delay(TICK_MILLIS)
            now = Instant.now()
        }
    }
    val code = Totp.code(secret, now)
    TextButton(onClick = onCopy, modifier = Modifier.testTag(TestTags.CODE)) {
        Text(
            stringResource(R.string.bar_code, code.grouped),
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.bar_code_seconds, code.secondsLeft.toInt()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun BrowserMenu(
    actions: BrowserActions,
    copyCode: (() -> Unit)?,
    close: () -> Unit,
) {
    MenuEntry(R.string.menu_fill, close, actions::fillSignIn)
    copyCode?.let { MenuEntry(R.string.menu_copy_code, close, it) }
    MenuEntry(R.string.menu_reload, close, actions::reload)
    HorizontalDivider()
    MenuEntry(R.string.menu_edit, close, actions::editLogin)
    MenuEntry(R.string.menu_lock, close, actions::lock)
    MenuEntry(R.string.menu_forget, close, actions::askToForget)
    HorizontalDivider()
    MenuEntry(R.string.menu_about, close, actions::showAbout)
}

@Composable
private fun MenuEntry(
    label: Int,
    close: () -> Unit,
    action: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = {
            close()
            action()
        },
    )
}

private const val TICK_MILLIS = 1_000L
