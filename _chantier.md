---
statut: actif
prochaine_action: "Étape 1 du cadrage v2 : squelette Kotlin/Compose + CI/release + Login Flow v2"
maj: 2027-01-01
session:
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
- API prête et déployée : `~/projets/glossarium` (v0.1.0, `instance-nextcloud`)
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

## Références

- `~/projets/glossarium/` — app Nextcloud, API et cadrage v1.
- `~/projets/armarium-mobile/AGENTS.md` — modèle Android cluf29.
