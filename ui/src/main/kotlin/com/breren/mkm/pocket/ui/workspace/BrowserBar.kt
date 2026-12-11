/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:14.248385
+ Revised: 	2026/12/11 15:23:53.744280
*/

/*
 * The slim bar above Cardmarket: Enter code, only while the page shown asks
 * for an authenticator code; the Desktop site switch (remembered); and the
 * menu: fill in the sign-in now, enter or copy the code (for a code field
 * nothing recognised), reload, change the saved sign-in, lock, forget,
 * Settings and About. Actions go to the app (dispatched by
 * app/AppActions.kt).
 */
package com.breren.mkm.pocket.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.breren.mkm.pocket.model.browse.SiteView
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.shared.TestTags

/** The bar. */
@Composable
fun BrowserBar(
    bar: BarView,
    actions: BrowserActions,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 8.dp)
                .testTag(TestTags.BROWSER_BAR),
    ) {
        // The step's one action: filled, so it stands apart from the Desktop site switch.
        if (bar.hasCode && bar.codeAsked) {
            Button(onClick = actions::enterCode, modifier = Modifier.testTag(TestTags.ENTER_CODE)) {
                Text(stringResource(R.string.bar_enter_code))
            }
        }
        Spacer(Modifier.weight(1f))
        DesktopChip(bar.site, actions)
        Menu(bar, actions)
    }
}

/** Desktop site, on or off: a tick when on, and an outline that shows on the bar in light and dark. */
@Composable
private fun DesktopChip(
    site: SiteView,
    actions: BrowserActions,
) {
    val desktop = site == SiteView.DESKTOP
    FilterChip(
        selected = desktop,
        onClick = { if (desktop) actions.mobileSite() else actions.desktopSite() },
        label = { Text(stringResource(R.string.bar_desktop)) },
        // The tick is drawn only: TalkBack already reads the chip as selected.
        leadingIcon = if (desktop) ({ Text(TICK, modifier = Modifier.clearAndSetSemantics {}) }) else null,
        border =
            FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = desktop,
                borderColor = MaterialTheme.colorScheme.outline,
            ),
        modifier = Modifier.testTag(TestTags.DESKTOP),
    )
}

@Composable
private fun Menu(
    bar: BarView,
    actions: BrowserActions,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.testTag(TestTags.MENU)) {
            Text(
                stringResource(R.string.bar_menu),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            BrowserMenu(actions, bar) { open = false }
        }
    }
}

@Composable
private fun BrowserMenu(
    actions: BrowserActions,
    bar: BarView,
    close: () -> Unit,
) {
    MenuEntry(R.string.menu_fill, close, actions::fillSignIn)
    if (bar.hasCode) {
        MenuEntry(R.string.menu_enter_code, close, actions::enterCode)
        MenuEntry(R.string.menu_copy_code, close, actions::copyCode)
    }
    MenuEntry(R.string.menu_reload, close, actions::reload)
    HorizontalDivider()
    MenuEntry(R.string.menu_edit, close, actions::editLogin)
    MenuEntry(R.string.menu_lock, close, actions::lock)
    MenuEntry(R.string.menu_forget, close, actions::askToForget)
    HorizontalDivider()
    MenuEntry(R.string.menu_settings, close, actions::showSettings)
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

private const val TICK = "✓"
