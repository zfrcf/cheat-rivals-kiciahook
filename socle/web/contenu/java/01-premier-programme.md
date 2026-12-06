---
id: java-01
langage: java
ordre: 1
titre: Premier programme, types et variables
resume: Structure d'un programme, compilation, types primitifs, String, conversions, pièges de la division.
duree: 35
objectifs: lire la structure class / main sans en avoir peur; comprendre la différence entre compilation et exécution; déclarer des variables typées (int, long, double, boolean, char, String); éviter les pièges de la division entière et de la concaténation
---
## La structure minimale

En Python, une ligne `print("Bonjour")` suffit. En Java, tout code vit dans une **classe**, et le programme démarre dans une méthode nommée `main` :

```java essai
class Main {
    public static void main(String[] args) {
        System.out.println("Bonjour");
        System.out.println(2 + 3);
    }
}
```

Pour l'instant, retiens seulement ceci (le reste viendra au fil des chapitres) :

| Morceau | Rôle |
|---|---|
| `class Main { ... }` | une classe nommée `Main` qui contient le code |
| `public static void main(String[] args)` | le **point d'entrée** : la JVM commence ici |
| `System.out.println(...)` | affiche une valeur puis passe à la ligne |
| `;` | termine **chaque** instruction |
| `{ }` | délimitent un bloc (classe, méthode, if, boucle…) |

`System.out.print(...)` (sans `ln`) affiche **sans** passer à la ligne.

> Dans Minecraft, c'est pareil à grande échelle : un mod Fabric est un ensemble de classes, et Fabric appelle la méthode `onInitialize()` de ta classe principale au lieu de `main`.

## Compiler, puis exécuter

Java ne lit pas ton fichier directement. Il y a deux étapes :

1. **compilation** : `javac Main.java` vérifie tout le code et le traduit en *bytecode* (`Main.class`) ;
2. **exécution** : `java Main` lance la machine virtuelle Java (JVM), qui exécute ce bytecode.

Conséquence pratique : beaucoup d'erreurs sont détectées **avant** que le programme tourne (faute de frappe, mauvais type, `;` oublié). Ce sont des **erreurs de compilation**. Les autres (division par zéro, indice hors limites…) surviennent pendant l'exécution : ce sont des **exceptions**.

C'est le même bytecode qui tourne sur Windows, Linux et Mac : c'est pour ça qu'un `.jar` de mod marche partout.

## Des variables avec un type déclaré

En Java, on annonce le **type** d'une variable à sa création, et il ne changera plus :

```java essai
class Main {
    public static void main(String[] args) {
        int blocs = 200;
        double vitesse = 4.3;
        boolean volant = false;
        char touche = 'Z';
        String pseudo = "Steve";

        blocs = blocs - 10;      // OK : on change la valeur, pas le type
        // blocs = "beaucoup";   // refusé à la compilation : un int ne contient pas de texte
        System.out.println(pseudo + " a " + blocs + " blocs");
    }
}
```

| Type | Contient | Exemple |
|---|---|---|
| `int` | entier de −2 147 483 648 à 2 147 483 647 | `int pv = 20;` |
| `long` | entier beaucoup plus grand (suffixe `L`) | `long graine = 8_675_309_123L;` |
| `double` | nombre à virgule | `double x = 12.5;` |
| `boolean` | `true` ou `false` | `boolean ok = true;` |
| `char` | **un** caractère, entre apostrophes | `char c = 'A';` |
| `String` | du texte, entre guillemets doubles | `String s = "Steve";` |

`int`, `long`, `double`, `boolean`, `char` sont des types **primitifs** (minuscule). `String` est une **classe** (majuscule) : c'est un objet, on y reviendra.

Les `_` dans `8_675_309_123L` ne servent qu'à la lisibilité. Une graine de monde Minecraft est justement un `long`.

`var` laisse Java deviner le type à partir de la valeur : `var nom = "Alex";` crée un `String`. Le type reste fixe ; c'est juste moins à écrire.

`final` rend une variable non modifiable : `final int TAILLE_STACK = 64;` (convention : MAJUSCULES pour les constantes).

## Le piège n°1 : la division entière

En Java, le type du résultat dépend du type des opérandes. **int divisé par int donne un int** (la partie décimale est jetée) :

```java essai
class Main {
    public static void main(String[] args) {
        System.out.println(7 / 2);      // 3
        System.out.println(7 / 2.0);    // 3.5 : un des deux est un double
        System.out.println(7 % 2);      // 1  : le reste
        int a = 7, b = 2;
        System.out.println((double) a / b);  // 3.5 : on convertit a avant de diviser
    }
}
```

`(double) a` est un **cast** : une conversion explicite. Dans l'autre sens, `(int) 3.9` donne `3` (troncature, pas arrondi). Pour arrondir : `Math.round(3.9)`.

## Le piège n°2 : `+` avec du texte

Avec un `String`, `+` **colle** au lieu d'additionner. Java évalue de gauche à droite :

```java essai
class Main {
    public static void main(String[] args) {
        System.out.println("Total : " + 10 + 20);    // Total : 1020
        System.out.println("Total : " + (10 + 20));  // Total : 30
        System.out.println(10 + 20 + " blocs");      // 30 blocs
    }
}
```

Dès qu'un `String` apparaît, tout ce qui suit est collé. Mets les calculs entre parenthèses.

## Convertir entre texte et nombres

```java
int n = Integer.parseInt("42");       // texte → int (exception si ce n'est pas un nombre)
double d = Double.parseDouble("2.5"); // texte → double
String s = String.valueOf(42);        // int → texte
String t = "" + 42;                   // raccourci courant, même résultat
```

Pour formater un nombre : `String.format("%.1f", 2.345)` donne `"2.3"`, et `System.out.printf("%d stacks%n", 3);` affiche directement. `%d` = entier, `%.2f` = deux décimales, `%s` = texte, `%n` = retour à la ligne.

## Conventions de nommage

Java est très codifié, et tout le monde (Minecraft et Fabric compris) suit les mêmes règles :

- variables et méthodes : `camelCase` → `nombreDeBlocs`, `getPlayer()` ;
- classes : `PascalCase` → `Main`, `BlockPos`, `ItemStack` ;
- constantes : `MAJUSCULES_AVEC_TIRETS` → `MAX_STACK_SIZE`.

Les respecter, c'est rendre ton code lisible par les autres… et lire facilement le leur.

=== exercice java-01-e1 | Afficher exactement
type: sortie
Complète `main` pour afficher exactement ces trois lignes. Utilise `System.out.print` (sans `ln`) pour la deuxième ligne, en deux morceaux.
--- depart
class Main {
    public static void main(String[] args) {
        System.out.println("Bonjour");
    }
}
--- sortie
Bonjour Steve
Niveau 5 atteint
Java est compilé.
--- solution
class Main {
    public static void main(String[] args) {
        System.out.println("Bonjour Steve");
        System.out.print("Niveau ");
        System.out.println(5 + " atteint");
        System.out.println("Java est compilé.");
    }
}
--- indice
`System.out.print("Niveau ");` n'ajoute pas de retour à la ligne : le `println` suivant continue sur la même ligne.
===

=== exercice java-01-e2 | Stacks et reste
Un stack contient 64 blocs. Complète les deux méthodes : chacune reçoit un nombre de blocs et doit **renvoyer** (`return`) un résultat.

- `stacks(blocs)` : nombre de stacks complets ;
- `reste(blocs)` : nombre de blocs qui restent.

On verra les méthodes en détail au chapitre 3 : ici, remplace seulement le `0` après `return` par un calcul utilisant `blocs`.
--- depart
class Solution {
    static int stacks(int blocs) {
        return 0;
    }

    static int reste(int blocs) {
        return 0;
    }
}
--- tests
egal(Solution.stacks(200), 3, "stacks(200) = 3");
egal(Solution.reste(200), 8, "reste(200) = 8");
egal(Solution.stacks(64), 1, "stacks(64) = 1");
egal(Solution.reste(64), 0, "reste(64) = 0");
egal(Solution.stacks(5), 0, "stacks(5) = 0");
egal(Solution.reste(5), 5, "reste(5) = 5");
--- solution
class Solution {
    static int stacks(int blocs) {
        return blocs / 64;
    }

    static int reste(int blocs) {
        return blocs % 64;
    }
}
--- indice
Entre deux `int`, `/` fait déjà une division entière en Java : c'est exactement ce qu'il faut ici.
===

=== exercice java-01-e3 | La moyenne qui ment
Cette méthode doit renvoyer la moyenne exacte de trois notes entières, mais `moyenne(1, 2, 2)` renvoie `1.0` au lieu de `1.666…`.

Lance **Vérifier** pour voir le problème, puis corrige **sans changer les types des paramètres**.
--- depart
class Solution {
    static double moyenne(int a, int b, int c) {
        return (a + b + c) / 3;
    }
}
--- tests
egal(Solution.moyenne(1, 2, 2), 5 / 3.0, "moyenne(1, 2, 2) = 1.666…");
egal(Solution.moyenne(10, 10, 10), 10.0, "moyenne(10, 10, 10) = 10.0");
egal(Solution.moyenne(0, 0, 1), 1 / 3.0, "moyenne(0, 0, 1) = 0.333…");
--- solution
class Solution {
    static double moyenne(int a, int b, int c) {
        return (a + b + c) / 3.0;
    }
}
--- indice
`(a + b + c)` est un `int`, `3` aussi : la division est entière, la partie décimale est perdue **avant** d'être convertie en `double`.
--- indice
Il suffit qu'un des deux côtés soit un `double` : `3.0`, ou un cast `(double)`.
===

=== exercice java-01-e4 | Le total qui colle
type: sortie
Le programme doit afficher `Total : 30 blocs`, mais il affiche `Total : 1020 blocs`. Corrige-le en ne touchant qu'à **une** ligne.
--- depart
class Main {
    public static void main(String[] args) {
        int coffre = 10;
        int inventaire = 20;
        System.out.println("Total : " + coffre + inventaire + " blocs");
    }
}
--- sortie
Total : 30 blocs
--- solution
class Main {
    public static void main(String[] args) {
        int coffre = 10;
        int inventaire = 20;
        System.out.println("Total : " + (coffre + inventaire) + " blocs");
    }
}
--- indice
Après `"Total : "`, chaque `+` colle du texte. Il faut faire l'addition d'abord.
===

=== quiz
? Que se passe-t-il si tu oublies un `;` en Java ?
+ Le programme ne compile pas : il ne démarre même pas.
- Le programme démarre puis s'arrête à cette ligne.
- Java ajoute le `;` tout seul.
> C'est une erreur de **compilation** : `javac` refuse le fichier avant toute exécution.

? Que vaut `7 / 2` en Java ?
+ 3
- 3.5
- 4
> Deux `int` → division entière. Pour obtenir 3.5 : `7 / 2.0` ou `(double) 7 / 2`.

? Qu'affiche `System.out.println("A" + 1 + 2);` ?
= A12
> Évaluation de gauche à droite : `"A" + 1` donne `"A1"`, puis `"A1" + 2` donne `"A12"`.

? Qu'affiche `System.out.println(1 + 2 + "A");` ?
= 3A
> `1 + 2` est calculé d'abord (deux int) → 3, puis collé à `"A"`.

? Quel type pour stocker la graine d'un monde Minecraft (ex. 8675309123) ?
- int
+ long
- double
> Elle dépasse la limite d'un `int` (environ 2,1 milliards). `long` va bien au-delà ; on écrit `8675309123L`.

? Que vaut `(int) 9.99` ?
+ 9
- 10
- 9.99
> Un cast vers `int` **tronque** : il coupe la partie décimale. Pour arrondir : `Math.round(9.99)`.

? Lesquelles respectent les conventions Java ?
+ `int nombreDeBlocs`
- `class itemStack`
+ `final int MAX_STACK_SIZE = 64;`
- `void Get_Player()`
> Variables et méthodes en camelCase, classes en PascalCase, constantes en MAJUSCULES.
===

=== cartes
Q: Les deux étapes pour lancer un programme Java ?
R: Compiler (`javac Main.java` → bytecode `.class`), puis exécuter (`java Main` dans la JVM).
Q: Erreur de compilation vs exception ?
R: Compilation : détectée avant le lancement (syntaxe, types). Exception : survient pendant l'exécution (division par zéro, null…).
Q: `7 / 2` en Java, et comment obtenir 3.5 ?
R: `3` (int / int). `7 / 2.0` ou `(double) 7 / 2`.
Q: Pourquoi `"Total : " + 10 + 20` affiche « Total : 1020 » ?
R: De gauche à droite, dès qu'un String est là, `+` colle. Écrire `"Total : " + (10 + 20)`.
Q: Convertir le texte "42" en int ?
R: `Integer.parseInt("42")` (et `Double.parseDouble` pour un double).
Q: Les 5 primitifs les plus utilisés ?
R: `int`, `long`, `double`, `boolean`, `char` (et `String`, qui est une classe).
Q: Conventions de nommage Java ?
R: `camelCase` (variables, méthodes), `PascalCase` (classes), `MAJUSCULES_TIRETS` (constantes).
===
