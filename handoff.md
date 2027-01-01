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
  `99-sensitive/release-keystore.md`) ; APK signé
  (`sha256 3f9d2077…1b52`, cert `9d4168ff…e389`) ; tag `v0.1.0` ;
  GitHub `cluf29/glossarium-android` release `v0.1.0` avec l'APK
  `glossarium-v0.1.0.apk`.
- **v0.1.1** (`5960c0b`) : corrige la connexion Login Flow qui n'aboutissait
  pas après l'autorisation dans le navigateur (aucun `POST /login/v2/poll`).
  Flow persisté, poll immédiat sur ON_RESUME, bouton « J'ai autorisé —
  continuer ». APK `glossarium-v0.1.1.apk` publié (release v0.1.1).
  **Recette réelle Lucas : OK** (connexion + app) le 2027-01-01.
- **À faire par Lucas (laptop)** : sauvegarde pass du keystore (commandes dans
  `99-sensitive/release-keystore.md`), runner GitHub Actions self-hosted
  `glossarium-vth`.
- **À faire** : retours d'usage ; ajouter les unités suivantes du manuel au
  programme glossarium (`99-sensitive/programme-more-8e.json`).

### Handoffs précédents

Voir `handoff_history.md`.
