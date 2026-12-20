<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.589686
+ Revised: 	2026/12/20 01:10:24.996175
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
| **3** | **8** |

Next item number: 5

## Index

- [1. Back up the release keys to KeePass and delete the plain copies](#1-back-up-the-release-keys-to-keepass-and-delete-the-plain-copies)
- [2. Find out how long Cardmarket keeps the app signed in](#2-find-out-how-long-cardmarket-keeps-the-app-signed-in)
- [4. Check every push and merge request on GitLab too](#4-check-every-push-and-merge-request-on-gitlab-too)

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
   (`./gradlew build`, then `ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest` on an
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

## 2. Find out how long Cardmarket keeps the app signed in

`[Pending manual review]`

**Why:** on the owner's phone Cardmarket ends the app's session after some
hours or a day (2026-12-19), while a desktop browser keeps it about 30 days.
The version after 0.3.0 changes three things that could be behind it or hide
it: it ticks a "stay signed in" box known only by its label, saves the
session's cookies whenever the app is left, and presses **Log in** again up
to 4 times a day. Cardmarket can't be opened from the dev PC, so only the
phone shows which one it was.
**Goal:** the owner opens the app and Cardmarket is signed in, every time,
without pressing anything.

### Implementation
1. On the phone, update to the version after 0.3.0 and use it for a few days.
2. With the phone on USB after a sign-in: `adb logcat -d | grep form_filled`.
   `stay_signed_in_box=ticked` means Cardmarket's form has the box and it is
   ticked: a session that still ends is Cardmarket's own limit, and signing
   in again by itself is the answer. `none` means the form has no such box,
   or one the script doesn't know: save the form's HTML (Chrome's
   `chrome://inspect`) and teach `stayName` or `stayLabel` in
   `platform/.../browse/FillScripts.kt` its name or label, with a `FillTest` case.
3. If the form is filled but not pressed, read why:
   `adb logcat -d | grep sign_in_not_pressed` (`unsure` = not exactly one
   submit button, `waiting` = a robot check or a disabled button, `changed` =
   the fields don't hold the saved sign-in). No such line: the limit of 4 a
   day, half an hour apart, held it back.
4. Once, with a wrong password saved: the form comes back filled and isn't
   pressed again. Save the right one after.

### Done when
- [ ] Opening the app shows Cardmarket signed in for several days running, with nothing pressed.
- [ ] A wrong password brings the form back filled and not pressed again within half an hour.

## 4. Check every push and merge request on GitLab too

[Blocking for 1.0]

**Why:** GitHub checks every push and pull request
(`.github/workflows/check.yml`), but GitLab runs only on a `v*` tag. A
`check` job could not be run on 2026-12-19: the account's free GitLab compute
minutes were used up, so the pipelines of v0.2.0, v0.2.1 and v0.3.0 failed
with `ci_quota_exceeded` before starting (GitHub built those releases). The
minutes are shared by all the owner's projects and come back on the first of
the month; they are never bought. One build took about 15 minutes on GitLab
(v0.1.0). The image is already pinned by digest and checked for JDK 21, and
the release build was proven in it on GitHub's runner.
**Goal:** GitLab runs the same checks as GitHub without using up the month's
minutes.

### Behaviour
- A push to `main` and every merge request runs `./gradlew --no-daemon build`
  (ktlint, detekt, source size, Android lint, every JVM test). Other branches
  are checked on GitHub only, to save minutes.
- No signing, no APK upload, no release on those runs; a tag keeps `release-build`.
- Codeberg gets no CI (its runners are FLOSS-only and time-limited).

### Out of scope
- Instrumented tests in CI (they need an emulator with a screen lock).
- Paid minutes.

### Implementation
1. From 2027-01-01, look that minutes are back: GitLab, the user's Usage
   Quotas page, Pipelines.
2. `.gitlab-ci.yml`: move the image and the JDK check to a hidden `.jdk21`
   job both jobs extend, and add a `check` job with
   `rules: - if: $CI_PIPELINE_SOURCE == "merge_request_event"` and
   `- if: $CI_COMMIT_BRANCH == $CI_DEFAULT_BRANCH`, running
   `./gradlew --no-daemon build`.
3. Prove it on a throwaway branch with a merge request, then delete the branch.

### Tests
- One green GitLab run for a merge request and one for `main`.

### Docs
- `docs/development.md`, "Checks on every push": GitLab's part. No changelog line (CI only).

### Done when
- [ ] A merge request and a push to `main` run `build` on GitLab, and it passes.
