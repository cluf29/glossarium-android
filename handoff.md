# Handoff courant — glossarium-mobile

## 2027-01-01 — v1.2.0 publiée par la CI, à tester par Lucas

- **App** : Android étudiante (Kotlin/Compose), 100 % Nextcloud (Login Flow
  v2), 160 tests JVM, version 1.2.0 / versionCode 5.
- **Dernières versions** : v0.1.0 → v0.1.1 (fix Login Flow) → v1.0.0 (examen,
  dictée, ludique) → v1.1.0 (verrou d'examen) → **v1.2.0** (rappel quotidien
  par notification locale + sécurité : `login_flow_token` chiffré,
  `SecretCipher` strict, R8 `isMinifyEnabled`, actions CI épinglées).
- **Release** : APK signé `glossarium-v1.2.0.apk` (1,9 Mo), publié par la CI
  (`Signed release` sur le runner self-hosted `glossarium-vth`, agent-vth).
  Certificat SHA-256 `9d4168ff…e389`. Keystore et props hors dépôt
  (`99-sensitive/release-keystore.md`).
- **Runner** : `~/projets/ops/ci-runner/github-runner-glossarium` + service
  systemd utilisateur sur agent-vth — voir `05-runbooks/runner-glossarium-vth.md`.
- **Prochaine action** : faire tester la v1.2.0 à Lucas (rappel dans
  Réglages, dictée en session quotidienne).
- **Dépôt** : `cluf29/glossarium-android` (`main` = publiée), CI GitHub
  Actions (tests, OSV), Dependabot retiré (zéro mail).

### Handoffs précédents

Voir `handoff_history.md`.
