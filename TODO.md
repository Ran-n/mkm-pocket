<!--
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/01 10:18:08.589686
+ Revised: 	2026/12/10 14:10:18.203546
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
| **4** | **2** |

Next item number: 5

## Index

- [1. Back up the release keys to KeePass and delete the plain copies](#1-back-up-the-release-keys-to-keepass-and-delete-the-plain-copies)
- [2. Check the Cardmarket sign-in on a real phone](#2-check-the-cardmarket-sign-in-on-a-real-phone)
- [3. Publish the first release and update a phone from N to N+1](#3-publish-the-first-release-and-update-a-phone-from-n-to-n1)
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
2. Check the signing key matches the app:
   `./gradlew -q :tools:sign:installDist`, then
   `tools/sign/build/install/mkm-pocket-sign/bin/mkm-pocket-sign public ~/.release-keys/mkm-pocket-release-signing.key`
   prints the first key in `README.md`.
3. Encrypt the signing key for unattended signing:
   `gpg -e -r AA4C66BE276AA0D8D95F003D11705FC643951387 -o ~/.release-keys/mkm-pocket-release-signing.key.gpg ~/.release-keys/mkm-pocket-release-signing.key`,
   then check `gpg -d … | b3sum` equals `b3sum` of the plain file.
4. Delete the plain minisign keys:
   `shred -u -z -n 3 ~/.release-keys/mkm-pocket-release-signing.key ~/.release-keys/mkm-pocket-release-backup.key`.

### Done when
- [ ] KeePass holds all four entries and opens each.
- [ ] `ls ~/.release-keys/mkm-pocket-*` shows only `.key.gpg`, `.p12` and `.pass.gpg` files.

## 2. Check the Cardmarket sign-in on a real phone

`[Pending manual review]`

**Why:** every test runs against fake Cardmarket pages on a `.invalid` host
(no test may reach Cardmarket from the dev PC). Whether the real sign-in form
matches the fill script's field guesses, whether Cloudflare's bot check lets
the WebView through, and how long Cardmarket keeps the session are only
known on a phone.
**Goal:** on the owner's phone the app fills the real sign-in form, the owner
taps **Log in** and stays signed in across restarts.

### Behaviour
- After setup and a fingerprint, Cardmarket opens; **Fill sign-in** puts the
  username, password and current code in the right fields and ticks
  "remember me"; nothing is submitted.
- Closing and reopening the app (fingerprint again) shows Cardmarket still
  signed in.
- Adding a new fingerprint in Android settings makes the next unlock say the
  login must be entered again.

### Implementation
1. Install the debug APK on the phone, set up the login (username, password,
   authenticator key from the authenticator app's export or Cardmarket's
   2FA setup page).
2. Sign in, close the app, reopen it next day; note how long the session
   lasts (if Cardmarket still asks after ~30 days, the fill makes that one tap).
3. If a field isn't filled, save the form's HTML (Chrome's remote devtools,
   `chrome://inspect`) into `app/src/androidTest/assets/` as a fake page and
   fix `platform/.../browse/LoginFiller.kt` against it, with a `FillTest` case.
4. Add a fingerprint, open the app, check the re-enter screen, remove it.

### Done when
- [ ] The real form is filled in one tap and the owner signs in.
- [ ] The session survives an app restart.
- [ ] A new fingerprint asks for the login again.

## 3. Publish the first release and update a phone from N to N+1

`[Pending manual review]`

**Why:** the app looks for updates on GitHub and GitLab; until a release
is published there, no phone can update itself.
**Goal:** a tag gives a signed APK with `.b3` and `.minisig`, the server
offers it, and the phone installs it itself.

### Implementation
1. Create the repositories (GitHub, GitLab, Codeberg; ask visibility) and push.
2. The first release keeps `mkmPocketVersion=0.1.0`: promote the changelog's
   `[Unreleased]`, commit, tag `v0.1.0` and push the tag (the forges' CI makes
   a draft release with the unsigned APK and its attestation).
3. On the dev PC, from the tag's checkout:
   `packaging/android/sign-release.sh` (signs the APK with the release
   keystore, writes `dist/mkm-pocket-<version>-android-universal-portable.apk`
   with its `.b3` and `.minisig`; asks for the GPG passphrase).
4. Attach the three files to each forge's draft release and publish it.
5. Install version N on the phone, publish N+1, open **About ›
   Check now**, update.

### Done when
- [ ] The phone updates itself from N to N+1.
- [ ] The release is on the three forges with its `.b3` and `.minisig`.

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
2. `.github/workflows/release.yml` and `check.yml`: replace every `uses: x@vN`
   by `uses: x@<40-char SHA> # vN.M.K`, the SHA of the release the tag points
   to today (`gh api repos/actions/checkout/git/ref/tags/v4.2.2` and so on;
   follow an annotated tag to its commit).
3. `.gitlab-ci.yml`: a `check` job on the same image with
   `rules: - if: $CI_PIPELINE_SOURCE == "merge_request_event"` and
   `- if: $CI_COMMIT_BRANCH`, running `./gradlew --no-daemon build`; pin the
   image by digest (`ghcr.io/cirruslabs/android-sdk:36@sha256:…`) in both jobs.
4. Push a throwaway branch to see both checks go green, then delete it.

### Tests
- The new workflows themselves: one green run on GitHub and on GitLab for a push and for a merge request.

### Docs
- `docs/development.md`, "Releases": the checks on every push and merge
  request, and how to bump a pinned SHA. No changelog line (CI only).

### Done when
- [ ] A push to a branch runs `build` on GitHub and GitLab, and it passes.
- [ ] `grep -rn "uses:" .github/workflows` shows only 40-character SHAs.
- [ ] The GitLab image is pinned by digest.
