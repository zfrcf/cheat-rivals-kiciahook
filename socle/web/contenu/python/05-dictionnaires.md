---
id: py-05
langage: python
ordre: 5
titre: Dictionnaires et ensembles
resume: Associer des clés à des valeurs, compter, regrouper ; les ensembles pour l'unicité et les doublons.
duree: 35
objectifs: créer, lire et modifier un dictionnaire; éviter les KeyError avec in et get; parcourir clés et valeurs avec items; compter des occurrences; utiliser un set pour supprimer des doublons et comparer des collections
---
## Associer une clé à une valeur

Une liste range des valeurs par **position**. Un dictionnaire (`dict`) les range par **nom** :

```python essai
joueur = {"pseudo": "Steve", "pv": 20, "niveau": 7}
print(joueur["pseudo"])     # Steve
joueur["pv"] = 14           # modifier
joueur["or"] = 120          # ajouter une nouvelle clé
del joueur["niveau"]        # supprimer
print(joueur)
```

- Les **clés** sont uniques (souvent des textes, parfois des nombres ou des tuples).
- Les **valeurs** peuvent être n'importe quoi : nombres, textes, listes, d'autres dictionnaires.
- Depuis Python 3.7, un dictionnaire garde **l'ordre d'insertion**.

C'est la structure à laquelle ressemblent le JSON, les fichiers de configuration, et la réponse de la plupart des API web : savoir manipuler un dict, c'est savoir lire tout ça.

## Lire sans planter

```python essai
prix = {"pain": 2, "torche": 1}
print("pain" in prix)            # True
print(prix.get("épée"))          # None au lieu d'une erreur
print(prix.get("épée", 0))       # 0 : valeur par défaut
# print(prix["épée"])            # KeyError: 'épée'
```

`d[cle]` plante si la clé n'existe pas ; `d.get(cle, defaut)` renvoie la valeur par défaut. Choisis selon le cas : si la clé **doit** exister, `d[cle]` te prévient vite d'un bug ; si son absence est normale, `get`.

## Parcourir

```python essai
stock = {"fer": 12, "or": 3, "diamant": 1}
for nom in stock:                 # les clés
    print(nom)
for nom, qte in stock.items():    # clés ET valeurs
    print(f"{nom} : {qte}")
print(list(stock.keys()), list(stock.values()))
```

`items()` est le plus utilisé : il donne des paires `(clé, valeur)` qu'on déballe directement dans le `for`.

## Le motif du comptage

Compter des occurrences est l'usage n°1 des dictionnaires :

```python essai
drops = ["os", "flèche", "os", "os", "ficelle", "flèche"]
compte = {}
for d in drops:
    compte[d] = compte.get(d, 0) + 1
print(compte)     # {'os': 3, 'flèche': 2, 'ficelle': 1}
```

À chaque élément : « valeur actuelle (ou 0 si absente) + 1 ». La bibliothèque standard a même un outil tout fait, `collections.Counter`, que tu verras plus tard : comprends d'abord le motif à la main.

Variante : **regrouper** des éléments par une caractéristique.

```python essai
fichiers = ["photo.jpg", "notes.txt", "jeu.jar", "vacances.jpg", "mod.jar"]
par_type = {}
for f in fichiers:
    ext = f.split(".")[-1]
    if ext not in par_type:
        par_type[ext] = []
    par_type[ext].append(f)
print(par_type)
```

C'est exactement la logique d'un script qui range ton dossier Téléchargements par type de fichier.

## Les ensembles (set)

Un `set` est une collection **sans doublons et sans ordre** :

```python essai
vus = {"fer", "or", "fer", "charbon"}
print(vus)                     # {'fer', 'or', 'charbon'} (ordre quelconque)
vus.add("diamant")
print("or" in vus)             # test très rapide, même avec des millions d'éléments

doublons = [3, 1, 3, 2, 1]
print(sorted(set(doublons)))   # [1, 2, 3] : on retire les doublons
```

Opérations ensemblistes, très pratiques pour comparer deux listes :

| Opération | Résultat |
|---|---|
| `a & b` | éléments présents dans les deux |
| `a \| b` | éléments présents dans l'un ou l'autre |
| `a - b` | éléments de `a` absents de `b` |

```python essai
mods_pc = {"sodium", "iris", "litematica", "modmenu"}
mods_serveur = {"sodium", "lithium", "modmenu"}
print(mods_pc - mods_serveur)   # ce que tu as en trop côté client
print(mods_pc & mods_serveur)   # en commun
```

> `{}` crée un **dictionnaire** vide, pas un ensemble. Un ensemble vide s'écrit `set()`.

## Choisir la bonne structure

| Besoin | Structure |
|---|---|
| suite ordonnée, doublons possibles | `list` |
| petit groupe fixe de valeurs | `tuple` |
| retrouver une valeur par un nom / une clé | `dict` |
| unicité, test « est-ce que j'ai déjà vu ça ? » | `set` |

Bien choisir sa structure de données simplifie souvent plus le code que n'importe quelle astuce.

=== exercice py-05-e1 | Compter les mots
Compte combien de fois chaque mot apparaît dans `texte` et range le résultat dans le dictionnaire `compte` (clé : le mot, valeur : le nombre).

`texte.split()` découpe le texte en liste de mots.
--- depart
texte = "le creeper explose le mur et le creeper fuit"
compte = {}
print(compte)
--- tests
egal(compte, {"le": 3, "creeper": 2, "explose": 1, "mur": 1, "et": 1, "fuit": 1}, "comptage correct")
autre = relancer('texte = "le creeper explose le mur et le creeper fuit"', 'texte = "a b a"')
egal(autre["compte"], {"a": 2, "b": 1}, "avec « a b a »")
--- solution
texte = "le creeper explose le mur et le creeper fuit"
compte = {}
for mot in texte.split():
    compte[mot] = compte.get(mot, 0) + 1
print(compte)
--- indice
Pour chaque mot : `compte[mot] = compte.get(mot, 0) + 1`.
===

=== exercice py-05-e2 | Le plus fréquent
À partir du dictionnaire `ventes` (objet → quantité vendue), trouve l'objet le plus vendu et range son **nom** dans `top`. En cas d'égalité, garde le premier rencontré.
--- depart
ventes = {"pain": 14, "torche": 30, "épée": 9, "seau": 30}
top = ""
print(top)
--- tests
egal(top, "torche", "le plus vendu est torche (le premier des ex aequo)")
autre = relancer('ventes = {"pain": 14, "torche": 30, "épée": 9, "seau": 30}', 'ventes = {"x": 1, "y": 5}')
egal(autre["top"], "y", "avec x:1, y:5 → y")
--- solution
ventes = {"pain": 14, "torche": 30, "épée": 9, "seau": 30}
top = ""
meilleur = -1
for nom, qte in ventes.items():
    if qte > meilleur:
        meilleur = qte
        top = nom
print(top)
--- indice
Garde deux variables pendant la boucle : la meilleure quantité vue jusqu'ici, et le nom correspondant.
--- indice
`>` (strict) et pas `>=` : ainsi un ex aequo trouvé plus tard ne remplace pas le premier.
===

=== exercice py-05-e3 | Doublons entre deux dossiers
`pc` et `cle_usb` sont deux listes de noms de fichiers. Calcule :
- `communs` : la liste **triée** des fichiers présents des deux côtés ;
- `a_copier` : la liste **triée** des fichiers présents sur le PC mais pas sur la clé.

Utilise des ensembles.
--- depart
pc = ["a.jpg", "b.txt", "c.jar", "d.png", "b.txt"]
cle_usb = ["c.jar", "a.jpg", "e.mp3"]
communs = []
a_copier = []
--- tests
egal(communs, ["a.jpg", "c.jar"], "communs triés")
egal(a_copier, ["b.txt", "d.png"], "à copier triés, sans doublon")
--- solution
pc = ["a.jpg", "b.txt", "c.jar", "d.png", "b.txt"]
cle_usb = ["c.jar", "a.jpg", "e.mp3"]
communs = sorted(set(pc) & set(cle_usb))
a_copier = sorted(set(pc) - set(cle_usb))
--- indice
Convertis chaque liste en `set`, puis `&` pour l'intersection et `-` pour la différence.
--- indice
`sorted(...)` accepte un ensemble et renvoie une liste triée.
===

=== quiz
? Que renvoie `{"a": 1}.get("b", 0)` ?
= 0
> La clé `"b"` n'existe pas : `get` renvoie la valeur par défaut.

? Que se passe-t-il avec `{"a": 1}["b"]` ?
- Ça renvoie None
+ KeyError
- Ça crée la clé "b"
> L'accès avec `[ ]` à une clé absente lève une `KeyError`.

? Que crée `{}` ?
+ Un dictionnaire vide
- Un ensemble vide
> Pour un ensemble vide : `set()`.

? Combien d'éléments dans `set([1, 2, 2, 3, 3, 3])` ?
= 3
> Un ensemble ne garde aucun doublon : {1, 2, 3}.

? Comment parcourir à la fois les clés et les valeurs de `d` ?
- `for k, v in d:`
+ `for k, v in d.items():`
- `for k, v in d.keys():`
> `items()` renvoie des paires (clé, valeur).

? Quelle structure pour vérifier très vite si un pseudo est déjà pris, parmi 100 000 ?
- list
+ set
- tuple
> Le test `in` sur un set (ou les clés d'un dict) est quasi instantané ; sur une liste, Python doit tout parcourir.
===

=== cartes
Q: Lire une clé qui peut manquer ?
R: `d.get(cle, defaut)` ; ou tester `if cle in d:`.
Q: Motif de comptage avec un dict ?
R: `compte[x] = compte.get(x, 0) + 1`
Q: Parcourir clés et valeurs ?
R: `for cle, valeur in d.items():`
Q: Retirer les doublons d'une liste ?
R: `set(liste)` (perd l'ordre) ; `sorted(set(liste))` pour une liste triée.
Q: Intersection / union / différence de deux sets ?
R: `a & b`, `a | b`, `a - b`
Q: Ensemble vide ?
R: `set()` — car `{}` est un dict vide.
===
