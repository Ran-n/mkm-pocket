/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 13:32:53.156836
+ Revised: 	2026/12/11 15:23:51.304097
*/

/*
 * The shell's two questions (PocketScreen.kt): "Close mkm pocket?" and
 * "Forget your sign-in?", each answered through PocketActions.
 */
package com.breren.mkm.pocket.ui.workspace

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.breren.mkm.pocket.ui.R
import com.breren.mkm.pocket.ui.shared.TestTags

@Composable
internal fun CloseDialog(actions: PocketActions) {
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
internal fun ForgetDialog(actions: PocketActions) {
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
