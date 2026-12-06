---
id: py-03
langage: python
ordre: 3
titre: Répéter : for, range, while
resume: Boucles for et while, range, accumulateurs, compteurs, break et continue, boucles imbriquées.
duree: 35
objectifs: répéter un bloc avec for et range; choisir entre for et while; construire un total ou un compteur dans une boucle; arrêter une boucle avec break ou sauter un tour avec continue; repérer et éviter une boucle infinie
---
## for : répéter un nombre connu de fois

```python essai
for i in range(5):
    print("Tour", i)
```

`range(5)` produit les nombres **0, 1, 2, 3, 4** : cinq valeurs, en commençant à 0 et en s'arrêtant **avant** 5. À chaque tour, `i` prend la valeur suivante.

| Écriture | Produit |
|---|---|
| `range(5)` | 0 1 2 3 4 |
| `range(1, 6)` | 1 2 3 4 5 |
| `range(0, 20, 5)` | 0 5 10 15 |
| `range(10, 0, -1)` | 10 9 8 … 1 |

La borne de fin n'est **jamais incluse**. C'est la source d'erreur n°1 (« off-by-one ») : pour aller de 1 à 10 inclus, c'est `range(1, 11)`.

`for` parcourt aussi directement un texte (lettre par lettre) ou une liste (élément par élément) :

```python essai
for lettre in "Steve":
    print(lettre)
for bloc in ["terre", "pierre", "bois"]:
    print("Je mine :", bloc)
```

## Le motif de l'accumulateur

Presque tous les calculs sur une série suivent ce schéma : **une variable créée avant la boucle, mise à jour dans la boucle, lue après**.

```python essai
total = 0                 # 1. avant : valeur de départ
for n in range(1, 101):
    total += n            # 2. dans : on ajoute
print(total)              # 3. après : 5050
```

Même schéma pour un compteur (`compte += 1` quand une condition est vraie), un maximum, ou un texte qu'on construit :

```python essai
mots = ["diamant", "or", "fer", "émeraude"]
plus_long = ""
for m in mots:
    if len(m) > len(plus_long):
        plus_long = m
print(plus_long)
```

> Erreur classique : mettre `total = 0` **dans** la boucle. Il est alors remis à zéro à chaque tour.

## while : répéter tant qu'une condition est vraie

`while` sert quand on ne sait pas à l'avance combien de tours il faudra :

```python essai
pv = 20
tours = 0
while pv > 0:
    pv -= 7
    tours += 1
print(f"Mort en {tours} coups")
```

Python vérifie la condition **avant chaque tour**. Si elle est fausse dès le début, le bloc ne s'exécute jamais.

> **Boucle infinie** : si rien dans le bloc ne rend la condition fausse, la boucle tourne pour toujours. Dans Socle, ton programme est arrêté au bout de 5 secondes avec un message ; sur ton PC, c'est **Ctrl + C** dans le terminal.

Quel outil choisir ?

- tu parcours quelque chose ou tu connais le nombre de tours : **`for`** ;
- tu attends qu'une situation change (une valeur atteint un seuil, l'utilisateur tape « quitter ») : **`while`**.

## break et continue

- `break` sort **immédiatement** de la boucle ;
- `continue` passe **directement au tour suivant**.

```python essai
for n in range(1, 50):
    if n % 7 != 0:
        continue          # pas un multiple de 7 : on passe
    if n > 30:
        break             # on s'arrête au premier multiple de 7 au-delà de 30
    print(n)
```

Un usage typique de `break` : chercher le premier élément qui convient, puis arrêter.

`while True:` + `break` est un motif courant pour un menu qui tourne jusqu'à ce qu'on quitte :

```python
while True:
    choix = input()
    if choix == "q":
        break
    print("Tu as choisi", choix)
```

## Boucles imbriquées

Une boucle dans une boucle : la boucle intérieure fait **tous** ses tours pour **chaque** tour de l'extérieure.

```python essai
for y in range(3):
    ligne = ""
    for x in range(5):
        ligne += "#" if (x + y) % 2 == 0 else "."
    print(ligne)
```

C'est exactement comme ça qu'on parcourt une grille de blocs (x, y) ou les pixels d'une image. Attention au coût : 100 × 100 = 10 000 tours, et 100 × 100 × 100 = un million.

`ligne += "#" if ... else "."` est une **expression conditionnelle** : la valeur vaut `"#"` si la condition est vraie, `"."` sinon.

=== exercice py-03-e1 | Compte à rebours
type: sortie
Affiche un compte à rebours de 5 à 1, puis `Décollage !`, avec **une seule** boucle `for` et `range`.
--- depart
for i in range(5):
    print(i)
--- sortie
5
4
3
2
1
Décollage !
--- solution
for i in range(5, 0, -1):
    print(i)
print("Décollage !")
--- indice
`range(debut, fin, pas)` avec un pas négatif compte à l'envers. La fin n'est pas incluse.
--- indice
`range(5, 0, -1)` donne 5, 4, 3, 2, 1. Le `print("Décollage !")` est **après** la boucle, donc pas indenté.
===

=== exercice py-03-e2 | Somme des multiples
Calcule dans `total` la somme de tous les nombres de 1 à `n` **inclus** qui sont multiples de 3 **ou** de 5.

Pour `n = 10` : 3 + 5 + 6 + 9 + 10 = 33.
--- depart
n = 10
total = 0
print(total)
--- tests
egal(total, 33, "n = 10 → 33")
for valeur, attendu in [(15, 60), (1, 0), (5, 8), (100, 2418)]:
    egal(relancer("n = 10", f"n = {valeur}")["total"], attendu, f"n = {valeur} → {attendu}")
--- solution
n = 10
total = 0
for i in range(1, n + 1):
    if i % 3 == 0 or i % 5 == 0:
        total += i
print(total)
--- indice
Pour aller de 1 à n inclus : `range(1, n + 1)`.
--- indice
Dans la boucle : `if i % 3 == 0 or i % 5 == 0:` puis `total += i`.
===

=== exercice py-03-e3 | Combien de coups ?
Un zombie a `pv` points de vie. Chaque coup d'épée retire `degats` points. Calcule avec une boucle `while` le nombre de coups nécessaires pour que ses pv tombent à 0 **ou moins**, et range-le dans `coups`.

Pour `pv = 20` et `degats = 7` : 3 coups (20 → 13 → 6 → −1).
--- depart
pv = 20
degats = 7
coups = 0
print(coups)
--- tests
egal(coups, 3, "pv=20, dégâts=7 → 3 coups")
for p, d, attendu in [(21, 7, 3), (1, 50, 1), (100, 1, 100), (0, 5, 0)]:
    autre = relancer("pv = 20\ndegats = 7", f"pv = {p}\ndegats = {d}")
    egal(autre["coups"], attendu, f"pv={p}, dégâts={d} → {attendu} coup(s)")
--- solution
pv = 20
degats = 7
coups = 0
while pv > 0:
    pv -= degats
    coups += 1
print(coups)
--- indice
Condition de la boucle : continuer **tant que** `pv > 0`.
--- indice
Dans la boucle, deux lignes : retirer les dégâts, ajouter 1 à `coups`.
===

=== exercice py-03-e4 | Damier
type: sortie
Affiche un damier de 4 lignes et 6 colonnes : `#` quand `(x + y)` est pair, `.` sinon. Utilise deux boucles imbriquées.
--- depart
for y in range(4):
    print("......")
--- sortie
#.#.#.
.#.#.#
#.#.#.
.#.#.#
--- solution
for y in range(4):
    ligne = ""
    for x in range(6):
        if (x + y) % 2 == 0:
            ligne += "#"
        else:
            ligne += "."
    print(ligne)
--- indice
Construis chaque ligne dans une variable texte vide, remplie par la boucle intérieure, puis affiche-la.
===

=== quiz
? Quels nombres produit `range(2, 6)` ?
- 2 3 4 5 6
+ 2 3 4 5
- 3 4 5 6
> Le début est inclus, la fin ne l'est jamais.

? Combien de fois s'affiche « A » ?
```python
for i in range(3):
    for j in range(4):
        print("A")
```
= 12
> 4 tours intérieurs pour chacun des 3 tours extérieurs : 3 × 4.

? Que vaut `total` à la fin ?
```python
for n in range(1, 4):
    total = 0
    total += n
```
- 6
+ 3
- 0
> `total = 0` est **dans** la boucle : il est remis à zéro à chaque tour. Au dernier tour, il vaut 0 + 3.

? Quand préférer `while` à `for` ?
- Pour parcourir une liste
+ Quand on ne connaît pas le nombre de tours à l'avance
- Toujours, c'est plus rapide
> `while` répète tant qu'une condition est vraie : utile pour attendre qu'une situation change.

? Que fait `continue` ?
- Il arrête la boucle
+ Il passe immédiatement au tour suivant
- Il recommence la boucle depuis le début
> `break` sort de la boucle ; `continue` saute la fin du tour actuel.

? Ce code s'arrête-t-il ?
```python
x = 10
while x > 0:
    print(x)
```
- Oui, après 10 tours
+ Non, c'est une boucle infinie
> `x` ne change jamais dans la boucle : `x > 0` reste vrai pour toujours.
===

=== cartes
Q: Que produit `range(a, b)` ?
R: Les entiers de a inclus à b **exclu**. `range(1, 11)` → 1 à 10.
Q: Compter à l'envers de 10 à 1 ?
R: `range(10, 0, -1)`
Q: Le motif de l'accumulateur ?
R: Initialiser AVANT la boucle (`total = 0`), mettre à jour DANS (`total += x`), lire APRÈS.
Q: for ou while ?
R: for : nombre de tours connu ou parcours d'une séquence. while : répéter tant qu'une condition est vraie.
Q: break vs continue ?
R: break sort de la boucle ; continue passe au tour suivant.
Q: Arrêter un programme bloqué dans le terminal ?
R: Ctrl + C (KeyboardInterrupt).
===
