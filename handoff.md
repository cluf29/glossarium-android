# Handoff courant — glossarium-mobile

## 2027-01-01 — v0.1.0 signée publiée, prête à tester

- **Décision Lucas** : app **étudiante uniquement**, 100 % Nextcloud (Login
  Flow v2, contenu via le carnet partagé, aucun contenu local).
- **Cadrage** : `06-decisions/2027-01-01-cadrage-v2.md`.
- **Code** : étapes 1-3 livrées (`e90de45`, `2ba1df2`, `ee6eaa2`) — 100 tests
  JVM, lint 0 erreur. Login Flow v2, Accueil, Quiz (QCM/saisie, re-test,
  récap), Écouter (TTS en-GB), Mes leçons, Mes mots, Réglages.
- **Release** : keystore `~/.config/glossarium/release.keystore` (props
  `glossarium.*` dans `~/.gradle/gradle.properties`, voir
  `notes/release-keystore.md`) ; APK signé
  (`sha256 3f9d2077…1b52`, cert `9d4168ff…e389`) ; tag `v0.1.0` ;
  GitHub `cluf29/glossarium-android` release `v0.1.0` avec l'APK
  `glossarium-v0.1.0.apk`.
- **À faire par Lucas (laptop)** : sauvegarde pass du keystore (commandes dans
  `notes/release-keystore.md`), runner GitHub Actions self-hosted
  `glossarium-vth`.
- **À faire** : recette téléphone (installation de l'APK, connexion avec
  `eleve`, session de quiz) ; plus tard collecte de retours.

### Handoffs précédents

Voir `handoff_history.md`.
