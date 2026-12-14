<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.396243
+ Revised: 	2026/12/14 04:38:49.817039
-->

# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Changed
- A new app icon: a card hang tag with CM printed in bold type, with a printed border, a brass grommet and a string loop, tucked into a denim pocket with golden stitching and copper rivets, on an ocean-teal gradient, with its own one-colour version for Android's themed icons

## [0.2.0] - 2026-12-11

### Added
- A card game picker on first start (and once after updating from 0.1.0): Cardmarket opens on that game's pages and never asks for it; "Another game" lets Cardmarket ask and remembers the game picked there
- Settings (Menu › Settings and About): the card game, the desktop site, then About
- A Desktop site switch in the bar shows Cardmarket's full site as on a computer, with zoom; the choice is kept
- An optional e-mail field, kept with the sign-in for reference and never filled in
- Enter code, in the bar on Cardmarket's code step, and in the menu as Enter the code: types the current code into the field you are in, or the page's code field

### Changed
- The authenticator code is no longer shown all the time: the bar offers Enter code only while the page asks for a code
- The sign-in form asks for the Cardmarket username, not "username or e-mail", and refuses an e-mail there, since Cardmarket signs in with the username only
- The sign-in fill also finds code fields by their placeholder, `aria-label` or `<label>` (also in German, Spanish, Italian and French, as an SMS code, and in camelCase names), never a card's number or security code (a field whose label names a security code and no one-time code, such as "Security code", is now taken for a card's and no longer filled), runs again when a page changes its address without loading, and checks again shortly after a page loads
- About moved into Settings
- The update banner shows above every screen, the card game picker and Settings included, so a download's progress and Cancel are always in sight
- Locking closes Settings and any open question, so the lock screen shows at once

### Fixed
- After Forget my sign-in, the next sign-in starts on a fresh page, never on one loaded while the old session was being signed out, and Cardmarket's cookies are cleared once more after the old page is gone, so nothing it was still loading signs you back in
- After unlocking, the page shown is filled again, so a code put in before the lock is replaced by the current one
- A code you typed or are typing yourself is never overwritten by the app
- A check for updates started while another was running keeps showing "Checking for updates…" until it ends
- The sign-in is not filled into a form whose Log in button sends to another site (`formaction`)
- After the page's renderer failed, nothing reloads by itself while Cardmarket is shown (a page that crashes it can't loop; unlocking loads it again), and Try again goes back to the page you were on, not the first page of the visit
- While the form asks for the username after an unlock (0.1.0 took an e-mail there), the hidden Cardmarket page gets nothing filled
- A save that fails unexpectedly shows the form again with what you typed, not the sign-in saved before
- With a card game chosen, Back passes over Cardmarket's game chooser left in the history
- Hiding a failed update's banner keeps that version hidden, as hiding its offer does
- A page that changes its address without loading is the one you come back to after unlocking
- Cardmarket addresses with characters such as `|` or `[ ]` in them (search filters) open instead of being blocked
- A vault key the phone's keystore can no longer recover asks to enter the sign-in again (saving then makes a new key), instead of failing on every try
- Forget my sign-in deletes the key even if a leftover file can't be deleted, and tries every such file; such a failure now shows on the empty sign-in form with its own message (not as a locked app), the old page goes as after any Forget, and saving a sign-in there deletes what was left
- A sign-in saved with an e-mail as the username opens the form after unlocking, to enter the username (Cancel still opens Cardmarket)

## [0.1.0] - 2026-12-10

### Added
- Cardmarket in the app, in a web view that keeps Cardmarket's session between runs, so it stays signed in as long as Cardmarket allows
- A sign-in form for your Cardmarket username, password and authenticator key (a base32 key or an `otpauth://` address), showing the code the key makes right now to compare with your authenticator app
- The sign-in saved on the phone only, sealed with a key in Android's keystore that opens only right after your fingerprint, face or (Android 11 and up) screen lock
- When Cardmarket asks you to sign in, the form is filled in for you (username, password, "stay signed in", then the authenticator code), only on Cardmarket's own pages over HTTPS and only in a sign-in form that sends to Cardmarket; the app never presses Log in
- A bar above Cardmarket with the current authenticator code (tap to copy; the copy is cleared when the code expires) and a menu: fill in my sign-in, copy the code, reload, change my sign-in, lock now, forget my sign-in, About
- The app locks after five minutes away and asks for your fingerprint again; locking keeps Cardmarket signed in
- After a new fingerprint is added to the phone, the app asks to enter the sign-in again
- Forget my sign-in deletes the saved sign-in and its key and signs you out of Cardmarket on this phone
- Payment and other https pages open inside the app, with a bar showing how far a page has loaded; mail and phone links open in the phone's apps; downloads (invoices) go to the Downloads folder, and Cardmarket's session goes only to Cardmarket even when a download is redirected elsewhere
- About: version, build, author, Breren, the licence and the project's links, plus updates: the app checks GitHub and GitLab, verifies a new version's signature and BLAKE3 checksum and hands it to Android's installer; a failed download can be tried again from its banner
- English and Spanish, light and dark
