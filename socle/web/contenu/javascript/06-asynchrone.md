---
id: js-06
langage: javascript
ordre: 6
titre: L'asynchrone : promesses, async/await et fetch
resume: Attendre sans bloquer : minuteries, promesses, async/await, gestion d'erreurs et appels d'API en parallèle.
duree: 50
objectifs: expliquer pourquoi JavaScript est asynchrone; créer une promesse qui se résout après un délai; consommer une promesse avec await; gérer les erreurs avec try/catch; appeler une API avec fetch et lire du JSON; lancer plusieurs opérations en parallèle avec Promise.all
---
## Pourquoi « asynchrone » ?

JavaScript n'exécute qu'**une seule chose à la fois** (un seul fil d'exécution). Si une requête réseau de 2 secondes bloquait ce fil, la page entière serait figée : plus de clics, plus de défilement.

La solution : lancer l'opération longue, **continuer**, et être prévenu quand elle se termine.

```javascript essai
console.log("1. Je lance la minuterie");
setTimeout(() => console.log("3. Minuterie terminée"), 500);
console.log("2. Je continue sans attendre");
```

L'ordre d'affichage est 1, 2, 3 : le callback de `setTimeout` est placé dans une file d'attente et exécuté **plus tard**, quand le code en cours est terminé. C'est la **boucle d'événements** (*event loop*). Même `setTimeout(f, 0)` passe après le code en cours.

## Les promesses

Une **promesse** (`Promise`) représente un résultat **futur**. Elle est d'abord *en attente*, puis soit **tenue** (*fulfilled*, avec une valeur), soit **rompue** (*rejected*, avec une erreur).

Créer une promesse qui se tient après un délai :

```javascript essai
function attendre(ms) {
  return new Promise((resolve) => {
    setTimeout(resolve, ms);
  });
}

attendre(300).then(() => console.log("300 ms plus tard"));
console.log("ceci s'affiche d'abord");
```

`new Promise((resolve, reject) => { … })` : on appelle `resolve(valeur)` en cas de succès, `reject(erreur)` en cas d'échec. `.then(f)` enregistre ce qu'il faut faire avec la valeur, `.catch(f)` ce qu'il faut faire en cas d'erreur.

En pratique, tu **créeras** rarement des promesses : `fetch`, les API de fichiers, les bases de données… en renvoient déjà. Tu les **consommeras**, avec `await`.

## async / await

`await` met en pause **la fonction en cours** (pas toute la page) jusqu'à ce que la promesse soit tenue, et donne sa valeur. Il s'utilise dans une fonction marquée `async` :

```javascript essai
const attendre = (ms) => new Promise((r) => setTimeout(r, ms));

async function compteARebours() {
  for (let i = 3; i > 0; i--) {
    console.log(i);
    await attendre(300);
  }
  console.log("Partez !");
  return "terminé";
}

compteARebours().then((r) => console.log("résultat :", r));
```

Le code se lit de haut en bas, comme du code normal. Une fonction `async` **renvoie toujours une promesse** : il faut l'attendre (`await f()` ou `.then`) pour avoir sa valeur.

> Dans cette appli, les exercices sont eux-mêmes dans une fonction `async` : tu peux utiliser `await` directement au premier niveau de ton code. C'est aussi le cas dans les modules JavaScript modernes (`<script type="module">`).

## Gérer les erreurs

Une promesse rompue fait **lancer une exception** à l'endroit du `await` : on l'attrape avec `try`/`catch`, comme une erreur normale.

```javascript essai
function chargerMonde(nom) {
  return new Promise((resolve, reject) => {
    setTimeout(() => {
      if (nom === "corrompu") reject(new Error("Fichier de monde illisible"));
      else resolve({ nom, chunks: 1024 });
    }, 200);
  });
}

async function demarrer(nom) {
  try {
    const monde = await chargerMonde(nom);
    console.log(`Monde ${monde.nom} chargé (${monde.chunks} chunks)`);
  } catch (erreur) {
    console.log("Échec :", erreur.message);
  } finally {
    console.log("(fin du chargement)");
  }
}

await demarrer("survie");
await demarrer("corrompu");
```

Une promesse rompue **sans** `catch` donne une erreur « Uncaught (in promise) » dans la console : ne laisse jamais une opération réseau sans gestion d'erreur.

## fetch : appeler une API

`fetch(url)` envoie une requête HTTP et renvoie une promesse de **réponse**. Le corps se lit ensuite avec `await reponse.json()` (ou `.text()`).

```javascript
async function statutServeur(adresse) {
  const reponse = await fetch(`https://api.mcsrvstat.us/3/${adresse}`);
  if (!reponse.ok) {                       // statut HTTP hors 200-299
    throw new Error(`HTTP ${reponse.status}`);
  }
  const donnees = await reponse.json();
  return donnees.online ? donnees.players.online : 0;
}
```

Deux pièges :

1. `fetch` ne rejette sa promesse **que** si le réseau échoue (pas de connexion, nom de domaine inconnu). Une réponse 404 ou 500 est une réponse « réussie » : il faut tester `reponse.ok` soi-même.
2. Un navigateur n'autorise une page à lire la réponse d'un **autre** site que si ce site l'accepte (règle **CORS**). Beaucoup d'API publiques l'acceptent ; sinon, il faut passer par un serveur à soi.

Envoyer des données :

```javascript
await fetch("https://exemple.fr/api/scores", {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ pseudo: "Steve", score: 42 }),
});
```

> Ne mets **jamais** de clé d'API secrète dans du JavaScript de navigateur : n'importe qui peut lire le code source de la page.

Une bonne habitude, utilisée dans les exercices : passer la fonction de requête **en paramètre** plutôt que d'appeler `fetch` en dur. On peut alors tester la fonction avec une fausse requête, sans réseau. C'est ce qu'on appelle l'**injection de dépendance**.

## En parallèle : Promise.all

```javascript essai
const attendre = (ms, v) => new Promise((r) => setTimeout(() => r(v), ms));

let debut = Date.now();
const a = await attendre(300, "A");
const b = await attendre(300, "B");
console.log(a, b, "l'un après l'autre :", Date.now() - debut, "ms");

debut = Date.now();
const [c, d] = await Promise.all([attendre(300, "C"), attendre(300, "D")]);
console.log(c, d, "en parallèle :", Date.now() - debut, "ms");
```

`Promise.all([p1, p2, …])` attend que **toutes** soient tenues et renvoie le tableau des résultats, dans l'ordre. Si une seule est rompue, `Promise.all` est rompue. `Promise.allSettled` attend tout, succès comme échecs, et donne l'état de chacune.

Interroger 10 serveurs l'un après l'autre prend 10 fois plus de temps qu'en parallèle : dès que des requêtes ne dépendent pas les unes des autres, lance-les ensemble.

=== exercice js-06-e1 | Attendre
Écris `attendre(ms)` qui renvoie une promesse tenue au bout de `ms` millisecondes.

Puis écris la fonction **async** `sequence(etapes, ms)` qui, pour chaque texte du tableau `etapes`, l'affiche avec `console.log` puis attend `ms` millisecondes avant le suivant. Elle renvoie le nombre d'étapes affichées.
--- depart
function attendre(ms) {
  setTimeout(() => {}, ms);
}
--- tests
let t0 = Date.now()
await attendre(150)
ok(Date.now() - t0 >= 140, "attendre(150) attend environ 150 ms")
ok(attendre(1) instanceof Promise, "attendre renvoie une promesse")
t0 = Date.now()
const n = await sequence(["Creuser", "Miner", "Rentrer"], 100)
egal(n, 3, "sequence renvoie 3")
ok(Date.now() - t0 >= 280, "les étapes sont espacées de 100 ms")
--- solution
function attendre(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function sequence(etapes, ms) {
  for (const etape of etapes) {
    console.log(etape);
    await attendre(ms);
  }
  return etapes.length;
}
--- indice
`return new Promise((resolve) => setTimeout(resolve, ms));`
--- indice
Dans `sequence`, une boucle `for…of` avec `await attendre(ms);` à chaque tour.
===

=== exercice js-06-e2 | Statut d'un serveur
Écris la fonction **async** `joueursEnLigne(adresse, requete)`.

`requete(url)` se comporte comme `fetch` : elle renvoie une promesse de réponse avec `ok`, `status` et `json()`. Appelle-la avec l'URL `https://api.mcsrvstat.us/3/` suivie de l'adresse, puis :
- si la réponse n'est pas `ok` : renvoie `-1` ;
- sinon lis le JSON : si `online` est faux, renvoie `0`, sinon renvoie `players.online` ;
- si `requete` échoue (erreur réseau, promesse rompue) : renvoie `-1` au lieu de planter.
--- depart
async function joueursEnLigne(adresse, requete) {
  const reponse = requete("https://api.mcsrvstat.us/3/" + adresse);
  const donnees = reponse.json();
  return donnees.players.online;
}
--- tests
const urls = []
const faux = (corps, ok = true, status = 200) => async (url) => { urls.push(url); return { ok, status, json: async () => corps } }
egal(await joueursEnLigne("play.exemple.fr", faux({ online: true, players: { online: 12, max: 40 } })), 12, "serveur avec 12 joueurs")
egal(urls[0], "https://api.mcsrvstat.us/3/play.exemple.fr", "URL appelée")
egal(await joueursEnLigne("mort.fr", faux({ online: false })), 0, "serveur hors ligne → 0")
egal(await joueursEnLigne("x.fr", faux({}, false, 500)), -1, "erreur HTTP 500 → -1")
const panne = async () => { throw new TypeError("Failed to fetch") }
egal(await joueursEnLigne("x.fr", panne), -1, "erreur réseau → -1")
--- solution
async function joueursEnLigne(adresse, requete) {
  try {
    const reponse = await requete("https://api.mcsrvstat.us/3/" + adresse);
    if (!reponse.ok) return -1;
    const donnees = await reponse.json();
    if (!donnees.online) return 0;
    return donnees.players.online;
  } catch (erreur) {
    return -1;
  }
}
--- indice
Il manque des `await` : `requete(...)` et `reponse.json()` renvoient des promesses.
--- indice
Entoure le tout d'un `try { … } catch (erreur) { return -1; }`.
===

=== exercice js-06-e3 | Tous les serveurs en parallèle
Écris la fonction **async** `tousLesStatuts(adresses, verifier)` où `verifier(adresse)` renvoie une promesse du nombre de joueurs (comme ta fonction précédente). Elle renvoie un tableau d'objets `{ adresse, joueurs }`, dans l'ordre des adresses.

Les vérifications doivent se faire **en parallèle** : avec 4 serveurs qui répondent chacun en 200 ms, le tout doit prendre environ 200 ms, pas 800.
--- depart
async function tousLesStatuts(adresses, verifier) {
  const resultats = [];
  for (const adresse of adresses) {
    resultats.push({ adresse, joueurs: await verifier(adresse) });
  }
  return resultats;
}
--- tests
const lent = (adresse) => new Promise((r) => setTimeout(() => r(adresse.length), 200))
const t0 = Date.now()
const r = await tousLesStatuts(["a.fr", "bb.fr", "ccc.fr", "d.fr"], lent)
const duree = Date.now() - t0
egal(r, [{ adresse: "a.fr", joueurs: 4 }, { adresse: "bb.fr", joueurs: 5 }, { adresse: "ccc.fr", joueurs: 6 }, { adresse: "d.fr", joueurs: 4 }], "résultats dans l'ordre")
ok(duree < 500, "en parallèle : " + duree + " ms (au lieu de ~800)")
egal(await tousLesStatuts([], lent), [], "aucune adresse")
--- solution
async function tousLesStatuts(adresses, verifier) {
  const nombres = await Promise.all(adresses.map((adresse) => verifier(adresse)));
  return adresses.map((adresse, i) => ({ adresse, joueurs: nombres[i] }));
}
--- indice
`adresses.map(verifier)` lance toutes les vérifications d'un coup et donne un tableau de promesses.
--- indice
`await Promise.all(tableauDePromesses)` donne le tableau des résultats, dans le même ordre.
===

=== quiz
? Dans quel ordre s'affichent A, B, C ?<br>`console.log("A"); setTimeout(() => console.log("B"), 0); console.log("C");`
+ A, C, B
- A, B, C
- B, A, C
> Le callback passe après le code en cours, même avec un délai de 0.

? Que renvoie toujours une fonction `async` ?
= une promesse
> Il faut l'attendre pour obtenir la valeur.

? `fetch` rejette-t-il sa promesse quand le serveur répond 404 ?
+ Non, il faut tester `reponse.ok`
- Oui
> Seule une erreur réseau rompt la promesse de fetch.

? Comment attraper l'erreur d'une promesse avec `await` ?
+ `try { await … } catch (e) { … }`
- `if (await …)`
- Ce n'est pas possible
> Une promesse rompue lance une exception au niveau du await.

? Que fait `Promise.all([p1, p2])` si `p2` est rompue ?
+ Elle est rompue aussi
- Elle renvoie seulement le résultat de p1
- Elle attend indéfiniment
> Pour avoir tous les états, succès comme échecs : Promise.allSettled.

? Où ne faut-il jamais mettre une clé d'API secrète ?
+ Dans le JavaScript exécuté par le navigateur
- Dans une variable d'environnement d'un serveur
> Le code d'une page est lisible par tous.
===

=== cartes
Q: Promesse qui se tient après un délai ?
R: `new Promise((resolve) => setTimeout(resolve, ms))`
Q: async / await ?
R: `await` attend une promesse dans une fonction `async` ; la fonction async renvoie une promesse.
Q: Appel fetch complet ?
R: `const r = await fetch(url); if (!r.ok) throw …; const data = await r.json();`
Q: Erreurs asynchrones ?
R: `try { await … } catch (e) { … } finally { … }`
Q: Plusieurs requêtes en parallèle ?
R: `const resultats = await Promise.all(urls.map((u) => fetch(u)));`
Q: Pourquoi passer la fonction de requête en paramètre ?
R: Injection de dépendance : on peut tester avec une fausse requête, sans réseau.
===
