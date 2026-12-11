/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:58:59.903270
+ Revised: 	2026/12/11 12:34:23.690359
*/

/*
 * The one screen. Keeps the window out of the recent-apps preview on
 * Android 13 and up (older ones have no switch for that short of blocking
 * screenshots everywhere), and out of screenshots and the preview on every
 * version while the login form shows the secrets. Hands itself to
 * the vault's unlock prompt and the installer, asks for files to upload, and
 * draws :ui's PocketScreen from the model's views. Back leaves the license
 * and the picker for Settings, Settings for Cardmarket, goes to the previous
 * page, then asks before closing (at once on the first game picker). The page shown last is saved, so after
 * process death the app returns to it once unlocked.
 */
package com.breren.mkm.pocket.app

import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.browse.GameChoice
import com.breren.mkm.pocket.platform.browse.BrowserHost
import com.breren.mkm.pocket.platform.browse.FileCount
import com.breren.mkm.pocket.platform.browse.FileRequest
import com.breren.mkm.pocket.ui.settings.SettingsView
import com.breren.mkm.pocket.ui.shared.PocketTheme
import com.breren.mkm.pocket.ui.workspace.BarView
import com.breren.mkm.pocket.ui.workspace.Overlay
import com.breren.mkm.pocket.ui.workspace.PocketScreen
import com.breren.mkm.pocket.ui.workspace.PocketScreenState
import com.breren.mkm.pocket.ui.workspace.Question
import com.breren.mkm.pocket.ui.workspace.ShellView
import java.io.IOException

/** The app's activity. */
class MainActivity : FragmentActivity() {
    private val container: PocketContainer
        get() = (application as PocketApplication).container

    internal val overlay = mutableStateOf(Overlay.NONE)
    internal val question = mutableStateOf(Question.NONE)
    internal lateinit var webViews: WebViewHolder
    internal lateinit var bridge: BrowserBridge
    private var pendingFiles: ((Array<Uri>?) -> Unit)? = null
    private val licenseText: String by lazy(::readLicense)

    private val pickFiles =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            deliverFiles(uris.toTypedArray().takeIf { it.isNotEmpty() })
        }
    private val pickFile =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            deliverFiles(uri?.let { arrayOf(it) })
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
        enableEdgeToEdge()
        container.activities.current = this
        onBackPressedDispatcher.addCallback(this, BackPress())
        if (container.access.view.value == AccessState.Loading) {
            container.access.start(savedInstanceState?.getString(SAVED_PAGE))
        }
        val actions = AppActions(this, container)
        bridge = BrowserBridge(this, container) { webViews.renew() }
        val host = BrowserHost(bridge, ::chooseFiles, container::fillValues, container.network)
        webViews = WebViewHolder(this, container.browsers, host)
        setContent { PocketTheme { Screen(actions) } }
    }

    override fun onResume() {
        super.onResume()
        container.activities.front.resumed(this)
    }

    override fun onPause() {
        container.activities.front.paused(this)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        container.access.lastPageUrl?.let { outState.putString(SAVED_PAGE, it) }
    }

    override fun onDestroy() {
        if (container.activities.current === this) container.activities.current = null
        webViews.destroy()
        // Any way the window is closed for good (Close, the recents list) counts: the next open asks to unlock.
        if (isFinishing) {
            container.lockPolicy.closed()
            container.updateSchedule.stop()
            container.update.quit()
        }
        super.onDestroy()
    }

    @Composable
    private fun Screen(actions: AppActions) {
        val access by container.access.view.collectAsStateWithLifecycle()
        val update by container.update.view.collectAsStateWithLifecycle()
        val settings by container.browserSettings.settings.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { container.updateSchedule.start() }
        // The login form shows the password and key on request: no screenshot or screen recording sees it.
        val showsSecrets = access is AccessState.Setup
        LaunchedEffect(showsSecrets) {
            if (showsSecrets) window.addFlags(SECURE) else window.clearFlags(SECURE)
        }
        val shell = ShellView(overlay.value, licenseText, question.value)
        val bar = BarView(container.access.login?.totp != null, bridge.codeAsked, settings.view)
        val state = PocketScreenState(access, update, shell, SettingsView(settings, container.about, update), bar)
        PocketScreen(state, actions) { modifier ->
            (access as? AccessState.Open)?.let {
                BrowserView(modifier, PageView(it, settings.view), webViews) { bridge.progress }
            }
        }
    }

    // A field without `multiple` gets a picker for one file, so the page never receives more than it asked for.
    private fun chooseFiles(
        request: FileRequest,
        onChosen: (Array<Uri>?) -> Unit,
    ) {
        pendingFiles?.invoke(null)
        pendingFiles = onChosen
        val types = request.mimeTypes.toTypedArray()
        when (request.count) {
            FileCount.ONE -> pickFile.launch(types)
            FileCount.MANY -> pickFiles.launch(types)
        }
    }

    private fun deliverFiles(files: Array<Uri>?) {
        pendingFiles?.invoke(files)
        pendingFiles = null
    }

    private fun readLicense(): String =
        try {
            assets.open(LICENSE_ASSET).bufferedReader().use { it.readText() }
        } catch (error: IOException) {
            container.log.error("license_unreadable", error)
            ""
        }

    /** Back: leaves Settings' pages, leaves the form when editing, goes to the previous page, then asks to close. */
    private inner class BackPress : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            val webView = webViews.current?.view
            val access = container.access.view.value
            when {
                container.browserSettings.settings.value.game == GameChoice.Unset -> question.value = Question.CLOSE
                overlay.value != Overlay.NONE -> overlay.value = overlay.value.back()
                access is AccessState.Setup && container.access.login != null -> container.access.cancelEdit()
                access is AccessState.Open && webView != null && webView.canGoBack() -> webView.goBack()
                else -> question.value = Question.CLOSE
            }
        }
    }

    private companion object {
        const val SAVED_PAGE = "page"
        const val LICENSE_ASSET = "LICENSE"
        const val SECURE = WindowManager.LayoutParams.FLAG_SECURE
    }
}
