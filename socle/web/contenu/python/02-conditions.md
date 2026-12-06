---
id: py-02
langage: python
ordre: 2
titre: Décider : if, elif, else
resume: Comparaisons, booléens, and / or / not, blocs indentés, conditions imbriquées.
duree: 30
objectifs: comparer des valeurs avec == != < > <= >=; écrire des if / elif / else correctement indentés; combiner des conditions avec and, or, not; éviter les pièges classiques (= au lieu de ==, ordre des elif)
---
## Comparer donne vrai ou faux

Une comparaison produit un **booléen** : `True` ou `False`.

```python essai
pv = 6
print(pv > 0)      # True
print(pv == 20)    # False
print(pv != 20)    # True
```

| Opérateur | Sens |
|---|---|
| `==` | égal à |
| `!=` | différent de |
| `<` `>` | strictement inférieur / supérieur |
| `<=` `>=` | inférieur / supérieur ou égal |

> `=` **range** une valeur, `==` **compare**. `if pv = 0:` est une erreur de syntaxe ; il faut `if pv == 0:`.

Python accepte les comparaisons enchaînées, comme en maths : `0 <= note <= 20`.

Les textes se comparent aussi : `"steve" == "Steve"` est `False` (majuscules différentes). Astuce : comparer `nom.lower() == "steve"`.

## if : exécuter un bloc seulement si…

```python essai
pv = 3
if pv < 5:
    print("Attention, vie basse !")
    print("Mange quelque chose.")
print("Cette ligne s'affiche toujours.")
```

Trois règles qui ne se discutent pas :

1. la ligne du `if` se termine par **`:`** ;
2. le bloc qui dépend du `if` est **décalé de 4 espaces** (l'*indentation*) ;
3. le bloc se termine à la première ligne qui revient à gauche.

En Python, l'indentation n'est pas décorative : c'est elle qui dit ce qui fait partie du bloc. Dans d'autres langages (Java, JavaScript, Rust), ce rôle est tenu par les accolades `{ }`.

## else et elif

```python essai
pv = 12
if pv <= 0:
    print("Mort")
elif pv < 5:
    print("Critique")
elif pv < 15:
    print("Blessé")
else:
    print("En forme")
```

Python teste les conditions **dans l'ordre** et exécute **seulement le premier bloc** dont la condition est vraie. Ensuite il saute tout le reste. Donc l'ordre compte :

```python
# FAUX : pv = 2 affiche « Blessé », car pv < 15 est testé avant pv < 5
if pv < 15:
    print("Blessé")
elif pv < 5:
    print("Critique")
```

Règle pratique : du cas le plus restrictif au plus large, et `else` pour « tout le reste ».

## and, or, not

| Expression | Vraie quand… |
|---|---|
| `a and b` | les **deux** sont vraies |
| `a or b` | **au moins une** est vraie |
| `not a` | `a` est fausse |

```python essai
heure = 22
pluie = False
if heure >= 20 or pluie:
    print("Je rentre")
if heure < 20 and not pluie:
    print("Je reste dehors")
```

Python s'arrête dès qu'il connaît la réponse : dans `x != 0 and 10 / x > 2`, si `x` vaut 0, la division n'est jamais calculée. On s'en sert pour se protéger d'une erreur.

## Ce que Python considère comme vrai

Dans un `if`, toute valeur est convertie en booléen. Sont **fausses** : `False`, `0`, `0.0`, `""` (texte vide), `[]` (liste vide), `{}`, `None`. Tout le reste est vrai.

```python essai
pseudo = ""
if pseudo:
    print("Bonjour", pseudo)
else:
    print("Pseudo vide !")
```

C'est pratique, mais reste explicite quand ça aide la lecture : `if len(liste) == 0:` est parfois plus clair que `if not liste:`.

## Conditions imbriquées

Un `if` peut contenir un autre `if` : on ajoute 4 espaces de plus.

```python
if connecte:
    if admin:
        print("Panneau d'administration")
    else:
        print("Accueil")
else:
    print("Connecte-toi")
```

Au-delà de deux niveaux, le code devient difficile à suivre : on préfère souvent combiner avec `and`, ou sortir tôt d'une fonction (on le verra au chapitre 6).

## Le cas pair / impair

Un classique qui revient partout : `n % 2 == 0` est vrai quand `n` est pair (le reste de la division par 2 est nul). Même idée pour « multiple de 3 » : `n % 3 == 0`.

=== exercice py-02-e1 | État de santé
Complète le code pour que la variable `etat` contienne :

| pv | etat |
|---|---|
| 0 ou moins | `"mort"` |
| de 1 à 6 | `"critique"` |
| de 7 à 14 | `"blessé"` |
| 15 et plus | `"en forme"` |

Les tests relancent ton code avec plusieurs valeurs de `pv`.
--- depart
pv = 12
etat = ""
print(etat)
--- tests
for valeur, attendu in [(12, "blessé"), (0, "mort"), (-3, "mort"), (1, "critique"), (6, "critique"), (7, "blessé"), (14, "blessé"), (15, "en forme"), (20, "en forme")]:
    autre = relancer("pv = 12", f"pv = {valeur}")
    egal(autre["etat"], attendu, f"pv = {valeur} → « {attendu} »")
--- solution
pv = 12
if pv <= 0:
    etat = "mort"
elif pv <= 6:
    etat = "critique"
elif pv <= 14:
    etat = "blessé"
else:
    etat = "en forme"
print(etat)
--- indice
Commence par le cas `pv <= 0`, puis `elif pv <= 6`, etc. Grâce à l'ordre, tu n'as pas besoin de tester la borne basse.
===

=== exercice py-02-e2 | Accès au serveur
Un joueur peut entrer sur le serveur si :
- il est **whitelisté**, **et** il n'est **pas banni** ;
- **ou** s'il est **admin** (même banni, l'admin passe toujours).

Mets le résultat (`True` ou `False`) dans la variable `acces`, en une seule expression avec `and`, `or`, `not`. Ne modifie pas les trois premières lignes : les tests les remplacent pour essayer tous les cas.
--- depart
whitelist = True
banni = False
admin = False
acces = False
print(acces)
--- tests
cas = [
    (True, False, False, True),
    (True, True, False, False),
    (False, False, False, False),
    (False, True, True, True),
    (True, True, True, True),
    (False, False, True, True),
]
for w, b, a, attendu in cas:
    code = f"whitelist = {w}\nbanni = {b}\nadmin = {a}"
    autre = relancer("whitelist = True\nbanni = False\nadmin = False", code)
    egal(autre["acces"], attendu, f"whitelist={w}, banni={b}, admin={a} → {attendu}")
--- solution
whitelist = True
banni = False
admin = False
acces = (whitelist and not banni) or admin
print(acces)
--- indice
La première condition se traduit par `whitelist and not banni`.
--- indice
Mets-la entre parenthèses, puis ajoute `or admin`.
===

=== exercice py-02-e3 | FizzBuzz d'un seul nombre
type: sortie
Le programme reçoit un nombre entier sur l'entrée. Affiche :
- `FizzBuzz` s'il est multiple de 3 **et** de 5 ;
- `Fizz` s'il est multiple de 3 seulement ;
- `Buzz` s'il est multiple de 5 seulement ;
- sinon, le nombre lui-même.

Avec l'entrée `30`, la sortie attendue est `FizzBuzz`. Pense à l'ordre des tests.
--- entree
30
--- depart
n = int(input())
if n % 3 == 0:
    print("Fizz")
elif n % 5 == 0:
    print("Buzz")
else:
    print(n)
--- sortie
FizzBuzz
--- solution
n = int(input())
if n % 3 == 0 and n % 5 == 0:
    print("FizzBuzz")
elif n % 3 == 0:
    print("Fizz")
elif n % 5 == 0:
    print("Buzz")
else:
    print(n)
--- indice
Le code de départ affiche `Fizz` pour 30, car `30 % 3 == 0` est testé en premier et Python s'arrête là.
--- indice
Le cas le plus restrictif (multiple de 3 **et** de 5) doit venir en premier.
===

=== quiz
? Quelle ligne est correcte ?
- `if score = 100:`
+ `if score == 100:`
- `if score == 100`
- `if (score == 100)`
> Il faut `==` pour comparer, et `:` en fin de ligne. (La dernière version oublie le `:`.)

? Avec `pv = 2`, qu'affiche ce code ?
```python
if pv < 10:
    print("A")
elif pv < 5:
    print("B")
else:
    print("C")
```
= A
> `pv < 10` est vrai : Python exécute ce bloc et ignore les `elif` et `else` suivants, même si `pv < 5` est vrai aussi.

? Que vaut `True and not False or False` ?
+ True
- False
> `not False` donne `True`, `True and True` donne `True`, `True or False` donne `True`.

? Lesquelles de ces valeurs sont considérées comme fausses dans un `if` ?
+ `0`
+ `""`
+ `[]`
- `"0"`
- `-1`
> `"0"` est un texte non vide (vrai), `-1` est un nombre non nul (vrai).

? Comment savoir si `n` est pair ?
- `n / 2 == 0`
+ `n % 2 == 0`
- `n // 2 == 0`
> Le reste de la division par 2 vaut 0 pour un nombre pair.

? Qu'est-ce qui délimite le bloc d'un `if` en Python ?
- Des accolades `{ }`
+ L'indentation (les espaces en début de ligne)
- Le mot `end`
> En Python, c'est le décalage qui définit le bloc. Java, JavaScript et Rust utilisent `{ }`.
===

=== cartes
Q: Différence entre `=` et `==` ?
R: `=` range une valeur dans une variable ; `==` compare deux valeurs et donne True / False.
Q: Dans un if / elif / else, combien de blocs s'exécutent au maximum ?
R: Un seul : le premier dont la condition est vraie (ou le else).
Q: Comment ordonner des elif sur des seuils ?
R: Du cas le plus restrictif au plus large (ou du plus petit seuil au plus grand), else en dernier.
Q: Valeurs « fausses » en Python ?
R: False, 0, 0.0, "" , [], {}, None. Tout le reste est vrai.
Q: Tester « n est multiple de 3 » ?
R: `n % 3 == 0`
Q: Pourquoi `x != 0 and 10 / x > 2` ne plante pas quand x vaut 0 ?
R: `and` s'arrête dès que la première partie est fausse : la division n'est pas calculée.
===
