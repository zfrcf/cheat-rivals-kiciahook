---
id: py-04
langage: python
ordre: 4
titre: Les listes
resume: Créer, lire, modifier, trier, découper ; parcourir avec for et enumerate ; compréhensions ; tuples.
duree: 35
objectifs: créer une liste et accéder à ses éléments par indice (y compris négatif); ajouter, retirer, chercher et trier; découper une liste avec le slicing; parcourir avec for et enumerate; écrire une compréhension de liste simple
---
## Une variable, plusieurs valeurs

```python essai
inventaire = ["pioche", "pain", "torche", "épée"]
print(inventaire[0])      # pioche : le PREMIER élément est à l'indice 0
print(inventaire[3])      # épée
print(inventaire[-1])     # épée : -1 = le dernier
print(len(inventaire))    # 4
```

Une liste est **ordonnée** et **modifiable**. Ses indices vont de `0` à `len(liste) - 1`. Demander `inventaire[4]` provoque une `IndexError` : il n'y a que 4 éléments (indices 0 à 3).

Les indices négatifs comptent depuis la fin : `-1` le dernier, `-2` l'avant-dernier.

## Modifier une liste

```python essai
sac = ["pain"]
sac.append("torche")        # ajoute à la fin
sac.insert(0, "pioche")     # insère à l'indice 0
sac[1] = "steak"            # remplace l'élément d'indice 1
retire = sac.pop()          # retire et renvoie le dernier
sac.remove("pioche")        # retire la première occurrence de cette valeur
print(sac, retire)
```

| Méthode | Effet |
|---|---|
| `l.append(x)` | ajoute `x` à la fin |
| `l.insert(i, x)` | insère `x` à l'indice `i` |
| `l.pop()` / `l.pop(i)` | retire et **renvoie** le dernier / celui d'indice `i` |
| `l.remove(x)` | retire la première valeur égale à `x` (erreur si absente) |
| `l.sort()` | trie **sur place** (modifie la liste) |
| `l.reverse()` | inverse l'ordre sur place |
| `l.index(x)` | indice de la première occurrence de `x` |
| `l.count(x)` | nombre d'occurrences de `x` |

Et des fonctions qui marchent sur toute liste : `len(l)`, `sum(l)`, `min(l)`, `max(l)`, `sorted(l)`.

> `l.sort()` modifie la liste et **renvoie `None`**. `sorted(l)` renvoie une **nouvelle** liste triée et laisse l'originale intacte. Écrire `l = l.sort()` détruit ta liste (elle devient `None`).

`x in l` teste la présence : `if "pain" in sac:`.

## Découper : le slicing

`liste[debut:fin]` renvoie une **nouvelle liste** de `debut` (inclus) à `fin` (exclu), même règle que `range`.

```python essai
n = [10, 20, 30, 40, 50, 60]
print(n[1:4])    # [20, 30, 40]
print(n[:2])     # [10, 20]          : depuis le début
print(n[3:])     # [40, 50, 60]      : jusqu'à la fin
print(n[-2:])    # [50, 60]          : les deux derniers
print(n[::2])    # [10, 30, 50]      : un sur deux
print(n[::-1])   # [60, 50, ..., 10] : à l'envers
```

Le slicing marche aussi sur les textes : `"Minecraft"[:4]` donne `"Mine"`.

## Parcourir

```python essai
scores = [12, 7, 19, 3]
for s in scores:
    print(s)

for i, s in enumerate(scores):
    print(f"Joueur {i + 1} : {s} points")
```

`enumerate` donne à la fois l'indice et la valeur. C'est plus propre que `for i in range(len(scores))`, que tu croiseras pourtant souvent.

> Ne retire pas d'éléments d'une liste **pendant** que tu la parcours avec `for` : des éléments sont sautés. Construis plutôt une nouvelle liste avec ce que tu gardes.

## Les compréhensions de liste

Construire une liste à partir d'une autre est si fréquent que Python a une syntaxe dédiée :

```python essai
prix = [3, 12, 7, 25]
doubles = [p * 2 for p in prix]              # [6, 24, 14, 50]
chers = [p for p in prix if p > 10]          # [12, 25]
print(doubles, chers)
```

Lis-la ainsi : « `p * 2` pour chaque `p` de `prix` (si condition) ». C'est équivalent à une boucle avec `append`, en une ligne. Garde-les **courtes** : si ça ne tient pas sur une ligne lisible, écris la boucle.

## Copie ou même liste ?

```python essai
a = [1, 2, 3]
b = a          # b désigne LA MÊME liste
b.append(4)
print(a)       # [1, 2, 3, 4] : a a « changé » aussi
c = a.copy()   # vraie copie (ou a[:] ou list(a))
c.append(5)
print(a, c)
```

Une variable est une **étiquette** sur une valeur, pas une boîte qui la contient. `b = a` colle une deuxième étiquette sur la même liste. C'est la même idée qu'on retrouvera en Java (références) et, de façon plus stricte, en Rust (propriété).

## Les tuples

Un **tuple** s'écrit avec des parenthèses et **ne peut pas être modifié** :

```python essai
position = (12, 64, -30)
x, y, z = position        # déballage
print(y)
# position[0] = 5        # TypeError : un tuple est immuable
```

On l'utilise pour un petit groupe de valeurs qui vont ensemble (coordonnées, couleur RGB) et pour renvoyer plusieurs valeurs d'une fonction.

=== exercice py-04-e1 | Statistiques de scores
À partir de la liste `scores`, calcule :
- `meilleur` : le plus grand score ;
- `moyenne` : la moyenne (nombre à virgule) ;
- `au_dessus` : combien de scores sont **strictement** au-dessus de la moyenne.
--- depart
scores = [12, 7, 19, 3, 14]
meilleur = 0
moyenne = 0
au_dessus = 0
--- tests
egal(meilleur, 19, "meilleur = 19")
ok(abs(moyenne - 11.0) < 1e-9, "moyenne = 11.0")
egal(au_dessus, 3, "3 scores au-dessus de 11")
autre = relancer("scores = [12, 7, 19, 3, 14]", "scores = [5, 5, 5, 25]")
egal((autre["meilleur"], autre["au_dessus"]), (25, 1), "avec [5, 5, 5, 25] : meilleur 25, un seul au-dessus de 10")
--- solution
scores = [12, 7, 19, 3, 14]
meilleur = max(scores)
moyenne = sum(scores) / len(scores)
au_dessus = 0
for s in scores:
    if s > moyenne:
        au_dessus += 1
--- indice
`max`, `sum` et `len` font l'essentiel du travail.
--- indice
Pour `au_dessus`, un compteur dans une boucle, ou `len([s for s in scores if s > moyenne])`.
===

=== exercice py-04-e2 | Trier sans casser
`blocs` doit rester **dans son ordre d'origine**, et `tries` doit contenir les mêmes blocs triés par ordre alphabétique.

Le code de départ contient deux erreurs classiques : exécute-le et regarde ce qu'il affiche.
--- depart
blocs = ["pierre", "bois", "terre", "argile"]
tries = blocs.sort()
print(blocs)
print(tries)
--- tests
egal(blocs, ["pierre", "bois", "terre", "argile"], "blocs n'a pas été modifié")
egal(tries, ["argile", "bois", "pierre", "terre"], "tries contient la liste triée")
--- solution
blocs = ["pierre", "bois", "terre", "argile"]
tries = sorted(blocs)
print(blocs)
print(tries)
--- indice
`blocs.sort()` modifie `blocs` et renvoie `None`. Quelle fonction renvoie une **nouvelle** liste triée ?
===

=== exercice py-04-e3 | Filtrer l'inventaire
`objets` contient des noms d'objets. Construis la liste `outils` qui contient, **dans l'ordre**, les objets dont le nom commence par `"pioche"` ou `"hache"`, mis en **majuscules**.

Pour tester le début d'un texte : `nom.startswith("pioche")`. Pour les majuscules : `nom.upper()`.
--- depart
objets = ["pioche_fer", "pain", "hache_bois", "torche", "pioche_diamant", "seau"]
outils = []
print(outils)
--- tests
egal(outils, ["PIOCHE_FER", "HACHE_BOIS", "PIOCHE_DIAMANT"], "les trois outils, en majuscules, dans l'ordre")
autre = relancer('objets = ["pioche_fer", "pain", "hache_bois", "torche", "pioche_diamant", "seau"]', 'objets = ["seau", "hache_or"]')
egal(autre["outils"], ["HACHE_OR"], "avec une autre liste")
--- solution
objets = ["pioche_fer", "pain", "hache_bois", "torche", "pioche_diamant", "seau"]
outils = [o.upper() for o in objets if o.startswith("pioche") or o.startswith("hache")]
print(outils)
--- indice
Une boucle avec `if` et `append`, ou une compréhension : `[o.upper() for o in objets if ...]`.
===

=== exercice py-04-e4 | Les trois derniers à l'envers
Range dans `recents` les **trois derniers** éléments de `historique`, du plus récent au plus ancien, en une seule ligne de slicing.
--- depart
historique = ["login", "mine", "craft", "build", "logout"]
recents = []
--- tests
egal(recents, ["logout", "build", "craft"], "les trois derniers, du plus récent au plus ancien")
egal(historique, ["login", "mine", "craft", "build", "logout"], "historique inchangé")
autre = relancer('historique = ["login", "mine", "craft", "build", "logout"]', 'historique = [1, 2, 3, 4]')
egal(autre["recents"], [4, 3, 2], "avec [1, 2, 3, 4] → [4, 3, 2]")
--- solution
historique = ["login", "mine", "craft", "build", "logout"]
recents = historique[-3:][::-1]
--- indice
`historique[-3:]` donne les trois derniers. Comment inverser une liste avec un slice ?
--- indice
`[::-1]` inverse. On peut enchaîner deux slices.
===

=== quiz
? Avec `l = ["a", "b", "c"]`, que vaut `l[-1]` ?
= c
> L'indice -1 désigne le dernier élément.

? Que vaut `[10, 20, 30, 40][1:3]` ?
- [10, 20, 30]
+ [20, 30]
- [20, 30, 40]
> De l'indice 1 inclus à 3 exclu.

? Après `x = [3, 1, 2].sort()`, que vaut `x` ?
- [1, 2, 3]
+ None
- [3, 1, 2]
> `.sort()` trie sur place et renvoie `None`. Utilise `sorted(...)` pour obtenir une nouvelle liste.

? Qu'affiche ce code ?
```python
a = [1, 2]
b = a
b.append(3)
print(len(a))
```
= 3
> `a` et `b` désignent la même liste : l'ajout est visible des deux côtés.

? Que produit `[n * n for n in range(4)]` ?
+ [0, 1, 4, 9]
- [1, 4, 9, 16]
- [0, 2, 4, 6]
> `range(4)` donne 0 à 3, chacun élevé au carré.

? Lesquelles de ces opérations sont impossibles sur un tuple `t = (1, 2, 3)` ?
+ `t[0] = 5`
+ `t.append(4)`
- `x, y, z = t`
- `len(t)`
> Un tuple est immuable : on peut le lire et le déballer, pas le modifier.
===

=== cartes
Q: Indice du premier et du dernier élément d'une liste ?
R: `l[0]` et `l[-1]` (ou `l[len(l) - 1]`).
Q: `l.sort()` vs `sorted(l)` ?
R: `l.sort()` modifie la liste et renvoie None. `sorted(l)` renvoie une nouvelle liste triée.
Q: Que fait `l[a:b]` ?
R: Une nouvelle liste de l'indice a (inclus) à b (exclu). `l[::-1]` inverse.
Q: Parcourir indice + valeur ?
R: `for i, v in enumerate(l):`
Q: Compréhension de liste avec filtre ?
R: `[expr for x in liste if condition]`, ex. `[p for p in prix if p > 10]`
Q: `b = a` copie-t-il la liste ?
R: Non : b et a désignent la même liste. Copie : `a.copy()`, `a[:]` ou `list(a)`.
Q: Liste vs tuple ?
R: Liste `[...]` modifiable ; tuple `(...)` immuable, pour un petit groupe de valeurs liées.
===
