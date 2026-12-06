---
id: js-03
langage: javascript
ordre: 3
titre: Fonctions
resume: Déclarations, fonctions fléchées, paramètres par défaut et reste, portée de bloc, fermetures et fonctions passées en argument.
duree: 45
objectifs: déclarer une fonction de trois façons; renvoyer une valeur avec return; utiliser paramètres par défaut et paramètre reste; comprendre la portée de bloc de let et const; créer une fermeture; passer une fonction en argument (callback)
---
## Trois façons d'écrire une fonction

```javascript essai
// 1. Déclaration
function aire(largeur, hauteur) {
  return largeur * hauteur;
}

// 2. Expression : une fonction rangée dans une constante
const perimetre = function (largeur, hauteur) {
  return 2 * (largeur + hauteur);
};

// 3. Fonction fléchée (arrow function)
const diagonale = (l, h) => Math.sqrt(l ** 2 + h ** 2);

console.log(aire(3, 4), perimetre(3, 4), diagonale(3, 4));
```

Les **fonctions fléchées** sont partout dans le JavaScript moderne :

```javascript
const double = (x) => x * 2;              // un paramètre, une expression : return implicite
const saluer = () => console.log("Salut"); // aucun paramètre
const stats = (a, b) => {                  // plusieurs instructions : accolades + return
  const somme = a + b;
  return { somme, moyenne: somme / 2 };
};
```

Avec des accolades, il faut écrire `return` ; sans accolades, le résultat de l'expression est renvoyé tout seul.

Comme en Python : **`console.log` affiche, `return` renvoie**. Une fonction sans `return` renvoie `undefined`.

## Paramètres

```javascript essai
// Valeur par défaut
function degats(attaque, armure = 0) {
  return Math.max(attaque - armure, 1);
}
console.log(degats(10), degats(10, 4));

// Paramètre reste : tous les arguments restants dans un tableau
function total(...nombres) {
  let s = 0;
  for (const n of nombres) s += n;
  return s;
}
console.log(total(1, 2, 3), total());

// Plusieurs options : un objet, déstructuré dans les paramètres
function creerServeur({ nom, port = 25565, pvp = true }) {
  return `${nom}:${port} (pvp ${pvp ? "on" : "off"})`;
}
console.log(creerServeur({ nom: "Bordeaux Craft", pvp: false }));
```

Le dernier motif, l'**objet d'options**, est très courant : l'appel reste lisible même avec beaucoup de paramètres, et leur ordre n'a plus d'importance.

JavaScript ne vérifie pas le nombre d'arguments : un argument manquant vaut `undefined`, un argument en trop est ignoré.

## La portée : `let` et `const` vivent dans leur bloc

Une variable déclarée avec `let` ou `const` n'existe qu'à l'intérieur des accolades `{ }` où elle est créée :

```javascript essai
const niveau = 1;
if (true) {
  const niveau = 99;        // une AUTRE variable, qui masque la première
  console.log("dans le bloc :", niveau);
}
console.log("dehors :", niveau);

for (let i = 0; i < 2; i++) {}
// console.log(i);          // ReferenceError: i is not defined
```

Une fonction voit les variables du code **qui l'entoure** à l'endroit où elle est écrite. C'est ce qui permet les fermetures.

## Les fermetures (closures)

Une fonction créée à l'intérieur d'une autre **garde accès** aux variables de celle-ci, même après la fin de son exécution :

```javascript essai
function creerCompteur() {
  let n = 0;                 // variable « privée »
  return () => {
    n++;
    return n;
  };
}
const kills = creerCompteur();
const morts = creerCompteur();
console.log(kills(), kills(), kills());   // 1 2 3
console.log(morts());                     // 1 : un compteur indépendant
```

Personne d'autre ne peut modifier `n` : c'est une façon de protéger un état. Les gestionnaires d'événements (chapitre DOM) utilisent sans arrêt ce mécanisme.

## Les fonctions sont des valeurs

On peut ranger une fonction dans une variable, la passer en argument, la renvoyer. Une fonction passée à une autre s'appelle un **callback** :

```javascript essai
function repeter(n, action) {
  for (let i = 0; i < n; i++) {
    action(i);
  }
}
repeter(3, (i) => console.log(`Vague de monstres n°${i + 1}`));

setTimeout(() => console.log("…une seconde plus tard"), 1000);
```

C'est la base de tout le JavaScript : `setTimeout(callback, délai)`, `bouton.addEventListener("click", callback)`, `tableau.map(callback)`… Une fonction qui reçoit ou renvoie une fonction est dite **d'ordre supérieur**.

Attention à la différence entre **passer** une fonction et **l'appeler** :

```javascript
setTimeout(saluer, 1000);     // bon : on donne la fonction
setTimeout(saluer(), 1000);   // faux : on l'appelle tout de suite et on donne son résultat
```

=== exercice js-03-e1 | Fléchées
Écris ces trois fonctions **fléchées** (avec `const`) :
- `carre(x)` renvoie `x` au carré ;
- `estPair(n)` renvoie `true` si `n` est pair ;
- `initiales(prenom, nom)` renvoie les deux initiales en majuscules, séparées par un point et suivies d'un point : `initiales("steve", "minecraft")` → `"S.M."`.
--- depart
const carre = (x) => {
  x * x;
};
--- tests
egal(carre(4), 16, "carre(4)")
egal(carre(-3), 9, "carre(-3)")
egal(estPair(10), true, "estPair(10)")
egal(estPair(7), false, "estPair(7)")
egal(estPair(0), true, "estPair(0)")
egal(initiales("steve", "minecraft"), "S.M.", "initiales(steve, minecraft)")
egal(initiales("Alex", "dupont"), "A.D.", "initiales(Alex, dupont)")
ok(!/function/.test(String(carre) + String(estPair) + String(initiales)), "trois fonctions fléchées")
--- solution
const carre = (x) => x * x;
const estPair = (n) => n % 2 === 0;
const initiales = (prenom, nom) => `${prenom[0].toUpperCase()}.${nom[0].toUpperCase()}.`;
--- indice
Le code de départ a des accolades mais pas de `return` : il renvoie `undefined`. Enlève les accolades, ou ajoute `return`.
--- indice
`n % 2` est le reste de la division par 2 ; `texte[0]` est la première lettre.
===

=== exercice js-03-e2 | Compteur à fermeture
Écris `creerCompteur(depart = 0)` qui renvoie un **objet** avec trois fonctions :
- `plus()` ajoute 1 et renvoie la nouvelle valeur ;
- `moins()` retire 1 et renvoie la nouvelle valeur ;
- `valeur()` renvoie la valeur actuelle.

Deux compteurs doivent être indépendants, et la valeur ne doit pas être modifiable de l'extérieur autrement que par ces fonctions.
--- depart
function creerCompteur(depart = 0) {
  return {};
}
--- tests
const a = creerCompteur()
egal(a.plus(), 1, "a.plus() → 1")
egal(a.plus(), 2, "a.plus() → 2")
egal(a.moins(), 1, "a.moins() → 1")
const b = creerCompteur(10)
egal(b.plus(), 11, "b part de 10")
egal(a.valeur(), 1, "a n'a pas bougé")
a.n = 1000
egal(a.valeur(), 1, "la valeur est privée")
--- solution
function creerCompteur(depart = 0) {
  let n = depart;
  return {
    plus: () => ++n,
    moins: () => --n,
    valeur: () => n,
  };
}
--- indice
Déclare `let n = depart;` dans la fonction, puis renvoie un objet dont les fonctions modifient ce `n`.
--- indice
`return { plus: () => { n++; return n; }, … }`
===

=== exercice js-03-e3 | Appliquer à chacun
Écris `appliquer(tableau, f)` qui renvoie un **nouveau** tableau contenant `f(x)` pour chaque élément `x` (sans utiliser `map`, que tu verras au chapitre suivant). Le tableau d'origine ne doit pas changer.

Écris ensuite `moyenne(...notes)` qui renvoie la moyenne de ses arguments, ou `0` s'il n'y en a aucun.
--- depart
function appliquer(tableau, f) {
  for (let i = 0; i < tableau.length; i++) {
    tableau[i] = f(tableau[i]);
  }
  return tableau;
}
--- tests
const t = [1, 2, 3]
egal(appliquer(t, (x) => x * 10), [10, 20, 30], "appliquer ×10")
egal(t, [1, 2, 3], "le tableau d'origine n'a pas changé")
egal(appliquer(["a", "b"], (s) => s.toUpperCase()), ["A", "B"], "majuscules")
egal(appliquer([], (x) => x), [], "tableau vide")
egal(moyenne(10, 20), 15, "moyenne(10, 20)")
egal(moyenne(7), 7, "moyenne(7)")
egal(moyenne(), 0, "moyenne() sans argument")
--- solution
function appliquer(tableau, f) {
  const resultat = [];
  for (const x of tableau) {
    resultat.push(f(x));
  }
  return resultat;
}

function moyenne(...notes) {
  if (notes.length === 0) return 0;
  let s = 0;
  for (const n of notes) s += n;
  return s / notes.length;
}
--- indice
Crée un tableau vide `const resultat = [];` et ajoute chaque résultat avec `resultat.push(...)`.
--- indice
`...notes` dans les paramètres range tous les arguments dans le tableau `notes`.
===

=== quiz
? Que renvoie `const f = (x) => { x * 2 };` appelée avec 5 ?
+ `undefined`
- `10`
> Avec des accolades, il faut un return explicite.

? Que vaut un paramètre pour lequel on n'a passé aucun argument (et sans valeur par défaut) ?
= undefined
> JavaScript ne vérifie pas le nombre d'arguments.

? Quel est le bon appel ?
+ `setTimeout(saluer, 1000)`
- `setTimeout(saluer(), 1000)`
> On passe la fonction, on ne l'appelle pas.

? Qu'est-ce qu'une fermeture (closure) ?
+ Une fonction qui garde accès aux variables de l'endroit où elle a été créée
- Une fonction qui ne renvoie rien
- Une fonction qui ferme le programme
> Elle « emporte » son environnement avec elle.

? Que fait `function f(...args)` ?
+ Range tous les arguments dans le tableau `args`
- Copie un tableau
- Crée trois paramètres
> C'est le paramètre reste.

? Où existe une variable déclarée avec `let` dans un `if` ?
+ Seulement dans les accolades du if
- Dans toute la fonction
- Partout dans le programme
> let et const ont une portée de bloc.
===

=== cartes
Q: Fonction fléchée avec retour implicite ?
R: `const double = (x) => x * 2;`
Q: Paramètre par défaut ?
R: `function f(a, b = 0) { … }`
Q: Paramètre reste ?
R: `function total(...nombres)` : tous les arguments dans un tableau.
Q: Objet d'options déstructuré ?
R: `function f({ nom, port = 25565 }) { … }` puis `f({ nom: "x" })`
Q: Fermeture : exemple type ?
R: Une fonction renvoyée qui modifie une variable `let` de la fonction qui l'a créée (compteur).
Q: Callback ?
R: Une fonction passée en argument à une autre, qui l'appellera plus tard.
===
