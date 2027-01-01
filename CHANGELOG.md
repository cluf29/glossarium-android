# Changelog

All notable user-visible changes to Glossarium are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

- **Nextcloud sign-in** (Login Flow v2): enter your Nextcloud server address,
  sign in in your browser, and the app receives an app password — no password
  is typed into the app. The app password is encrypted on the phone with an
  Android Keystore key; signing out erases the connection.
- **Server check**: after sign-in, the app calls the Glossarium API
  (`GET /api/v1/home`) and shows the server response on a temporary home
  screen. An expired or revoked access returns to the sign-in screen with a
  clear message.
- **French interface** with a Material 3 theme that follows the system light
  and dark mode.
- **Release pipeline**: JVM unit tests, dependency vulnerability scan, signed
  GitHub release workflow, F-Droid metadata (`fastlane/`) and Zapstore
  manifest.
