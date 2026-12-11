<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.624389
+ Revised: 	2026/12/11 19:06:44.770255
-->

# Backlog

Ideas worth keeping that don't block 1.0 and aren't planned yet. Planned
work (everything that blocks 1.0) lives in `TODO.md`; nothing here is picked
up by "do next". Items are light on purpose: the full spec is written when
an item is promoted to `TODO.md`, against the code as it is then.

| To do | Backlog |
|:-----:|:-------:|
| **4** | **8** |

Next backlog number: 9

## Index

- [B1. Downloads of `blob:` and `data:` links](#b1-downloads-of-blob-and-data-links)
- [B2. Screen-lock unlock on Android 9 and 10](#b2-screen-lock-unlock-on-android-9-and-10)
- [B3. Licence key from Clavren](#b3-licence-key-from-clavren)
- [B4. More card games in the picker](#b4-more-card-games-in-the-picker)
- [B5. Keep an unsaved edit across the 5-minute lock](#b5-keep-an-unsaved-edit-across-the-5-minute-lock)
- [B6. Clear the copied code after the app was left](#b6-clear-the-copied-code-after-the-app-was-left)
- [B7. Cookies cleared after a cancelled save on a replaced key](#b7-cookies-cleared-after-a-cancelled-save-on-a-replaced-key)
- [B8. Code refresh without the sign-in fields](#b8-code-refresh-without-the-sign-in-fields)

## B1. Downloads of `blob:` and `data:` links

**Why:** Android's download manager only fetches `http(s)` URLs, so a file
a page builds itself (a `blob:` or `data:` link) isn't saved; the app says
so instead. Whether Cardmarket makes such links (exports, invoices) is not
known yet.
**Goal:** if a page starts making them, read them through a small script
and save them with the system's file picker.

## B2. Screen-lock unlock on Android 9 and 10

**Why:** before Android 11 a key can't be tied to "a fingerprint **or** the
screen lock for each use", so on Android 9 and 10 only biometrics unlock.
**Goal:** decide whether a time-bound key (unlock valid a few seconds)
is acceptable there, or keep biometrics only.

## B3. Licence key from Clavren

**Why:** Breren's apps ask for a licence key from Breren's licence server (Clavren); mkm
pocket started as a personal tool and ships without one.
**Goal:** decide whether it gets the standard licence screen and lock before
it is offered to anyone else, and build it to the shared Clavren spec if so.

## B4. More card games in the picker

**Why:** the picker lists only the 16 games whose Cardmarket address could
be checked on 2026-12-11 (`CardGames.KNOWN`, model `browse/CardGame.kt`).
Cardmarket also sells Gundam, Sorcery, Grand Archive, Naruto Mythos,
Hololive OCG, Shadowverse Evolve, Palworld, Elestrals, Godzilla and
Bluthelden (added in 2026), whose address (`/en/<Game>`) is not known yet;
for those, "Another game" lets Cardmarket ask and remembers the answer.
**Goal:** on the phone, pick each such game on Cardmarket's own first page,
note the address it opens, and add it to `CardGames.KNOWN` with its test.

## B5. Keep an unsaved edit across the 5-minute lock

**Why:** Change my sign-in, then more than 5 minutes in another app (a
password manager): the lock asks to unlock and then opens Cardmarket, so
what was typed in the form is gone (0.1.0 did the same).
**Goal:** keep the form's draft in the model and show the form again after
the unlock, or decide the loss is the price of the lock.

## B6. Clear the copied code after the app was left

**Why:** Android 10 and up let only the app in front read the clipboard,
so a code copied before switching apps isn't cleared when it expires (the
comment in `AppActions.copyCode` says so; 0.1.0 did the same).
**Goal:** remember the pending clear and do it when the window gets focus
again, if the clipboard still holds that code.

## B7. Cookies cleared after a cancelled save on a replaced key

**Why:** after a new fingerprint made the key unusable, a save that makes a
new key deletes the old vault file before the prompt; cancelling it and
locking shows the empty form, which the window treats as after Forget, so
Cardmarket's cookies are cleared too. Rare (it needs that key change while
the app is open), and the old sign-in was unusable already.
**Goal:** clear cookies only on an explicit Forget.

## B8. Code refresh without the sign-in fields

**Why:** each code refresh (every 30 s, up to 10 times) runs the whole
fill, so a page with the sign-in form and a code field together would get
an emptied username or password filled again. No such Cardmarket page is
known.
**Goal:** refresh only the code field.
