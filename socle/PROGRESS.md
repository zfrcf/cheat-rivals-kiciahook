# Socle — suivi du projet

Appli Android (Android 8+, cible : Huawei P30 sous Android 10) pour apprendre Python, HTML, CSS,
JavaScript, Java et Rust : cours, exercices vérifiés automatiquement, quiz, cartes de révision
(répétition espacée), bac à sable, recherche dans les cours et dans la doc officielle.

## Architecture

- `web/` : l'appli (HTML/CSS/JS sans framework), embarquée dans l'APK.
  - `src/app.js` écrans et navigation (#/...) ; `src/donnees.js` progression (localStorage) et révisions (Leitner) ;
    `src/executeurs.js` exécution ; `src/harnais.js` programmes de test (partagé avec le vérificateur) ;
    `src/erreurs.js` explications d'erreurs en français ; `src/editeur.js` CodeMirror 6 + barre de symboles.
  - Exécution : JavaScript dans un Web Worker ; HTML/CSS/DOM dans une iframe (tests sur styles calculés) ;
    Python avec Pyodide 0.27.7 (Python 3.12, hors ligne, secours Wandbox) ; Java via Wandbox (JDK 22, option
    `-Dstdout.encoding=UTF-8` obligatoire pour les accents) ; Rust via Rust Playground (édition 2024), Wandbox si stdin.
  - `contenu/<langage>/NN-*.md` : un fichier par chapitre (format décrit dans `outils/parseur.mjs`).
  - `outils/construire.mjs` : pré-rendu Markdown + coloration, bundle esbuild, copie dans l'APK.
  - `outils/verifier.mjs` : **chaque solution doit passer, chaque code de départ doit échouer** (Chromium pour
    Python/JS/HTML/CSS, javac/rustc locaux pour Java/Rust ; `--distant` teste aussi les serveurs en ligne).
- `android/` : coquille Kotlin (WebView + WebViewAssetLoader + pont `Natif.requete` pour les requêtes sans CORS).
- `.github/workflows/socle.yml` : build web → vérification du contenu → APK ; commit contenant
  `[publier vX.Y]` → release `socle-vX.Y` avec `Socle.apk`. Clé de signature « dev » publique (`android/signature`).

## Commandes

```
cd socle/web && npm ci && npm run build && node outils/verifier.mjs [--seul=py-] [--distant]
cd socle/android && ./gradlew :app:assembleRelease     # SDK : /opt/android-sdk (à réinstaller par session)
```

## État

- [x] Moteur complet, APK compilé localement (6,2 Mo).
- [x] Python 1, Java 1.
- [ ] Contenu v1 : Python 1-6, HTML 1-4, CSS 1-5, JavaScript 1-6, Java 1-6, Rust 1-6.
- [ ] Contenu v1.1 : Python 7-12 (chaînes, exceptions, fichiers/pathlib + projet doublons, classes, modules,
      projet), Java 7-11 (collections, records/enums, exceptions, lambdas/streams, vers Fabric),
      Rust 7-9 (Vec/HashMap/itérateurs, traits, projet chunk de voxels), JS 7-8 (modules, projet).
- [ ] Jamais testé sur le vrai téléphone (WebView du P30 : version inconnue ; Pyodide 0.27 demande WebAssembly
      avec exceptions natives, Chrome 95+ ; sinon secours en ligne automatique).
