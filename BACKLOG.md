<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.624389
+ Revised: 	2026/12/11 12:23:36.647299
-->

# Backlog

Ideas worth keeping that don't block 1.0 and aren't planned yet. Planned
work (everything that blocks 1.0) lives in `TODO.md`; nothing here is picked
up by "do next". Items are light on purpose: the full spec is written when
an item is promoted to `TODO.md`, against the code as it is then.

| To do | Backlog |
|:-----:|:-------:|
| **4** | **4** |

Next backlog number: 5

## Index

- [B1. Downloads of `blob:` and `data:` links](#b1-downloads-of-blob-and-data-links)
- [B2. Screen-lock unlock on Android 9 and 10](#b2-screen-lock-unlock-on-android-9-and-10)
- [B3. Licence key from Clavren](#b3-licence-key-from-clavren)
- [B4. More card games in the picker](#b4-more-card-games-in-the-picker)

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
