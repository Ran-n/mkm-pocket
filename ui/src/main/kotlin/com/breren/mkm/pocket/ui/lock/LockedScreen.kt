/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.296005
+ Revised: 	2026/12/10 13:59:13.441507
*/

/*
 * The screens around unlocking: the locked screen (Unlock, or the problem
 * that stopped the last unlock with Try again) and the busy screen shown
 * while loading, saving or opening the login. Actions go to AccessController.
 */
package com.breren.mkm.pocket.ui.lock

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.shared.CenteredScreen
import com.breren.mkm.pocket.ui.shared.ProblemCard
import com.breren.mkm.pocket.ui.shared.TestTags

/** "mkm pocket is locked": Unlock, or the last problem and Try again. */
@Composable
fun LockedScreen(
    problem: Problem?,
    actions: LockActions,
) {
    CenteredScreen(TestTags.LOCKED) {
        Text(
            stringResource(R.string.locked_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        if (problem != null) {
            // A locked screen only ever meets retry problems: the ones needing the form open the form instead.
            ProblemCard(problem) { actions.unlock() }
        } else {
            Text(stringResource(R.string.locked_body), textAlign = TextAlign.Center)
            Button(onClick = actions::unlock, modifier = Modifier.fillMaxWidth().testTag(TestTags.UNLOCK)) {
                Text(stringResource(R.string.locked_unlock))
            }
        }
    }
}

/** A spinner and what is happening. */
@Composable
fun BusyScreen(message: String) {
    CenteredScreen(TestTags.BUSY) {
        CircularProgressIndicator()
        Text(message, textAlign = TextAlign.Center)
    }
}
