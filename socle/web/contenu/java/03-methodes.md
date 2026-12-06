---
id: java-03
langage: java
ordre: 3
titre: Méthodes
resume: Découper un programme Java en méthodes : signature, types de retour, void, surcharge, portée, récursivité et la classe Math.
duree: 40
objectifs: lire et écrire la signature d'une méthode; renvoyer une valeur typée ou rien avec void; surcharger une méthode; comprendre le passage par valeur; écrire une méthode récursive simple; utiliser Math
---
## Anatomie d'une méthode

```java
static double distance(int x1, int z1, int x2, int z2) {
    int dx = x2 - x1;
    int dz = z2 - z1;
    return Math.sqrt(dx * dx + dz * dz);
}
```

| Morceau | Sens |
|---|---|
| `static` | la méthode appartient à la classe, pas à un objet (expliqué au chapitre 5) |
| `double` | le **type de retour** : ce que la méthode renvoie |
| `distance` | le nom, en camelCase, de préférence un verbe ou ce qu'il calcule |
| `(int x1, int z1, …)` | les **paramètres**, chacun avec son type |
| `return …;` | renvoie la valeur et quitte la méthode |

Le compilateur vérifie tout : appeler `distance("a", 2)` ou oublier un `return` dans une méthode qui doit renvoyer un `double` est refusé **avant** l'exécution.

Une méthode qui ne renvoie rien a le type `void` :

```java essai
class Main {
    static void annoncer(String pseudo, int niveau) {
        System.out.println(pseudo + " passe niveau " + niveau + " !");
    }

    static int carre(int x) {
        return x * x;
    }

    public static void main(String[] args) {
        annoncer("Steve", 8);
        int c = carre(7);
        System.out.println(c + carre(2));
    }
}
```

## La surcharge

Plusieurs méthodes peuvent porter le **même nom** si leurs **paramètres** diffèrent (en nombre ou en types). Java choisit la bonne selon l'appel :

```java essai
class Main {
    static int aire(int cote) {
        return cote * cote;
    }

    static int aire(int largeur, int hauteur) {
        return largeur * hauteur;
    }

    static double aire(double rayon) {
        return Math.PI * rayon * rayon;
    }

    public static void main(String[] args) {
        System.out.println(aire(4));       // carré
        System.out.println(aire(3, 5));    // rectangle
        System.out.println(aire(1.0));     // cercle
    }
}
```

C'est ce qui permet à `System.out.println` d'accepter un `int`, un `String`, un `double`… : ce sont des surcharges différentes. Le type de retour seul ne suffit pas à distinguer deux méthodes.

## Passage par valeur

Java passe toujours une **copie** de la valeur des arguments :

```java essai
class Main {
    static void doubler(int n) {
        n = n * 2;                  // modifie la copie locale
    }

    static void viderPremier(int[] t) {
        t[0] = 0;                   // modifie le tableau désigné
    }

    public static void main(String[] args) {
        int x = 5;
        doubler(x);
        System.out.println(x);      // 5

        int[] tab = {9, 9, 9};
        viderPremier(tab);
        System.out.println(tab[0]); // 0
    }
}
```

- Pour un primitif, la méthode reçoit une copie du nombre : l'original ne change pas.
- Pour un objet ou un tableau, la méthode reçoit une copie de la **référence** (l'adresse) : elle désigne le même objet, et peut donc le modifier.

Pour qu'une méthode « change » un nombre, elle doit le **renvoyer** : `x = doubler(x);`.

## La classe Math

```java essai
class Main {
    public static void main(String[] args) {
        System.out.println(Math.max(3, 8) + " " + Math.min(3, 8));
        System.out.println(Math.abs(-12));
        System.out.println(Math.pow(2, 10));       // 1024.0 (double)
        System.out.println(Math.sqrt(144));        // 12.0
        System.out.println(Math.round(2.5));       // 3 (long)
        System.out.println(Math.floorDiv(-7, 16)); // -1 : division vers le bas
        System.out.println(Math.floorMod(-7, 16)); // 9  : reste toujours positif
        System.out.println(Math.hypot(3, 4));      // 5.0 : √(3² + 4²)
    }
}
```

`floorDiv` et `floorMod` sont exactement ce qu'utilise Minecraft pour savoir dans quel chunk se trouve un bloc : le bloc `x = -7` est dans le chunk `-1`, à la position `9` dans ce chunk. Avec `/` et `%`, on obtiendrait 0 et -7, ce qui est faux pour les coordonnées négatives.

## La récursivité

Une méthode peut s'appeler elle-même. Il faut toujours un **cas de base** qui arrête les appels :

```java essai
class Main {
    static long factorielle(int n) {
        if (n <= 1) {
            return 1;                      // cas de base
        }
        return n * factorielle(n - 1);    // appel récursif
    }

    public static void main(String[] args) {
        System.out.println(factorielle(5));    // 120
        System.out.println(factorielle(20));
    }
}
```

Sans cas de base (ou avec un cas jamais atteint), les appels s'empilent jusqu'à l'erreur `StackOverflowError`. La récursivité est naturelle pour les structures en arbre (dossiers, arbres de recherche) ; pour une simple répétition, une boucle est plus claire.

## Bonnes pratiques

- Une méthode fait **une** chose, son nom le dit : `calculerDegats`, `estVivant`, `chargerConfig`.
- Les méthodes qui répondent oui/non commencent souvent par `est`, `a`, `peut` (`isAlive`, `hasItem`, `canPlace` en anglais, comme dans le code de Minecraft).
- Préfère renvoyer un résultat plutôt qu'afficher : une méthode qui renvoie se teste, se réutilise et se combine.

=== exercice java-03-e1 | Distance entre deux points
Complète `distance(int x1, int z1, int x2, int z2)` qui renvoie la distance (à vol d'oiseau, en `double`) entre deux points du plan, et `distanceManhattan(...)` qui renvoie la distance en suivant la grille (somme des écarts absolus, en `int`).
--- depart
class Solution {
    static double distance(int x1, int z1, int x2, int z2) {
        return 0;
    }

    static int distanceManhattan(int x1, int z1, int x2, int z2) {
        return 0;
    }
}
--- tests
egal(Solution.distance(0, 0, 3, 4), 5.0, "distance (0,0)-(3,4) = 5.0");
egal(Solution.distance(10, 10, 10, 10), 0.0, "même point → 0.0");
ok(Math.abs(Solution.distance(-5, 2, 1, -6) - 10.0) < 1e-9, "distance (-5,2)-(1,-6) = 10.0");
egal(Solution.distanceManhattan(0, 0, 3, 4), 7, "Manhattan (0,0)-(3,4) = 7");
egal(Solution.distanceManhattan(-5, 2, 1, -6), 14, "Manhattan avec des négatifs = 14");
--- solution
class Solution {
    static double distance(int x1, int z1, int x2, int z2) {
        int dx = x2 - x1;
        int dz = z2 - z1;
        return Math.sqrt(dx * dx + dz * dz);
    }

    static int distanceManhattan(int x1, int z1, int x2, int z2) {
        return Math.abs(x2 - x1) + Math.abs(z2 - z1);
    }
}
--- indice
Pythagore : `Math.sqrt(dx * dx + dz * dz)` (ou `Math.hypot(dx, dz)`).
--- indice
Manhattan : `Math.abs(x2 - x1) + Math.abs(z2 - z1)`.
===

=== exercice java-03-e2 | Chunks
Minecraft découpe le monde en chunks de 16 × 16 blocs. Complète :
- `chunk(int coord)` : le numéro de chunk qui contient la coordonnée de bloc `coord` ;
- `positionDansChunk(int coord)` : la position du bloc dans son chunk, de 0 à 15.

Attention aux coordonnées **négatives** : le bloc -1 est dans le chunk -1, en position 15.
--- depart
class Solution {
    static int chunk(int coord) {
        return coord / 16;
    }

    static int positionDansChunk(int coord) {
        return coord % 16;
    }
}
--- tests
egal(Solution.chunk(0), 0, "chunk(0)");
egal(Solution.chunk(15), 0, "chunk(15)");
egal(Solution.chunk(16), 1, "chunk(16)");
egal(Solution.chunk(-1), -1, "chunk(-1)");
egal(Solution.chunk(-16), -1, "chunk(-16)");
egal(Solution.chunk(-17), -2, "chunk(-17)");
egal(Solution.positionDansChunk(37), 5, "positionDansChunk(37)");
egal(Solution.positionDansChunk(-1), 15, "positionDansChunk(-1)");
egal(Solution.positionDansChunk(-16), 0, "positionDansChunk(-16)");
--- solution
class Solution {
    static int chunk(int coord) {
        return Math.floorDiv(coord, 16);
    }

    static int positionDansChunk(int coord) {
        return Math.floorMod(coord, 16);
    }
}
--- indice
`/` arrondit vers zéro : -1 / 16 donne 0. Il faut arrondir vers le bas.
--- indice
`Math.floorDiv` et `Math.floorMod` (Minecraft fait aussi `coord >> 4` et `coord & 15`, qui donnent le même résultat).
===

=== exercice java-03-e3 | Surcharge
Écris trois méthodes `formater` (même nom, paramètres différents) qui renvoient un `String` :
- `formater(int x, int y, int z)` → `"(x, y, z)"`, par exemple `"(10, 64, -5)"` ;
- `formater(int x, int z)` → `"(x, z)"` ;
- `formater(double x, double y, double z)` → chaque nombre arrondi à **une** décimale : `"(1.5, 64.0, -2.3)"`. Utilise `String.format("%.1f", valeur)`, avec `java.util.Locale.ROOT` en premier argument pour avoir un point et pas une virgule.
--- depart
class Solution {
}
--- tests
egal(Solution.formater(10, 64, -5), "(10, 64, -5)", "formater(int, int, int)");
egal(Solution.formater(3, -7), "(3, -7)", "formater(int, int)");
egal(Solution.formater(1.54, 64.0, -2.26), "(1.5, 64.0, -2.3)", "formater(double, double, double)");
--- solution
class Solution {
    static String formater(int x, int y, int z) {
        return "(" + x + ", " + y + ", " + z + ")";
    }

    static String formater(int x, int z) {
        return "(" + x + ", " + z + ")";
    }

    static String formater(double x, double y, double z) {
        return String.format(java.util.Locale.ROOT, "(%.1f, %.1f, %.1f)", x, y, z);
    }
}
--- indice
Trois méthodes `static String formater(...)` avec des listes de paramètres différentes.
--- indice
`String.format(java.util.Locale.ROOT, "(%.1f, %.1f, %.1f)", x, y, z)`.
===

=== exercice java-03-e4 | PGCD récursif
Écris `pgcd(int a, int b)` de façon **récursive** (algorithme d'Euclide) : si `b` vaut 0, le PGCD est `a` ; sinon, c'est le PGCD de `b` et de `a % b`.

Écris ensuite `simplifier(int num, int den)` qui renvoie la fraction simplifiée sous forme de texte `"num/den"`.
--- depart
class Solution {
    static int pgcd(int a, int b) {
        return 1;
    }
}
--- tests
egal(Solution.pgcd(48, 18), 6, "pgcd(48, 18)");
egal(Solution.pgcd(17, 5), 1, "pgcd(17, 5)");
egal(Solution.pgcd(64, 0), 64, "pgcd(64, 0)");
egal(Solution.simplifier(32, 64), "1/2", "32/64");
egal(Solution.simplifier(27, 9), "3/1", "27/9");
egal(Solution.simplifier(7, 3), "7/3", "7/3 déjà simplifiée");
--- solution
class Solution {
    static int pgcd(int a, int b) {
        if (b == 0) {
            return a;
        }
        return pgcd(b, a % b);
    }

    static String simplifier(int num, int den) {
        int d = pgcd(num, den);
        return (num / d) + "/" + (den / d);
    }
}
--- indice
Cas de base : `if (b == 0) return a;` ; sinon `return pgcd(b, a % b);`.
===

=== quiz
? Quel type de retour pour une méthode qui ne renvoie rien ?
= void
> Elle peut utiliser `return;` sans valeur pour sortir plus tôt.

? Deux méthodes peuvent-elles avoir le même nom ?
+ Oui, si leurs paramètres diffèrent
- Oui, si leur type de retour diffère
- Non, jamais
> C'est la surcharge ; le type de retour seul ne suffit pas.

? Après `int x = 5; doubler(x);` (où doubler fait `n = n * 2`), que vaut x ?
= 5
> La méthode reçoit une copie de la valeur.

? Que vaut `-1 / 16` en Java ?
+ `0`
- `-1`
> La division entière arrondit vers zéro ; Math.floorDiv(-1, 16) donne -1.

? Que provoque une récursion sans cas de base ?
+ `StackOverflowError`
- Une boucle infinie silencieuse
- Une erreur de compilation
> Chaque appel occupe la pile, qui finit par déborder.

? Que renvoie `Math.pow(2, 3)` ?
+ `8.0` (un double)
- `8` (un int)
> pow renvoie toujours un double.
===

=== cartes
Q: Signature d'une méthode ?
R: `static TypeRetour nom(Type param, …)` — void si rien n'est renvoyé.
Q: Surcharge ?
R: Même nom, paramètres différents (nombre ou types).
Q: Passage des arguments en Java ?
R: Toujours par valeur : copie du nombre pour un primitif, copie de la référence pour un objet.
Q: Chunk d'un bloc de coordonnée x ?
R: `Math.floorDiv(x, 16)` et position `Math.floorMod(x, 16)` (ou `x >> 4`, `x & 15`).
Q: Récursivité : la règle d'or ?
R: Toujours un cas de base qui arrête les appels.
Q: Formater un nombre avec 1 décimale ?
R: `String.format(Locale.ROOT, "%.1f", x)`
===
