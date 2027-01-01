# Runner GitHub Actions self-hosted `glossarium-vth` (laptop)

Statut 2027-01-01 : **pas encore enregistré** → les jobs `build`, `release`
et `candidate` du workflow `ci.yml` restent `queued` (les jobs `test` et
`security` tournent sur `ubuntu-latest`).

Le runner doit tourner sur le **laptop** (plan de contrôle) : il lui faut le
JDK 17 (`~/.local/share/jdk-17.0.21.1+2`), le SDK Android (`~/Android/Sdk`) et
les propriétés de signature (`~/.gradle/gradle.properties`, clés
`glossarium.*` — hors dépôt, voir `99-sensitive/release-keystore.md`).

## Enregistrement (une fois)

1. Jeton d'enregistrement (expire 1 h) :
   ```
   curl -s -X POST -H "Authorization: Bearer $(cat ~/.config/github-tokens/cluf29-boil-my-egg)" \
     https://api.github.com/repos/cluf29/glossarium-android/actions/runners/registration-token
   ```
2. Sur le laptop :
   ```
   mkdir -p ~/actions-runner-glossarium && cd ~/actions-runner-glossarium
   curl -LO https://github.com/actions/runner/releases/download/v2.339.1/actions-runner-linux-x64-2.339.1.tar.gz
   tar xzf actions-runner-linux-x64-2.339.1.tar.gz
   ./config.sh --url https://github.com/cluf29/glossarium-android \
     --token <JETON> --name glossarium-vth --labels glossarium-vth --unattended
   ./svc.sh install && ./svc.sh start     # ou ./run.sh pour un test
   ```
3. Vérifier : onglet Actions du dépôt → le runner apparaît dans Settings →
   Actions → Runners ; pousser une modif sur `main` et voir `Debug APK` passer.

## Pièges

- Les runs d'avant l'enregistrement restent `queued` indéfiniment : ils ont
  été annulés le 2027-01-01. Un tag `v*` déjà publié ne doit **pas** être
  relancé (la release existe déjà) — ne pas re-pousser de tag.
- Le certificat de signature est lié à la clé : voir `docs/releases.md`
  (« Never re-tag a published release »).
- Jamais de secret dans GitHub : le keystore reste dans `~/.gradle` du laptop.
