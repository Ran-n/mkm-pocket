<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.589686
+ Revised: 	2026/12/15 19:58:27.339505
-->

# TODO

The planned work: everything here blocks the first release (1.0). Each item
is self-contained: reading it alone is enough to implement it fully, without
asking anything. Work top to bottom unless an item says otherwise.

Every item here blocks 1.0 and carries the tag line `[Blocking for 1.0]`, or
`[Pending manual review]` when its code is done and tested and only a
one-time human action is left (safeguarding a credential, checking on a
real phone). "1.0" means the next major version bump (first stable
release), not the next minor/patch. Anything that doesn't block 1.0 lives
in `BACKLOG.md` as a light `B<n>` item and is promoted here when it is
planned. Done or dropped items are deleted, never marked done: history
lives in git, `CHANGELOG.md` and `docs/design-decisions.md`.

| To do | Backlog |
|:-----:|:-------:|
| **4** | **4** |

Next item number: 5

## Index

- [1. Back up the release keys to KeePass and delete the plain copies](#1-back-up-the-release-keys-to-keepass-and-delete-the-plain-copies)
- [2. Check the Cardmarket sign-in on a real phone](#2-check-the-cardmarket-sign-in-on-a-real-phone)
- [3. Update a phone from 0.1.0 to the next release](#3-update-a-phone-from-010-to-the-next-release)
- [4. Check every push and merge request in CI, with pinned actions](#4-check-every-push-and-merge-request-in-ci-with-pinned-actions)

## Adding an item

- Write for someone who has never seen the conversation: what happens today,
  what should happen instead, and why each non-obvious decision was made.
- Be concrete: real file paths, names, sizes, colours, keys. No open "maybe";
  if the implementer must choose, say how to choose and how to check.
- Use the template below. Implementation is a numbered list of steps in the
  order to do them; Done when is a checklist.
- Number it with "Next item number" above, then increase that number.
- File order is priority: the first item is the next one to do.
- Numbers ascend in file order. Deleting leaves a gap; when adding at the top
  or moving an item breaks the order, renumber every item in file order (from
  the lowest number in use) and update every reference to them.
- Keep the Index in file order: one `- [<n>. title](#anchor)` line per item;
  update it whenever an item is added, retitled, moved or deleted.
- Keep the count table above the Index equal to the items here and in
  `BACKLOG.md`, in both files; update it whenever an item is added, deleted,
  promoted or parked.
- Screenshots go in `docs/todo/<n>-<slug>.png`, linked from the item.
- Split anything bigger than one sitting into items that ship alone.

## Implementing an item

1. Read the whole item and every file it names; check `git status` first.
2. If the code has drifted from the item, adapt and note it; if the item
   contradicts a newer decision, ask before building.
3. Do the Implementation steps in order.
4. Write the listed tests, plus any others the change needs.
5. Lint, format, update file headers and run every test group until clean
   (`./gradlew build`, then `./gradlew connectedDebugAndroidTest` on an
   emulator).
6. For visible changes, run the app and check it in the states the item names.
7. Update the listed docs; write the changelog line when committing.
8. Tick every Done when line, with evidence.
9. Delete the item, its Index line and its screenshots; add follow-up work as
   new items (here if it's planned, in `BACKLOG.md` if not).

## Template

```markdown
## <n>. <short imperative title>

**Why:** what happens today and what is wrong with it.
**Goal:** the result, as the user will see it.

### Behaviour
- One bullet per case, edge cases included.

### Out of scope
- What this item deliberately doesn't change.

### Implementation
1. `<path>`: what changes and why.

### Tests
- `<test file>`: each case and what it proves.

### Docs
- `<doc file>`: what to change. Changelog: "<line>".

### Done when
- [ ] Checkable result.
```

---

## 1. Back up the release keys to KeePass and delete the plain copies

`[Pending manual review]`

**Why:** the two minisign keys and the Android signing keystore were made on
the dev PC in `~/.release-keys`. The keystore's password is there only
GPG-encrypted, but the two minisign keys are still plain files until a backup
exists. Losing the Android keystore means no update can ever replace an
installed copy; losing both minisign keys means installed copies refuse every
update.
**Goal:** every key has a copy in the owner's KeePass, and no secret is left
in a plain file.

### Behaviour
- KeePass holds four entries, each with the file attached:
  `mkm-pocket-release-signing.key` (minisign, key id `3d8f30d673d498ba`),
  `mkm-pocket-release-backup.key` (minisign, key id `9e7b75b4bc3e580b`),
  `mkm-pocket-android-release.p12` (alias `mkm-pocket`, certificate
  SHA-256 `03:5B:54:A2:82:A5:9F:87:75:6C:C3:C9:9B:86:77:19:AD:8A:56:10:03:D3:70:23:7F:E7:95:CD:38:F0:66:DD`)
  and its password (decrypt with
  `gpg -d ~/.release-keys/mkm-pocket-android-release.pass.gpg`; the same
  password opens the store and the key).
- The backup minisign key lives **only** in KeePass afterwards.
- The `.gpg` files in `~/.release-keys` are never deleted: the release script
  needs them.

### Out of scope
- Rotating any key.

### Implementation
1. Attach the four files and the password to KeePass entries, save and
   close KeePass, reopen it and check each attachment opens.
2. Already done (2026-12-10): the signing key is GPG-encrypted in
   `~/.release-keys/mkm-pocket-release-signing.key.gpg`, and 0.1.0 was signed
   from it; its signature checks against the first key in `README.md`.
3. Delete the plain minisign keys:
   `shred -u -z -n 3 ~/.release-keys/mkm-pocket-release-signing.key ~/.release-keys/mkm-pocket-release-backup.key`.

### Done when
- [ ] KeePass holds all four entries and opens each.
- [ ] `ls ~/.release-keys/mkm-pocket-*` shows only `.key.gpg`, `.p12` and `.pass.gpg` files.

## 2. Check the Cardmarket sign-in on a real phone

`[Pending manual review]`

**Why:** every test runs against fake Cardmarket pages on a `.invalid` host
(no test may reach Cardmarket from the dev PC). Whether the real sign-in form
matches the fill script's field guesses, whether Cloudflare's bot check lets
the WebView through, and whether Cardmarket really keeps the session about
30 days (the owner's experience on the desktop) are only known on a phone.
**Goal:** on the owner's phone the app fills the real sign-in form, presses
**Log in** once by itself, and stays signed in across restarts.

### Behaviour
- After setup and a fingerprint, Cardmarket opens; its sign-in page gets the
  username, password and current code in the right fields and ticks
  "remember me", then the app presses **Log in** (at most once a day by
  itself, after the robot check when there is one) and the code step's
  button right after it. A wrong
  password brings the form back filled, and it is not pressed again that
  day.
- Closing and reopening the app (fingerprint again) shows Cardmarket still
  signed in.
- Adding a new fingerprint in Android settings makes the next unlock say the
  login must be entered again.
- On the code step the code is typed in by itself; if not, the bar shows
  **Enter code** and one tap (after tapping the field, if needed) puts it in.
- The chosen game's page (`/en/<Game>`) opens without Cardmarket asking for
  a game, and Cardmarket keeps the account's own language there (if it
  switches to English, the address needs the account's language: note it).
- **Desktop site** shows Cardmarket's full site (laid out 1280 pixels wide,
  same browser identity), and Cloudflare lets it through as it does the
  phone site. If the pages stay in their phone layout, Cardmarket picks its
  layout by user agent, not width: note it.
- A page that changes its address without loading (a step drawn by script)
  is filled and is the page unlocking returns to; Back passes over
  Cardmarket's game chooser once a game is chosen. The emulator can't show
  either: its fake pages (`loadDataWithBaseURL`) give the web view no
  address change and `data:` history entries.

### Implementation
1. Install the debug APK on the phone, set up the login (username, password,
   authenticator key from the authenticator app's export or Cardmarket's
   2FA setup page).
2. Sign in, close the app, reopen it next day; note how long the session
   lasts (if Cardmarket still asks after ~30 days, the app signs in again by itself).
3. If **Log in** isn't pressed by itself, read the reason in logcat
   (`adb logcat | grep sign_in_not_pressed`: `unsure` = not exactly one
   submit button, `waiting` = a robot check or a disabled button,
   `changed` = the fields don't hold the saved sign-in) and fix the `PRESS`
   script in `FillScripts.kt` against the saved form, with a `PressLogInTest`
   case. If a field isn't filled, save the form's HTML (Chrome's remote devtools,
   `chrome://inspect`) into `app/src/androidTest/assets/` as a fake page and
   fix `platform/.../browse/FillScripts.kt` against it, with a `FillTest` case.
4. Add a fingerprint, open the app, check the re-enter screen, remove it.
5. Sign out on Cardmarket and sign in again to reach the code step: check the
   code is typed in by itself, else that **Enter code** shows and works; if
   neither, save the code page's HTML as in step 3 and fix `FillScripts.kt`.
6. Pick a game, check the page and its language; turn **Desktop site** on
   and off.

### Done when
- [x] The real form is filled and pressed once by itself, and the owner is signed in (0.3.0, 2026-12-15).
- [ ] A wrong password brings the form back filled and not pressed again that day.
- [ ] The session survives an app restart.
- [ ] A new fingerprint asks for the login again.
- [ ] The code step gets the code by itself or with one tap of **Enter code**.
- [ ] The chosen game opens in the account's language.
- [x] The desktop site loads, past the robot check (0.3.0, 2026-12-15).

## 3. Update a phone from 0.1.0 to the next release

`[Pending manual review]`

**Why:** 0.1.0 is the first published release; the in-app update from one
real release to the next has only been tested against fake forges
(`UpdateTest`, `FakeForges`).
**Goal:** a phone with 0.1.0 finds the next release on GitHub or GitLab,
checks its signature and checksum, and installs it itself.

### Implementation
1. On the phone, uninstall any debug or test build (it is signed with another
   key) and install `mkm-pocket-0.1.0-android-universal-portable.apk` from a
   release page.
2. Publish the next release the usual way (`docs/development.md`, "Releases").
3. On the phone: **About › Check now** (0.1.0's menu), then **Install update**.
4. After the update the card game picker shows once; pick a game, then
   unlock as usual.

### Done when
- [ ] The phone updates itself from 0.1.0 to the next release.
- [ ] After the update, the saved sign-in still opens with the fingerprint.
- [ ] The picker shows once after the update and the chosen game's page opens.

## 4. Check every push and merge request in CI, with pinned actions

[Blocking for 1.0]

**Why:** CI runs only on a `v*` tag (`.github/workflows/release.yml`,
`.gitlab-ci.yml`), so a push to `main` or a merge request that breaks the
build, lint or a test is found only when a release is tagged. The GitHub
workflow also names its actions by a moving tag (`actions/checkout@v4`,
`actions/setup-java@v4`, `actions/attest-build-provenance@v2`,
`actions/upload-artifact@v4`, `actions/download-artifact@v4`): whoever
controls those tags controls code that runs with the release job's
`id-token: write` and `attestations: write`.
**Goal:** every push and merge request on GitHub and GitLab runs the same
checks and JVM tests as a release; every action is pinned to a full commit
SHA with its version in a comment.

### Behaviour
- A push to any branch and every pull/merge request runs `./gradlew --no-daemon build`
  (ktlint, detekt, source size, Android lint, every JVM test).
- No signing, no APK upload, no release on those runs; tags keep the release jobs as today.
- Codeberg gets no CI (its runners are FLOSS-only and time-limited).

### Out of scope
- Instrumented tests in CI (they need an emulator with a screen lock).
- Changing the release jobs beyond the pinning.

### Implementation
1. `.github/workflows/check.yml`: `on: push` (branches `**`) and
   `pull_request`; `permissions: contents: read`; one job on
   `ubuntu-24.04`: checkout, setup-java (temurin 21, gradle cache),
   `./gradlew --no-daemon build`.
2. `.github/workflows/release.yml` and `check.yml`: move every action to its
   current major first (`actions/setup-java@v5`, and the newest majors of
   checkout, upload-artifact, download-artifact and attest-build-provenance:
   the 0.1.0 run warned that `setup-java@v4` is deprecated and that the others
   still target Node.js 20), then replace every `uses: x@vN`
   by `uses: x@<40-char SHA> # vN.M.K`, the SHA of the release the tag points
   to today (`gh api repos/actions/checkout/git/ref/tags/v4.2.2` and so on;
   follow an annotated tag to its commit).
3. `.gitlab-ci.yml`: a `check` job on the same image with
   `rules: - if: $CI_PIPELINE_SOURCE == "merge_request_event"` and
   `- if: $CI_COMMIT_BRANCH`, running `./gradlew --no-daemon build`; pin the
   image by digest (`ghcr.io/cirruslabs/android-sdk:36@sha256:…`) in both jobs,
   and make both jobs fail unless `java -version` reports 21 (GitHub pins
   temurin 21; GitLab uses whatever JDK the image brings).
4. Push a throwaway branch to see both checks go green, then delete it.

### Tests
- The new workflows themselves: one green run on GitHub and on GitLab for a push and for a merge request.

### Docs
- `docs/development.md`, "Releases": the checks on every push and merge
  request, and how to bump a pinned SHA. No changelog line (CI only).

### Done when
- [ ] A push to a branch runs `build` on GitHub and GitLab, and it passes.
- [ ] `grep -rn "uses:" .github/workflows` shows only 40-character SHAs, and a run shows no deprecation warning.
- [ ] The GitLab image is pinned by digest, and both jobs check for JDK 21.
