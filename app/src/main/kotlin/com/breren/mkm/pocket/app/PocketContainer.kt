/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/10 13:59:00.089611
+ Revised: 	2026/12/19 23:56:53.119318
*/

/*
 * The composition root: the only place that knows every concrete type. It
 * builds the model's controllers with :platform's implementations, once per
 * process (PocketApplication holds it). Instrumented tests replace the parts
 * that need a person or the internet (the vault's fingerprint prompt, the
 * updater's forges, keys and installer) through ContainerConfig.
 */
package com.breren.mkm.pocket.app

import android.content.Context
import android.webkit.CookieManager
import com.breren.mkm.pocket.model.about.AboutInfo
import com.breren.mkm.pocket.model.access.AccessController
import com.breren.mkm.pocket.model.access.AccessHooks
import com.breren.mkm.pocket.model.access.AccessState
import com.breren.mkm.pocket.model.browse.BrowserSettingsController
import com.breren.mkm.pocket.model.browse.CardmarketPages
import com.breren.mkm.pocket.model.browse.CardmarketSite
import com.breren.mkm.pocket.model.browse.FillValues
import com.breren.mkm.pocket.model.browse.LoginFill
import com.breren.mkm.pocket.model.browse.PressRules
import com.breren.mkm.pocket.model.browse.SignInPresses
import com.breren.mkm.pocket.model.lock.LockPolicy
import com.breren.mkm.pocket.model.logging.LogLevel
import com.breren.mkm.pocket.model.logging.Logger
import com.breren.mkm.pocket.model.network.TransportPolicy
import com.breren.mkm.pocket.model.update.AppInstaller
import com.breren.mkm.pocket.model.update.BuildKind
import com.breren.mkm.pocket.model.update.Forge
import com.breren.mkm.pocket.model.update.Forges
import com.breren.mkm.pocket.model.update.RunningCopy
import com.breren.mkm.pocket.model.update.UpdateController
import com.breren.mkm.pocket.model.update.UpdateFolder
import com.breren.mkm.pocket.model.update.UpdateSchedule
import com.breren.mkm.pocket.model.update.Updater
import com.breren.mkm.pocket.model.update.VerifiedDownload
import com.breren.mkm.pocket.model.update.Version
import com.breren.mkm.pocket.model.update.signature.ReleaseKey
import com.breren.mkm.pocket.model.update.signature.ReleaseKeys
import com.breren.mkm.pocket.model.vault.LoginVault
import com.breren.mkm.pocket.platform.browse.CardmarketWebViewFactory
import com.breren.mkm.pocket.platform.browse.DownloadAddress
import com.breren.mkm.pocket.platform.browse.WebDownloads
import com.breren.mkm.pocket.platform.browse.WebViewBrowserData
import com.breren.mkm.pocket.platform.device.MonotonicClock
import com.breren.mkm.pocket.platform.device.PreferencesBrowserSettingsStore
import com.breren.mkm.pocket.platform.device.PreferencesPressedStepStore
import com.breren.mkm.pocket.platform.device.PreferencesUpdateSettingsStore
import com.breren.mkm.pocket.platform.device.WallClock
import com.breren.mkm.pocket.platform.install.PackageInstallerAppInstaller
import com.breren.mkm.pocket.platform.keys.ActivityHolder
import com.breren.mkm.pocket.platform.keys.BiometricUnlock
import com.breren.mkm.pocket.platform.keys.VaultKey
import com.breren.mkm.pocket.platform.logging.AndroidLogSink
import com.breren.mkm.pocket.platform.network.ForgeUpdateSource
import com.breren.mkm.pocket.platform.network.HttpClients
import com.breren.mkm.pocket.platform.network.NetworkStatus
import com.breren.mkm.pocket.platform.network.UpdateHttp
import com.breren.mkm.pocket.platform.storage.KeystoreLoginVault
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** What a test may replace; release builds use the defaults. [site] lets tests open pages that aren't Cardmarket. */
class ContainerConfig(
    val vault: ((Context, ActivityHolder, Logger) -> LoginVault)? = null,
    val site: String = CardmarketSite.HOME,
    val releaseTarget: String = BuildConfig.RELEASE_TARGET,
    val releaseKeys: List<ReleaseKey> = ReleaseKeys.BUILT_IN,
    val forges: List<Forge> = Forges.DEFAULT,
    val installer: ((Context, ActivityHolder, Logger) -> AppInstaller)? = null,
)

/** Every long-lived object of the app, wired once. */
class PocketContainer(
    context: Context,
    config: ContainerConfig,
) {
    private val app = context.applicationContext

    // the handler logs a failure no flow caught (they catch their own) instead of letting it close the app
    private val scope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.Main.immediate +
                CoroutineExceptionHandler { _, error -> log.error("coroutine_failed", error) },
        )
    private val transport = if (BuildConfig.DEBUG) TransportPolicy.HTTP_ALLOWED else TransportPolicy.HTTPS_ONLY
    private val userAgent = "mkm-pocket/${BuildConfig.VERSION_NAME}"
    val loginFill = LoginFill(WallClock)

    val log: Logger = Logger.root(AndroidLogSink(if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.INFO))
    val activities = ActivityHolder()
    val network: NetworkStatus = NetworkStatus.of(app)
    val lockPolicy = LockPolicy(MonotonicClock)

    private val vault: LoginVault =
        config.vault?.invoke(app, activities, log.child("vault"))
            ?: KeystoreLoginVault(
                File(app.noBackupFilesDir, VAULT_FILE),
                VaultKey(app.packageManager, log.child("vault")),
                BiometricUnlock(activities, log.child("vault")),
                log.child("vault"),
            )

    /** The card game and desktop site: preferences, not the vault, so Forget leaves them. */
    val browserSettings =
        BrowserSettingsController(
            PreferencesBrowserSettingsStore(app.getSharedPreferences("browser", Context.MODE_PRIVATE)),
            log.child("settings"),
        )
    val pages = CardmarketPages(config.site)

    /** Whether the app presses Log in after the fill (at most 4 times a day) and its code step (within 5 minutes). */
    val signInPresses =
        SignInPresses(
            PreferencesPressedStepStore(
                app.getSharedPreferences("browser", Context.MODE_PRIVATE),
                log.child("sign_in"),
            ),
            PressRules({ browserSettings.settings.value.pressLogIn }, WallClock),
            log.child("sign_in"),
        )

    /** Cookies, storage and cache of the web views: Forget clears them. */
    val browserData = WebViewBrowserData(app, log.child("browser"))

    val access =
        AccessController(
            vault,
            browserData,
            scope,
            log.child("access"),
            AccessHooks(
                home = { pages.home(browserSettings.settings.value.game) },
                saved = signInPresses::allowAgain,
            ),
        )

    private val copy =
        RunningCopy(
            build = BuildKind.of(config.releaseTarget, log.child("update")),
            version =
                Version.parse(BuildConfig.VERSION_NAME)
                    ?: error("the build's version isn't semver: ${BuildConfig.VERSION_NAME}"),
            keys = config.releaseKeys,
        )
    private val updateFolder = File(app.cacheDir, "updates")

    val update: UpdateController = buildUpdate(config)
    val updateSchedule = UpdateSchedule(update, scope)

    private val downloads =
        WebDownloads(
            app,
            transport,
            DownloadAddress(
                HttpClients.downloadProbes(transport),
                { url -> CookieManager.getInstance().getCookie(url) },
                { url -> CardmarketSite.isCardmarket(url.toString()) },
            ),
            scope,
            log.child("downloads"),
        )
    val browsers = CardmarketWebViewFactory(downloads, log.child("browser"))

    val about = AboutInfo(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toLong(), copy.build)

    /** The values to fill into a sign-in form now; null while locked. */
    // Only while Cardmarket is shown: the form asking for the username (after an unlock) has the login opened too.
    fun fillValues(): FillValues? =
        access.login?.takeIf { access.view.value is AccessState.Open }?.let(loginFill::values)

    private fun buildUpdate(config: ContainerConfig): UpdateController {
        val updateLog = log.child("update")
        val http =
            UpdateHttp(HttpClients.updateChecks(userAgent, transport), HttpClients.downloads(userAgent, transport))
        val source = ForgeUpdateSource(http, updateLog)
        val installer =
            config.installer?.invoke(app, activities, updateLog)
                ?: PackageInstallerAppInstaller(app, activities, updateLog)
        val download = VerifiedDownload(updateFolder, MonotonicClock, updateLog)
        val updater = Updater(copy, config.forges, source, download, installer, updateLog)
        val store = PreferencesUpdateSettingsStore(app.getSharedPreferences("updates", Context.MODE_PRIVATE))
        UpdateFolder.sweep(updateFolder, WallClock, updateLog)
        return UpdateController(updater, copy, store, scope, WallClock, updateLog)
    }

    private companion object {
        const val VAULT_FILE = "vault.bin"
    }
}
