/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 12:23:35.344506
+ Revised: 	2026/12/15 10:16:43.169047
*/

/*
 * Settings: the card game Cardmarket opens on (with a button to the
 * picker), the desktop site switch (the same as the bar's), the switch for
 * pressing Log in after the fill, a note that Forget leaves them, and then
 * About (ui/about). Kept in shared
 * preferences, not the vault (model BrowserSettings). Actions go to the app
 * (dispatched by app/AppActions.kt).
 */
package com.breren.mkm.pocket.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.breren.mkm.pocket.model.about.AboutInfo
import com.breren.mkm.pocket.model.browse.BrowserSettings
import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.model.browse.SiteView
import com.breren.mkm.pocket.model.update.UpdateView
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.about.AboutActions
import com.breren.mkm.pocket.ui.about.AboutSection
import com.breren.mkm.pocket.ui.shared.TestTags
import com.breren.mkm.pocket.ui.update.UpdateActions

/** What Settings can do besides About's actions. */
interface SettingsActions {
    /** The game Cardmarket opens on from now on. */
    fun chooseGame(choice: GameChoice)

    /** Opens the game picker. */
    fun changeGame()

    fun desktopSite()

    fun mobileSite()

    /** The app presses Log in after filling the sign-in. */
    fun pressLogIn()

    /** The app only fills the sign-in. */
    fun leaveLogInToMe()
}

/** What Settings shows: the browser settings, then About's app and update details. */
class SettingsView(
    val settings: BrowserSettings,
    val about: AboutInfo,
    val update: UpdateView,
)

/** The Settings screen, About included. */
@Composable
fun SettingsScreen(
    view: SettingsView,
    actions: SettingsActions,
    aboutActions: AboutActions,
    updateActions: UpdateActions,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .testTag(TestTags.SETTINGS),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = aboutActions::back) { Text(stringResource(R.string.action_back)) }
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
        GameSetting(view.settings.game, actions)
        val settings = view.settings
        SwitchSetting(
            Toggle(settings.view == SiteView.DESKTOP, actions::desktopSite, actions::mobileSite),
            SwitchText(R.string.settings_desktop, R.string.settings_desktop_help),
            TestTags.SETTINGS_DESKTOP,
        )
        SwitchSetting(
            Toggle(settings.pressLogIn, actions::pressLogIn, actions::leaveLogInToMe),
            SwitchText(R.string.settings_press, R.string.settings_press_help),
            TestTags.SETTINGS_PRESS,
        )
        Text(
            stringResource(R.string.settings_kept),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider()
        AboutSection(view.about, view.update, aboutActions, updateActions)
    }
}

@Composable
private fun GameSetting(
    game: GameChoice,
    actions: SettingsActions,
) {
    Column {
        Text(
            stringResource(R.string.settings_game),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(gameName(game), style = MaterialTheme.typography.bodyLarge)
    }
    OutlinedButton(
        onClick = actions::changeGame,
        modifier = Modifier.fillMaxWidth().testTag(TestTags.SETTINGS_GAME),
    ) { Text(stringResource(R.string.settings_game_change)) }
}

/** A switch's state, and what turning it on or off does. */
private class Toggle(
    val checked: Boolean,
    val turnOn: () -> Unit,
    val turnOff: () -> Unit,
)

/** A switch's title and the line under it. */
private class SwitchText(
    @param:StringRes val title: Int,
    @param:StringRes val help: Int,
)

/** The whole row toggles the switch, so it is one control for TalkBack. */
@Composable
private fun SwitchSetting(
    toggle: Toggle,
    text: SwitchText,
    tag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .toggleable(value = toggle.checked, role = Role.Switch) { on ->
                    if (on) toggle.turnOn() else toggle.turnOff()
                }.testTag(tag),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(text.title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(text.help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = toggle.checked, onCheckedChange = null)
    }
}

@Composable
private fun gameName(game: GameChoice): String =
    when (game) {
        is GameChoice.Game -> game.game.title
        GameChoice.AskCardmarket, GameChoice.Unset -> stringResource(R.string.settings_game_ask)
    }
