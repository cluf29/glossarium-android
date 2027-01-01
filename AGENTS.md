# glossarium-mobile

Application Android (Kotlin / Jetpack Compose) cliente de l'app Nextcloud
`glossarium` : vocabulaire anglais-français pour enfant avec répétition
espacée (sessions de quiz, progression, leçons partagées). AGPL-3.0-only.

## Où sont les outils

- **API** : app Nextcloud `glossarium` — `~/projets/glossarium`, REST
  `/index.php/apps/glossarium/api/v1/` (auth Basic app password + header
  `OCS-APIRequest: true`), Login Flow v2 Nextcloud côté Android.
- **Modèles Android cluf29** : `~/projets/armarium-mobile/` (pipeline complet :
  Gradle/Kotlin/Compose, CI, releases signées, fastlane, Zapstore, keystore) et
  `~/projets/cave-a-vin-mobile/`.
- Instance : Nextcloud privée de la famille — URL et comptes réels **hors
  dépôt** (voir `~/lus-ops/`). Dépôt public : ne jamais les écrire ici.

## Règles

- Aucune donnée réelle ni secret dans le dépôt (ni keystore).
- Docs publiques en anglais ; docs internes (ce dossier) en français.
- Chaque modification livrée = une release (versionCode / versionName,
  CHANGELOG, tag, release GitHub) — même règle que armarium-mobile.
- Le programme (leçons) est construit par l'agent, pas par l'utilisateur.
