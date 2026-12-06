---
id: js-04
langage: javascript
ordre: 4
titre: Tableaux et objets
resume: Les deux structures de données de JavaScript, les méthodes map, filter, reduce, find et sort, la déstructuration et le JSON.
duree: 50
objectifs: manipuler un tableau avec push, includes, slice et splice; transformer avec map, filter et reduce; trier correctement avec sort et une fonction de comparaison; créer et lire un objet; déstructurer et copier avec la syntaxe de décomposition; convertir en JSON et inversement
---
## Les tableaux

```javascript essai
const mods = ["Sodium", "Iris"];
mods.push("Lithium");             // ajoute à la fin
console.log(mods.length, mods[0], mods.at(-1));
console.log(mods.includes("Iris"), mods.indexOf("Iris"));
const dernier = mods.pop();       // retire et renvoie le dernier
console.log(dernier, mods);
console.log([1, 2, 3, 4, 5].slice(1, 3));   // copie de l'indice 1 inclus à 3 exclu : [2, 3]
console.log(["a", "b", "c"].join(" / "));
```

`const` empêche de **réassigner** la variable, pas de modifier le contenu : `mods.push(...)` marche très bien sur un tableau `const`.

| Méthode | Effet | Modifie le tableau ? |
|---|---|---|
| `push(x)` / `pop()` | ajoute / retire à la fin | oui |
| `unshift(x)` / `shift()` | ajoute / retire au début | oui |
| `splice(i, n)` | retire `n` éléments à partir de `i` | oui |
| `slice(debut, fin)` | copie d'une portion | non |
| `includes(x)`, `indexOf(x)` | recherche | non |
| `join(sep)` | assemble en texte | non |
| `sort()`, `reverse()` | trie, inverse | **oui** |

## map, filter, reduce : transformer sans boucle

Ces trois méthodes prennent un **callback** et renvoient un **nouveau** résultat ; le tableau d'origine ne change pas.

```javascript essai
const joueurs = [
  { pseudo: "Steve", niveau: 12, enLigne: true },
  { pseudo: "Alex", niveau: 30, enLigne: false },
  { pseudo: "Herobrine", niveau: 99, enLigne: true },
];

// map : transforme chaque élément
const pseudos = joueurs.map((j) => j.pseudo);
console.log(pseudos);

// filter : garde ceux qui passent le test
const connectes = joueurs.filter((j) => j.enLigne);
console.log(connectes.length);

// reduce : réduit le tableau à une seule valeur
const totalNiveaux = joueurs.reduce((acc, j) => acc + j.niveau, 0);
console.log(totalNiveaux);

// Enchaîner
console.log(joueurs.filter((j) => j.enLigne).map((j) => j.pseudo).join(", "));
```

`reduce((accumulateur, element) => nouvelAccumulateur, valeurDeDepart)` : l'accumulateur part de la valeur de départ et passe d'élément en élément. Donne **toujours** la valeur de départ (ici `0`).

Autres méthodes à callback :

| Méthode | Renvoie |
|---|---|
| `find(f)` | le **premier** élément qui passe le test (ou `undefined`) |
| `findIndex(f)` | son indice (ou `-1`) |
| `some(f)` | `true` si **au moins un** passe |
| `every(f)` | `true` si **tous** passent |
| `forEach(f)` | rien : juste exécuter `f` sur chacun |

## Trier : le piège de `sort()`

```javascript essai
console.log([10, 9, 100, 1].sort());              // [1, 10, 100, 9] (!)
console.log([10, 9, 100, 1].sort((a, b) => a - b));  // [1, 9, 10, 100]
console.log([10, 9, 100, 1].sort((a, b) => b - a));  // décroissant
console.log(["éclair", "zombie", "arc"].sort((a, b) => a.localeCompare(b, "fr")));
```

Sans argument, `sort` compare les éléments **comme du texte** : « 100 » vient avant « 9 » parce que « 1 » < « 9 ». Pour des nombres, donne toujours une fonction de comparaison :

- résultat **négatif** : `a` avant `b` ;
- **positif** : `b` avant `a` ;
- **zéro** : ordre inchangé.

`(a, b) => a - b` trie par ordre croissant. Pour des objets : `(a, b) => b.score - a.score`. `sort` **modifie** le tableau : pour garder l'original, trie une copie : `[...t].sort(...)` ou `t.toSorted(...)` (navigateurs récents).

## Les objets

Un objet regroupe des valeurs sous des **noms** (clés), comme un dictionnaire Python :

```javascript essai
const serveur = {
  nom: "Bordeaux Craft",
  port: 25565,
  mods: ["Lithium", "Fabric API"],
  proprietaire: { pseudo: "Steve" },
};
console.log(serveur.nom, serveur["port"]);
serveur.version = "1.21.4";               // ajouter
delete serveur.port;                       // supprimer
console.log(serveur.proprietaire.pseudo);
console.log(serveur.admin?.pseudo);         // undefined au lieu d'une erreur
console.log(Object.keys(serveur));
for (const [cle, valeur] of Object.entries(serveur)) {
  console.log(cle, "→", valeur);
}
```

- Notation pointée `obj.cle`, ou crochets `obj["cle"]` quand la clé est dans une variable : `obj[nomDeCle]`.
- `?.` (chaînage optionnel) évite le célèbre `TypeError: Cannot read properties of undefined`.
- `Object.keys`, `Object.values`, `Object.entries` pour parcourir.

## Déstructuration et décomposition

```javascript essai
const joueur = { pseudo: "Alex", niveau: 30, pv: 20 };
const { pseudo, niveau } = joueur;          // extraire des propriétés
console.log(pseudo, niveau);

const [premier, second, ...reste] = [5, 8, 13, 21];
console.log(premier, second, reste);

// ... (spread) : copier et compléter
const copie = { ...joueur, pv: 12 };        // copie avec pv modifié
const tous = [...[1, 2], ...[3, 4], 5];
console.log(copie, joueur.pv, tous);
```

Copier avec `...` est une copie **superficielle** : les objets imbriqués restent partagés. Pour une copie complète : `structuredClone(obj)`.

Rappel important : `const a = b` ne copie **pas** un objet ou un tableau. Les deux noms désignent le **même** objet ; modifier l'un modifie « l'autre ».

## JSON

JSON (*JavaScript Object Notation*) est le format texte qu'utilisent presque toutes les API web et beaucoup de fichiers de configuration (les `fabric.mod.json` des mods Minecraft, par exemple).

```javascript essai
const config = { nom: "Bordeaux Craft", maxJoueurs: 20, pvp: true };
const texte = JSON.stringify(config);         // objet → texte
console.log(texte);
console.log(JSON.stringify(config, null, 2)); // joliment indenté
const relu = JSON.parse('{"nom":"Test","mods":["a","b"]}');  // texte → objet
console.log(relu.mods[1]);
```

En JSON, les clés sont **toujours entre guillemets doubles**, pas de virgule finale, pas de commentaires, pas de fonctions. `JSON.parse` lance une `SyntaxError` sur un texte invalide.

=== exercice js-04-e1 | Joueurs en ligne
Écris `enLigneTries(joueurs)` qui renvoie le tableau des **pseudos** des joueurs **en ligne**, triés par **niveau décroissant**. Le tableau reçu ne doit pas être modifié.
--- depart
function enLigneTries(joueurs) {
  return joueurs.map((j) => j.pseudo);
}
--- tests
const liste = [
  { pseudo: "Steve", niveau: 12, enLigne: true },
  { pseudo: "Alex", niveau: 30, enLigne: false },
  { pseudo: "Herobrine", niveau: 99, enLigne: true },
  { pseudo: "Notch", niveau: 45, enLigne: true },
]
const avant = JSON.stringify(liste)
egal(enLigneTries(liste), ["Herobrine", "Notch", "Steve"], "en ligne, niveau décroissant")
egal(JSON.stringify(liste), avant, "le tableau d'origine n'a pas changé")
egal(enLigneTries([]), [], "tableau vide")
egal(enLigneTries([{ pseudo: "A", niveau: 9, enLigne: true }, { pseudo: "B", niveau: 10, enLigne: true }]), ["B", "A"], "10 avant 9 (tri numérique)")
--- solution
function enLigneTries(joueurs) {
  return joueurs
    .filter((j) => j.enLigne)
    .sort((a, b) => b.niveau - a.niveau)
    .map((j) => j.pseudo);
}
--- indice
Enchaîne trois étapes : `filter` (en ligne), `sort` (niveau décroissant), `map` (pseudo).
--- indice
`filter` renvoie un nouveau tableau : le `sort` qui suit ne touche donc pas l'original.
--- indice
Décroissant : `(a, b) => b.niveau - a.niveau`.
===

=== exercice js-04-e2 | Inventaire
Écris `totalParType(objets)` qui reçoit un tableau d'objets `{ type, quantite }` et renvoie un **objet** associant à chaque type la somme de ses quantités. Utilise `reduce`.

`totalParType([{type:"bois", quantite:10}, {type:"pierre", quantite:5}, {type:"bois", quantite:3}])` → `{ bois: 13, pierre: 5 }`.
--- depart
function totalParType(objets) {
  return {};
}
--- tests
egal(totalParType([{ type: "bois", quantite: 10 }, { type: "pierre", quantite: 5 }, { type: "bois", quantite: 3 }]), { bois: 13, pierre: 5 }, "exemple de la consigne")
egal(totalParType([]), {}, "inventaire vide")
egal(totalParType([{ type: "diamant", quantite: 1 }]), { diamant: 1 }, "un seul objet")
ok(/reduce/.test(String(totalParType)), "utilise reduce")
--- solution
function totalParType(objets) {
  return objets.reduce((acc, o) => {
    acc[o.type] = (acc[o.type] ?? 0) + o.quantite;
    return acc;
  }, {});
}
--- indice
La valeur de départ de l'accumulateur est un objet vide : `reduce((acc, o) => { …; return acc; }, {})`.
--- indice
Même motif que le comptage en Python : `acc[o.type] = (acc[o.type] ?? 0) + o.quantite;`
===

=== exercice js-04-e3 | Modifier une configuration JSON
Écris `activerPvp(texteJson)` qui reçoit le contenu d'un fichier de configuration (texte JSON), et renvoie un **nouveau texte JSON** où :
- `pvp` vaut `true` ;
- `maxJoueurs` est augmenté de 10 ;
- les autres réglages sont conservés.

Si le texte n'est pas du JSON valide, la fonction renvoie `null` (utilise `try`/`catch`).
--- depart
function activerPvp(texteJson) {
  const config = texteJson;
  config.pvp = true;
  return config;
}
--- tests
const r = activerPvp('{"nom":"Bordeaux Craft","pvp":false,"maxJoueurs":20}')
egal(typeof r, "string", "renvoie du texte")
egal(r && JSON.parse(r), { nom: "Bordeaux Craft", pvp: true, maxJoueurs: 30 }, "pvp activé et 10 places de plus")
egal(JSON.parse(activerPvp('{"maxJoueurs":5,"motd":"Salut"}')), { maxJoueurs: 15, motd: "Salut", pvp: true }, "autres réglages conservés")
egal(activerPvp("{pas du json}"), null, "texte invalide → null")
--- solution
function activerPvp(texteJson) {
  try {
    const config = JSON.parse(texteJson);
    const nouvelle = { ...config, pvp: true, maxJoueurs: config.maxJoueurs + 10 };
    return JSON.stringify(nouvelle);
  } catch (e) {
    return null;
  }
}
--- indice
Texte → objet : `JSON.parse` ; objet → texte : `JSON.stringify`.
--- indice
`try { … } catch (e) { return null; }` attrape la `SyntaxError` d'un JSON invalide.
===

=== exercice js-04-e4 | Déstructurer une réponse d'API
Une API renvoie des objets comme `reponse` ci-dessous. Écris `resumeServeur(reponse)` qui renvoie le texte `"<hote> : <en ligne>/<max> joueurs"`, par exemple `"play.exemple.fr : 12/40 joueurs"`.

Si le serveur est hors ligne, `players` est absent : renvoie alors `"<hote> : hors ligne"`. Utilise la déstructuration et `?.`.
--- depart
function resumeServeur(reponse) {
  return reponse.hostname + " : " + reponse.players.online + "/" + reponse.players.max + " joueurs";
}
--- tests
egal(resumeServeur({ hostname: "play.exemple.fr", online: true, players: { online: 12, max: 40 } }), "play.exemple.fr : 12/40 joueurs", "serveur en ligne")
egal(resumeServeur({ hostname: "mc.test.fr", online: false }), "mc.test.fr : hors ligne", "serveur hors ligne")
egal(resumeServeur({ hostname: "vide.fr", online: true, players: { online: 0, max: 10 } }), "vide.fr : 0/10 joueurs", "0 joueur n'est pas hors ligne")
--- solution
function resumeServeur(reponse) {
  const { hostname, players } = reponse;
  if (players?.online === undefined) {
    return `${hostname} : hors ligne`;
  }
  return `${hostname} : ${players.online}/${players.max} joueurs`;
}
--- indice
`const { hostname, players } = reponse;` extrait les deux propriétés.
--- indice
Attention : `if (!players?.online)` serait faux pour 0 joueur (0 est falsy). Compare à `undefined`.
===

=== quiz
? Que donne `[10, 9, 100].sort()` ?
+ `[10, 100, 9]`
- `[9, 10, 100]`
- `[100, 10, 9]`
> Sans comparateur, le tri se fait comme sur du texte.

? Quelle méthode renvoie le premier élément qui passe un test ?
= find
> filter renverrait un tableau de tous ceux qui passent.

? Après `const b = a;` (a est un tableau), `b.push(4)` modifie-t-il `a` ?
+ Oui, a et b désignent le même tableau
- Non, b est une copie
> Pour copier : `[...a]`.

? Que renvoie `[1, 2, 3].map((x) => x * 2)` ?
+ `[2, 4, 6]`
- `12`
- `undefined`
> map transforme chaque élément et renvoie un nouveau tableau.

? Quel texte est du JSON valide ?
+ `{"pvp": true}`
- `{pvp: true}`
- `{'pvp': true}`
> Clés entre guillemets doubles obligatoires.

? Que vaut `serveur.admin?.pseudo` si `serveur` n'a pas de propriété `admin` ?
+ `undefined`
- Une TypeError
- `null`
> Le chaînage optionnel s'arrête au premier maillon absent.
===

=== cartes
Q: map / filter / reduce ?
R: Transformer chaque élément / garder ceux qui passent / réduire à une valeur.
Q: Trier des nombres par ordre croissant ?
R: `t.sort((a, b) => a - b)` (modifie t ; `[...t].sort(...)` pour une copie).
Q: Copier un objet en changeant une propriété ?
R: `const copie = { ...obj, pv: 12 };`
Q: Déstructurer ?
R: `const { pseudo, niveau } = joueur;` / `const [a, b, ...reste] = tableau;`
Q: Objet ↔ texte JSON ?
R: `JSON.stringify(obj)` / `JSON.parse(texte)` (SyntaxError si invalide).
Q: Parcourir les clés et valeurs d'un objet ?
R: `for (const [k, v] of Object.entries(obj))`
===
