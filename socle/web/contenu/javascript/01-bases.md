---
id: js-01
langage: javascript
ordre: 1
titre: Les bases du JavaScript
resume: Variables let et const, types, chaînes de caractères, opérateurs et le piège des conversions automatiques.
duree: 40
objectifs: déclarer des variables avec const et let; reconnaître les types primitifs avec typeof; construire du texte avec les gabarits; convertir proprement texte et nombres; comparer avec === plutôt que ==; utiliser les méthodes de chaînes courantes
---
## Pourquoi JavaScript ?

JavaScript est **le** langage des navigateurs : c'est lui qui rend une page interactive (boutons, formulaires, contenu qui se met à jour). Il tourne aussi en dehors du navigateur avec **Node.js** : outils en ligne de commande, serveurs, et même cette appli, dont le code est en JavaScript.

Si tu connais déjà Python, beaucoup d'idées sont les mêmes ; la syntaxe change : accolades `{ }` au lieu de l'indentation, et des points-virgules en fin d'instruction (facultatifs, mais recommandés).

```javascript essai
console.log("Bonjour depuis JavaScript !");
console.log(2 + 3, "et", 10 / 4);
```

`console.log` est l'équivalent de `print` : il affiche dans la **console** (ici, la zone de résultat ; dans un navigateur, l'onglet Console des outils de développement, F12).

## const et let

```javascript essai
const pseudo = "Steve";     // ne sera jamais réassignée
let pv = 20;                // va changer
pv = pv - 6;
pv -= 2;                    // raccourci
pv++;                       // +1
console.log(pseudo, pv);
// pseudo = "Alex";         // TypeError: Assignment to constant variable.
```

- `const` : la variable ne peut pas être **réassignée**. C'est le choix par défaut.
- `let` : quand la valeur doit changer (compteur, total…).
- `var` : l'ancienne façon, avec des règles de portée piégeuses. Tu la verras dans du vieux code ; ne l'utilise pas.

Règle pratique : écris `const` partout, et passe à `let` seulement quand le programme te dit qu'il faut réassigner.

Les noms de variables s'écrivent en **camelCase** en JavaScript : `nombreDeJoueurs`, pas `nombre_de_joueurs`.

## Les types de base

```javascript essai
console.log(typeof 42);          // number (entiers et décimaux, un seul type)
console.log(typeof 3.14);        // number
console.log(typeof "texte");     // string
console.log(typeof true);        // boolean
console.log(typeof undefined);   // undefined : « pas encore de valeur »
console.log(typeof null);        // object (!) : un bug historique, null veut dire « vide exprès »
console.log(0.1 + 0.2);          // 0.30000000000000004, comme dans tous les langages
```

| Type | Exemples |
|---|---|
| `number` | `42`, `-3.5`, `NaN` (*Not a Number*, résultat d'un calcul impossible), `Infinity` |
| `string` | `"double"`, `'simple'`, `` `gabarit` `` |
| `boolean` | `true`, `false` |
| `undefined` | variable déclarée sans valeur, propriété absente |
| `null` | « aucune valeur », mis volontairement |

(Il existe aussi `bigint` pour les entiers immenses et `symbol`, rares au début.)

## Les chaînes et les gabarits

Les **gabarits** (*template literals*) utilisent l'accent grave `` ` `` (Alt Gr + 7 sur un clavier de PC, bouton `` ` `` de la barre de symboles dans cette appli) et insèrent des valeurs avec `${ }` :

```javascript essai
const joueur = "Steve";
const niveau = 7;
console.log(`${joueur} est niveau ${niveau}, bientôt ${niveau + 1}.`);
console.log("Ancienne méthode : " + joueur + " est niveau " + niveau);
const multi = `ligne 1
ligne 2`;
console.log(multi);
```

Méthodes de chaînes à connaître :

```javascript essai
const s = "  Bordeaux Craft  ";
console.log(s.trim());                   // retire les espaces autour
console.log(s.trim().toUpperCase());     // BORDEAUX CRAFT
console.log(s.length);                   // 18
console.log(s.includes("Craft"));        // true
console.log("a,b,c".split(","));         // [ 'a', 'b', 'c' ]
console.log("creeper".startsWith("cr")); // true
console.log("minecraft".slice(0, 4));    // mine
console.log("tnt".replaceAll("t", "T")); // TnT
console.log("ab".repeat(3));             // ababab
```

Les chaînes sont **immuables** : `s.toUpperCase()` renvoie une **nouvelle** chaîne, `s` ne change pas.

## Le piège des conversions automatiques

JavaScript essaie d'être « arrangeant » et convertit les types tout seul. C'est la source de bugs n°1 :

```javascript essai
console.log("5" + 3);     // "53" : + avec un texte = concaténation
console.log("5" - 3);     // 2 : - force la conversion en nombre
console.log("5" * "2");   // 10
console.log(1 + true);    // 2
console.log(Number("42"), Number("42 px"), Number(""));  // 42 NaN 0
console.log(parseInt("42 px"), parseFloat("3.5 kg"));   // 42 3.5
```

Ce qui vient d'un formulaire, de `prompt()` ou d'une URL est **toujours du texte**. Convertis explicitement avec `Number(...)` avant de calculer, et vérifie le résultat avec `Number.isNaN(x)`.

## Comparer : toujours `===`

```javascript essai
console.log(5 == "5");    // true  : == convertit avant de comparer
console.log(5 === "5");   // false : === compare aussi le type
console.log(0 == "");     // true (!)
console.log(null == undefined, null === undefined);  // true false
console.log(NaN === NaN); // false : NaN n'est égal à rien, utiliser Number.isNaN
```

Utilise **toujours** `===` et `!==`. Les règles de `==` sont si tordues que tous les guides de style l'interdisent.

Opérateurs : `+ - * /`, `%` (reste), `**` (puissance), `Math.floor`, `Math.round`, `Math.max`, `Math.min`, `Math.random()` (entre 0 et 1). Logique : `&&` (et), `||` (ou), `!` (non).

=== exercice js-01-e1 | Fiche de joueur
type: sortie
Avec les constantes données, affiche exactement ces deux lignes en utilisant des **gabarits** :

```texte
Steve (niveau 7) : 18/20 PV
Il lui manque 2 PV.
```

Le nombre de PV manquants doit être **calculé** (20 moins les PV).
--- depart
const pseudo = "Steve";
const niveau = 7;
const pv = 18;
console.log(pseudo + niveau + pv);
--- sortie
Steve (niveau 7) : 18/20 PV
Il lui manque 2 PV.
--- solution
const pseudo = "Steve";
const niveau = 7;
const pv = 18;
console.log(`${pseudo} (niveau ${niveau}) : ${pv}/20 PV`);
console.log(`Il lui manque ${20 - pv} PV.`);
--- indice
Un gabarit s'écrit entre accents graves et insère une valeur avec `${…}` : `` `${pseudo} (niveau ${niveau})` ``.
--- indice
On peut calculer dans `${ }` : `${20 - pv}`.
===

=== exercice js-01-e2 | Le bug du « 428 »
Le programme lit une quantité tapée par l'utilisateur (donc du **texte**) et y ajoute 8. Il obtient `"428"` au lieu de `50`.

Corrige-le : `total` doit être le **nombre** 50. Utilise `const` pour les variables qui ne changent pas.
--- depart
let saisie = "42";
let total = saisie + 8;
console.log(total);
--- tests
egal(total, 50, "total vaut 50")
egal(typeof total, "number", "total est un nombre")
egal(typeof saisie, "string", "saisie reste le texte reçu")
--- solution
const saisie = "42";
const total = Number(saisie) + 8;
console.log(total);
--- indice
`+` entre un texte et un nombre colle les deux textes. Convertis d'abord : `Number(saisie)`.
===

=== exercice js-01-e3 | Analyser une commande
Le serveur reçoit la commande brute `commande` (avec des espaces en trop et des majuscules au hasard). Calcule :
- `propre` : la commande sans les espaces autour, tout en minuscules ;
- `morceaux` : le tableau des mots de `propre` (séparés par un espace) ;
- `quantite` : le **nombre** contenu dans le dernier mot ;
- `estGive` : `true` si `propre` commence par `/give`.
--- depart
const commande = "   /GIVE Steve Diamond 64  ";
const propre = commande;
const morceaux = [];
const quantite = 0;
const estGive = false;
--- tests
egal(propre, "/give steve diamond 64", "propre")
egal(morceaux, ["/give", "steve", "diamond", "64"], "morceaux")
egal(quantite, 64, "quantite est le nombre 64")
egal(estGive, true, "estGive")
--- solution
const commande = "   /GIVE Steve Diamond 64  ";
const propre = commande.trim().toLowerCase();
const morceaux = propre.split(" ");
const quantite = Number(morceaux[morceaux.length - 1]);
const estGive = propre.startsWith("/give");
--- indice
Les méthodes s'enchaînent : `commande.trim().toLowerCase()`.
--- indice
Le dernier élément d'un tableau : `morceaux[morceaux.length - 1]` (ou `morceaux.at(-1)`).
===

=== quiz
? Quel mot-clé utiliser par défaut pour déclarer une variable ?
+ `const`
- `let`
- `var`
> const par défaut, let si la variable doit être réassignée, jamais var.

? Que vaut `"5" + 3` ?
+ `"53"`
- `8`
- Une erreur
> Avec un texte, + concatène.

? Que vaut `5 === "5"` ?
+ `false`
- `true`
> === compare aussi le type : nombre ≠ texte.

? Que renvoie `typeof "42"` ?
= string
> Les guillemets en font un texte.

? Comment insérer la variable `x` dans un gabarit ?
+ `` `valeur : ${x}` ``
- `"valeur : ${x}"`
- `` `valeur : {x}` ``
> Uniquement avec les accents graves.

? Que donne `Number("12 kg")` ?
+ `NaN`
- `12`
- `"12"`
> Number refuse un texte qui n'est pas entièrement un nombre ; parseFloat donnerait 12.
===

=== cartes
Q: const, let, var ?
R: const par défaut (pas de réassignation), let si ça change, jamais var.
Q: Insérer une valeur dans du texte ?
R: Gabarit : `` `Bonjour ${nom}` ``
Q: Pourquoi toujours === ?
R: == convertit les types avant de comparer (`0 == ""` est vrai) ; === compare valeur et type.
Q: Texte en nombre ?
R: `Number("42")` (NaN si invalide) ; `parseInt` / `parseFloat` lisent le début.
Q: Tester NaN ?
R: `Number.isNaN(x)` (car `NaN === NaN` est faux).
Q: Nettoyer et découper une chaîne ?
R: `s.trim().toLowerCase().split(" ")`
===
