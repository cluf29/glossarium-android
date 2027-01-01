# Glossarium

Android student companion for the [Glossarium](https://github.com/cluf29/glossarium)
Nextcloud app: practise English–French vocabulary with short daily quiz
sessions and spaced repetition, using a notebook shared by a parent or teacher.

All lessons, words and progress live on your Nextcloud server. The app is
**online only** and stores no content locally: no database, no cache, no sync
queue. It signs in with your Nextcloud account through **Login Flow v2** and
keeps only the resulting app password, encrypted at rest with an Android
Keystore key. No ads, no analytics, no tracking. Open source under
**AGPL-3.0-only**.

## Status (v0.1.0 in progress)

The v0.1.0 development is split into four steps; this repository currently
contains **step 1**:

- Gradle / Kotlin / Jetpack Compose (Material 3) project, single `:app` module,
  `applicationId ch.cluf.glossarium`, minSdk 26, targetSdk 36, compileSdk 37.2,
  French interface following the system light/dark theme.
- **Nextcloud sign-in** with Login Flow v2: the user enters the server URL
  (HTTPS only, no server hard-coded), the system browser opens the Nextcloud
  login/authorisation page, and the app polls the Login Flow endpoint until
  access is granted (HTTP 404 means still waiting).
- **Encrypted app password**: stored in `SharedPreferences("glossarium_prefs")`
  encrypted with AES-256-GCM using a non-exportable key in the Android Keystore
  (`enc:v1:` prefix, IV + ciphertext in Base64). URL and login name stay in
  clear (not secrets). Android backup and device transfer are disabled.
- Minimal HTTP client (`HttpURLConnection` + `org.json`, no third-party HTTP or
  serialization library): Basic auth with login + app password, header
  `OCS-APIRequest: true`, 10 s connect / 30 s read timeouts, response size caps,
  TLS from the system trust store only, redirects disabled.
- After sign-in the app calls `GET /api/v1/home` and shows the server response
  (temporary home preview); a `401` clears the stored credentials and returns
  to the sign-in screen. Signing out clears everything.

The student home screen, quiz, lessons, words and text-to-speech arrive in the
next steps.

## Architecture

A single Gradle module `app`, Kotlin + Jetpack Compose (Material 3), no
third-party HTTP, serialization, DI or database library.

```
app/src/main/java/ch/cluf/glossarium/
├── MainActivity.kt              Compose entry point
├── GlossariumApp.kt             Application: initialises AppContainer
├── AppContainer.kt              singleton prefs + Nextcloud client factory
├── data/api/                    ApiFailure (error classes)
├── data/net/                    GlossariumClient, LoginFlowParser, HttpRules
├── settings/                    AppPrefs, SecretCipher, ConnectionState
└── ui/                          AppRoot, theme, screens (Login, HomePreview)
```

- `GlossariumClient` targets `{server}/index.php/apps/glossarium/api/v1`;
  Login Flow v2 targets `{server}/index.php/login/v2`.
- Login Flow parsing and origin checks are pure: `login`, `poll.endpoint` and
  `server` must be exactly the same HTTPS origin (scheme, host, port) as the
  URL entered by the user; the stored URL is always the user-entered one.
- `ApiFailure` classifies failures: offline, `401` (revoked app password),
  `403`/`404`/`400` with the server message, `5xx`, HTML instead of JSON
  (Glossarium app disabled on the instance) and unexpected statuses.

## Build and tests

Prerequisites: JDK 17 and Android SDK with platform **API 37.2**
(`platforms;android-37.2`) and `build-tools;36.0.0`.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/Android/Sdk
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.
Install on a connected device or emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The Gradle wrapper (9.9.4) is bundled and pinned by
`distributionSha256Sum`. Versions: AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0,
Compose BOM 2026.12.00, `core-ktx` 1.20.0, `activity-compose` 1.13.1,
`coroutines` 1.11.0; `compileSdk = 37` (`compileSdkMinor = 2`),
`targetSdk = 36`, `minSdk = 26` (Android 8.0). `local.properties`
(`sdk.dir=...`) is not versioned.

Dependencies are locked in `app/gradle.lockfile`; regenerate it after a
dependency change with `./gradlew :app:dependencies --write-locks`.

## Installation

- **GitHub release**: download the APK from
  [the latest release](https://github.com/cluf29/glossarium-android/releases/latest)
  once v0.1.0 is published (signed release APK, same signature for life for
  updates).
- **Obtainium**: paste `https://github.com/cluf29/glossarium-android` into
  *Add App*.
- **F-Droid**: metadata is prepared in `fastlane/` and
  [`docs/fdroid.md`](docs/fdroid.md).
- **Zapstore**: manifest in `zapstore.yaml`.

Release versioning and signing policy are documented in
[`docs/releases.md`](docs/releases.md).

## Privacy and security

- **HTTPS only**: `usesCleartextTraffic="false"`, server URL must start with
  `https://`, TLS trusts the system trust store only (no self-signed
  certificates), automatic redirects are disabled.
- **No secrets in the repository**: no server instance, account or keystore is
  hard-coded or committed; signing properties live outside the repository in
  `~/.gradle/gradle.properties`.
- **Encrypted app password**: AES-256-GCM with a non-exportable Android
  Keystore key; Android backup and device transfer are disabled.
- **Logout** clears the URL, login name, app password and linked flag. The app
  password stays listed in Nextcloud (Settings → Security) until it is revoked
  there manually.
- Dependencies are locked in `app/gradle.lockfile` and scanned by
  `osv-scanner` in CI; Dependabot watches declared dependencies and GitHub
  Actions.

## Contributing

Contributions are welcome! Open an issue first for non-trivial changes, then
open a pull request against `main`. User-visible changes update `CHANGELOG.md`.

## License

Glossarium is distributed under the **GNU Affero General Public License v3.0**
(`AGPL-3.0-only`). See the full text in [`LICENSE`](LICENSE).
