# Changelog

All notable user-visible changes to Glossarium are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/).

## 0.1.1 — 2027-01-01

### Fixed

- **Nextcloud sign-in** (Login Flow v2): sign-in now completes after granting
  access in the browser. The pending connection is kept when the app goes to
  the background or is recreated, the app checks the authorisation as soon as
  you return to it, and a “I have authorised — continue” button triggers the
  check immediately.

## 0.1.0 — 2027-01-01

First release: the student companion app for Glossarium (Nextcloud).

### Added

- **Nextcloud sign-in** (Login Flow v2): enter your Nextcloud server address,
  sign in in your browser, and the app receives an app password — no password
  is typed into the app. The app password is encrypted on the phone with an
  Android Keystore key; signing out erases the connection.
- **Accueil** — the "Aujourd'hui" card: words to review, new words, current
  lesson and progress, big Start / Continue button, "Tout est à jour" state.
- **Quiz** — daily session served by the server: multiple-choice EN→FR, typed
  FR→EN, feedback with the expected answer, retry of missed words, session
  summary; leave and resume at any time (the queue lives on the server).
- **Écouter** — English pronunciation (en-GB) through Android text-to-speech
  on questions, feedback and word lists; never graded, hidden when no English
  voice is available.
- **Mes leçons** — lesson list with seen/total and to-review counts, current
  lesson highlighted.
- **Mes mots** — all accessible words grouped by lesson with a readable state
  (to review / learning / known / to discover), translation and Écouter.
- **Réglages** — connected server and account, sign out, version, licence.
- **French interface** with a Material 3 theme that follows the system light
  and dark mode.
- **Release pipeline**: JVM unit tests, dependency vulnerability scan, signed
  GitHub release workflow, F-Droid metadata (`fastlane/`) and Zapstore
  manifest.
