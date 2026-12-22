<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.693855
+ Revised: 	2026/12/22 12:37:31.097629
-->

# Development guide

[README](../README.md) · [User guide](user-guide.md) · **Development guide** · [Design decisions](design-decisions.md)

How to build, test and release mkm pocket. New here? Read
[Repository layout](#repository-layout), then run [the checks](#checks-and-tests).

[Clone](#clone) · [Layout](#repository-layout) · [Build](#build) · [Checks and tests](#checks-and-tests) · [Screenshots](#screenshots) · [Release keys](#release-keys) · [Releases](#releases)

## Clone

| Forge | HTTPS | SSH |
|---|---|---|
| GitHub | `https://github.com/Ran-n/mkm-pocket.git` | `git@github.com:Ran-n/mkm-pocket.git` |
| GitLab | `https://gitlab.com/Ran-n/mkm-pocket.git` | `git@gitlab.com:Ran-n/mkm-pocket.git` |
| Codeberg | `https://codeberg.org/Ran-n/mkm-pocket.git` | `git@codeberg.org:Ran-n/mkm-pocket.git` |

You need JDK 21 and the Android SDK (platform 36, build-tools 36); put the
SDK folder in `local.properties` as `sdk.dir=...` (forward slashes on
Windows).

## Repository layout

| Path | What it is |
|---|---|
| `model/` | Pure Kotlin: domain, rules, ports; JUnit 5 tests |
| `platform/` | Android implementations: Keystore key and fingerprint prompt, encrypted login file, Cardmarket web view and sign-in fill, update network, installer |
| `ui/` | Compose screens, strings (`values/`, `values-es/`), Breren logo drawables |
| `app/` | Activity, composition root, manifest; instrumented tests in `src/androidTest` |
| `tools/sign/` | `mkm-pocket-sign`, the release signing tool |
| `build-logic/` | Gradle convention plugins (Kotlin, Android, Compose, quality checks) |
| `config/` | detekt and Android lint settings |
| `gradle/libs.versions.toml` | Every dependency and tool version |
| `packaging/android/sign-release.sh` | Signs a release on the dev PC |
| `packaging/ci/ci.sh` | The checks every push runs (the check workflow and the dev PC) |
| `packaging/ci/release-build.sh` | The release workflow's build step |
| `assets/breren-logo.svg` | Breren's original logo (README footer; About draws it from `ui` drawables) |
| `assets/mkm-pocket-icon.svg` | The app icon for the README |

## Build

```sh
./gradlew installDebug        # debug build on a connected phone or emulator
./gradlew assembleRelease     # unsigned release APK in app/build/outputs/apk/release/
```

The web view opens every `https` page inside, so a payment page and its
return to Cardmarket stay in the app (`model/.../browse/LinkPolicy.kt`);
mail and phone links go to the phone's apps, anything else opens nowhere. The
sign-in fill (`platform/.../browse/LoginFiller.kt`) runs only on
`https` pages of `cardmarket.com` and its subdomains, checks the page's address again inside the script, and never
submits the form.

Never open Cardmarket from the dev PC while working on the app (no scripted
requests, no test against the real site): every test uses fake pages.

Release builds are shrunk by R8 in full mode. A debug build never shows a
class R8 stripped, so before every release install the release APK on an
emulator or phone, signed with the debug key
(`apksigner sign --ks ~/.android/debug.keystore --ks-pass pass:android`),
set up a login and check that the browser opens.

## Checks and tests

```sh
bash packaging/ci/ci.sh                # the checks every push runs: run it before pushing (same script as GitHub's check workflow)
./gradlew build                        # the same as ci.sh, by hand: ktlint, detekt, size checks, lint, unit tests, release build
./gradlew --stop                       # stops the Gradle daemon that ci.sh leaves warm on the dev PC
./gradlew ktlintFormat                 # fix formatting
ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest    # instrumented tests, on that emulator
```

**The instrumented tests uninstall the app at the end, from every device
Gradle sees**, with the saved sign-in in it, even from a phone whose install
was refused. So they refuse to start unless `ANDROID_SERIAL` names only
emulators (`app/build.gradle.kts`); a phone may then stay plugged in.

The instrumented tests need an emulator with a screen lock for the Keystore
check: `adb shell locksettings set-pin 1111`. Unlock it and keep it awake
before a run: a locked or sleeping emulator fails nearly every test with "No
compose hierarchies found" or "timed out waiting for Cardmarket open"
(`adb shell svc power stayon true`, `adb shell input keyevent KEYCODE_WAKEUP`,
`adb shell input keyevent 82`, `adb shell input text 1111`, `adb shell input keyevent 66`). The on-screen
keyboard must stay hidden while the emulator's hardware keyboard is on, or it covers the form's messages
and the setup tests fail with "is not displayed": `adb shell settings put secure show_ime_with_hard_keyboard 0`. Each test runs in a fresh
process with no saved login and no settings (Test Orchestrator); `AppHarness`
chooses One Piece before each, except in the picker's own tests.
`TestPocketApplication` keeps the login in memory and sets the site to
`https://cardmarket.invalid/` (a name that never resolves, RFC 6761), so no
test reaches Cardmarket. `FakeCardmarket` loads fake sign-in pages into the
web view with `loadDataWithBaseURL` under a `cardmarket.com` address, with no
network.

| Group | Where | What |
|---|---|---|
| Unit (model) | `model/src/test` | Base32 (look-alike letters refused), authenticator keys (settings no authenticator uses refused) and `otpauth://` addresses, codes against RFC 6238's vectors, login form checks (username without `@`, optional e-mail), saved-login format (a 0.1.0 record without e-mail still opens), card games and Cardmarket's page addresses, footer pages never learned as games (`CardGameTest`), the chooser sent on once per load (`GameRedirectTest`), browser settings, pressing Log in on by default (`BrowserSettingsTest`), pressing Log in by itself at most 4 times a day, half an hour apart, and the code step once within 5 minutes of it, recorded before the click and given back when not pressed (only the open claim), kept across restarts, a clock set back starting the wait over (`SignInPressesTest`), the saved-sign-in hook only after a real save (`AccessSetupTest`), links, the access states (setup, unlock, lock, forget, problems) and actions arriving while the unlock prompt is up (`AccessRaceTest`), lock timing, versions, signatures, checksums, updates (an unbuilt pre-release never hiding a wanted release, a clock set back after a failed check, a download that fails to close, a Cancel during a stalled download) |
| Unit (platform) | `platform/src/test` | An install ended by allowing installs started again, a real no not (`InstallPermissionTest`), Browser settings and the step pressed in preferences (`PreferencesBrowserSettingsStoreTest`, `PreferencesPressedStepStoreTest`), Update source against a MockWebServer (statuses, forge redirects followed, size caps, HTTPS only, a cancel stopping the request at once, an abort ending a stalled download's read), download redirects followed on every host with the cookie only on trusted hops (`DownloadAddressTest`), keystore failures mapped to the vault's own (`VaultFailuresTest`), failure sorting, web view errors, download rules, install statuses, upload accept types, fingerprint prompt errors, file replacement, saved update and browser settings |
| Unit (tools) | `tools/sign/src/test` | Signing tool (`verify` checking the `.b3` too, a new key owner-only), README keys |
| Unit (ui) | `ui/src/test` | English/Spanish parity, contrast, Breren logo |
| Unit (app) | `app/src/test` `PublicSourceTest` | No server name, address, token or local account name in the repository or the release APK |
| Unit (app) | `app/src/test` `OverlayBackTest`, `BackHistoryTest` | Back from the license and the picker to Settings, from Settings to Cardmarket; Back in the page history passing over Cardmarket's game chooser |
| Unit (app) | `app/src/test` `LauncherIconTest` | The manifest uses the adaptive icon, whose background, foreground and themed layers are the app's own drawables (never the template's green robot) |
| Unit (app) | `app/src/test` `ScriptModeTest` | Every shell script and `gradlew` is executable in git (the release workflows run them) |
| Unit (app) | `app/src/test` `WorkflowPinTest` | Every GitHub workflow names its actions by a full commit, with the version in a comment, and GitLab's image has a digest |
| Unit (app) | `app/src/test` `ReleaseNotesTest` | The release scripts' awk program finds the notes of the version in `gradle.properties` in CHANGELOG.md (needs `awk` on the PATH) |
| Unit (app) | `app/src/test` `SignScriptSdkTest` | `sign-release.sh` reads the SDK path from `local.properties` in every form Android Studio writes (needs `bash` on the PATH) |
| Instrumented flows | `app/src/androidTest` `BrowserFlowTest`, `FillTest`, `PressLogInTest`, `SearchFocusTest`, `CodeStepTest`, `GameAndSiteTest` (with `FirstGameTest`), `NetworkProblemTest`, `UpdateTest` | Setup (e-mail as username refused, e-mail kept apart), unlock, lock, forget, the username form after an unlock, Back, renderer crash, the sign-in fill on fake pages (with pressing off never submits; other sites, change-password and sign-up forms and forms posting elsewhere stay empty; a code field known by its label or a camelCase name filled by itself; a form whose Log in button sends elsewhere stays empty; a password field outside any form taking only a field outside any form; fields bound to the form with `form="…"` filled), pressing Log in (once; the same form back not pressed; pressed again on the menu's Fill in my sign-in; the code step right after it, never a code page on its own; a robot check waited for, also one still loading; the switch turned off during the wait gives the claimed press back; a hidden trap field never gets the username; never two buttons, a hidden button, loose fields or someone else's username; nothing with the switch off), the search box focused by a touch only, never by the page or the web view, a "stay signed in" box known by its label ticked, Enter code only on a code step (into a likely field, into the focused one; never for a quantity box), the game picker first and the home following the game, Settings changing it, Back from the picker and Settings, a lock closing Settings, Cardmarket's chooser replaced, a game learned from it, Desktop site laying Cardmarket out 1280 pixels wide with the user agent untouched, another site keeping its phone layout, both switches kept, Forget keeping both, no-network and site-down cards, updates from fake forges (the banner also over the first picker and Settings) |
| Security | `SecurityTest` | FLAG_SECURE on the setup form, exported components, backups, cleartext, logcat, Keystore key |
| Vault | `KeystoreVaultTest` | the real vault on the phone's keystore: Forget (file, leftovers and key gone, an undeletable leftover reported) and Save up to its prompt (leftovers swept, a new key takes the old file, a stuck leftover never stops it) |
| Screenshots | `ScreenshotTest` | Screens light and dark, English and Spanish (setup, setup with problems, enter again, after a Forget that couldn't delete everything, locked, unlock cancelled, browser bar with and without Enter code, the game picker first and from Settings, Settings with About from its top and scrolled to its end); the bar's are captured alone, so a change in it can't hide under the whole screen's tolerance |

## Screenshots

Baselines live in `app/src/androidTest/assets/screenshots/`, made on the
`generic_phone_api34` emulator (1080x2400, 420 dpi, API 34 Google APIs).
Each run writes its captures to
`app/build/outputs/connected_android_test_additional_output/`. After a
visible change: run the tests, look at every new capture, then copy the
reviewed ones over the baselines.

## Release keys

All in `~/.release-keys` on the dev PC, backed up in the owner's KeePass:

| File | What |
|---|---|
| `mkm-pocket-release-signing.key.gpg` | minisign signing key (key id `3d8f30d673d498ba`), GPG-encrypted |
| `mkm-pocket-android-release.p12` | Android signing keystore, alias `mkm-pocket` |
| `mkm-pocket-android-release.pass.gpg` | its password (store and key), GPG-encrypted |

The backup minisign key (key id `9e7b75b4bc3e580b`) is only in KeePass. The
public keys are built into the app (`model/.../ReleaseKeys.kt`) and printed
in the README; `SignToolTest` keeps the two equal. The Android
certificate's SHA-256 is in the README too. Never delete the `.gpg` files.

## Checks on every push

`.github/workflows/check.yml` runs `packaging/ci/ci.sh` on GitHub for every push
to a branch and every pull request: ktlint, detekt, source sizes, Android
lint, every JVM test and the release build. Run `bash packaging/ci/ci.sh` on the
dev PC before pushing: it is the same script, and faster there with warm caches. The instrumented tests stay on
the dev PC. GitLab builds tags only for now (TODO 4), and a tag's GitLab
pipeline fails with `ci_quota_exceeded` when the month's free minutes are
used up; releases don't depend on it.

Workflows name every action by its full commit, never by a tag its owner can
move, and `.gitlab-ci.yml` its image by digest (`WorkflowPinTest` checks both). To update one, take its latest release and that release's commit:

```sh
tag=$(gh api repos/actions/checkout/releases/latest --jq .tag_name)
gh api "repos/actions/checkout/commits/$tag" --jq .sha
```

Write it as `uses: actions/checkout@<commit> # <tag>`, the same in every
workflow, after reading the release notes of any new major version.

## Releases

1. Bump `mkmPocketVersion` in `gradle.properties` and promote the
   changelog's `[Unreleased]` section; commit; tag `vX.Y.Z`; push the tag.
2. The release workflow builds and tests, attests the unsigned APK and opens
   a draft release (GitHub). Download its unsigned APK outside the checkout
   (the script wants a clean tree) and check it:
   `gh attestation verify <apk> --repo Ran-n/mkm-pocket`.
3. From the tag's clean checkout:
   `packaging/android/sign-release.sh <unsigned-apk>` (without an argument it
   builds the APK itself). It writes the signed
   `dist/mkm-pocket-<version>-android-universal-portable.apk` with its `.b3`
   and `.minisig`.
4. Delete the draft's `-unsigned` APK and its `.b3` (no unsigned build is
   ever published), attach the three signed files to the GitHub draft and
   to new GitLab and Codeberg releases, then publish. Phones find the
   release on GitHub and GitLab.
