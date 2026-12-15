/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:03.490922
+ Revised: 	2026/12/15 14:51:31.881904
*/

/*
 * The app's one-way flow into Cardmarket: the screens call these actions,
 * the controller saves or opens the login (LoginVault, behind the
 * fingerprint) and publishes a new AccessState that every screen redraws
 * from. It owns no Android type; the web view reports pages back through
 * pageShown/pageProblem (dispatched by app/BrowserBridge.kt). One flow runs
 * at a time: a new action cancels the one before.
 *
 * Locking forgets the opened login but never Cardmarket's own session:
 * keeping that is the app's purpose, so the web view's cookies stay until
 * the person chooses Forget.
 */
package com.breren.mkm.pocket.model.access

import com.breren.mkm.pocket.model.browse.CardmarketSite
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.vault.BrowserData
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.model.vault.FieldProblem
import com.breren.mkm.pocket.model.vault.LoginForm
import com.breren.mkm.pocket.model.vault.LoginVault
import com.breren.mkm.pocket.model.vault.VaultException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the app tells the controller about: where Cardmarket opens now, and what follows a saved sign-in. */
class AccessHooks(
    val home: () -> String = { CardmarketSite.HOME },
    val saved: () -> Unit = {},
)

/** Runs setup, unlocking, locking and forgetting; publishes [view]. [hooks] say where Cardmarket opens now. */
class AccessController(
    private val vault: LoginVault,
    private val browserData: BrowserData,
    private val scope: CoroutineScope,
    private val log: Logger,
    private val hooks: AccessHooks = AccessHooks(),
) {
    private val mutableView = MutableStateFlow<AccessState>(AccessState.Loading)
    private var job: Job? = null
    private var shownUrl: String? = null
    private var visits = 0

    // From Forget until a login opens again: pages that still finish meanwhile aren't remembered.
    private var forgetting = false

    // The kind of the form shown last, so a second Save tap during Saving keeps it (EDIT keeps its Cancel).
    private var setupKind = SetupKind.FIRST

    // The form being saved, while its save runs: an unexpected failure shows it again, not an older login.
    private var saving: CardmarketLogin? = null

    /** What the screen draws. */
    val view: StateFlow<AccessState> = mutableView.asStateFlow()

    /** The login while the app is unlocked; null when locked. Read by the web view to fill sign-in forms. */
    var login: CardmarketLogin? = null
        private set

    /** The page shown last, kept across a lock (and saved by the app across process death). */
    val lastPageUrl: String?
        get() = shownUrl

    /** With a login saved, asks to unlock and opens [returnUrl] (or [home]); else the form. */
    fun start(returnUrl: String? = null) =
        launchFlow {
            shownUrl = returnUrl
            if (vault.hasLogin()) unlockSaved() else show(AccessState.Setup(SetupKind.FIRST))
        }

    /** Asks to unlock again. */
    fun unlock() = launchFlow { unlockSaved() }

    /** Checks [draft] and, when it is complete, seals it in the vault (the person unlocks) and opens Cardmarket. */
    fun save(draft: CardmarketLogin) =
        launchFlow {
            val kind = setupKind
            val problems = LoginForm.problems(draft)
            if (problems.isNotEmpty()) {
                log.info("form_incomplete", "problems" to problems)
                return@launchFlow show(AccessState.Setup(kind, draft, problems))
            }
            val cleaned = LoginForm.cleaned(draft)
            saving = draft
            show(AccessState.Saving)
            val saved = attempt({ AccessState.Setup(kind, draft, problem = it) }) { vault.save(cleaned) }
            saving = null
            if (saved != null) {
                log.info("login_saved", "kind" to kind, "has_secret" to (cleaned.totp != null))
                // A sign-in saved (a corrected password, say; the person's own act) gets its press on the next form.
                hooks.saved()
                currentCoroutineContext().ensureActive()
                openWith(cleaned)
            }
        }

    /** Opens the form with the open login in it, to change it. */
    fun editLogin() {
        val open = login ?: return
        job?.cancel()
        show(AccessState.Setup(SetupKind.EDIT, open))
    }

    /** Leaves the form without saving, back to Cardmarket. */
    fun cancelEdit() {
        val open = login ?: return
        job?.cancel()
        openWith(open)
    }

    /**
     * Deletes the saved login and signs out of Cardmarket on this phone (its cookies, storage and cache). The login
     * is dropped at once, and the deleting runs to its end even if another action starts meanwhile.
     */
    fun forget() {
        login = null
        shownUrl = null
        forgetting = true
        launchFlow {
            // A vault that fails to delete something shows it on the empty form (the old page goes as after any
            // Forget): saving a sign-in there makes a new key, which deletes what is left first.
            val forgotten =
                withContext(NonCancellable) {
                    // Signed out of Cardmarket even when the vault fails.
                    try {
                        attempt(
                            { AccessState.Setup(SetupKind.FIRST, problem = Problem.FORGET_INCOMPLETE) },
                        ) { vault.forget() }
                    } finally {
                        browserData.clear()
                    }
                }
            if (forgotten == null) return@launchFlow
            log.info("login_forgotten")
            // Shown even when a newer action started meanwhile: the vault is empty now, the form is the truth.
            show(AccessState.Setup(SetupKind.FIRST))
        }
    }

    /** Opens Cardmarket's home again (the card game changed): the page shown before is forgotten. */
    fun goHome() {
        shownUrl = null
        val current = mutableView.value
        if (current is AccessState.Open) show(AccessState.Open(hooks.home(), ++visits))
    }

    /** The web view shows [url]. */
    fun pageShown(url: String) {
        // Pages still loading while Forget signs out aren't the page to come back to (a lock keeps recording).
        if (!forgetting) shownUrl = url
    }

    /** The page couldn't load: shows [problem] over Cardmarket, with Retry. */
    fun pageProblem(problem: Problem) {
        val current = mutableView.value
        if (current is AccessState.Open) show(current.copy(problem = problem))
    }

    /** Reloads the page that is open (after a page problem). */
    fun reload() {
        val current = mutableView.value
        if (current is AccessState.Open) show(AccessState.Open(shownUrl ?: current.url, ++visits))
    }

    /** Locks now: forgets the opened login (Cardmarket's session stays) and waits for an unlock. */
    fun lock() {
        job?.cancel()
        login = null
        log.info("locked")
        show(if (vault.hasLogin()) AccessState.Locked() else AccessState.Setup(SetupKind.FIRST))
    }

    /** Back after the lock timeout: forgets the opened login and asks to unlock again, returning to the same page. */
    fun relock() {
        // Only an open login needs locking: a locked or first-run screen holds nothing to hide, and a save under way
        // (the person just confirmed it's them) must not be cancelled for it; it ends in Cardmarket, unlocked.
        if (login == null || mutableView.value == AccessState.Saving) return
        login = null
        launchFlow {
            log.info("locked_after_timeout")
            unlockSaved()
        }
    }

    private suspend fun unlockSaved() {
        show(AccessState.Unlocking)
        val opened = attempt(::lockedOrReenter) { vault.open() } ?: return
        currentCoroutineContext().ensureActive()
        log.info("unlocked")
        // 0.1.0 took an e-mail as the username; Cardmarket signs in with the username only: ask for it first
        // (Cancel still opens Cardmarket).
        if (usernameIsEmail(opened)) {
            login = opened
            log.info("username_is_email")
            return show(AccessState.Setup(SetupKind.EDIT, opened, listOf(FieldProblem.USERNAME_IS_EMAIL)))
        }
        openWith(opened)
    }

    private fun openWith(opened: CardmarketLogin) {
        login = opened
        forgetting = false
        show(AccessState.Open(shownUrl ?: hooks.home(), ++visits))
    }

    private fun lockedOrReenter(problem: Problem): AccessState =
        if (problem.remedy == Remedy.ENTER_AGAIN) {
            AccessState.Setup(SetupKind.REENTER, problem = problem)
        } else {
            AccessState.Locked(problem)
        }

    /** Runs [action]; on a vault failure logs it, shows what [failed] makes of its problem and returns null. */
    private suspend fun <T> attempt(
        failed: (Problem) -> AccessState,
        action: suspend () -> T,
    ): T? {
        val failure =
            try {
                return action()
            } catch (error: VaultException) {
                error
            }
        val problem = Problems.of(failure.problem)
        if (problem ==
            Problem.APP_FAILURE
        ) {
            log.error("vault_failed", failure)
        } else {
            log.warn("vault_refused", "problem" to problem)
        }
        show(failed(problem))
        return null
    }

    private fun show(state: AccessState) {
        if (state is AccessState.Setup) setupKind = state.kind
        mutableView.value = state
    }

    /**
     * Runs [block] as the one current flow, cancelling the one before. Anything no step expected is logged and
     * shows APP_FAILURE instead of closing the app.
     */
    private fun launchFlow(block: suspend () -> Unit) {
        job?.cancel()
        saving = null
        job = scope.launch { runCatching { block() }.onFailure(::flowFailed) }
    }

    private fun usernameIsEmail(opened: CardmarketLogin): Boolean =
        FieldProblem.USERNAME_IS_EMAIL in LoginForm.problems(opened)

    private fun flowFailed(error: Throwable) {
        if (error is CancellationException) throw error
        log.error("flow_failed_unexpectedly", error)
        val draft = saving
        saving = null
        show(
            when {
                // A save that failed keeps what was typed in the form it came from.
                draft != null -> AccessState.Setup(setupKind, draft, problem = Problem.APP_FAILURE)
                login?.let(::usernameIsEmail) == true ->
                    AccessState.Setup(
                        SetupKind.EDIT,
                        login,
                        listOf(FieldProblem.USERNAME_IS_EMAIL),
                        Problem.APP_FAILURE,
                    )
                login != null -> AccessState.Open(shownUrl ?: hooks.home(), ++visits, Problem.APP_FAILURE)
                vault.hasLogin() -> AccessState.Locked(Problem.APP_FAILURE)
                else -> AccessState.Setup(SetupKind.FIRST, problem = Problem.APP_FAILURE)
            },
        )
    }
}
