---
id: java-02
langage: java
ordre: 2
titre: Conditions, switch et boucles
resume: if/else, le piège de == sur les String, les switch modernes, et les boucles for, for-each, while.
duree: 40
objectifs: écrire des conditions avec if, else if et else; comparer des String avec equals et non ==; utiliser un switch moderne avec des flèches; choisir entre for, for-each, while et do-while; contrôler une boucle avec break et continue
---
## if, else if, else

Même logique qu'en JavaScript, avec des conditions **obligatoirement booléennes** : `if (pv)` est refusé à la compilation si `pv` est un `int`. Il faut écrire `if (pv > 0)`.

```java essai
class Main {
    public static void main(String[] args) {
        int pv = 6;
        boolean bouclier = true;
        if (pv <= 0) {
            System.out.println("Mort");
        } else if (pv < 8 && !bouclier) {
            System.out.println("En danger");
        } else {
            System.out.println("Ça va");
        }
        String etat = pv > 10 ? "en forme" : "blessé";   // ternaire
        System.out.println(etat);
    }
}
```

Opérateurs : `==`, `!=`, `<`, `<=`, `>`, `>=`, et `&&`, `||`, `!`.

## Le piège n°1 de Java : comparer des String

```java essai
class Main {
    public static void main(String[] args) {
        String a = "Steve";
        String b = new String("Steve");     // même texte, autre objet
        System.out.println(a == b);         // false (!)
        System.out.println(a.equals(b));    // true
        System.out.println("steve".equalsIgnoreCase(a));  // true
    }
}
```

Pour les **objets** (dont `String`), `==` teste si c'est **le même objet en mémoire**, pas si le contenu est identique. Un texte lu au clavier, reçu du réseau ou construit par un calcul est un **nouvel** objet : `==` donnera `false` même avec le même texte. Pour comparer des textes, **toujours** `.equals(...)`.

`==` reste correct pour les types primitifs (`int`, `double`, `char`, `boolean`).

Astuce défensive : `"admin".equals(role)` ne plante pas si `role` vaut `null`, alors que `role.equals("admin")` lance une `NullPointerException`.

## switch moderne

Depuis Java 14, le `switch` s'écrit avec des **flèches** et peut **produire une valeur** :

```java essai
class Main {
    public static void main(String[] args) {
        String dimension = "nether";
        int danger = switch (dimension) {
            case "overworld" -> 1;
            case "nether" -> 3;
            case "end" -> 5;
            default -> 0;
        };
        System.out.println("Danger : " + danger);

        switch (danger) {
            case 1, 2 -> System.out.println("Tranquille");
            case 3, 4 -> System.out.println("Prudence");
            default -> {
                System.out.println("Prépare-toi.");
                System.out.println("Vraiment.");
            }
        }
    }
}
```

- Pas de `break` à écrire, pas de « chute » dans le cas suivant.
- Plusieurs valeurs par cas : `case 1, 2 ->`.
- Utilisé comme expression (`int danger = switch …`), il doit couvrir **tous** les cas : d'où le `default`.

L'ancienne forme (`case "nether": … break;`) existe encore dans beaucoup de code, y compris dans Minecraft : sache la lire.

## Les boucles

```java essai
class Main {
    public static void main(String[] args) {
        for (int i = 1; i <= 3; i++) {
            System.out.println("Tour " + i);
        }

        String[] mods = {"Sodium", "Iris", "Lithium"};
        for (String mod : mods) {                 // for-each
            System.out.println(mod);
        }

        int faim = 3;
        while (faim > 0) {
            System.out.println("Je mange (faim " + faim + ")");
            faim--;
        }

        int essais = 0;
        do {                                      // au moins un tour
            essais++;
        } while (essais < 0);
        System.out.println("essais : " + essais);
    }
}
```

| Boucle | Quand |
|---|---|
| `for (int i = 0; i < n; i++)` | besoin du compteur |
| `for (Type x : collection)` | parcourir un tableau ou une liste |
| `while (condition)` | nombre de tours inconnu |
| `do { } while (condition);` | au moins un passage (menu, saisie à redemander) |

`break` sort de la boucle, `continue` passe au tour suivant.

### Le piège du dépassement

```java
int total = 2_000_000_000;
total = total + 2_000_000_000;   // -294967296 : l'int a « débordé » sans prévenir
```

Un `int` ne dépasse pas environ 2,1 milliards ; au-delà, il repart dans les négatifs. Pour de grands nombres (temps en millisecondes, graines, compteurs cumulés), utilise `long`.

=== exercice java-02-e1 | Couche du monde
Complète `zone(int y)` qui renvoie le nom de la couche selon la hauteur `y` :
- en dessous de `-64` : `"vide"` ;
- de `-64` à `-1` : `"deepslate"` ;
- de `0` à `62` : `"pierre"` ;
- `63` et au-dessus : `"surface"`.
--- depart
class Solution {
    static String zone(int y) {
        return "surface";
    }
}
--- tests
egal(Solution.zone(-100), "vide", "zone(-100)");
egal(Solution.zone(-64), "deepslate", "zone(-64) : la borne est incluse");
egal(Solution.zone(-1), "deepslate", "zone(-1)");
egal(Solution.zone(0), "pierre", "zone(0)");
egal(Solution.zone(62), "pierre", "zone(62)");
egal(Solution.zone(63), "surface", "zone(63)");
egal(Solution.zone(200), "surface", "zone(200)");
--- solution
class Solution {
    static String zone(int y) {
        if (y < -64) {
            return "vide";
        } else if (y < 0) {
            return "deepslate";
        } else if (y < 63) {
            return "pierre";
        }
        return "surface";
    }
}
--- indice
Teste du bas vers le haut : `if (y < -64) … else if (y < 0) … else if (y < 63) …`.
===

=== exercice java-02-e2 | Armes et administrateurs
Complète les deux méthodes :
- `degats(String arme)` avec un **switch à flèches** : `"epee_bois"` → 4, `"epee_fer"` → 6, `"epee_diamant"` → 7, `"hache_diamant"` → 9, tout le reste → 1 ;
- `estAdmin(String pseudo)` renvoie `true` si le pseudo est `"Steve"` ou `"Alex"`, sinon `false` (et `false` pour `null`, sans planter).
--- depart
class Solution {
    static int degats(String arme) {
        return 1;
    }

    static boolean estAdmin(String pseudo) {
        return pseudo == "Steve" || pseudo == "Alex";
    }
}
--- tests
egal(Solution.degats("epee_bois"), 4, "epee_bois");
egal(Solution.degats("epee_diamant"), 7, "epee_diamant");
egal(Solution.degats("hache_diamant"), 9, "hache_diamant");
egal(Solution.degats("poisson"), 1, "objet inconnu → 1");
egal(Solution.estAdmin("Steve"), true, "Steve est admin");
egal(Solution.estAdmin(new String("Alex")), true, "Alex (texte construit à part) est admin");
egal(Solution.estAdmin(new StringBuilder("Ste").append("ve").toString()), true, "« Ste » + « ve » est admin");
egal(Solution.estAdmin("Herobrine"), false, "Herobrine n'est pas admin");
egal(Solution.estAdmin(null), false, "null → false sans planter");
--- solution
class Solution {
    static int degats(String arme) {
        return switch (arme) {
            case "epee_bois" -> 4;
            case "epee_fer" -> 6;
            case "epee_diamant" -> 7;
            case "hache_diamant" -> 9;
            default -> 1;
        };
    }

    static boolean estAdmin(String pseudo) {
        return "Steve".equals(pseudo) || "Alex".equals(pseudo);
    }
}
--- indice
`return switch (arme) { case "epee_bois" -> 4; … default -> 1; };` (attention au `;` final).
--- indice
`pseudo == "Steve"` compare les objets, pas le texte. Écris `"Steve".equals(pseudo)` : ça marche aussi quand `pseudo` est `null`.
===

=== exercice java-02-e3 | Somme des chiffres
Complète `sommeChiffres(long n)` qui renvoie la somme des chiffres de `n` (supposé positif ou nul), avec une boucle `while`. Par exemple, `sommeChiffres(4096)` → 4 + 0 + 9 + 6 = 19.

Indice mathématique : `n % 10` donne le dernier chiffre, `n / 10` retire le dernier chiffre.
--- depart
class Solution {
    static int sommeChiffres(long n) {
        int somme = 0;
        return somme;
    }
}
--- tests
egal(Solution.sommeChiffres(4096), 19, "4096 → 19");
egal(Solution.sommeChiffres(7), 7, "7 → 7");
egal(Solution.sommeChiffres(0), 0, "0 → 0");
egal(Solution.sommeChiffres(8675309123L), 44, "une graine de monde → 44");
--- solution
class Solution {
    static int sommeChiffres(long n) {
        int somme = 0;
        while (n > 0) {
            somme += n % 10;
            n = n / 10;
        }
        return somme;
    }
}
--- indice
`while (n > 0) { somme += n % 10; n = n / 10; }`
--- indice
`n % 10` est un `long` : `somme += …` le convertit automatiquement (le `+=` fait la conversion), alors que `somme = somme + n % 10` serait refusé.
===

=== exercice java-02-e4 | Table de multiplication
type: sortie
Affiche la table de 7, de 1 à 10, au format `7 x 1 = 7`. Saute la ligne `7 x 5` avec `continue`.
--- depart
class Main {
    public static void main(String[] args) {
        for (int i = 1; i <= 10; i++) {
        }
    }
}
--- sortie
7 x 1 = 7
7 x 2 = 14
7 x 3 = 21
7 x 4 = 28
7 x 6 = 42
7 x 7 = 49
7 x 8 = 56
7 x 9 = 63
7 x 10 = 70
--- solution
class Main {
    public static void main(String[] args) {
        for (int i = 1; i <= 10; i++) {
            if (i == 5) {
                continue;
            }
            System.out.println("7 x " + i + " = " + (7 * i));
        }
    }
}
--- indice
Attention aux parenthèses : `"= " + 7 * i` marche (la multiplication passe avant), mais `"= " + 7 + i` collerait « 7 » et « i ».
===

=== quiz
? `String a = "x"; String b = new String("x");` Que vaut `a == b` ?
+ `false`
- `true`
> == compare les objets ; pour le texte, equals.

? Comment comparer deux String sans risquer une NullPointerException si `s` est null ?
+ `"texte".equals(s)`
- `s.equals("texte")`
- `s == "texte"`
> On appelle equals sur la constante, qui n'est jamais null.

? Faut-il écrire `break` dans un switch à flèches (`case x ->`) ?
+ Non
- Oui, à chaque cas
> Les flèches ne « tombent » jamais dans le cas suivant.

? Quelle boucle passe au moins une fois dans son corps ?
= do-while
> La condition est testée à la fin.

? `if (pv)` avec `int pv = 5;` …
+ est refusé à la compilation
- vaut true
- vaut false
> Une condition doit être un boolean en Java.

? Que se passe-t-il si un `int` dépasse 2 147 483 647 ?
+ Il repart dans les négatifs sans erreur
- Une exception est lancée
- Il devient automatiquement un long
> C'est un dépassement (overflow) silencieux : utilise long.
===

=== cartes
Q: Comparer deux textes en Java ?
R: `a.equals(b)` (ou `"constante".equals(variable)`), jamais `==`.
Q: switch moderne qui renvoie une valeur ?
R: `int d = switch (x) { case "a" -> 1; case "b", "c" -> 2; default -> 0; };`
Q: for-each en Java ?
R: `for (String mod : mods) { … }`
Q: Condition en Java ?
R: Toujours un boolean : `if (pv > 0)`, pas `if (pv)`.
Q: int ou long ?
R: long dès que ça peut dépasser ~2,1 milliards (temps en ms, graines, cumuls).
Q: do-while ?
R: `do { … } while (condition);` : le corps s'exécute au moins une fois.
===
