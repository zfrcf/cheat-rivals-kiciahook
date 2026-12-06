---
id: java-04
langage: java
ordre: 4
titre: Tableaux, String et listes
resume: Les tableaux à taille fixe, les ArrayList et HashMap, les méthodes de String et StringBuilder.
duree: 50
objectifs: créer et parcourir un tableau; éviter ArrayIndexOutOfBoundsException; utiliser Arrays.toString, Arrays.sort et Arrays.equals; manipuler une ArrayList et une HashMap avec les génériques; utiliser les méthodes courantes de String; construire du texte avec StringBuilder
---
## Les tableaux

Un tableau Java a une **taille fixe**, choisie à sa création, et un **seul type** d'éléments :

```java essai
import java.util.Arrays;

class Main {
    public static void main(String[] args) {
        int[] scores = {12, 45, 7, 30};
        String[] mods = new String[3];       // 3 cases, valeur par défaut null
        mods[0] = "Sodium";

        System.out.println(scores.length);   // 4 (pas de parenthèses !)
        System.out.println(scores[1]);
        scores[2] = 99;
        System.out.println(Arrays.toString(scores));
        System.out.println(Arrays.toString(mods));

        int total = 0;
        for (int s : scores) {
            total += s;
        }
        System.out.println("Total : " + total);
    }
}
```

- Les indices vont de `0` à `length - 1`. Accéder à `scores[4]` lance `ArrayIndexOutOfBoundsException`.
- Valeurs par défaut d'un tableau neuf : `0` pour les nombres, `false` pour les booléens, `null` pour les objets.
- Afficher directement un tableau donne quelque chose comme `[I@1b6d3586` (son adresse) : utilise `Arrays.toString`.

Outils de `java.util.Arrays` :

| Méthode | Effet |
|---|---|
| `Arrays.toString(t)` | texte lisible |
| `Arrays.sort(t)` | trie **sur place** |
| `Arrays.equals(a, b)` | compare le **contenu** (`a == b` compare les références) |
| `Arrays.copyOf(t, n)` | copie (et redimensionne) |
| `Arrays.fill(t, v)` | remplit |

Tableau à deux dimensions : `int[][] grille = new int[16][16];` puis `grille[x][z]`. Un chunk de Minecraft est justement stocké sous forme de tableaux.

## ArrayList : une liste qui grandit

Quand la taille n'est pas connue à l'avance, on utilise une `ArrayList` :

```java essai
import java.util.ArrayList;
import java.util.List;

class Main {
    public static void main(String[] args) {
        List<String> joueurs = new ArrayList<>();
        joueurs.add("Steve");
        joueurs.add("Alex");
        joueurs.add("Herobrine");
        joueurs.remove("Herobrine");

        System.out.println(joueurs.size() + " " + joueurs.get(0));
        System.out.println(joueurs.contains("Alex"));
        System.out.println(joueurs);         // [Steve, Alex] : affichage lisible

        List<Integer> niveaux = new ArrayList<>(List.of(5, 12, 3));
        niveaux.sort(null);                  // ordre naturel
        System.out.println(niveaux);
    }
}
```

- `List<String>` : les **chevrons** (génériques) indiquent le type des éléments. Le compilateur refusera d'y ajouter un nombre.
- Les génériques n'acceptent pas les primitifs : on écrit `List<Integer>`, `List<Double>`, `List<Boolean>` (versions « objet » de `int`, `double`, `boolean`). Java convertit automatiquement dans les deux sens.
- `List.of(...)` crée une liste **non modifiable** ; pour une liste modifiable, on l'enveloppe : `new ArrayList<>(List.of(...))`.
- On déclare la variable avec l'interface `List` et on crée une `ArrayList` : on pourrait changer d'implémentation sans toucher au reste du code.

## HashMap : associer des clés à des valeurs

```java essai
import java.util.HashMap;
import java.util.Map;

class Main {
    public static void main(String[] args) {
        Map<String, Integer> inventaire = new HashMap<>();
        inventaire.put("bois", 32);
        inventaire.put("pierre", 64);
        inventaire.put("bois", inventaire.get("bois") + 10);
        inventaire.merge("fer", 3, Integer::sum);    // ajoute 3, ou crée la clé

        System.out.println(inventaire.get("bois"));
        System.out.println(inventaire.getOrDefault("diamant", 0));
        System.out.println(inventaire.containsKey("pierre"));
        for (Map.Entry<String, Integer> e : inventaire.entrySet()) {
            System.out.println(e.getKey() + " → " + e.getValue());
        }
    }
}
```

`get` renvoie `null` si la clé est absente : `getOrDefault` évite la `NullPointerException`. Une `HashMap` ne garantit **aucun ordre** de parcours ; `TreeMap` trie les clés, `LinkedHashMap` garde l'ordre d'insertion.

## Les méthodes de String

```java essai
class Main {
    public static void main(String[] args) {
        String s = "  /give Steve diamond 64 ";
        String propre = s.strip();
        System.out.println(propre.length());
        System.out.println(propre.charAt(0));              // '/'
        System.out.println(propre.substring(1, 5));        // "give"
        System.out.println(propre.indexOf("Steve"));       // 6
        System.out.println(propre.contains("diamond"));
        System.out.println(propre.toUpperCase());
        System.out.println(propre.replace("diamond", "emerald"));
        String[] morceaux = propre.split(" ");
        System.out.println(morceaux.length + " morceaux, quantité " + Integer.parseInt(morceaux[3]));
        System.out.println(String.join(", ", "a", "b", "c"));
        System.out.println("minecraft:stone".startsWith("minecraft:"));
    }
}
```

Une `String` est **immuable** : chaque méthode renvoie une nouvelle chaîne. `Integer.parseInt("64")` convertit un texte en nombre (et lance `NumberFormatException` si ce n'est pas un nombre).

## StringBuilder : construire du texte efficacement

Concaténer avec `+` dans une boucle crée une nouvelle chaîne à chaque tour. Pour construire un long texte morceau par morceau, on utilise un `StringBuilder` :

```java essai
class Main {
    public static void main(String[] args) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 5; i++) {
            sb.append(i);
            if (i < 5) sb.append(" > ");
        }
        System.out.println(sb.toString());
        System.out.println(new StringBuilder("Steve").reverse());
    }
}
```

=== exercice java-04-e1 | Statistiques de scores
Complète :
- `max(int[] scores)` : le plus grand score (le tableau n'est jamais vide), **sans** trier ;
- `auDessus(int[] scores, int seuil)` : combien de scores sont **strictement** supérieurs à `seuil`.
--- depart
class Solution {
    static int max(int[] scores) {
        return scores[0];
    }

    static int auDessus(int[] scores, int seuil) {
        return 0;
    }
}
--- tests
egal(Solution.max(new int[]{12, 45, 7, 30}), 45, "max de {12, 45, 7, 30}");
egal(Solution.max(new int[]{-5, -2, -9}), -2, "max avec des négatifs");
egal(Solution.max(new int[]{8}), 8, "un seul score");
egal(Solution.auDessus(new int[]{12, 45, 7, 30}, 12), 2, "au-dessus de 12 (strictement)");
egal(Solution.auDessus(new int[]{}, 0), 0, "tableau vide");
int[] t = {3, 1, 2};
Solution.max(t);
ok(java.util.Arrays.equals(t, new int[]{3, 1, 2}), "le tableau n'a pas été modifié");
--- solution
class Solution {
    static int max(int[] scores) {
        int m = scores[0];
        for (int s : scores) {
            if (s > m) {
                m = s;
            }
        }
        return m;
    }

    static int auDessus(int[] scores, int seuil) {
        int n = 0;
        for (int s : scores) {
            if (s > seuil) {
                n++;
            }
        }
        return n;
    }
}
--- indice
Pars du premier score, puis parcours avec `for (int s : scores)` en gardant le plus grand vu.
===

=== exercice java-04-e2 | Inverser sans toucher
Écris `inverse(int[] t)` qui renvoie un **nouveau** tableau contenant les éléments de `t` dans l'ordre inverse. `t` ne doit pas être modifié.
--- depart
class Solution {
    static int[] inverse(int[] t) {
        for (int i = 0; i < t.length / 2; i++) {
            int tmp = t[i];
            t[i] = t[t.length - 1 - i];
            t[t.length - 1 - i] = tmp;
        }
        return t;
    }
}
--- tests
int[] t = {1, 2, 3, 4};
int[] r = Solution.inverse(t);
ok(java.util.Arrays.equals(r, new int[]{4, 3, 2, 1}), "inverse de {1, 2, 3, 4} = " + java.util.Arrays.toString(r));
ok(java.util.Arrays.equals(t, new int[]{1, 2, 3, 4}), "t n'a pas été modifié");
ok(r != t, "un nouveau tableau est renvoyé");
ok(java.util.Arrays.equals(Solution.inverse(new int[]{}), new int[]{}), "tableau vide");
--- solution
class Solution {
    static int[] inverse(int[] t) {
        int[] r = new int[t.length];
        for (int i = 0; i < t.length; i++) {
            r[i] = t[t.length - 1 - i];
        }
        return r;
    }
}
--- indice
Crée `int[] r = new int[t.length];` puis remplis `r[i]` avec l'élément symétrique de `t`.
===

=== exercice java-04-e3 | Identifiants Minecraft
Dans Minecraft, les objets ont un identifiant `espace:nom`, comme `minecraft:stone` ou `create:cogwheel`. Écris `compterParEspace(List<String> ids)` qui renvoie une `Map<String, Integer>` associant à chaque espace de noms le nombre d'identifiants. Un identifiant sans `:` appartient à l'espace `minecraft`.
--- depart
import java.util.*;

class Solution {
    static Map<String, Integer> compterParEspace(List<String> ids) {
        return new HashMap<>();
    }
}
--- tests
Map<String, Integer> attendu = new HashMap<>();
attendu.put("minecraft", 3);
attendu.put("create", 2);
attendu.put("sodium", 1);
egal(Solution.compterParEspace(List.of("minecraft:stone", "create:cogwheel", "dirt", "create:shaft", "sodium:options", "minecraft:oak_log")), attendu, "comptage par espace");
egal(Solution.compterParEspace(List.of()), new HashMap<String, Integer>(), "liste vide");
--- solution
import java.util.*;

class Solution {
    static Map<String, Integer> compterParEspace(List<String> ids) {
        Map<String, Integer> compte = new HashMap<>();
        for (String id : ids) {
            String espace = id.contains(":") ? id.substring(0, id.indexOf(':')) : "minecraft";
            compte.merge(espace, 1, Integer::sum);
        }
        return compte;
    }
}
--- indice
L'espace est la partie avant `:` : `id.substring(0, id.indexOf(':'))`, ou `id.split(":")[0]`.
--- indice
Compter : `compte.put(espace, compte.getOrDefault(espace, 0) + 1);` ou `compte.merge(espace, 1, Integer::sum);`.
===

=== exercice java-04-e4 | Mots inversés
Écris `inverserMots(String phrase)` qui renvoie la phrase avec les mots dans l'ordre inverse, séparés par **un seul** espace, sans espaces autour. Utilise un `StringBuilder`.

`inverserMots("  le creeper  explose ")` → `"explose creeper le"`.
--- depart
class Solution {
    static String inverserMots(String phrase) {
        return phrase;
    }
}
--- tests
egal(Solution.inverserMots("le creeper explose"), "explose creeper le", "phrase simple");
egal(Solution.inverserMots("  le creeper  explose "), "explose creeper le", "espaces multiples");
egal(Solution.inverserMots("seul"), "seul", "un seul mot");
egal(Solution.inverserMots("   "), "", "rien que des espaces");
--- solution
class Solution {
    static String inverserMots(String phrase) {
        String propre = phrase.strip();
        if (propre.isEmpty()) {
            return "";
        }
        String[] mots = propre.split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = mots.length - 1; i >= 0; i--) {
            sb.append(mots[i]);
            if (i > 0) {
                sb.append(' ');
            }
        }
        return sb.toString();
    }
}
--- indice
`split("\\s+")` découpe sur un ou plusieurs espaces ; fais d'abord `strip()` pour éviter un mot vide au début.
--- indice
Parcours le tableau de mots de la fin vers le début et ajoute-les au `StringBuilder`.
===

=== quiz
? Comment obtenir la taille d'un tableau `t` ?
+ `t.length`
- `t.length()`
- `t.size()`
> length sans parenthèses pour un tableau ; length() pour une String ; size() pour une liste.

? Que lance `t[t.length]` ?
= ArrayIndexOutOfBoundsException
> Le dernier indice valide est length - 1.

? Pourquoi écrire `List<Integer>` et pas `List<int>` ?
+ Les génériques n'acceptent que des objets
- C'est une faute de frappe courante, les deux marchent
> Integer est la version objet de int.

? Que renvoie `map.get("absent")` sur une HashMap ?
+ `null`
- `0`
- Une exception
> D'où getOrDefault.

? Comment comparer le contenu de deux tableaux ?
+ `Arrays.equals(a, b)`
- `a == b`
- `a.equals(b)`
> == et equals comparent les références pour un tableau.

? Pourquoi utiliser un StringBuilder dans une boucle ?
+ Pour éviter de créer une nouvelle String à chaque concaténation
- Parce que + est interdit dans une boucle
> Les String sont immuables.
===

=== cartes
Q: Afficher un tableau lisiblement ?
R: `Arrays.toString(t)`
Q: Liste modifiable de textes ?
R: `List<String> l = new ArrayList<>();` puis `add`, `get(i)`, `size()`, `remove`, `contains`.
Q: Compter avec une HashMap ?
R: `map.merge(cle, 1, Integer::sum);`
Q: length / length() / size() ?
R: Tableau / String / collection (List, Map…).
Q: Texte en nombre ?
R: `Integer.parseInt("64")` (NumberFormatException si invalide).
Q: Découper sur un ou plusieurs espaces ?
R: `s.strip().split("\\s+")`
===
