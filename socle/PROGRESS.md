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

- [x] Moteur complet, APK compilé localement.
- [x] Contenu v1 : 33 chapitres, 110 exercices vérifiés, 200 questions de quiz, 202 cartes de révision.
      Python 1-6, HTML 1-4, CSS 1-5, JavaScript 1-6, Java 1-6 (lien Fabric au ch. 6), Rust 1-6.
- [x] Panneau « HTML/CSS de la page (fixe) » dans les exercices CSS/JS ; l'aperçu s'affiche pendant la
      vérification (une iframe masquée n'a pas de mise en page).
- [x] Release v1.0 publiée le 06/12/2026 : socle-v1.0, Socle.apk (6,4 Mo).
- [ ] Contenu v1.1 (listé dans `aVenir` de `contenu/langages.json`, affiché dans l'appli) : Python 7-12,
      HTML 5-6, CSS 6-8, JavaScript 7-9, Java 7-11 (dont projet premier mod Fabric), Rust 7-9.
- [ ] Jamais testé sur le vrai téléphone (WebView du P30 : version inconnue ; Pyodide 0.27 demande WebAssembly
      avec exceptions natives, Chrome 95+ ; sinon secours en ligne automatique).

## Pièges connus (contenu)

- Tests DOM : `minlength` n'est pas vérifié sur une valeur posée par script (seulement après saisie réelle).
- Tests de mise en page : utiliser `largeur(px)` et `doc.documentElement.clientWidth`, jamais une largeur en dur.
- Java : `egal` compare avec `Objects.equals` → mêmes types (Integer/Long/Double) ; tableaux : `Arrays.equals`.
- Rust : pas de `fn main` dans le code de l'élève pour les exercices à tests.
