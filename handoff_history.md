# Handoff history — glossarium-mobile

- 2027-01-01 : création du projet (v2 Android de glossarium), décision Lucas.
- 2027-01-01 (suite) : cadrage v2, dépôt GitHub cluf29/glossarium-android,
  étapes 1-3 livrées, keystore créé, v0.1.0 signée publiée (release + APK).
- 2027-01-01 : v0.1.1 (fix Login Flow, recette Lucas OK), v1.0.0 (examen,
  dictée, ludique), v1.1.0 (verrou d'examen), v1.2.0 (rappel quotidien,
  token chiffré, R8, actions CI épinglées). Historique réécrit (note keystore
  et identifiants retirés). Runner self-hosted `glossarium-vth` enregistré
  sur agent-vth — la CI publie la release signée (v1.2.0). Dependabot retiré.
- 2027-01-02 : claim Zapstore C1 signé (cluf29, nsec hors dépôt), `zsp check`
  confirme `published_version_code: 5`. Puis v1.3.0 (examen sans Écouter ni
  lecture auto TTS avant la réponse ; l'écoute reste l'indice du feedback ;
  session quotidienne inchangée), 168 tests JVM, versionCode 6, release
  signée `glossarium-v1.3.0.apk` publiée par la CI, Zapstore publié
  (`published_version_code: 6`).
