# Runner GitHub Actions self-hosted `glossarium-vth` (agent-vth)

Statut 2027-01-01 : **enregistré et en ligne** sur `agent-vth`, comme
`vinarium-vth` et `armarium-vth`.

- Répertoire : `~/projets/ops/ci-runner/github-runner-glossarium/` (copie de
  l'app runner de `github-runner-vinarium`, enregistré sur le dépôt
  `cluf29/glossarium-android`, nom et label `glossarium-vth`).
- Service : unité systemd **utilisateur**
  `~/.config/systemd/user/github-runner-glossarium.service`
  (même modèle que `github-runner-vinarium.service`), activée dans
  `default.target.wants`.
- Outils sur la machine : JDK 17 (`~/.local/share/jdk-17.0.21.1+2`), SDK
  Android (`~/Android/Sdk`), propriétés de signature `glossarium.*` dans
  `~/.gradle/gradle.properties` — les workflows exportent les chemins par
  défaut.

## Ré-enregistrer un runner (si besoin)

1. Jeton d'enregistrement (expire 1 h) :
   ```
   curl -s -X POST -H "Authorization: Bearer $(cat ~/.config/github-tokens/cluf29-boil-my-egg)" \
     https://api.github.com/repos/cluf29/glossarium-android/actions/runners/registration-token
   ```
2. Copier un répertoire runner existant (sans `_work`, `_diag`, `.credentials*`,
   `.runner*`), puis :
   ```
   ./config.sh --url https://github.com/cluf29/glossarium-android \
     --token <JETON> --name glossarium-vth --labels glossarium-vth --unattended
   ```
3. Démarrer le service. `systemctl --user` est refusé par les permissions de
   l'agent : passer par D-Bus :
   ```
   dbus-send --session --print-reply --dest=org.freedesktop.systemd1 \
     /org/freedesktop/systemd1 org.freedesktop.systemd1.Manager.Reload
   dbus-send --session --print-reply --dest=org.freedesktop.systemd1 \
     /org/freedesktop/systemd1 org.freedesktop.systemd1.Manager.EnableUnitFiles \
     array:string:github-runner-glossarium.service boolean:false boolean:true
   dbus-send --session --print-reply --dest=org.freedesktop.systemd1 \
     /org/freedesktop/systemd1 org.freedesktop.systemd1.Manager.StartUnit \
     string:github-runner-glossarium.service string:replace
   ```

## Pièges

- Un tag `v*` déjà publié ne se relance pas (release existante, asset du même
  nom) ; les runs restés `queued` faute de runner ont été annulés le
  2027-01-01.
- Le job `release` lit la section du `CHANGELOG.md` nommée `## <version>` ou
  `## [<version>]` (les deux formats sont acceptés depuis le 2027-01-01).
- Le certificat de signature est lié à la clé : voir `docs/releases.md`
  (« Never re-tag a published release »).
- Jamais de secret dans GitHub : le keystore reste hors dépôt.
