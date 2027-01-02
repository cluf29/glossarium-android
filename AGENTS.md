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
- **Chaque modification livrée = une release** (versionCode / versionName,
  CHANGELOG, tag annoté, release GitHub), puis **publication manuelle sur
  Zapstore** avec `zsp publish` (`zapstore.yaml` à la racine, `zsp check` pour
  confirmer le `versionCode` publié) — l'indexer public ne reprend pas les
  releases de façon fiable, ne pas l'attendre (même règle que Vinarium).
  L'app n'est pas encore revendiquée sur Zapstore (`zsp check` → `listed:
  false`) : le claim C1 est une étape unique de Lucas.
- Le programme (leçons) est construit par l'agent, pas par l'utilisateur.
