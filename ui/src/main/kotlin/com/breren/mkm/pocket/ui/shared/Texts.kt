/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 11:18:09.451632
+ Revised: 	2026/12/11 17:25:33.483602
*/

/*
 * The sentence for each problem, form field and update failure the model names, in the
 * phone's language (res/values and res/values-es hold every key; a test
 * keeps them equal). The model decides which applies; this only words it.
 */
package com.breren.mkm.pocket.ui.shared

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.breren.mkm.pocket.model.access.Problem
import com.breren.mkm.pocket.model.update.InstallReason
import com.breren.mkm.pocket.model.update.NetworkReason
import com.breren.mkm.pocket.model.update.UpdateFailure
import com.breren.mkm.pocket.model.vault.FieldProblem
import com.breren.mkm.pocket.ui.R

/** The sentence for a field the form can't save with. */
@StringRes
fun fieldText(problem: FieldProblem): Int =
    when (problem) {
        FieldProblem.USERNAME_EMPTY -> R.string.field_username_empty
        FieldProblem.USERNAME_IS_EMAIL -> R.string.field_username_is_email
        FieldProblem.EMAIL_INVALID -> R.string.field_email_invalid
        FieldProblem.PASSWORD_EMPTY -> R.string.field_password_empty
        FieldProblem.SECRET_NOT_BASE32 -> R.string.field_secret_not_base32
        FieldProblem.SECRET_BAD_ADDRESS -> R.string.field_secret_bad_address
        FieldProblem.SECRET_MIGRATION_EXPORT -> R.string.field_secret_migration
    }

/** The string resource that explains [problem]. */
@StringRes
fun problemText(problem: Problem): Int =
    when (problem) {
        Problem.NO_NETWORK -> R.string.problem_no_network
        Problem.SITE_DOWN -> R.string.problem_site_down
        Problem.CERTIFICATE -> R.string.problem_certificate
        Problem.KEY_INVALIDATED -> R.string.problem_key_invalidated
        Problem.VAULT_UNREADABLE -> R.string.problem_vault_unreadable
        Problem.NO_SCREEN_LOCK -> R.string.problem_no_screen_lock
        Problem.LOCKED_OUT -> R.string.problem_locked_out
        Problem.SENSOR_UNAVAILABLE -> R.string.problem_sensor_unavailable
        Problem.CANCELLED -> R.string.problem_cancelled
        Problem.FORGET_INCOMPLETE -> R.string.problem_forget_incomplete
        Problem.APP_FAILURE -> R.string.problem_app_failure
    }

/** The short reason a network failure gives. */
@StringRes
fun reasonText(reason: NetworkReason): Int =
    when (reason) {
        NetworkReason.TimedOut -> R.string.reason_timed_out
        NetworkReason.NotFound -> R.string.reason_not_found
        NetworkReason.ConnectionFailed -> R.string.reason_connection_failed
        NetworkReason.TooLarge -> R.string.reason_too_large
        NetworkReason.NotHttps -> R.string.reason_not_https
        NetworkReason.SecureConnectionFailed -> R.string.reason_secure_connection_failed
        NetworkReason.CutShort -> R.string.reason_cut_short
        is NetworkReason.ServerAnswered -> R.string.reason_server_answered
    }

/** Why Android didn't install an update, as words. */
@StringRes
fun installReasonText(reason: InstallReason): Int =
    when (reason) {
        InstallReason.REFUSED -> R.string.install_refused
        InstallReason.NO_SPACE -> R.string.install_no_space
        InstallReason.CONFLICT -> R.string.install_conflict
        InstallReason.INCOMPATIBLE -> R.string.install_incompatible
        InstallReason.INVALID -> R.string.install_invalid
        InstallReason.BLOCKED -> R.string.install_blocked
        InstallReason.NOT_CONFIRMED -> R.string.install_not_confirmed
        InstallReason.FAILED -> R.string.install_failed
    }

/** The reason as text ("the server answered 503"). */
@Composable
fun reasonSentence(reason: NetworkReason): String =
    if (reason is NetworkReason.ServerAnswered) {
        stringResource(R.string.reason_server_answered, reason.status)
    } else {
        stringResource(reasonText(reason))
    }

/** Why an update of [version] failed, as one sentence. */
@Composable
fun updateFailureSentence(
    version: String,
    failure: UpdateFailure,
): String =
    when (failure) {
        UpdateFailure.ChecksumMismatch -> stringResource(R.string.update_checksum_mismatch, version)
        UpdateFailure.NotSigned -> stringResource(R.string.update_not_signed, version)
        UpdateFailure.Cancelled -> stringResource(R.string.update_cancelled, version)
        is UpdateFailure.Network ->
            stringResource(
                R.string.update_download_failed,
                version,
                reasonSentence(failure.reason),
            )
        is UpdateFailure.BadAnswer, is UpdateFailure.AllSources -> stringResource(R.string.update_bad_answer)
        is UpdateFailure.Storage -> stringResource(R.string.update_storage_failed, version)
        is UpdateFailure.Install ->
            stringResource(
                R.string.update_install_failed,
                version,
                stringResource(installReasonText(failure.reason)),
            )
    }

/** Why a check failed, as one sentence: "Couldn't check for updates: GitHub: …; GitLab: …." */
@Composable
fun checkFailureSentence(failure: UpdateFailure): String {
    val reasons =
        if (failure is UpdateFailure.AllSources) {
            failure.reasons.map { "${it.source}: ${checkReason(it.failure)}" }.joinToString("; ")
        } else {
            checkReason(failure)
        }
    return stringResource(R.string.check_failed, reasons)
}

/** One source's reason, in a few words. */
@Composable
private fun checkReason(failure: UpdateFailure): String =
    if (failure is UpdateFailure.Network) reasonSentence(failure.reason) else stringResource(R.string.reason_bad_answer)
