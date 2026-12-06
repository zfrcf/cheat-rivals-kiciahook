---
id: js-02
langage: javascript
ordre: 2
titre: Conditions et boucles
resume: if, else, switch, l'opérateur ternaire, les valeurs « fausses », ?? et les boucles for, for…of et while.
duree: 40
objectifs: écrire des conditions avec if, else if et else; connaître les valeurs falsy; choisir entre ||, ?? et le ternaire; utiliser switch; parcourir avec for, for…of et while; contrôler une boucle avec break et continue
---
## if, else if, else

Les accolades délimitent les blocs ; la condition est **entre parenthèses** :

```javascript essai
const pv = 6;
if (pv <= 0) {
  console.log("Mort");
} else if (pv < 8) {
  console.log("En danger");
} else {
  console.log("En forme");
}
```

Comparaisons : `===`, `!==`, `<`, `<=`, `>`, `>=`. Combinaisons : `&&` (et), `||` (ou), `!` (non).

```javascript
if (age >= 13 && !estBanni) { … }
```

## Valeurs « vraies » et « fausses »

Une condition n'est pas forcément un booléen. JavaScript convertit la valeur, et **six valeurs** comptent comme fausses (*falsy*) :

`false`, `0`, `""` (texte vide), `null`, `undefined`, `NaN`.

Tout le reste est vrai (*truthy*), y compris `"0"`, `"false"`, `[]` (tableau vide) et `{}`.

```javascript essai
const pseudo = "";
if (!pseudo) {
  console.log("Pseudo manquant");
}
console.log(Boolean("0"), Boolean([]), Boolean(0));
```

## Valeurs par défaut : `||` et `??`

```javascript essai
const reglageVolume = 0;            // l'utilisateur a choisi « muet »
console.log(reglageVolume || 50);   // 50 : faux ! 0 est falsy
console.log(reglageVolume ?? 50);   // 0  : ?? ne remplace que null et undefined
```

- `a || b` : `b` si `a` est **falsy** (y compris 0 et "").
- `a ?? b` : `b` seulement si `a` est `null` ou `undefined`.

Pour une valeur par défaut, `??` est presque toujours ce que tu veux. Cousin utile : `obj?.prop`, qui renvoie `undefined` au lieu de planter si `obj` est vide (on le reverra avec les objets).

## Le ternaire

Une condition **qui produit une valeur**, en une ligne :

```javascript essai
const joueurs = 1;
const texte = `${joueurs} joueur${joueurs > 1 ? "s" : ""} en ligne`;
console.log(texte);
```

`condition ? siVrai : siFaux`. Parfait pour un petit choix ; au-delà de deux cas, reviens au `if`.

## switch

Pour comparer **une** valeur à plusieurs cas précis :

```javascript essai
const dimension = "nether";
switch (dimension) {
  case "overworld":
    console.log("Monde normal");
    break;
  case "nether":
  case "end":
    console.log("Dimension dangereuse");
    break;
  default:
    console.log("Dimension inconnue");
}
```

N'oublie pas `break` : sans lui, l'exécution « tombe » dans le cas suivant. (Ici, `nether` et `end` partagent volontairement le même code.)

## Les boucles

```javascript essai
// for classique : initialisation ; condition ; étape
for (let i = 1; i <= 3; i++) {
  console.log(`Tour ${i}`);
}

// for…of : chaque élément d'un tableau (ou chaque lettre d'un texte)
const mods = ["Sodium", "Iris", "Lithium"];
for (const mod of mods) {
  console.log(mod);
}

// while : tant que la condition est vraie
let faim = 3;
while (faim > 0) {
  console.log(`Je mange… (faim ${faim})`);
  faim--;
}
```

| Boucle | Quand |
|---|---|
| `for (let i = 0; i < n; i++)` | on a besoin du compteur `i` |
| `for (const x of tableau)` | parcourir les éléments : le plus lisible |
| `while (condition)` | on ne sait pas combien de tours à l'avance |

> Ne confonds pas `for…of` (les **valeurs**) avec `for…in` (les **clés** d'un objet). Sur un tableau, `for…in` donne les indices sous forme de texte : piège.

`break` sort de la boucle ; `continue` passe directement au tour suivant.

```javascript essai
for (const n of [3, -1, 8, 0, 5]) {
  if (n < 0) continue;     // on ignore les négatifs
  if (n === 0) break;      // on s'arrête au premier zéro
  console.log(n);
}
```

=== exercice js-02-e1 | Mention
Complète la fonction `mention(note)` pour qu'elle **renvoie** (avec `return`) :
- `"Note invalide"` si la note est inférieure à 0 ou supérieure à 20 ;
- `"Très bien"` à partir de 16 ;
- `"Bien"` à partir de 14 ;
- `"Assez bien"` à partir de 12 ;
- `"Passable"` à partir de 10 ;
- `"Ajourné"` sinon.

(Les fonctions sont détaillées au chapitre suivant : ici, écris seulement le corps.)
--- depart
function mention(note) {
  return "Ajourné";
}
--- tests
egal(mention(17), "Très bien", "mention(17)")
egal(mention(16), "Très bien", "mention(16) : la borne compte")
egal(mention(14.5), "Bien", "mention(14.5)")
egal(mention(12), "Assez bien", "mention(12)")
egal(mention(10), "Passable", "mention(10)")
egal(mention(9.9), "Ajourné", "mention(9.9)")
egal(mention(-1), "Note invalide", "mention(-1)")
egal(mention(21), "Note invalide", "mention(21)")
--- solution
function mention(note) {
  if (note < 0 || note > 20) {
    return "Note invalide";
  }
  if (note >= 16) {
    return "Très bien";
  } else if (note >= 14) {
    return "Bien";
  } else if (note >= 12) {
    return "Assez bien";
  } else if (note >= 10) {
    return "Passable";
  }
  return "Ajourné";
}
--- indice
Commence par le cas invalide : `if (note < 0 || note > 20) { return "Note invalide"; }`.
--- indice
Ensuite, teste du plus haut au plus bas : le premier `if` vrai l'emporte.
===

=== exercice js-02-e2 | Volume par défaut
La fonction `volumeEffectif(reglage)` reçoit le volume choisi par l'utilisateur, ou `undefined`/`null` s'il n'a rien choisi. Elle doit renvoyer `50` dans ce cas, et sinon le réglage **tel quel**, même s'il vaut `0` (muet).

Le code de départ a un bug : trouve-le.
--- depart
function volumeEffectif(reglage) {
  return reglage || 50;
}
--- tests
egal(volumeEffectif(undefined), 50, "rien choisi → 50")
egal(volumeEffectif(null), 50, "null → 50")
egal(volumeEffectif(80), 80, "80 → 80")
egal(volumeEffectif(0), 0, "0 (muet) doit rester 0")
--- solution
function volumeEffectif(reglage) {
  return reglage ?? 50;
}
--- indice
`0` est une valeur *falsy* : `0 || 50` vaut 50. Quel opérateur ne remplace que `null` et `undefined` ?
===

=== exercice js-02-e3 | Compter les voyelles
Complète `compterVoyelles(texte)` qui renvoie le nombre de voyelles (`a e i o u y`, minuscules **ou** majuscules) dans `texte`. Utilise une boucle `for…of`.
--- depart
function compterVoyelles(texte) {
  let n = 0;
  return n;
}
--- tests
egal(compterVoyelles("creeper"), 3, "creeper → 3")
egal(compterVoyelles("ENDERMAN"), 3, "ENDERMAN → 3")
egal(compterVoyelles("rythme"), 2, "rythme → 2 (y compte)")
egal(compterVoyelles(""), 0, "texte vide → 0")
egal(compterVoyelles("Bzzt !"), 0, "aucune voyelle → 0")
--- solution
function compterVoyelles(texte) {
  let n = 0;
  for (const lettre of texte.toLowerCase()) {
    if ("aeiouy".includes(lettre)) {
      n++;
    }
  }
  return n;
}
--- indice
`for (const lettre of texte)` parcourt les lettres une par une.
--- indice
Passe d'abord le texte en minuscules, puis teste `"aeiouy".includes(lettre)`.
===

=== exercice js-02-e4 | Pyramide
type: sortie
Le programme lit une hauteur avec `prompt()` (ici, l'entrée fournie vaut `4`). Affiche une pyramide d'étoiles de cette hauteur, centrée avec des espaces **à gauche seulement** :

```texte
   *
  ***
 *****
*******
```

À la ligne `i` (de 1 à `h`), il y a `h - i` espaces puis `2 × i - 1` étoiles.
--- entree
4
--- depart
const h = Number(prompt());
for (let i = 1; i <= h; i++) {
  console.log("*");
}
--- sortie
   *
  ***
 *****
*******
--- solution
const h = Number(prompt());
for (let i = 1; i <= h; i++) {
  console.log(" ".repeat(h - i) + "*".repeat(2 * i - 1));
}
--- indice
`"*".repeat(3)` donne `"***"`.
===

=== quiz
? Laquelle de ces valeurs est *truthy* ?
- `0`
- `""`
+ `"0"`
- `null`
> Un texte non vide est vrai, même s'il contient « 0 ».

? Que vaut `0 ?? 10` ?
= 0
> ?? ne remplace que null et undefined.

? Que se passe-t-il si on oublie `break` dans un `case` de switch ?
+ L'exécution continue dans le cas suivant
- Une erreur de syntaxe
- Rien de particulier
> C'est le « fall-through ».

? Quelle boucle pour parcourir les éléments d'un tableau ?
+ `for (const x of tableau)`
- `for (const x in tableau)`
> for…in donne les clés (indices en texte).

? Que fait `continue` ?
+ Passe au tour suivant de la boucle
- Sort de la boucle
- Recommence la boucle depuis le début
> break, lui, sort de la boucle.

? Que vaut `joueurs > 1 ? "s" : ""` quand `joueurs` vaut 1 ?
+ `""`
- `"s"`
> La condition est fausse : on prend la valeur après les deux-points.
===

=== cartes
Q: Les 6 valeurs falsy ?
R: `false`, `0`, `""`, `null`, `undefined`, `NaN`
Q: `||` vs `??` ?
R: `||` remplace toute valeur falsy (dont 0 et "") ; `??` seulement null et undefined.
Q: Ternaire ?
R: `condition ? siVrai : siFaux`
Q: for…of vs for…in ?
R: for…of : les valeurs d'un tableau ; for…in : les clés d'un objet.
Q: break / continue ?
R: break sort de la boucle ; continue passe au tour suivant.
Q: Répéter un texte n fois ?
R: `"ab".repeat(n)`
===
