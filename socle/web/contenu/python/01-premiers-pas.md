---
id: py-01
langage: python
ordre: 1
titre: Premiers pas : afficher, calculer, ranger
resume: print, opérations, variables, types, f-strings, input, lire une erreur.
duree: 30
objectifs: afficher du texte et des résultats avec print; calculer avec + - * / // % **; ranger des valeurs dans des variables; distinguer int, float, str et bool; lire le message d'erreur de Python
---
## Un programme, c'est une liste d'ordres

Python lit ton fichier **de haut en bas, une ligne après l'autre**, et exécute chaque ligne. Rien de magique : si une ligne est fausse, il s'arrête là et te dit pourquoi.

```python essai
print("Bonjour")
print("Je sais compter :", 2 + 3)
```

`print(...)` affiche ce qu'on lui donne entre parenthèses. Plusieurs valeurs séparées par des virgules sont affichées sur la même ligne, séparées par un espace.

- Du **texte** s'écrit entre guillemets : `"Bonjour"` ou `'Bonjour'`. On appelle ça une **chaîne** (*string*).
- Un **nombre** s'écrit sans guillemets : `42`, `3.5`.
- `"2 + 3"` affiche le texte `2 + 3` ; `2 + 3` affiche `5`.

## Calculer

| Opération | Symbole | Exemple | Résultat |
|---|---|---|---|
| Addition | `+` | `7 + 2` | `9` |
| Soustraction | `-` | `7 - 2` | `5` |
| Multiplication | `*` | `7 * 2` | `14` |
| Division | `/` | `7 / 2` | `3.5` |
| Division entière | `//` | `7 // 2` | `3` |
| Reste (modulo) | `%` | `7 % 2` | `1` |
| Puissance | `**` | `2 ** 10` | `1024` |

`//` et `%` vont ensemble et servent tout le temps. Exemple concret : un stack Minecraft contient 64 blocs. Avec 200 blocs :

```python essai
print(200 // 64)   # nombre de stacks complets : 3
print(200 % 64)    # blocs qui restent : 8
```

> `/` donne **toujours** un nombre à virgule : `10 / 2` vaut `5.0`, pas `5`. Si tu veux un entier, utilise `//`.

Les priorités sont celles des maths : `2 + 3 * 4` vaut `14`. Mets des parenthèses dès que tu as un doute : `(2 + 3) * 4` vaut `20`.

Tout ce qui suit un `#` est un **commentaire** : Python l'ignore. Sers-t'en pour expliquer le *pourquoi*, pas le *quoi*.

## Les variables : des étiquettes sur des valeurs

```python essai
blocs = 200
par_stack = 64
stacks = blocs // par_stack
print("Stacks :", stacks)
```

`blocs = 200` ne veut **pas** dire « blocs est égal à 200 » comme en maths. Ça veut dire : *calcule ce qui est à droite, puis colle l'étiquette `blocs` dessus*. D'où cette ligne, absurde en maths mais très courante :

```python essai
vies = 3
vies = vies - 1   # on calcule 3 - 1, puis vies désigne 2
vies -= 1         # raccourci : même chose
print(vies)       # 1
```

Règles pour les noms :

- lettres, chiffres et `_`, sans commencer par un chiffre : `score_max`, `joueur2` ;
- Python distingue majuscules et minuscules : `Score` et `score` sont deux variables différentes ;
- convention Python : minuscules et mots séparés par `_` (*snake_case*) ;
- évite les accents : ça fonctionne, mais beaucoup d'outils et de claviers s'y prennent mal.

## Les types de base

Chaque valeur a un **type**. `type(x)` te le donne.

| Type | Exemples | Sert à |
|---|---|---|
| `int` | `0`, `-7`, `200` | nombres entiers |
| `float` | `3.5`, `0.1`, `5.0` | nombres à virgule (avec un **point**) |
| `str` | `"Steve"`, `'64'`, `""` | du texte |
| `bool` | `True`, `False` | vrai ou faux |

Le type décide de ce qu'on peut faire :

```python essai
print(3 + 4)        # 7      : addition de deux int
print("3" + "4")    # 34     : collage de deux str
print("ha" * 3)     # hahaha : répétition
print("3" + 4)      # erreur : on ne colle pas un texte et un nombre
```

Pour passer d'un type à l'autre : `int("42")` donne `42`, `str(42)` donne `"42"`, `float("2.5")` donne `2.5`.

> Les nombres à virgule ne sont pas exacts : `0.1 + 0.2` donne `0.30000000000000004`. C'est normal et vrai dans tous les langages : l'ordinateur stocke les nombres en binaire. Pour de l'argent, on compte en centimes avec des `int`.

## Les f-strings : mélanger texte et valeurs

Le plus propre pour fabriquer un texte avec des valeurs dedans : un `f` devant les guillemets, et les valeurs entre `{ }`.

```python essai
nom = "Steve"
pv = 17.5
print(f"{nom} a {pv} points de vie")
print(f"Moitié : {pv / 2}")
print(f"Arrondi à 1 décimale : {pv / 3:.1f}")
```

`{valeur:.1f}` veut dire « nombre à virgule, 1 chiffre après la virgule ». `:.2f` en donne deux.

## Lire ce que tape l'utilisateur

`input()` attend une ligne tapée au clavier et la renvoie **toujours sous forme de texte** (`str`), même si on tape un nombre.

```python
age = input()          # si on tape 25, age vaut "25" (texte)
age = int(input())     # conversion : age vaut 25 (nombre)
print(age + 10)
```

Dans l'appli, ce que « tape » l'utilisateur se met dans le champ **Entrée** du bac à sable (une valeur par ligne).

## Lire une erreur (la compétence n°1)

Quand Python s'arrête, il affiche un **traceback**. Lis-le **par la fin** :

```texte
Traceback (most recent call last):
  File "<ton code>", line 2, in <module>
TypeError: can only concatenate str (not "int") to str
```

1. **Dernière ligne** : le type d'erreur (`TypeError`) et le message. Ici : « on ne peut coller que du texte à du texte ».
2. **Ligne au-dessus** : où ça s'est produit (`line 2`).
3. Le reste indique le chemin pour y arriver (utile plus tard, avec les fonctions).

Les plus fréquentes au début : `NameError` (nom inconnu, souvent une faute de frappe), `SyntaxError` (Python n'arrive pas à lire la ligne), `TypeError` (mauvais type), `ValueError` (bon type, mauvaise valeur : `int("abc")`).

Dans Socle, sous chaque erreur, un encadré **En clair** traduit les cas courants. Mais lis toujours le message original d'abord : c'est lui que tu verras sur ton PC.

=== exercice py-01-e1 | Afficher exactement
type: sortie
Écris un programme qui affiche **exactement** ces trois lignes (majuscules, espaces et ponctuation compris).

La vérification compare ta sortie caractère par caractère : c'est volontairement strict, comme le serait un autre programme qui lirait ta sortie.
--- depart
print("Bonjour")
--- sortie
Bonjour Steve
Il me reste 3 vies.
Fin du test : 100 %
--- solution
print("Bonjour Steve")
print("Il me reste 3 vies.")
print("Fin du test : 100 %")
--- indice
Un `print(...)` par ligne. Le texte va entre guillemets.
--- indice
Vérifie l'espace avant `:` et avant `%` sur la dernière ligne.
===

=== exercice py-01-e2 | Ranger des blocs en stacks
Tu as `blocs = 200`. Un stack contient 64 blocs.

Complète le code pour que :
- `stacks` contienne le nombre de stacks **complets** ;
- `reste` contienne le nombre de blocs qui restent.

Utilise des **calculs** à partir de `blocs` : les tests relancent ton code avec d'autres valeurs (130, 64, 5…). Écrire `stacks = 3` directement ne passera pas.
--- depart
blocs = 200
stacks = 0
reste = 0
print(f"{stacks} stacks et {reste} blocs")
--- tests
egal(stacks, 3, "200 blocs → 3 stacks")
egal(reste, 8, "200 blocs → 8 qui restent")
for n, s, r in [(130, 2, 2), (64, 1, 0), (5, 0, 5)]:
    autre = relancer("blocs = 200", f"blocs = {n}")
    egal((autre["stacks"], autre["reste"]), (s, r), f"{n} blocs → {s} stacks et {r} qui restent")
--- solution
blocs = 200
stacks = blocs // 64
reste = blocs % 64
print(f"{stacks} stacks et {reste} blocs")
--- indice
La division entière `//` donne le nombre de stacks complets.
--- indice
Le reste de la division se calcule avec `%`.
===

=== exercice py-01-e3 | Moyenne de trois temps
On mesure trois temps de chargement en secondes : `t1`, `t2`, `t3`.

1. Calcule leur moyenne dans une variable `moyenne`.
2. Affiche-la avec **une** décimale, sous la forme : `Moyenne : 2.3 s`

Attention aux priorités : `t1 + t2 + t3 / 3` ne calcule pas une moyenne.
--- depart
t1 = 2.4
t2 = 1.9
t3 = 2.6
moyenne = 0
print(moyenne)
--- tests
ok(abs(moyenne - 2.3) < 1e-9, "moyenne vaut (2.4 + 1.9 + 2.6) / 3")
egal(sortie().strip(), "Moyenne : 2.3 s", "affichage « Moyenne : 2.3 s »")
autre = relancer("t1 = 2.4", "t1 = 5.0")
ok(abs(autre["moyenne"] - (5.0 + 1.9 + 2.6) / 3) < 1e-9, "la moyenne est bien calculée (essai avec t1 = 5.0)")
--- solution
t1 = 2.4
t2 = 1.9
t3 = 2.6
moyenne = (t1 + t2 + t3) / 3
print(f"Moyenne : {moyenne:.1f} s")
--- indice
Parenthèses : `(t1 + t2 + t3) / 3`.
--- indice
Pour une décimale dans une f-string : `{moyenne:.1f}`.
===

=== exercice py-01-e4 | Dans 10 ans
type: sortie
Le programme reçoit un âge sur l'entrée (ici `25`). Lis-le avec `input()` (sans texte entre les parenthèses), puis affiche :

`Dans 10 ans, tu auras 35 ans.`

Le code de départ contient l'erreur classique : lance-le avec **Exécuter** et lis le message avant de corriger.
--- entree
25
--- depart
age = input()
print("Dans 10 ans, tu auras " + age + 10 + " ans.")
--- sortie
Dans 10 ans, tu auras 35 ans.
--- solution
age = int(input())
print(f"Dans 10 ans, tu auras {age + 10} ans.")
--- indice
`input()` renvoie du texte. Convertis-le avec `int(...)` avant de calculer.
--- indice
Une f-string évite les conversions pour l'affichage : `f"... {age + 10} ..."`.
===

=== quiz
? Que vaut `17 // 5` ?
- 3.4
+ 3
- 2
- 4
> `//` est la division entière : on garde la partie entière de 17 / 5 = 3.4.

? Que vaut `17 % 5` ?
= 2
> `%` donne le reste : 17 = 3 × 5 + **2**.

? Que vaut `10 / 2` ?
- 5
+ 5.0
- "5"
> `/` renvoie toujours un `float`, même quand la division tombe juste.

? Quel est le type de `input()` quand l'utilisateur tape `42` ?
- int
- float
+ str
> `input()` renvoie toujours du texte. Il faut `int(input())` pour obtenir un nombre.

? Après ces lignes, que vaut `x` ?
```python
x = 5
x = x * 2
x -= 3
```
= 7
> 5 × 2 = 10, puis 10 − 3 = 7. Chaque ligne repart de la valeur actuelle.

? Quand Python affiche un traceback, où lis-tu en premier ?
- La première ligne, « Traceback (most recent call last) »
+ La dernière ligne : type d'erreur et message
- Le numéro de ligne tout en haut
> La dernière ligne dit **ce qui** s'est passé ; la ligne au-dessus dit **où**.

? Lesquelles de ces lignes provoquent une erreur ?
+ `print("Score : " + 10)`
- `print("Score :", 10)`
- `print(f"Score : {10}")`
+ `print(int("dix"))`
> On ne colle pas `str` + `int` avec `+` (TypeError), et `int("dix")` ne peut pas convertir ce texte (ValueError). La virgule et la f-string, elles, fonctionnent.
===

=== cartes
Q: Différence entre `/` et `//` ?
R: `/` donne toujours un float (`7 / 2` → `3.5`). `//` donne la division entière (`7 // 2` → `3`).
Q: À quoi sert `%` ?
R: Le reste de la division entière : `200 % 64` → `8`. Pratique pour « ce qui reste », pair/impair (`n % 2`).
Q: Que renvoie `input()` ?
R: Toujours une chaîne (`str`). Convertir avec `int(...)` ou `float(...)` pour calculer.
Q: Comment insérer une valeur dans un texte proprement ?
R: Une f-string : `f"{nom} a {pv} PV"`. Avec `{x:.2f}` pour 2 décimales.
Q: Que veut dire `x = x + 1` ?
R: Calcule `x + 1` avec la valeur actuelle, puis fais désigner ce résultat par `x`. Raccourci : `x += 1`.
Q: Dans un traceback, que lire en premier ?
R: La dernière ligne (type + message), puis la ligne juste au-dessus (où).
Q: Les 4 types de base ?
R: `int` (entier), `float` (virgule), `str` (texte), `bool` (`True` / `False`).
===
