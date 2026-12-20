<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.726756
+ Revised: 	2026/12/20 01:10:25.966133
-->

# User guide

[README](../README.md) · **User guide** · [Development guide](development.md) · [Design decisions](design-decisions.md)

How to use mkm pocket, screen by screen. New here? Start with
[Setting up](#setting-up).

[Setting up](#setting-up) · [Unlocking](#unlocking) · [Signing in to Cardmarket](#signing-in-to-cardmarket) · [The bar and the menu](#the-bar-and-the-menu) · [Back](#back) · [Settings](#settings) · [Updates](#updates) · [About](#about) · [Troubleshooting](#troubleshooting) · [Help](#help)

## Setting up

The phone needs a screen lock (PIN, pattern or password); a fingerprint is
better.

1. Open mkm pocket. **Which card game?** comes first: pick the game you buy
   and sell (One Piece, Pokémon, Magic…). Cardmarket then opens on that
   game's pages and never asks for it. A game not in the list? Pick
   **Another game (Cardmarket asks)**: Cardmarket shows its own list, and
   the game you pick there is remembered. You can change it later in
   [Settings](#settings).
2. **Your Cardmarket sign-in** asks for:
   - **Cardmarket username** and **Password**: the ones you sign in with.
     Cardmarket signs in with the username only, not the e-mail.
   - **Authenticator key**: the secret behind your authenticator app's
     six-digit codes. Leave it empty if your account doesn't use codes.
   - **E-mail (optional)**: your account's e-mail, kept with the sign-in for
     your own reference. It is never filled into Cardmarket.
3. Check the line under the key: **Current code** must match your
   authenticator app right now. If it doesn't, the key is wrong.
4. Press **Save and open Cardmarket** and confirm with your fingerprint (or
   the screen lock). Cardmarket opens.

### Where to find the authenticator key

The key is a string of letters A to Z and digits 2 to 7 (often shown in
groups of four), or an `otpauth://` address holding it.

- Most authenticator apps can export or show an account's key: Aegis, 2FAS,
  Bitwarden, Proton Pass and others show it in the account's details.
- Google Authenticator's export makes a QR code for several accounts at once
  (`otpauth-migration://`); mkm pocket can't read that. Use another app's
  export, or the next way.
- Or turn two-step sign-in off and on again in Cardmarket's account
  settings: the setup page shows the key (under the QR code, often "can't
  scan?"). Add it to your authenticator app **and** to mkm pocket at the
  same time.

## Unlocking

Opening mkm pocket asks for your fingerprint, face or screen lock (on Android
9 and 10, only fingerprint or face). After 5 minutes in the background, or
after **Close**, it locks again. Locking doesn't sign you out of Cardmarket:
the page you had open comes back after unlocking.

If you remove the phone's screen lock, Android destroys the key on purpose,
and the app asks for your sign-in again. On Android 9 and 10 adding a
fingerprint does the same; from Android 11 a new fingerprint just opens the
app too, as adding one takes the screen lock, which opens it already.

## Signing in to Cardmarket

When Cardmarket shows its sign-in page, the app fills in your username and
password and ticks "remember me" as soon as the page has loaded; on the code
page it puts in the current code, and a new one each time it expires. Then
it presses **Log in** for you, and the code page's button right after it.
If Cardmarket shows its "I'm not a robot" check, tick it: the app waits for
it, then presses. By itself the app presses **Log in** at most 4 times a day,
and not twice within half an hour: if Cardmarket asks again sooner (a wrong
password, say), the form is filled but you press it yourself, so a wrong password never loops into a
locked account. A code page that doesn't come right after a Log in the app
pressed (confirming a payout, say) is always yours to press. If a field
stays empty (the page changed after loading), open the menu (top right) and
press **Fill in my sign-in**: it fills the form again and, on the sign-in
form, presses Log in again at once. **Settings › Press Log in for
me** turns the pressing off.

The code isn't shown all the time: only while Cardmarket's page asks for a
code, the bar shows **Enter code**. Tap it and the current code goes into
the field you are in (or the page's code field). If the code didn't land,
tap the field first, then **Enter code**; **Menu › Copy the code** copies it
to paste yourself.

Cardmarket asks for the password and code again from time to time (after some hours, or up to about 30 days); the app
signs you back in by itself.

Secure (`https`) pages open inside the app, so a payment page comes back to
Cardmarket by itself; mail and phone links open in their apps. Your sign-in
is only ever filled into Cardmarket's own pages.

## The bar and the menu

The bar above Cardmarket holds **Enter code** (only on the code step),
**Desktop site** and the **Menu**. **Desktop site** switches between
Cardmarket's phone layout and the full site as on a computer (zoom with two
fingers); the choice is kept. The phone still says it is a phone, so
Cardmarket's robot check lets it through as on the phone layout.

| Item | What it does |
|---|---|
| **Fill in my sign-in** | Fills in Cardmarket's sign-in form again and presses Log in again at once (it is filled when the page loads) |
| **Enter the code** | Types the current code into the field you are in, or the page's code field |
| **Copy the code** | Copies the current code (hidden from the clipboard preview) |
| **Reload the page** | Reloads the page |
| **Change my sign-in** | Edits the saved username, password, key or e-mail |
| **Lock now** | Locks at once |
| **Forget my sign-in** | Deletes the saved sign-in from this phone and signs you out of Cardmarket here. Your account isn't touched. |
| **Settings and About** | The card game, the desktop site, pressing Log in, then About (version, license, updates) |

## Back

The phone's Back goes, in order:

1. from the license or the card game list back to Settings, and from
   Settings back to Cardmarket;
2. from **Change my sign-in** back to Cardmarket, without saving;
3. to Cardmarket's previous page (passing over its own game list when you
   chose a game);
4. on the first page, or before a game was ever picked, it asks **Close mkm
   pocket?**: **Close** closes and locks the app, **Stay** keeps you where
   you are.

## Settings

- **Card game**: the game Cardmarket opens on. **Change the card game**
  shows the list again; picking one opens that game's pages.
- **Show Cardmarket's desktop site**: the same switch as the bar's
  **Desktop site**.
- **Press Log in for me**: on at first. Off, the app only fills in the
  sign-in and you press **Log in** yourself.

**Forget my sign-in** leaves these settings as they are. About follows
below them.

## Updates

When GitHub or GitLab has a newer version, a banner says so above every screen,
the card game picker and Settings included: **Install update**, **Skip this
version** or **Hide** (Settings' Updates part also offers **Install update**). The download is checked against
its signature and checksum; the banner then says it is installing, and Android
asks to install it. The first time it also asks to allow installs from mkm
pocket: allow it, go back, and the update carries on.
Android closes the app to replace it: press **Open** in its window to come back.
**Settings › Check now** checks right away; **Check for updates automatically**
turns the automatic checks on or off.

## About

At the end of Settings: version and build, author, Breren, the license (**Read the license**), the
third-party code and links.

## Troubleshooting

| What you see | What to do |
|---|---|
| The phone has no connection | Turn on Wi-Fi or mobile data, then **Try again**. |
| Cardmarket can't be reached right now | Cardmarket is down or busy; **Try again** in a moment. |
| Cardmarket's certificate isn't trusted | Check the phone's date and the network (a public Wi-Fi login page can cause it), then **Try again**. It can't be skipped. |
| The saved sign-in can't be opened any more | The phone's screen lock was removed (or, on Android 9 and 10, a fingerprint added), so Android destroyed the key on purpose, or its keystore lost it; **Enter it again**. |
| The saved sign-in can't be read | **Enter it again**. |
| Set up a screen lock on this phone first | Add one in Android's settings (on Android 9 and 10, also a fingerprint or face), then **Try again**. |
| Too many tries | Unlock the phone with its screen lock, then **Try again**. |
| Forget my sign-in couldn't delete all of it | You're signed out of Cardmarket. Fill in the form and tap **Save and open Cardmarket**: that deletes what was left. |
| Cardmarket signs in with your username, not your e-mail | Type the Cardmarket username (the name shown on your profile); the e-mail goes in **E-mail (optional)**. |
| Current code doesn't match the authenticator app | The key is wrong or the phone's clock is off; set the time to automatic. |
| An update wasn't installed (checksum or signature) | The download was damaged or not genuine; try again later and report it if it repeats. |

To collect a log for a report, with the phone on USB:
`adb logcat -d --pid=$(adb shell pidof com.breren.mkm.pocket) > mkm-pocket.log`.
The app never logs your username, password, key, codes or cookies.

## Help

Report problems as [CONTRIBUTING](../CONTRIBUTING.md#reporting-bugs)
describes, on [GitHub](https://github.com/Ran-n/mkm-pocket/issues),
[GitLab](https://gitlab.com/Ran-n/mkm-pocket/-/issues) or
[Codeberg](https://codeberg.org/Ran-n/mkm-pocket/issues).
