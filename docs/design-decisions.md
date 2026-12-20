<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.663183
+ Revised: 	2026/12/20 01:10:25.527721
-->

# Design decisions

[README](../README.md) · [User guide](user-guide.md) · [Development guide](development.md) · **Design decisions**

Why mkm pocket is built the way it is. Each entry: the decision, then why.

## Modules

The approved Kotlin + Android layout: Gradle modules `app`, `model`,
`platform`, `ui`, plus `tools/sign`, with the build conventions in
`build-logic`.

- `model` is pure Kotlin/JVM: the domain types, the rules (authenticator
  codes, the login form checks, link policy, lock timing, the access states,
  version comparison, update checks) and the interfaces (`LoginVault`,
  `BrowserData`, `UpdateSource`, `AppInstaller`…) that `platform`
  implements. Every rule is tested on the JVM, without an emulator.
- `platform` is Android: Keystore, biometric prompt, the encrypted login
  file, the web view and its sign-in fill, OkHttp for updates,
  PackageInstaller.
- `ui` is Compose screens that take state and actions; it never touches
  `platform`.
- `app` is the composition root (`PocketContainer`) and the activity. Only it
  knows every concrete type; tests swap parts through `ContainerConfig`.
- `tools/sign` is the release signing tool, the skeleton's `tools` layer. It
  shares `model`'s signature and naming code, so a release and the app's
  check can't drift.

## Why an app, not a saved web page

Cardmarket has no API for a person's own account, and its "remember me"
lasts about 30 days on a desktop browser (the owner's experience; in the app
it ended after some hours or a day, TODO item 2), after which it asks for the password and an
authenticator code again. A home-screen web page can't hold those safely or
type them. The app keeps them encrypted under a key only a fingerprint (or
the screen lock) opens, and fills the form when Cardmarket asks.

## Filling, then pressing Log in once

Until 0.2.1 the person pressed **Log in** themselves: pressing it
automatically could look like a bot to Cardmarket's protection, loop on a
wrong password and lock the account, and hide a changed sign-in page. On
2026-12-15 the owner asked for no taps at all, so the app now presses, with
guards that answer each of those reasons:

- **Two rules that need no guess about Cardmarket's pages** (`SignInPresses`
  in :model; the real pages can't be checked from the dev PC, so "no form"
  can't prove a sign-in worked). **Log in** is pressed by itself at most 4
  times in 24 hours and never twice within half an hour: a wrong password
  brings the form back at once, filled, and the person presses it; left
  alone it gets a few tries a day, never a stream of them that could lock
  the account. 0.3.0 pressed once a day, for sessions of 30 days; on the
  owner's phone Cardmarket ended them after some hours or a day, so the
  form was often filled and left there (2026-12-19). **The code step** is pressed
  once, and only within 5 minutes of a Log in the app pressed: a code page
  reached any other way (a payout or a 2FA change asking to confirm) is the
  person's. Saving a sign-in (only once the vault has it:
  `AccessHooks.saved`) or **Fill in my sign-in** lets Log in be pressed at
  once, and so its code step after it.
- **Each press is recorded before the click** (`claim`) and written at once
  (commit): a click whose answer is lost to the navigation it starts, or to
  the app dying, still counts; a page that turns out not to be pressable
  gives the claim back, and only that claim (a late answer from an earlier
  page never gives back a newer one). The record (the step, and the last
  day's Log in times) is kept in preferences, so a restart buys no try; a press time
  ahead of the clock (set back), one that can't be read, or a step kept
  without its time is moved to now, with the code step counted as done, and
  a step that can't be read counts as the code step pressed: no code page is
  pressed on a guessed time. A press waiting on a robot
  check holds its claim and gives it back if the wait ends unpressed: the
  page left, the switch turned off, or the app locked.
- **Only what is surely the sign-in** (the `PRESS` script in
  `FillScripts.kt`). A real form (not loose fields) whose username and
  password fields hold exactly the saved ones, or a shown code field
  holding the code the app put in; that form's only submit button, shown
  (two: which one signs in is a guess; a hidden one means the page signs in
  some other way); Cardmarket over https, checked again at the moment of the
  press. A username someone else typed is never pressed, and a hidden text
  field before the password (a trap for robots) never gets the username
  while a shown one is there. A username or password the app put in is
  remembered on its field, so a corrected saved sign-in replaces it.
  It clicks the button rather than submitting the form, so the page's own
  handlers run as on a tap.
- **Robot checks are the person's.** While a Cloudflare Turnstile,
  reCAPTCHA or hCaptcha answer anywhere on the page is empty, while such a
  check is drawn but its answer field isn't there yet, or while the button
  is disabled, the press waits (up to about 30 seconds, then the person
  presses). The switch is checked again on every try, so turning it off
  stops a waiting press. The app never touches the check itself.
- **A code close to its end isn't pressed** (under 5 seconds left): the
  press waits for the next code, which is put in when the old one expires,
  and presses that one.
- **The switch.** Settings' **Press Log in for me** (on by default, in the
  browser preferences) turns pressing off; the fill stays.

On the owner's phone (0.3.0, 2026-12-15) the real sign-in was filled and
pressed by itself, the code step too, and the owner was signed in. How long
the session then lasts is TODO 2. If Cardmarket's form
ever has two submit buttons, or none, the app fills and the person presses,
as before.

The fill script
(`LoginFiller.kt`, its JavaScript in `FillScripts.kt`) runs when a page
finishes loading, when a page changes its address without loading
(`doUpdateVisitedHistory`: a sign-in step drawn by script), checks again
1 and 3 seconds later (a form drawn after the load), and runs from the
menu's **Fill in my sign-in**:

- runs only on `https` pages of `cardmarket.com` and its subdomains, checked
  in Kotlin before running it and again inside the script against
  `location`;
- finds the username, password and code fields by their names, types,
  autocomplete hints, placeholders, `aria-label`s and `<label>`s, sets their values the way typing does (input and change
  events), and ticks the "remember me" box;
- leaves alone a form with two password fields or a `new-password` field
  (changing the password, signing up), so the saved password never lands in
  a "new password" box, and a form whose action, or any of its buttons'
  `formaction`, isn't Cardmarket over `https`, so tapping its button can't
  send the password anywhere else;
- puts in a new code each time the last one expires (up to 10 times, about
  five minutes, while the page stays the same; a code it put in is also
  replaced after the page changes its address, one the person typed
  never), and stops as soon as the page changes or the web view goes away
  (a late answer from the page is ignored).

Code fields come in two kinds. A **sure** one (`autocomplete="one-time-code"`,
or a name or label naming a one-time code: otp, 2fa, authenticator, an SMS code, Bestätigungscode, código de verificación…, never a card's number, holder or security code; a
field whose label names a security code ("Security code", "Sicherheitscode", "Código de seguridad",
"Codice di sicurezza", "Code de sécurité") and no one-time code or SMS is a card's CVV, so it's neither kind) is
filled by itself, even while hidden, since a page may show its code box only
later; only a shown one makes the bar offer Enter code. A **likely** one (a page with no password field and a
visible text field labelled "code", or 6 to 8 characters long and numeric
together, so a quantity box isn't one) isn't
filled by itself, since a wrong guess would type the code into, say, a
search box; the bar then shows **Enter code**. That button (and the menu's
**Enter the code**) types the code into the field the person is in, else
the shown sure field, else the likely one, never a hidden one (nothing would
seem to happen); finding none, it says so. The code isn't on screen otherwise:
it is needed only on that step (the owner's request), and **Copy the code**
stays in the menu for a field nothing recognises.

The username is Cardmarket's username only: Cardmarket doesn't sign in with
the e-mail, so a username with `@` is refused with a message. The e-mail is
an optional field of its own, saved in the vault with the sign-in (the
record gained `email`, absent in a 0.1.0 record, which still opens) and
never filled into any page. A 0.1.0 sign-in whose username holds an `@`
opens the form after unlocking, with that message (Cancel still opens
Cardmarket); while that form shows, the hidden Cardmarket page gets nothing
filled: the fill works only while Cardmarket is shown.

## The saved sign-in

Username, password, authenticator key and the optional e-mail are one JSON record, encrypted with
AES-256-GCM under an Android Keystore key (`mkm-pocket-vault`; StrongBox when
the phone has it) and written to `noBackupFilesDir/vault.bin` (12-byte IV,
then the ciphertext), replaced atomically. The key:

- needs an unlock for every use: Android 11 and up accept a fingerprint, face
  or the screen lock (`AUTH_BIOMETRIC_STRONG | AUTH_DEVICE_CREDENTIAL`);
  Android 9 and 10 can't tie a per-use key to the screen lock, so only
  biometrics unlock there (`BACKLOG.md` B2);
- is opened through `BiometricPrompt` with a `CryptoObject`, so the
  fingerprint really unlocks the key, not only a yes/no;
- is destroyed by Android when the screen lock is removed. The app then asks
  for the sign-in again (and makes a new key on save). On Android 9 and 10,
  where only biometrics open it, enrolling a new fingerprint invalidates it
  too. From Android 11 that does nothing: a key the screen lock also opens
  is tied to the lock's own id, which enrolment doesn't change
  (`KeyStore2ParameterUtils.addSids`; seen on Android 14, 2026-12-19). The
  owner chose to keep it so: enrolling takes the screen lock, and whoever
  has that opens the app with it anyway.

The setup form never goes into saved instance state (`remember`, not
`rememberSaveable`), and the screen is `FLAG_SECURE` while it shows. Backups
are off (`allowBackup="false"`, data extraction rules exclude everything).

## Locking

More than 5 minutes in the background locks the app (measured on the
monotonic clock, so changing the phone's time can't skip it). **Close**
locks at once, and the next open always asks to unlock, however soon:
Android usually keeps the process after the window closes, so a closed
window is counted as a lock (`LockPolicy.closed`).

Locking drops the decrypted sign-in from memory but keeps Cardmarket's
cookies: staying signed in is the point of the app. **Forget my sign-in**
deletes the key, the file (and any temporary copy a cut-short write left
beside it) and every cookie and web storage. A file it can't delete still
leaves the key deleted, and the empty form says so; saving a sign-in there
deletes what is left. It leaves the
browser settings (below): they hold nothing about the account.

## Card game and desktop site

Cardmarket's first page (`/` or `/<language>`) asks which card game to
show. The app asks once instead (the picker comes first while no game was
ever chosen, so a 0.1.0 install sees it once after updating) and opens
`/en/<Game>`; a link or redirect to that first page loads the game's page
instead (`CardmarketPages.replacement`). The games offered
(`CardGames.KNOWN`) are those whose address was checked on 2026-12-11
against Cardmarket's own URLs in search results: Cardmarket refuses
scripted visits and its `robots.txt` bars AI agents, so nothing was fetched
from it. Games added in 2026 whose address couldn't be checked (Gundam,
Sorcery, Grand Archive and others) are left out; **Another game
(Cardmarket asks)** keeps Cardmarket's own first page, and the game picked
there is remembered (`CardmarketPages.learnedGame`). Only `/en/` addresses
could be checked; whether Cardmarket then keeps the account's own language
is so on the owner's phone (2026-12-19). The chooser is sent on once per load
(`GameRedirect`): if Cardmarket answered the game's page with the chooser
again, the chooser shows instead of a loop (a page that sends itself back by
script after it finished isn't caught: the person sees it flick and can pick
"Another game"). A game is learned only from a
page that loaded. Any `/<language>/<Word>` page opened from the chooser
counts, so a game the app doesn't list yet is learned too, except the footer
and account pages it knows (Imprint, Terms, Contact…); another page taken
for a game by mistake is changed in Settings.

**Desktop site** lays Cardmarket's pages out at a desktop's width and
nothing more (`DesktopLayout.kt`): a script run at the start of every
Cardmarket page (`addDocumentStartJavaScript`, Cardmarket's origins only)
sets the page's viewport to 1280 pixels wide, and the web view fits that
to the screen, with zoom. The user agent and client hints stay the web
view's own. Up to 0.2.1 it sent Chrome's desktop user agent (`X11; Linux
x86_64`) and "not mobile" client hints instead; on the owner's phone
Cloudflare's "I'm not a robot" check then never let it through (the phone
site passed), as the page's scripts still saw a phone behind a desktop's
name. With the layout-only widening, 0.3.0 passed the check and showed the
full site on the owner's phone (2026-12-15). It is applied to each new web
view, also after its renderer died. A
web view too old for document-start scripts gets only the wide viewport,
where a page that asks for the device's width keeps its phone layout.

**The search box** never gets the focus by itself (`SearchFocus.kt`): a new
page pulled the person into it, with the keyboard over the page. Android's
web view gives a page's first field the focus when the view gets it
(`setNeedInitialFocus(false)` stops that), and a page can focus the box
itself, so a document-start script on Cardmarket's pages takes the focus
off a search field until the person has touched the page or pressed a key.

Both settings are kept in shared preferences (`browser`), not the vault:
they hold nothing secret, and a locked app still needs the game to know its
home page.

## Network

- The web view loads `https` only, with the system's certificate
  authorities; a certificate error is never skipped.
- No network, site down and certificate errors each have their own message.
  A 5xx answer is only logged, so Cloudflare's own check page stays visible.
- Downloads go through Android's download manager. It follows redirects to
  any host (even plain `http`) and sends the request's headers again on each
  hop, so the app follows every download's redirects first, on any host
  (`DownloadAddress.kt`: each answer's headers read and the answer closed
  before its file, at most 5 hops, plain `http` refused in a release build,
  the cookie only to Cardmarket over `https`) and hands over the final
  address, with Cardmarket's cookies only when that address is still
  Cardmarket's. Other hosts are followed too, so a redirect to plain `http`
  further on is caught there rather than left to the download manager. The
  download manager still follows a redirect of its own, so an address that
  answered the app with the file but the download manager with a redirect
  would be followed unchecked: for a Cardmarket address that passes the
  cookie on, which Cardmarket itself would have to do, and it already holds
  the session. `blob:`
  and `data:` links are refused with a message (`BACKLOG.md` B1).
- The copied code is marked sensitive (hidden from the clipboard preview on
  Android 13 and up) and cleared once it expires, if the clipboard still
  holds it.
- The web view keeps its own user agent and client hints, on the desktop
  site too (above): a phone claiming to be a desktop fails Cloudflare's
  robot check.

## Logging

Records are structured (an event name and key=value fields) and go to
logcat through `AndroidLogSink`: DEBUG and up in debug builds, INFO and up
in release builds. Since logcat can be read over USB debugging, no field
ever holds the username, password, authenticator key, a code or a cookie.
`CardmarketLogin`, `FillValues` and `TotpSecret` hide their values in
`toString()`, the username included.

## Links

Every `https` page opens inside, so a checkout's payment page and its return
to Cardmarket stay in the app; the sign-in is only filled on Cardmarket's own
pages. `mailto:` and `tel:` open in the phone's apps; plain `http`,
`javascript:`, `file:`, `intent:` and the like open nowhere.

## A public repository

The code is public so anyone can check what the app does. Nothing personal
is in it: the sign-in is typed on the phone and stays there.
`PublicSourceTest` reads the repository and the release APK and fails on a
host name that isn't a forge, documentation, Cardmarket or a reserved
example, a subdomain of breren.com, a public IP address, a token or key
shape, or the building account's name.

## Updates from GitHub and GitLab

The app asks both forges at the same time, on every screen: a minute after
it opens, then whenever a check is due while it stays open (24 hours after
the last successful check, an hour after a failure; looked at every hour,
stopped when the app is closed), and from **Settings › Check now**: GitHub's `releases/latest` and GitLab's `releases/permalink/latest`
for `Ran-n/mkm-pocket`. The newest version either offers wins; a tie goes
to GitHub; a forge that fails is ignored while the other answers, and only
when both fail does the check fail, naming each reason. Requests carry only
the URL, `Accept` and `User-Agent: mkm-pocket/<version>`: no cookie, no
identifier. A release counts only with its APK, `.b3`
and `.minisig`; a newer release missing one of them (still being uploaded)
shows "mkm pocket X is out, but has no build for this phone yet", never
"up to date", unless an older complete release newer than the running copy
is there: that one is offered meanwhile.

- An offer is shown only when its version is newer than the running one;
  older or equal is never offered.
- The `.minisig` is checked against the two built-in keys (minisign's
  prehashed format, a trusted comment naming the version, the file name and
  its BLAKE3), and the BLAKE3 of the download is checked against the `.b3`
  and the signature, before Android's installer is shown.
- A build from source never updates itself.
- Android installs through a PackageInstaller session; it checks the APK is
  signed with the same certificate. The first time it sends the person to
  its settings to allow installs, then ends the session as refused (seen on
  Android 14 updating 0.1.0 to 0.3.0): when installs weren't allowed before
  and are now, the app starts the install again (`InstallPermission.kt`). After the update, Android's own "Open"
  button starts the new version.

## Release keys

Two minisign keys: the signing key (also GPG-encrypted in `~/.release-keys`
for unattended signing) and a backup key kept only in the owner's KeePass,
for replacing the first. The Android signing keystore is a PKCS12 file in
`~/.release-keys`, its password GPG-encrypted. No key goes to CI or a forge.

## Releases

A tag `vX.Y.Z` runs the release workflow: checks, tests, the unsigned
release APK, its build provenance and a draft release (GitHub). GitLab has
no drafts, so its job keeps the APK as an artifact. The maintainer signs on
the dev PC (`packaging/android/sign-release.sh`, with the APK from the
draft) and attaches the signed APK, `.b3` and `.minisig` everywhere. The APK
is its own installer, so there is one asset:
`mkm-pocket-<version>-android-universal-portable.apk`.

## Tests against fake pages

No test reaches Cardmarket. The emulator tests open a home page on
`cardmarket.invalid` (a name that never resolves) and load fake sign-in pages
with `loadDataWithBaseURL` under a `cardmarket.com` address (`FakeCardmarket`).
The fill is tested on those pages; the real form is checked by hand on a
phone (TODO item 2). Authenticator codes are checked against RFC 6238's
vectors. Updates are tested against fake GitHub and GitLab answers on the
emulator (`FakeForges`).

## Quality numbers

ktlint (`ktlint_official`, 120 columns) and detekt with the clean-code
numbers: functions 40 lines, parameters 4, nesting 3, complexity 10, files
500 lines (`sourceSizeCheck`), and 20 functions per file or class (detekt's
own default is 11; Android's framework classes and the ports here need
more). Every compiler and lint warning is an error.
