---
id: py-06
langage: python
ordre: 6
titre: Fonctions
resume: Découper un programme en blocs réutilisables : paramètres, return, valeurs par défaut, portée, annotations de type.
duree: 40
objectifs: définir une fonction avec def et l'appeler; distinguer print et return; utiliser des paramètres par défaut et nommés; comprendre la portée locale; annoter les types; écrire des fonctions courtes avec retour anticipé
---
## Pourquoi des fonctions ?

Dès qu'un bout de code sert deux fois, ou qu'il mérite un nom, on en fait une **fonction**. Trois bénéfices :

1. **Ne pas se répéter** : une correction se fait à un seul endroit.
2. **Lire plus facilement** : `calculer_degats(attaque, armure)` dit ce qu'il fait.
3. **Tester** : une fonction qui prend des entrées et renvoie une sortie se vérifie toute seule. C'est exactement ce que font les tests de cette appli.

```python essai
def saluer(pseudo):
    print(f"Bienvenue sur le serveur, {pseudo} !")

saluer("Steve")
saluer("Alex")
```

- `def` + nom + parenthèses avec les **paramètres** + `:`.
- Le corps est indenté.
- Une fonction ne fait rien tant qu'on ne l'**appelle** pas.

## print n'est pas return

C'est **la** confusion la plus fréquente chez les débutants.

```python essai
def double_affiche(x):
    print(x * 2)        # montre à l'écran, puis renvoie None

def double(x):
    return x * 2        # renvoie la valeur à celui qui appelle

a = double_affiche(5)   # affiche 10
b = double(5)           # n'affiche rien
print(a, b)             # None 10
```

- `print` parle à **l'humain** devant l'écran.
- `return` donne un résultat **au programme**, qui peut le stocker, le comparer, le réutiliser.

Une fonction sans `return` renvoie `None`. Dans les exercices, on te demandera presque toujours de **renvoyer** : c'est ce que les tests vérifient.

`return` **arrête** la fonction immédiatement. On en profite pour le **retour anticipé**, qui évite les `if` imbriqués :

```python essai
def peut_rejoindre(age, banni):
    if banni:
        return False
    if age < 13:
        return False
    return True

print(peut_rejoindre(15, False), peut_rejoindre(15, True))
```

## Plusieurs paramètres, valeurs par défaut, arguments nommés

```python essai
def degats(attaque, armure=0, critique=False):
    base = max(attaque - armure, 1)
    if critique:
        base *= 2
    return base

print(degats(10))                    # armure=0, critique=False
print(degats(10, 4))                 # 6
print(degats(10, critique=True))     # argument nommé : 20
print(degats(armure=2, attaque=7))   # l'ordre n'importe plus : 5
```

- Les paramètres avec valeur par défaut viennent **après** les autres.
- Les **arguments nommés** rendent l'appel lisible : `critique=True` vaut mieux qu'un `True` mystérieux.

> Piège classique : ne mets jamais une liste ou un dict vide comme valeur par défaut (`def f(x=[])`). Elle est créée **une seule fois** et partagée entre tous les appels. Écris `def f(x=None):` puis `if x is None: x = []`.

## Renvoyer plusieurs valeurs

```python essai
def min_max(nombres):
    return min(nombres), max(nombres)    # renvoie un tuple

bas, haut = min_max([4, 9, 1, 7])         # déballage
print(bas, haut)
```

## La portée : ce que la fonction voit

Une variable créée **dans** une fonction est **locale** : elle disparaît à la fin de l'appel et n'écrase pas une variable du même nom à l'extérieur.

```python essai
score = 100

def reinitialiser():
    score = 0          # crée une NOUVELLE variable locale
    print("dedans :", score)

reinitialiser()
print("dehors :", score)   # toujours 100
```

La bonne pratique : une fonction reçoit ce dont elle a besoin **par ses paramètres** et donne son résultat **par `return`**. Elle ne bricole pas les variables globales (le mot-clé `global` existe, mais si tu en as besoin, c'est souvent que la conception peut être améliorée).

## Annoter les types et documenter

Python ne vérifie pas les types à l'exécution, mais on peut les **indiquer**. Les éditeurs (VS Code, PyCharm) et des outils comme `mypy` s'en servent pour détecter les erreurs avant de lancer le programme.

```python essai
def moyenne(notes: list[float]) -> float:
    """Renvoie la moyenne d'une liste non vide de notes."""
    return sum(notes) / len(notes)

print(moyenne([12, 15.5, 9]))
help(moyenne)
```

- `notes: list[float]` : le paramètre attendu.
- `-> float` : le type renvoyé.
- La chaîne entre `"""` juste sous le `def` est la **docstring** : c'est elle qu'affiche `help()`.

## Une bonne fonction

- Elle fait **une seule chose**, et son nom le dit (un verbe : `calculer_`, `est_`, `charger_`).
- Elle tient sur un écran.
- Elle prend des paramètres et renvoie un résultat, sans `input()` ni `print()` au milieu quand ce n'est pas son rôle.

Ce découpage est celui de tout projet sérieux, d'un script de sauvegarde Linux à un mod Minecraft.

=== exercice py-06-e1 | Renvoyer, pas afficher
Écris la fonction `aire_rectangle(largeur, hauteur)` qui **renvoie** l'aire du rectangle.
--- depart
def aire_rectangle(largeur, hauteur):
    print(largeur * hauteur)
--- tests
egal(aire_rectangle(3, 4), 12, "3 × 4 = 12")
egal(aire_rectangle(10, 0), 0, "10 × 0 = 0")
egal(aire_rectangle(2.5, 2), 5.0, "2.5 × 2 = 5.0")
--- solution
def aire_rectangle(largeur, hauteur):
    return largeur * hauteur
--- indice
`print` affiche mais la fonction renvoie `None`. Remplace-le par `return`.
===

=== exercice py-06-e2 | Dégâts avec armure
Écris `degats(attaque, armure=0, critique=False)` :
- dégâts de base = `attaque - armure`, mais **jamais moins de 1** ;
- si `critique` est vrai, les dégâts sont **doublés** (après le minimum).
--- depart
def degats(attaque, armure, critique):
    pass
--- tests
egal(degats(10), 10, "degats(10) sans armure")
egal(degats(10, 4), 6, "degats(10, 4)")
egal(degats(3, 8), 1, "minimum 1 : degats(3, 8)")
egal(degats(10, critique=True), 20, "critique doublé : degats(10, critique=True)")
egal(degats(3, 8, True), 2, "minimum puis doublé : degats(3, 8, True)")
--- solution
def degats(attaque, armure=0, critique=False):
    base = max(attaque - armure, 1)
    if critique:
        base *= 2
    return base
--- indice
Donne des valeurs par défaut dans la ligne `def` : `armure=0, critique=False`.
--- indice
`max(attaque - armure, 1)` garantit au moins 1.
===

=== exercice py-06-e3 | Mot de passe valide
Écris `mot_de_passe_valide(mdp)` qui renvoie `True` seulement si le mot de passe :
- fait **au moins 8 caractères** ;
- contient **au moins un chiffre** ;
- contient **au moins une majuscule**.

Utilise des retours anticipés. `c.isdigit()` et `c.isupper()` testent un caractère.
--- depart
def mot_de_passe_valide(mdp):
    return True
--- tests
egal(mot_de_passe_valide("Creeper2025"), True, "Creeper2025 est valide")
egal(mot_de_passe_valide("court1A"), False, "trop court")
egal(mot_de_passe_valide("sansmajuscule1"), False, "pas de majuscule")
egal(mot_de_passe_valide("SansChiffre"), False, "pas de chiffre")
egal(mot_de_passe_valide("ABCDEFG8"), True, "ABCDEFG8 est valide")
--- solution
def mot_de_passe_valide(mdp):
    if len(mdp) < 8:
        return False
    a_chiffre = False
    a_majuscule = False
    for c in mdp:
        if c.isdigit():
            a_chiffre = True
        if c.isupper():
            a_majuscule = True
    return a_chiffre and a_majuscule
--- indice
Commence par `if len(mdp) < 8: return False`.
--- indice
Parcours les caractères avec deux drapeaux `a_chiffre` et `a_majuscule` mis à `False`, puis passés à `True` quand tu en trouves un.
--- indice
Version courte possible : `any(c.isdigit() for c in mdp)`.
===

=== exercice py-06-e4 | Statistiques d'une partie
Écris `resume(scores)` qui reçoit une liste non vide de scores et **renvoie un tuple** `(minimum, maximum, moyenne)`, la moyenne arrondie à 1 décimale avec `round(x, 1)`.
--- depart
def resume(scores):
    pass
--- tests
egal(resume([10, 20, 30]), (10, 30, 20.0), "resume([10, 20, 30])")
egal(resume([7]), (7, 7, 7.0), "un seul score")
egal(resume([3, 4, 4]), (3, 4, 3.7), "moyenne arrondie : 3.7")
--- solution
def resume(scores):
    moyenne = round(sum(scores) / len(scores), 1)
    return min(scores), max(scores), moyenne
--- indice
`return a, b, c` renvoie un tuple de trois valeurs.
===

=== quiz
? Que renvoie une fonction qui n'a pas de `return` ?
+ None
- 0
- Une chaîne vide
> Sans `return`, Python renvoie automatiquement `None`.

? Après `def f(x): print(x * 2)` puis `r = f(3)`, que vaut `r` ?
- 6
+ None
- "6"
> `print` affiche 6 mais ne renvoie rien : `r` vaut `None`.

? Laquelle de ces lignes est invalide ?
- `def f(a, b=2):`
+ `def f(a=1, b):`
- `def f(a, b=2, c=3):`
> Les paramètres sans valeur par défaut doivent venir avant ceux qui en ont une.

? Pourquoi éviter `def ajouter(x, liste=[])` ?
+ La liste par défaut est partagée entre tous les appels
- Python l'interdit
- La liste est recréée à chaque appel, c'est lent
> La valeur par défaut est évaluée une seule fois, à la définition. Utilise `None` à la place.

? Comment s'appelle la chaîne entre `"""` juste sous un `def` ?
= docstring
> Elle documente la fonction et s'affiche avec `help()`.

? Une variable créée dans une fonction, sans `global`…
+ est locale et disparaît à la fin de l'appel
- modifie la variable du même nom à l'extérieur
- reste disponible partout après l'appel
> C'est la portée locale.
===

=== cartes
Q: Différence entre print et return ?
R: `print` affiche pour l'humain ; `return` renvoie une valeur au code appelant (et arrête la fonction).
Q: Paramètre avec valeur par défaut ?
R: `def f(a, b=0):` — les paramètres par défaut viennent après les autres.
Q: Appeler avec un argument nommé ?
R: `f(10, critique=True)`
Q: Renvoyer plusieurs valeurs ?
R: `return a, b` (un tuple), puis `x, y = f()`.
Q: Valeur par défaut mutable : le bon motif ?
R: `def f(x=None):` puis `if x is None: x = []`.
Q: Annoter les types d'une fonction ?
R: `def f(nom: str, n: int = 1) -> bool:`
Q: Retour anticipé ?
R: Sortir tôt avec `return` dès qu'un cas est réglé, pour éviter les if imbriqués.
===
