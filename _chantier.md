---
statut: actif
prochaine_action: "Faire tester la v1.3.0 (examen sans Écouter avant la réponse) à Lucas"
maj: 2027-01-02
session: ses_d2a9e8665ffersnRx2qFXap5YI
---

# Chantier glossarium-mobile

Application Android cliente de l'app Nextcloud `glossarium` (vocabulaire
anglais-français, répétition espacée). Décision Lucas 2027-01-01 :
« manque plus que l'application android » → v2 du chantier glossarium.

## Contexte

- **Décision Lucas 2027-01-01** : app **uniquement en mode « étudiant »** (pas
  d'écran de gestion : ni éditeur, ni import, ni partage) et **basée sur
  Nextcloud** — connexion avec le compte Nextcloud de l'élève (Login Flow v2),
  contenu 100 % côté serveur via le carnet partagé, aucun contenu local.
- API prête et déployée : `~/projets/glossarium` (v1.0.0, instance familiale)
  — `/api/v1/home`, `/lessons`, `/lessons/{id}`, `/sessions`,
  `/sessions/{id}`, `/sessions/{id}/answers`, `/progress`.
- Modèles de pipeline Android cluf29 : `~/projets/armarium-mobile/`
  (Kotlin/Compose, Login Flow v2, releases signées, fastlane, Zapstore) et
  `~/projets/cave-a-vin-mobile/`.
- Identité dev : GitHub `cluf29`, dépôt `cluf29/glossarium-android` (créé le
  2027-01-01, public, AGPL-3.0-only) ; remote local `github` + helper
  credential configurés.
- Cadrage v2 : `06-decisions/2027-01-01-cadrage-v2.md` (proposé) — app
  étudiante uniquement, 100 % Nextcloud, en ligne, Kotlin/Compose, Login
  Flow v2, 4 étapes.
- Avancement : **étape 1 livrée** le 2027-01-01 (commit `e90de45`, poussé) —
  socle Gradle/Compose, CI, Login Flow v2, 39 tests JVM, APK debug. **Étape 2
  livrée** (`2ba1df2`) — accueil, quiz QCM/saisie, Écouter, resync ; 82 tests
  JVM. **Étape 3 livrée** (`ee6eaa2`) — Mes leçons, Mes mots, réglages, 100
  tests JVM. **Étape 4 (v0.1.0) livrée** : keystore créé
  (`~/.config/glossarium/release.keystore`), APK release signé, tag `v0.1.0`,
  release GitHub `cluf29/glossarium-android` + APK
  (`glossarium-v0.1.0.apk`). Reste : recette téléphone (Lucas), sauvegarde
  pass du keystore, runner `glossarium-vth`.
- **2027-01-01 — bug connexion (v0.1.0) et fix v0.1.1** : sur téléphone, la
  connexion échoue après l'autorisation — diagnostic logs serveur : l'app ne
  POSTait jamais `/login/v2/poll` (le polling ne repartait pas au retour du
  navigateur). Fix (`5960c0b`) : flow persisté, poll immédiat sur ON_RESUME,
  bouton « J'ai autorisé — continuer ». Relâché en `v0.1.1` (APK signé
  `glossarium-v0.1.1.apk`, 111 tests JVM). **Recette réelle Lucas : OK** —
  connexion Login Flow et app validées sur téléphone le 2027-01-01.
- **v1.0.0 (2027-01-01)** : étape 4 du cadrage v1.0 livrée (`b0c950f`) —
  dictée (TTS), examen de leçon, ludique (XP, niveau, série, Coco, badges),
  versionCode 3 ; 134 tests JVM ; APK signé `glossarium-v1.0.0.apk` publié
  (release `v1.0.0` de `cluf29/glossarium-android`).
- **Audit sécurité 2027-01** (rapport :
  `~/projets/glossarium/notes/audit-securite-2027-01.md`) : note keystore
  sortie du dépôt public (`10d65b5`, déplacée en `99-sensitive/`),
  identifiants réels retirés des docs (`10d65b5`) ; historique publié encore
  porteur (décision Lucas : réécriture ou non).

- **v1.1.0 (2027-01-01)** : verrou d'examen — message de verrou sur l'Accueil
  (`gate`), leçons verrouillées dans « Mes leçons », échec = leçon à refaire,
  révision toujours lançable sous verrou (`d7420c9`, 143 tests JVM,
  versionCode 4, APK `glossarium-v1.1.0.apk`, release `v1.1.0`).
- **Runner CI `glossarium-vth` (2027-01-01)** : enregistré sur `agent-vth`
  (répertoire `~/projets/ops/ci-runner/github-runner-glossarium`, service
  systemd utilisateur) ; `build`/`release`/`candidate` tournent — run 22 :
  `Debug APK` vert sur `glossarium-vth`. Runbook :
  `05-runbooks/runner-glossarium-vth.md`. Le job `release` accepte aussi les
  titres `## <version>` du CHANGELOG.
- **v1.2.0 (2027-01-01)** : rappel quotidien (notification locale, réglage
  heure/désactivation, Android 13+ `POST_NOTIFICATIONS`), sécurité
  (`login_flow_token` chiffré, `SecretCipher` strict, R8 `isMinifyEnabled`,
  actions CI épinglées par SHA), versionCode 5. **Release publiée par la CI**
  (`Signed release` sur `glossarium-vth`) — APK 1,9 Mo (R8), 160 tests JVM.
- **Zapstore (2027-01-02)** : claim C1 signé via le wizard `zsp` (identité
  cluf29, `~/.config/glossarium/nostr.nsec`, 0600) ; `zsp check` →
  `listed: true`, `proof` cluf29 valide jusqu'au 2029-01-01,
  `published_version_code: 5` (v1.2.0). Fiche :
  https://zapstore.dev/apps/ch.cluf.glossarium. Les prochaines releases se
  publient avec `SIGN_WITH="$(cat ~/.config/glossarium/nostr.nsec)" zsp
  publish --skip-preview` puis `zsp check`.
- **v1.3.0 (2027-01-02)** : en examen uniquement, plus de bouton Écouter sur
  l'énoncé ni de lecture automatique TTS à l'apparition de la question ;
  l'instruction de dictée devient une saisie sans « Écoute » ; l'écoute du mot
  reste l'indice dans le feedback après la réponse (et dans le résumé). Session
  quotidienne inchangée. Logique extraite dans `QuestionHints` (8 tests JVM
  ajoutés, 168 tests JVM verts), versionCode 6. Release `v1.3.0` publiée par
  la CI (`Signed release` sur `glossarium-vth`) — APK signé
  `glossarium-v1.3.0.apk` (1,9 Mo), commit `a42b6f7`. Zapstore :
  `zsp publish` + `zsp check` → `listed: true`, `published_version_code: 6`.

## Références

- `~/projets/glossarium/` — app Nextcloud, API et cadrage v1.
- `~/projets/armarium-mobile/AGENTS.md` — modèle Android cluf29.
