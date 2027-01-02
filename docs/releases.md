# Releases

Glossarium follows [Semantic Versioning](https://semver.org/)
(`MAJOR.MINOR.PATCH`) and publishes signed APKs through GitHub Releases.

## Versioning

- **`versionName`** in `app/build.gradle.kts` is the release version and
  **must equal the Git tag** without its leading `v` (tag `v0.1.0` ↔
  `versionName = "0.1.0"`).
- **`versionCode`** is a strictly increasing positive integer. Increment it on
  every release, even for a patch: Android and Obtainium refuse to install an
  update with a lower or equal `versionCode`.
- Version bump rules:
  - **MAJOR**: incompatible changes or a major milestone.
  - **MINOR**: new features, backwards compatible.
  - **PATCH**: bug fixes, small improvements, compatible security fixes.
- Bump `versionName` and `versionCode` in the same pull request that prepares
  the release and merge it through the normal PR flow before tagging.
- **Every version bump PR includes the matching `CHANGELOG.md` section**
  (`## [X.Y.Z] - YYYY-MM-DD`), written for end users: what changed for them,
  with no internal/CI jargon. That section is the GitHub release body. The
  release job fails if the section is missing, so a tag cannot publish
  without user-facing notes. For versions after the first release, end the
  section with a
  `**Full Changelog**: https://github.com/cluf29/glossarium-android/compare/vPREV...vNEW`
  line.
- Keep the `versionCode = N` and `versionName = "X.Y.Z"` lines literal in
  `app/build.gradle.kts` (not in a version catalog): F-Droid reads them with a
  regular expression (see [`fdroid.md`](fdroid.md)).

## Pre-release candidate and internal smoke test

Before tagging a release, maintainers validate the exact signed APK that
would be published:

1. Trigger the CI workflow manually on `main` (`workflow_dispatch` — Actions
   → CI → Run workflow, or via the API). The `candidate` job runs on the
   self-hosted runner and:
   - builds `:app:assembleRelease` with the release keystore;
   - uploads the signed APK as artifact `glossarium-candidate` (retention
     14 days, file `glossarium-candidate.apk`);
   - writes `versionName` and the APK SHA-256 to the run summary.
   It creates no tag and no GitHub release; the `build` and `release` jobs do
   not run on `workflow_dispatch`.
2. Download the artifact and run the internal emulator smoke test on it
   (`scripts/test-apk-emulator.sh`, an internal script that is not part of the
   public branch): fresh boot, install, launch, sign-in against a test
   Nextcloud account, check logcat for `FATAL EXCEPTION`, capture screenshots.
3. Go/no-go: if the smoke test is green, tag the release commit (`vX.Y.Z`)
   and push the tag. If it fails, fix in a pull request and restart from
   step 1.

## Release checklist

1. The release commit is on `main` (merged via pull request, `Unit tests`
   green) and includes the user-facing `CHANGELOG.md` section for the new
   version.
2. Update `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt`
   for both locales (`fr`, `en-US`, at most 500 characters each). F-Droid
   uses these notes for the new version; pushing the release tag is enough
   for F-Droid to detect it (`UpdateCheckMode: Tags`, see
   [`fdroid.md`](fdroid.md)).
3. `versionName` matches the intended tag; `versionCode` is strictly greater
   than the previous release.
4. The signed release candidate passed the internal emulator smoke test
   (see above).
5. For a published release, the build is also **tested on a real device**
   against a Nextcloud server with the Glossarium app installed; do not tag
   untested commits.
6. Create and push an annotated tag on the release commit:
   ```bash
   git tag -a v0.1.0 -m "Glossarium 0.1.0"
   git push origin v0.1.0
   ```
7. The tag triggers the `release` workflow on the self-hosted runner: it
   extracts the matching `CHANGELOG.md` section as the release notes (failing
   if the section is missing), builds `:app:assembleRelease` signed with the
   release keystore, renames the APK to `glossarium-vX.Y.Z.apk`, and creates
   the GitHub release with those notes.
8. Publish the release on Zapstore with [`zsp publish`](https://github.com/zapstore/zsp),
   run from the project directory (it contains `zapstore.yaml`). Then run
   `zsp check` and confirm that the published `versionCode` is the new one.
   The public indexer follows the repository, but at an undocumented pace and
   not reliably: do not wait for it, publish every release by hand.
   The app is claimed (`ch.cluf.glossarium`, proof owner cluf29); set
   `SIGN_WITH` to the maintainer nsec before running `zsp publish`.

## When to release

- **Every change delivered on the public branch ships as a release**: code,
  dependency update or user documentation (PATCH for a fix or a dependency
  update, MINOR for a feature). No delivered change without a release.
- **Batch tested changes**: release a coherent set of changes once it has been
  tested on a device, rather than on every commit.
- **Security hotfix**: release immediately as a PATCH version when a security
  issue affects users.
- Small, frequent, tested releases are preferred over large releases.

## Signing policy

- Release APKs are signed with the project's release keystore. The keystore
  lives outside the repository (never committed) and its secrets are never
  written in the repository, an issue or a log.
- **The same keystore must be used for the entire lifetime of the app.**
  Android only accepts updates signed with the same certificate; changing the
  keystore would prevent Obtainium and existing installs from updating (users
  would have to uninstall and reinstall and sign in again).
- If the release signing properties are absent on the build machine,
  `assembleRelease` produces an unsigned APK and the release step must not be
  used. The release runner (`glossarium-vth`) has the keystore configured out
  of band (`~/.gradle/gradle.properties`, keys `glossarium.storeFile`,
  `glossarium.storePassword`, `glossarium.keyAlias`,
  `glossarium.keyPassword`). No signing secret is stored in GitHub.
- The release certificate SHA-256 fingerprint is published with the first
  signed release. Verify any published APK with
  `apksigner verify --print-certs glossarium-vX.Y.Z.apk`.

## Never re-tag a published release

Once a release and its tag are published, **never move, delete or re-push the
tag**. Obtainium and users rely on immutable releases; moving a tag creates
confusion, breaks checks and may trigger duplicate releases. If a published
release is wrong, publish a new PATCH version instead.

## Obtainium and F-Droid

- Obtainium tracks the GitHub repository
  `https://github.com/cluf29/glossarium-android` (deep link
  `obtainium://add/https://github.com/cluf29/glossarium-android`) and installs
  each new signed GitHub release.
- Because `versionCode` increases on every release and the signature never
  changes, updates install seamlessly over the previous version.
- Release asset name: `glossarium-vX.Y.Z.apk` (one APK per release).
- F-Droid signs its own source build with a different key; switching between
  the GitHub APK and the F-Droid build requires an uninstall/reinstall and a
  new sign-in. All lessons and progress live on Nextcloud, so no learning data
  is lost.
