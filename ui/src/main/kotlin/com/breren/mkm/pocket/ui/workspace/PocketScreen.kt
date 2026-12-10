/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:14.323786
+ Revised: 	2026/12/10 13:59:14.323786
*/

/*
 * The shell: draws the step the model is at (the login form, busy, locked,
 * Cardmarket) and, over it, About and the license when asked, plus the
 * "Close?" and "Forget?" questions. Cardmarket's web view is the app's view
 * (it lives in :platform), handed in as a slot. Keeps no state of its own;
 * everything comes from the model's views and goes back as actions.
 */
package com.breren.mkm.pocket.ui.workspace

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.breren.mkm.pocket.model.about.AboutInfo
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.otp.TotpSecret
import com.breren.mkm.pocket.model.update.UpdateView
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.about.AboutActions
import com.breren.mkm.pocket.ui.about.AboutScreen
import com.breren.mkm.pocket.ui.about.LicenseScreen
import com.breren.mkm.pocket.ui.lock.BusyScreen
import com.breren.mkm.pocket.ui.lock.LockActions
import com.breren.mkm.pocket.ui.lock.LockedScreen
import com.breren.mkm.pocket.ui.setup.SetupActions
import com.breren.mkm.pocket.ui.setup.SetupScreen
import com.breren.mkm.pocket.ui.shared.ProblemCard
import com.breren.mkm.pocket.ui.shared.TestTags
import com.breren.mkm.pocket.ui.update.UpdateActions
import com.breren.mkm.pocket.ui.update.UpdateBannerBar

/** Which page is over Cardmarket. */
enum class Overlay { NONE, ABOUT, LICENSE }

/** Which question is open. */
enum class Question { NONE, CLOSE, FORGET }

/** What the shell itself shows: the page over Cardmarket, the license text it may show, the open question. */
class ShellView(
    val overlay: Overlay,
    val licenseText: String,
    val question: Question,
)

/** Everything the shell draws; [secret] is the open login's authenticator secret, if it has one. */
class PocketScreenState(
    val access: AccessState,
    val secret: TotpSecret?,
    val update: UpdateView,
    val about: AboutInfo,
    val shell: ShellView,
)

/** Every action the shell's screens can take. */
interface PocketActions :
    SetupActions,
    LockActions,
    BrowserActions,
    UpdateActions,
    AboutActions {
    fun confirmClose()

    fun confirmForget()

    fun dismissQuestion()
}

/** The whole screen; [browser] draws Cardmarket's web view. */
@Composable
fun PocketScreen(
    state: PocketScreenState,
    actions: PocketActions,
    browser: @Composable (Modifier) -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            // Cardmarket stays composed under About and the licence: leaving it would destroy its web view,
            // and coming back would reload the page and lose what was typed into it.
            Column(modifier = Modifier.fillMaxSize()) {
                if (state.shell.overlay == Overlay.NONE) UpdateBannerBar(state.update.banner, actions)
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) { Step(state, actions, browser) }
            }
            if (state.shell.overlay != Overlay.NONE) {
                // An opaque Surface: it hides Cardmarket and takes every touch meant for it.
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    when (state.shell.overlay) {
                        Overlay.ABOUT -> AboutScreen(state.about, state.update, actions, actions)
                        Overlay.LICENSE -> LicenseScreen(state.shell.licenseText, actions::back)
                        Overlay.NONE -> Unit
                    }
                }
            }
        }
        when (state.shell.question) {
            Question.CLOSE -> CloseDialog(actions)
            Question.FORGET -> ForgetDialog(actions)
            Question.NONE -> Unit
        }
    }
}

@Composable
private fun Step(
    state: PocketScreenState,
    actions: PocketActions,
    browser: @Composable (Modifier) -> Unit,
) {
    when (val step = state.access) {
        AccessState.Loading -> BusyScreen(stringResource(R.string.busy_loading))
        is AccessState.Setup -> SetupScreen(step, actions)
        AccessState.Saving -> BusyScreen(stringResource(R.string.busy_saving))
        AccessState.Unlocking -> BusyScreen(stringResource(R.string.busy_unlocking))
        is AccessState.Locked -> LockedScreen(step.problem, actions)
        is AccessState.Open -> BrowserScreen(state.secret, step, actions, browser)
    }
}

@Composable
private fun BrowserScreen(
    secret: TotpSecret?,
    open: AccessState.Open,
    actions: PocketActions,
    browser: @Composable (Modifier) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        BrowserBar(secret, actions)
        Box(modifier = Modifier.fillMaxWidth().weight(1f).testTag(TestTags.BROWSER)) {
            browser(Modifier.fillMaxSize())
            open.problem?.let { problem ->
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize()) { ProblemCard(problem) { actions.reload() } }
                }
            }
        }
    }
}

@Composable
private fun CloseDialog(actions: PocketActions) {
    AlertDialog(
        modifier = Modifier.testTag(TestTags.CLOSE_DIALOG),
        onDismissRequest = actions::dismissQuestion,
        title = { Text(stringResource(R.string.close_title)) },
        confirmButton = {
            TextButton(
                onClick = actions::confirmClose,
            ) { Text(stringResource(R.string.close_confirm)) }
        },
        dismissButton = {
            TextButton(
                onClick = actions::dismissQuestion,
            ) { Text(stringResource(R.string.close_stay)) }
        },
    )
}

@Composable
private fun ForgetDialog(actions: PocketActions) {
    AlertDialog(
        modifier = Modifier.testTag(TestTags.FORGET_DIALOG),
        onDismissRequest = actions::dismissQuestion,
        title = { Text(stringResource(R.string.forget_title)) },
        text = { Text(stringResource(R.string.forget_body)) },
        confirmButton = {
            TextButton(
                onClick = actions::confirmForget,
            ) { Text(stringResource(R.string.forget_confirm)) }
        },
        dismissButton = {
            TextButton(
                onClick = actions::dismissQuestion,
            ) { Text(stringResource(R.string.forget_keep)) }
        },
    )
}
