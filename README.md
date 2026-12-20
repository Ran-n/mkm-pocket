<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.356462
+ Revised: 	2026/12/20 01:10:24.936263
-->

<div align="center">

<img src="assets/mkm-pocket-icon.svg" alt="mkm pocket icon: a paper tag reading CM tucked into a stitched denim pocket, on teal" width="144">

# mkm pocket

### Cardmarket on your phone, signed in, behind your fingerprint

Cardmarket signs you out every few weeks and asks for your password and an
authenticator code again. mkm pocket keeps both on your phone, locked with
your fingerprint, and signs you in for you.

[![Download mkm pocket](assets/badges/download.svg)](https://github.com/Ran-n/mkm-pocket/releases/latest)

[![GitHub-releases](assets/badges/github-releases.svg)](https://github.com/Ran-n/mkm-pocket/releases)
[![GitLab-releases](assets/badges/gitlab-releases.svg)](https://gitlab.com/Ran-n/mkm-pocket/-/releases)
[![Codeberg-releases](assets/badges/codeberg-releases.svg)](https://codeberg.org/Ran-n/mkm-pocket/releases)

[![Android 9+](assets/badges/android-9.svg)](#download-and-install)
[![Status: pre-release](assets/badges/status.svg)](CHANGELOG.md)
[![Languages: English, Spanish](assets/badges/languages.svg)](#questions)
[![License: PBL v2.0](assets/badges/license.svg)](LICENSE)

[Why](#why-mkm-pocket) · [A day with it](#a-day-with-mkm-pocket) · [Download](#download-and-install) · [Getting started](#getting-started) · [Privacy](#privacy-and-your-data) · [Questions](#questions) · [Source](#run-from-source)

</div>

> [!NOTE]
> Pre-release: every test group passes on the emulator, and on a real phone
> the app signs in to Cardmarket by itself and shows its desktop site; the
> rest of the phone check is still to do. What's planned:
> [TODO.md](TODO.md). What changed: [CHANGELOG.md](CHANGELOG.md).
>
> mkm pocket is an independent app. It isn't made, endorsed or supported by
> Cardmarket.

---

## Why mkm pocket?

A home-screen shortcut to Cardmarket forgets you as soon as Cardmarket's
session runs out, and then you need your password and your authenticator app
at the same time. mkm pocket removes that step.

- **Stays signed in.** Cardmarket's own session is kept between runs, as in a browser; locking the app never signs you out.
- **Signs you back in by itself.** When Cardmarket asks again, the app fills in your username, password and the current authenticator code and presses **Log in**. A session that ends after a few hours costs you nothing.
- **Locked with your fingerprint.** Your sign-in is sealed with a key in the phone's secure hardware that only your fingerprint, face or screen lock opens.
- **Never loops on a wrong password.** By itself it presses Log in at most 4 times a day, half an hour apart; if Cardmarket asks again sooner, you press it, so a wrong password can't lock your account. Settings can turn the pressing off.
- **Only on Cardmarket.** The sign-in is typed into Cardmarket's own pages over HTTPS, never anywhere else.
- **Updates itself.** A new version is checked against its signature before Android installs it.

---

## A day with mkm pocket

1. You open the app and touch the fingerprint sensor. Cardmarket is there, signed in, on the page you left, in your card game.
2. You buy a few cards. Payment pages open inside the app and come back to Cardmarket when they're done.
3. Five minutes after you leave, the app locks. Opening it asks for your fingerprint again; Cardmarket stays signed in.
4. Later Cardmarket has signed you out. The app fills in the sign-in form and presses **Log in**, then puts the code in and presses **Confirm**. If Cardmarket shows its robot check, you tick it and the app goes on.
5. The code didn't land in a field? On that page the bar shows **Enter code**: tap the field, then the button.
6. Want the full site? **Desktop site** in the bar lays Cardmarket out as on a computer, and stays on.

---

## Download and install

mkm pocket is in the [latest release](https://github.com/Ran-n/mkm-pocket/releases/latest), also on [GitLab](https://gitlab.com/Ran-n/mkm-pocket/-/releases) and [Codeberg](https://codeberg.org/Ran-n/mkm-pocket/releases).

| System | File | What it is |
|---|---|---|
| Android 9 or newer | `mkm-pocket-<version>-android-universal-portable.apk` | **The app. Pick this one.** Android installs it; there is no separate installer. |

Once installed, the app updates itself: it asks GitHub and GitLab for a newer
version and checks its signature before Android's installer is shown. Your
saved sign-in survives updates; uninstalling removes it.

> [!NOTE]
> Android asks once to allow installs from your browser (or file manager),
> and once more, at the first update, to allow them from mkm pocket.

<details>
<summary>Check that a download is genuine</summary>

Each APK comes with a `.b3` file (its BLAKE3 checksum) and a `.minisig` file
(its signature). With [`b3sum`](https://github.com/BLAKE3-team/BLAKE3) and
[`minisign`](https://jedisct1.github.io/minisign/) in the folder of the
download:

```sh
b3sum --check mkm-pocket-<version>-android-universal-portable.apk.b3
minisign -Vm mkm-pocket-<version>-android-universal-portable.apk -P RWQ9jzDWc9SYulWGEX2nSiF2TP8YO0H/nU6yqVHjqvIx13dUxrgaDcls
```

The second key, kept offline for when the first has to be replaced, is
`RWSee3W0vD5YC0XIYEAH8ctW4p8Tzd5hxpkaTrKnN3RBsrz/8cQLQxof`. A signature by
either key is genuine; the app trusts exactly these two.

The APK itself is signed for Android with the certificate whose SHA-256 is
`03:5B:54:A2:82:A5:9F:87:75:6C:C3:C9:9B:86:77:19:AD:8A:56:10:03:D3:70:23:7F:E7:95:CD:38:F0:66:DD`
(`apksigner verify --print-certs <apk>`).

</details>

---

## Getting started

1. Install the APK on your phone (Android 9 or newer, with a screen lock set).
2. Get your **authenticator key**: the secret your authenticator app makes Cardmarket's codes from (see [Where do I find my authenticator key?](#where-do-i-find-my-authenticator-key)).
3. Open mkm pocket, pick your card game, and type your Cardmarket username (not the e-mail), password and the key. The app shows the code the key makes right now: check it matches your authenticator app.
4. Press **Save and open Cardmarket** and confirm with your fingerprint.

The [user guide](docs/user-guide.md) covers every screen and what each
message means.

---

## Privacy and your data

- **No account, no telemetry.** The app talks to Cardmarket (the pages you open) and, to look for updates, to GitHub and GitLab (the request carries only the app's name and version; **Settings › Check for updates automatically** turns it off).
- **What is saved:** your username, password, authenticator key and (if you give it) e-mail, in one file sealed with AES-256 by a key in Android's keystore (StrongBox or the trusted execution environment when the phone has them) that works only right after your fingerprint, face or screen lock. Cardmarket's own cookies are kept by the phone's web view, as a browser keeps them.
- **Nothing leaves the phone.** No backups include the app's data; the sign-in form is hidden from screenshots and the recent-apps preview, and on Android 13 and up the whole app is kept out of that preview.
- **Only Cardmarket gets your sign-in.** The form is filled only on `cardmarket.com` pages over HTTPS, and only in a form that sends to Cardmarket; a lookalike site, a change-password form or a form posting elsewhere gets nothing.
- **Forget it any time.** **Menu › Forget my sign-in** deletes the saved sign-in and its key and signs you out of Cardmarket on this phone.

> [!WARNING]
> Removing the phone's screen lock destroys the key that seals your sign-in;
> on Android 9 and 10, adding a fingerprint does too. The app then asks you to
> type it in again; nothing else is lost. From Android 11 a fingerprint added
> later opens the app like the others: adding one takes the screen lock, which
> opens the app as well.

---

## Questions

<details><summary><b>Is it free?</b></summary>

Yes, for personal and non-commercial use, under the
[PayBack License v2.0](LICENSE). Commercial use needs a revenue-share
agreement.

</details>

<details><summary><b id="where-do-i-find-my-authenticator-key">Where do I find my authenticator key?</b></summary>

It's the secret behind the 6-digit codes: a string of letters A to Z and
digits 2 to 7, or an `otpauth://` address. Ways to get it:

- **Export it from your authenticator app.** Aegis and 2FAS can show or export each account's key. Google Authenticator's export is a QR code holding several accounts, which the app can't read: use one of the other ways.
- **Set up two-step sign-in again.** In Cardmarket's account settings, turn the authenticator off and on, and Cardmarket shows a new QR code. If it doesn't also show the key as text, scan the QR code with a QR reader that shows what it holds: the `otpauth://` address it gives can be pasted as it is. Add the account to your authenticator app and to mkm pocket at the same time.

If your account doesn't use codes, leave the field empty.

</details>

<details><summary><b>Can it press Log in for me?</b></summary>

It does: once the form holds your sign-in, it presses **Log in** once, and
the code page's button once. If Cardmarket asks again (a wrong password, a
changed page) within half an hour, you press it yourself, and by itself the
app presses Log in at most 4 times a day, so it never loops into a locked
account. A robot check is left to you; the app waits for it. **Settings ›
Press Log in for me** turns the pressing off.

</details>

<details><summary><b>Which phones does it run on?</b></summary>

Android 9 or newer, with a screen lock. On Android 9 and 10 the unlock is
fingerprint or face only; from Android 11 the screen lock works too.

</details>

<details><summary><b>Is there an iPhone version?</b></summary>

No, Android only.

</details>

<details><summary><b>How do I update it?</b></summary>

The app offers new versions itself (**Menu › Settings and About › Check now** checks right
away). Builds made from source never update themselves.

</details>

<details><summary><b>How do I report a problem?</b></summary>

See [Reporting Bugs](CONTRIBUTING.md#reporting-bugs) and open an issue on
[GitHub](https://github.com/Ran-n/mkm-pocket/issues),
[GitLab](https://gitlab.com/Ran-n/mkm-pocket/-/issues) or
[Codeberg](https://codeberg.org/Ran-n/mkm-pocket/issues). Never put your
password or authenticator key in an issue.

</details>

---

## Run from source

You need [JDK 21](https://adoptium.net/) and the
[Android SDK](https://developer.android.com/studio#command-line-tools-only)
(platform 36); write its folder in `local.properties` as `sdk.dir=...`.

```sh
git clone https://github.com/Ran-n/mkm-pocket.git
cd mkm-pocket
./gradlew installDebug
```

**Test it:** `./gradlew build` (lint, style, size checks and unit tests), then
`ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest` with an emulator running
(they uninstall the app at the end, so they refuse to run on a phone).

**Build it:** `./gradlew assembleRelease`. A release for the forges is signed
with `packaging/android/sign-release.sh` (see the [development guide](docs/development.md#releases)).

The [development guide](docs/development.md) covers the layout, the tests,
the release keys and releases.

---

## Contributing

Contributions are welcome; [CONTRIBUTING.md](CONTRIBUTING.md) explains how.
Contributors are recorded in [CONTRIBUTORS](CONTRIBUTORS), which is also the
license's revenue-share record.

---

## Technical details

| Document | What's in it |
|---|---|
| [User guide](docs/user-guide.md) | Every screen, every message, troubleshooting |
| [Development guide](docs/development.md) | Layout, building, tests, release keys, releases |
| [Design decisions](docs/design-decisions.md) | Why the app is built the way it is |
| [TODO.md](TODO.md) | Planned work |
| [CONTRIBUTING.md](CONTRIBUTING.md) | How to contribute |
| [CHANGELOG.md](CHANGELOG.md) | What changed in each version |
| [CONTRIBUTORS](CONTRIBUTORS) | Who owns what |

**Built with** Kotlin, Jetpack Compose, Android's web view, the Android
Keystore and biometric prompt, OkHttp and BouncyCastle. Codes follow RFC 6238.

**Credits:** the badges in `assets/badges/` were made with [shields.io](https://shields.io), the forge logos on them come from [Simple Icons](https://simpleicons.org) (CC0); every other asset is the project's own.

---

## License

[PayBack License (PBL) v2.0](LICENSE): free for personal and non-commercial use; commercial use shares revenue with the project's owners.

---

<div align="center">

<a href="https://breren.com"><img src="assets/breren-logo.svg" alt="Breren logo" width="56"></a>

Made by **[Breren](https://breren.com)**

</div>
