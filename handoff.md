# Handoff courant — glossarium-mobile

## 2027-01-02 — v1.3.0 publiée (examen sans écoute avant la réponse)

- **App** : Android étudiante (Kotlin/Compose), 100 % Nextcloud (Login Flow
  v2), 168 tests JVM, version 1.3.0 / versionCode 6.
- **Dernières versions** : v0.1.0 → v0.1.1 (fix Login Flow) → v1.0.0 (examen,
  dictée, ludique) → v1.1.0 (verrou d'examen) → v1.2.0 (rappel quotidien +
  sécurité) → **v1.3.0** (en examen : plus de bouton Écouter ni de lecture
  automatique TTS sur l'énoncé, instruction de dictée sans « Écoute » ;
  l'écoute du mot reste l'indice dans le feedback après la réponse ; session
  quotidienne et résumé inchangés).
- **Release** : APK signé `glossarium-v1.3.0.apk` (1,9 Mo), publié par la CI
  (`Signed release` sur le runner self-hosted `glossarium-vth`, agent-vth).
  Certificat SHA-256 `9d4168ff…e389`. Keystore et props hors dépôt
  (`99-sensitive/release-keystore.md`).
- **Zapstore** : `zsp publish --skip-preview` fait, `zsp check` → `listed:
  true`, `published_version_code: 6`.
- **Runner** : `~/projets/ops/ci-runner/github-runner-glossarium` + service
  systemd utilisateur sur agent-vth — voir `05-runbooks/runner-glossarium-vth.md`.
- **Prochaine action** : faire tester la v1.3.0 à Lucas (examen sans Écouter
  avant la réponse, feedback avec Écouter).
- **Dépôt** : `cluf29/glossarium-android` (`main` = publiée), CI GitHub
  Actions (tests, OSV), Dependabot retiré (zéro mail).

### Handoffs précédents

Voir `handoff_history.md`.
