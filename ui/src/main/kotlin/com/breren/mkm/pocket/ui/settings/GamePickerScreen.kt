/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 12:23:35.309597
+ Revised: 	2026/12/11 12:23:35.309597
*/

/*
 * The card game picker: shown first while no game was ever chosen (a new
 * install, or one updated from 0.1.0), and from Settings. Lists the games
 * whose Cardmarket address is known (model CardGames.KNOWN) and "Another
 * game", which lets Cardmarket's own first page ask. The chosen game is a
 * filled button. Choices go to the app (dispatched by app/AppActions.kt).
 */
package com.breren.mkm.pocket.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.breren.mkm.pocket.model.browse.CardGames
import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.shared.CenteredScreen
import com.breren.mkm.pocket.ui.shared.TestTags

/** The picker; [current] is marked, and Back shows only when it was opened from Settings ([onBack]). */
@Composable
fun GamePickerScreen(
    current: GameChoice,
    actions: SettingsActions,
    onBack: (() -> Unit)?,
) {
    CenteredScreen(TestTags.GAMES) {
        onBack?.let { back ->
            TextButton(
                onClick = back,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.action_back)) }
        }
        Text(
            stringResource(R.string.games_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.games_body),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        CardGames.KNOWN.forEach { game ->
            val choice = GameChoice.Game(game)
            ChoiceButton(game.title, TestTags.game(game.slug), current == choice) { actions.chooseGame(choice) }
        }
        val other = stringResource(R.string.games_other)
        ChoiceButton(other, TestTags.GAME_OTHER, current == GameChoice.AskCardmarket) {
            actions.chooseGame(GameChoice.AskCardmarket)
        }
        Text(
            stringResource(R.string.games_other_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One choice: a filled button when it is the [chosen] one (read out as "…, chosen"), outlined otherwise. */
@Composable
private fun ChoiceButton(
    label: String,
    tag: String,
    chosen: Boolean, // flag-ok: draws the one chosen entry differently
    onClick: () -> Unit,
) {
    val modifier = Modifier.fillMaxWidth().testTag(tag)
    if (chosen) {
        val spoken = stringResource(R.string.games_chosen, label)
        Button(onClick = onClick, modifier = modifier.semantics { contentDescription = spoken }) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(label) }
    }
}
