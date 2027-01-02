# Changelog

All notable user-visible changes to Glossarium are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.3.0] - 2027-01-02

### Changed

- **Exams without listening** — during an exam, the English word is no longer
  read aloud or offered with Écouter before you answer: you rely on the French
  translation and what you have learned. After your answer, the feedback still
  shows the right answer and lets you listen to the word, so a mistake comes
  with its pronunciation hint. Daily sessions are unchanged: Écouter and the
  automatic dictation read stay available.

**Full Changelog**: https://github.com/cluf29/glossarium-android/compare/v1.2.0...v1.3.0

## [1.2.0] - 2027-01-01

### Added

- **Daily reminder** — optional local notification every day at the time you
  choose (18:00 by default), set in Réglages: “Ta leçon t’attend” opens the app
  when tapped. The reminder is restored after restarting the phone and turned
  off when disabled.

### Security

- **Hardened storage** — the temporary connection token is now encrypted on
  the phone like the app password, and stored secrets that lack the encrypted
  format are refused. Release builds are now optimised (smaller APK).

**Full Changelog**: https://github.com/cluf29/glossarium-android/compare/v1.1.0...v1.2.0

## [1.1.0] - 2027-01-01

### Added

- **Exam lock** — lessons now follow a path: once every word of a lesson has
  been seen, its exam must be passed before the next lesson's new words
  unlock. Home shows the exam to take (“Réussis l’examen de … pour débloquer
  la leçon suivante”) and resumes are still counted, and Mes leçons marks
  locked lessons “Réussis d’abord l’examen de la leçon précédente”.
- **Retry tomorrow** — when a lesson's exam cannot be retaken until the next
  day, Home shows “Examen à retenter demain” with the retry date and no
  action button.

### Changed

- **Failed exam** — a failed exam resets the lesson: the result screen now
  tells the student to redo the lesson's words in the daily session before
  retaking the exam, instead of “retry tomorrow”.

### Compatibility

- New server fields (`gate`, `locked`) are optional: everything still works
  against a 1.0.x server.

## [1.0.0] - 2027-01-01

### Added

- **Lesson exams** — once every word of a lesson has been seen, take a
  writing-only exam (listening dictation and typed translation, no multiple
  choice) from the new “Examen prêt” card on Home or the Exam button in
  Mes leçons. 80 % of first-try answers validates the lesson (badge kept for
  good); below that, the exam can be retried tomorrow and the missed words
  come back in the next daily session.
- **Dictation** — the English word is read aloud by text-to-speech (en-GB),
  played once automatically and replayable with the Écouter button. The
  English word is never shown on screen: the French translation is the hint,
  and the question stays playable without a speech engine.
- **Exam result screen** — score and percentage, pass mark, validated badge
  (or “Encore réussi !”), retry-tomorrow message, missed words with Écouter,
  and buttons back to Mes leçons or Home.
- **Rewards** — level and name with an XP progress bar, daily streak 🔥,
  badges, Coco the parrot 🦜 with encouraging messages, and varied feedback
  titles. XP gained, level bar, streak and Coco also appear at the end of
  daily sessions and exams. Subtle Compose animations, no sound.
- **Mes leçons** — validated lesson counter and per-lesson exam state:
  locked, ready, continue, retry tomorrow (with date) or validated.
- **Accueil** — gamification block (Coco, level, XP bar, streak, badges) and
  the ready-exam card; everything still works against a 0.1.x server.

## [0.1.1] - 2027-01-01

### Fixed

- **Nextcloud sign-in** (Login Flow v2): sign-in now completes after granting
  access in the browser. The pending connection is kept when the app goes to
  the background or is recreated, the app checks the authorisation as soon as
  you return to it, and a “I have authorised — continue” button triggers the
  check immediately.

## [0.1.0] - 2027-01-01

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
