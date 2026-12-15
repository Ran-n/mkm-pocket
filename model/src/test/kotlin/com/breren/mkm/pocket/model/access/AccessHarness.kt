/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:06.246957
+ Revised: 	2026/12/15 14:51:31.945447
*/

/*
 * One AccessController wired to an in-memory vault and browser data, for
 * the access tests. The vault answers the way the phone's would: a queued
 * problem stands for what the unlock prompt or the key store said, and a
 * gate holds every vault call until the test opens it (the prompt is up).
 */
package com.breren.mkm.pocket.model.access

import com.breren.mkm.pocket.model.RecordingSink
import com.breren.mkm.pocket.model.vault.BrowserData
import com.breren.mkm.pocket.model.vault.CardmarketLogin
import com.breren.mkm.pocket.model.vault.LoginVault
import com.breren.mkm.pocket.model.vault.VaultException
import com.breren.mkm.pocket.model.vault.VaultProblem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle

/**
 * A vault in memory; [nextProblem] makes the next save or open fail with it, [saveCrash] the next save throw
 * something no step expects; [gate] holds every call.
 */
class MemoryVault : LoginVault {
    var saved: CardmarketLogin? = null
    var nextProblem: VaultProblem? = null
    var gate: CompletableDeferred<Unit>? = null
    var forgetProblem: VaultProblem? = null
    var saveCrash: RuntimeException? = null
    var forgets = 0
    var opens = 0

    override fun hasLogin(): Boolean = saved != null

    override suspend fun save(login: CardmarketLogin) {
        gate?.await()
        failIfAsked()
        saveCrash?.let {
            saveCrash = null
            throw it
        }
        saved = login
    }

    override suspend fun open(): CardmarketLogin {
        opens++
        gate?.await()
        failIfAsked()
        return saved ?: throw VaultException(VaultProblem.KEY_INVALIDATED)
    }

    override suspend fun forget() {
        gate?.await()
        forgets++
        saved = null
        forgetProblem?.let { throw VaultException(it) }
    }

    private fun failIfAsked() {
        nextProblem?.let {
            nextProblem = null
            throw VaultException(it)
        }
    }
}

/** Counts clears. */
class CountingBrowserData : BrowserData {
    var clears = 0

    override suspend fun clear() {
        clears++
    }
}

@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle: the test library's own way to run queued flows
class AccessHarness {
    val scope = TestScope()
    val sink = RecordingSink()
    val vault = MemoryVault()
    val browserData = CountingBrowserData()
    var saves = 0
    val controller = AccessController(vault, browserData, scope, sink.logger(), AccessHooks(saved = { saves++ }))

    /** The state once every launched flow has run. */
    fun state(): AccessState {
        scope.advanceUntilIdle()
        return controller.view.value
    }

    /** The state after running what is ready, without waiting for a held vault call. */
    fun now(): AccessState {
        scope.testScheduler.runCurrent()
        return controller.view.value
    }

    /** A phone with [login] saved, started and unlocked. */
    fun open(login: CardmarketLogin): AccessState {
        vault.saved = login
        controller.start()
        return state()
    }
}
