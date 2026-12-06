---
id: java-05
langage: java
ordre: 5
titre: Classes et objets
resume: Créer ses propres types : champs, constructeurs, méthodes d'instance, encapsulation, static, toString, equals et les records.
duree: 50
objectifs: écrire une classe avec des champs, un constructeur et des méthodes; créer des objets avec new; utiliser this; protéger l'état avec private et des méthodes d'accès; distinguer static et instance; redéfinir toString et equals; utiliser un record pour une donnée immuable
---
## Classe et objet

Une **classe** est un plan de construction ; un **objet** (ou **instance**) est une chose construite d'après ce plan. La classe `Joueur` décrit ce qu'a et ce que sait faire **tout** joueur ; `steve` et `alex` sont deux objets `Joueur` distincts, chacun avec ses propres valeurs.

```java essai
class Joueur {
    // Champs : l'état de chaque objet
    String pseudo;
    int pv;

    // Constructeur : appelé par new, initialise l'objet
    Joueur(String pseudo) {
        this.pseudo = pseudo;
        this.pv = 20;
    }

    // Méthodes d'instance : agissent sur CET objet
    void subirDegats(int degats) {
        pv = Math.max(0, pv - degats);
    }

    boolean estVivant() {
        return pv > 0;
    }
}

class Main {
    public static void main(String[] args) {
        Joueur steve = new Joueur("Steve");
        Joueur alex = new Joueur("Alex");
        steve.subirDegats(7);
        System.out.println(steve.pseudo + " : " + steve.pv);
        System.out.println(alex.pseudo + " : " + alex.pv);
        System.out.println(steve.estVivant());
    }
}
```

- `new Joueur("Steve")` réserve un objet en mémoire et appelle le **constructeur** (même nom que la classe, pas de type de retour).
- `this` désigne l'objet en cours : `this.pseudo = pseudo` distingue le champ du paramètre qui porte le même nom.
- Une méthode sans `static` est une méthode **d'instance** : on l'appelle sur un objet (`steve.subirDegats(7)`) et elle accède à ses champs.

Une variable de type objet contient une **référence** : `Joueur j = steve;` ne copie pas le joueur, `j` et `steve` désignent le **même** objet. Une référence qui ne désigne rien vaut `null`, et appeler une méthode dessus lance une `NullPointerException`.

## Encapsulation : protéger l'état

Avec des champs publics, n'importe quel code peut écrire `steve.pv = -500;`. On rend les champs **privés** et on expose des méthodes qui garantissent les règles :

```java essai
class Joueur {
    private final String pseudo;     // final : fixé une fois pour toutes
    private int pv = 20;
    private static final int PV_MAX = 20;

    Joueur(String pseudo) {
        if (pseudo == null || pseudo.isBlank()) {
            throw new IllegalArgumentException("pseudo vide");
        }
        this.pseudo = pseudo;
    }

    String getPseudo() { return pseudo; }
    int getPv() { return pv; }

    void soigner(int quantite) {
        pv = Math.min(PV_MAX, pv + quantite);   // jamais plus que le max
    }

    void subirDegats(int degats) {
        pv = Math.max(0, pv - degats);          // jamais négatif
    }
}

class Main {
    public static void main(String[] args) {
        Joueur j = new Joueur("Steve");
        j.subirDegats(15);
        j.soigner(100);
        System.out.println(j.getPseudo() + " " + j.getPv());
        // j.pv = -500;   // refusé à la compilation : pv est private
    }
}
```

| Mot-clé | Visible depuis |
|---|---|
| `private` | la classe elle-même seulement |
| *(rien)* | le même package |
| `protected` | le package + les sous-classes |
| `public` | partout |

Règle de base : champs `private`, méthodes `public` (ou sans mot-clé dans un petit programme). L'objet reste toujours dans un état valide, quoi que fasse le reste du code.

## static : à la classe, pas à l'objet

```java
class Joueur {
    static int nombreDeJoueurs = 0;   // UN SEUL compteur partagé
    private final String pseudo;      // un pseudo PAR objet

    Joueur(String pseudo) {
        this.pseudo = pseudo;
        nombreDeJoueurs++;
    }

    static boolean pseudoValide(String p) {   // pas besoin d'objet pour l'appeler
        return p.matches("[A-Za-z0-9_]{3,16}");
    }
}
```

On appelle une méthode statique sur la **classe** : `Joueur.pseudoValide("Steve")`, comme `Math.max(...)`. Une méthode `static` n'a pas de `this` : elle ne peut pas lire les champs d'instance. Les constantes s'écrivent `static final`, en MAJUSCULES.

## toString et equals

Tous les objets héritent de méthodes par défaut, souvent inutiles telles quelles :

```java essai
import java.util.Objects;

class Position {
    private final int x, y, z;

    Position(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ", " + z + ")";
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Position p)) return false;
        return x == p.x && y == p.y && z == p.z;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, z);
    }
}

class Main {
    public static void main(String[] args) {
        Position a = new Position(10, 64, -5);
        Position b = new Position(10, 64, -5);
        System.out.println(a);              // utilise toString
        System.out.println(a == b);         // false : deux objets
        System.out.println(a.equals(b));    // true : même contenu
    }
}
```

- `toString()` est appelée automatiquement quand on affiche un objet ou qu'on le concatène à un texte.
- `equals` définit « même contenu ». Si on redéfinit `equals`, on **doit** redéfinir `hashCode` (sinon `HashMap` et `HashSet` se comportent mal).
- `@Override` demande au compilateur de vérifier qu'on redéfinit bien une méthode existante (une faute de frappe dans le nom devient une erreur, au lieu d'une méthode ignorée).

## Les records : des données sans code répétitif

Pour un simple groupe de valeurs immuables, Java (16 et plus) a les **records** : constructeur, accesseurs, `equals`, `hashCode` et `toString` sont générés.

```java essai
record Position(int x, int y, int z) {
    Position monter(int n) {
        return new Position(x, y + n, z);    // un record ne change pas : on en crée un nouveau
    }
}

class Main {
    public static void main(String[] args) {
        Position p = new Position(10, 64, -5);
        System.out.println(p);                       // Position[x=10, y=64, z=-5]
        System.out.println(p.y());                   // accesseur généré
        System.out.println(p.monter(3));
        System.out.println(p.equals(new Position(10, 64, -5)));
    }
}
```

Le code de Minecraft moderne utilise beaucoup de records (positions, configurations, paquets réseau).

=== exercice java-05-e1 | La classe Joueur
Écris la classe `Joueur` :
- un constructeur `Joueur(String pseudo)` ; le joueur commence avec 20 PV ;
- `getPseudo()` et `getPv()` ;
- `subirDegats(int d)` : retire `d` PV, sans descendre sous 0 ;
- `soigner(int n)` : ajoute `n` PV, sans dépasser 20 ;
- `estVivant()` : vrai si les PV sont au-dessus de 0.

Les champs doivent être `private`.
--- depart
class Joueur {
    String pseudo;
    int pv;
}
--- tests
Joueur s = new Joueur("Steve");
egal(s.getPseudo(), "Steve", "pseudo");
egal(s.getPv(), 20, "20 PV au départ");
s.subirDegats(7);
egal(s.getPv(), 13, "après 7 dégâts : 13");
s.soigner(50);
egal(s.getPv(), 20, "soigner ne dépasse pas 20");
s.subirDegats(25);
egal(s.getPv(), 0, "pas en dessous de 0");
egal(s.estVivant(), false, "mort à 0 PV");
Joueur a = new Joueur("Alex");
egal(a.getPv(), 20, "deux joueurs indépendants");
boolean prives = java.util.Arrays.stream(Joueur.class.getDeclaredFields()).filter(f -> !java.lang.reflect.Modifier.isStatic(f.getModifiers())).allMatch(f -> java.lang.reflect.Modifier.isPrivate(f.getModifiers()));
ok(prives, "les champs sont private");
--- solution
class Joueur {
    private final String pseudo;
    private int pv = 20;

    Joueur(String pseudo) {
        this.pseudo = pseudo;
    }

    String getPseudo() {
        return pseudo;
    }

    int getPv() {
        return pv;
    }

    void subirDegats(int d) {
        pv = Math.max(0, pv - d);
    }

    void soigner(int n) {
        pv = Math.min(20, pv + n);
    }

    boolean estVivant() {
        return pv > 0;
    }
}
--- indice
Le constructeur : `Joueur(String pseudo) { this.pseudo = pseudo; }` et le champ `private int pv = 20;`.
--- indice
Bornes : `Math.max(0, pv - d)` et `Math.min(20, pv + n)`.
===

=== exercice java-05-e2 | Un coffre qui se protège
Écris la classe `Coffre` qui contient au plus `capacite` objets (des `String`) :
- constructeur `Coffre(int capacite)` ;
- `boolean ajouter(String objet)` : ajoute et renvoie `true`, ou renvoie `false` si le coffre est plein ;
- `int nombre()` : nombre d'objets ;
- `List<String> contenu()` : renvoie le contenu **sans** permettre de le modifier de l'extérieur (utilise `List.copyOf(...)`).
- `static int totalCrees()` : combien de coffres ont été créés en tout.
--- depart
import java.util.*;

class Coffre {
    List<String> objets = new ArrayList<>();
}
--- tests
int avant = Coffre.totalCrees();
Coffre c = new Coffre(2);
egal(c.ajouter("épée"), true, "ajout 1");
egal(c.ajouter("pain"), true, "ajout 2");
egal(c.ajouter("seau"), false, "coffre plein : refusé");
egal(c.nombre(), 2, "2 objets");
egal(c.contenu(), List.of("épée", "pain"), "contenu dans l'ordre");
boolean protege;
try { c.contenu().add("triche"); protege = false; } catch (UnsupportedOperationException e) { protege = true; }
ok(protege && c.nombre() == 2, "le contenu ne se modifie pas de l'extérieur");
new Coffre(27);
egal(Coffre.totalCrees() - avant, 2, "deux coffres créés");
--- solution
import java.util.*;

class Coffre {
    private static int crees = 0;
    private final int capacite;
    private final List<String> objets = new ArrayList<>();

    Coffre(int capacite) {
        this.capacite = capacite;
        crees++;
    }

    boolean ajouter(String objet) {
        if (objets.size() >= capacite) {
            return false;
        }
        objets.add(objet);
        return true;
    }

    int nombre() {
        return objets.size();
    }

    List<String> contenu() {
        return List.copyOf(objets);
    }

    static int totalCrees() {
        return crees;
    }
}
--- indice
Le compteur partagé par tous les coffres est un champ `static`, incrémenté dans le constructeur.
--- indice
Renvoyer directement `objets` permettrait à n'importe qui de le modifier : `return List.copyOf(objets);` renvoie une copie non modifiable.
===

=== exercice java-05-e3 | Un record Position
Écris le record `Position(int x, int y, int z)` avec :
- `Position deplacer(int dx, int dy, int dz)` qui renvoie une **nouvelle** position ;
- `int distanceManhattan(Position autre)` ;
- `boolean memeChunk(Position autre)` : vrai si les deux positions sont dans le même chunk (même `Math.floorDiv(x, 16)` et même `Math.floorDiv(z, 16)` ; la hauteur ne compte pas).
--- depart
class Position {
}
--- tests
Position p = new Position(10, 64, -5);
egal(p.y(), 64, "accesseur y()");
egal(p.deplacer(1, -4, 5), new Position(11, 60, 0), "deplacer");
egal(p, new Position(10, 64, -5), "p n'a pas changé (et equals fonctionne)");
egal(p.distanceManhattan(new Position(0, 60, 0)), 19, "distance de Manhattan");
egal(p.memeChunk(new Position(15, 0, -16)), true, "même chunk");
egal(p.memeChunk(new Position(16, 64, -5)), false, "chunk voisin en x");
egal(p.memeChunk(new Position(10, 64, -17)), false, "chunk voisin en z");
egal(p.toString(), "Position[x=10, y=64, z=-5]", "toString généré");
--- solution
record Position(int x, int y, int z) {
    Position deplacer(int dx, int dy, int dz) {
        return new Position(x + dx, y + dy, z + dz);
    }

    int distanceManhattan(Position autre) {
        return Math.abs(x - autre.x) + Math.abs(y - autre.y) + Math.abs(z - autre.z);
    }

    boolean memeChunk(Position autre) {
        return Math.floorDiv(x, 16) == Math.floorDiv(autre.x, 16)
            && Math.floorDiv(z, 16) == Math.floorDiv(autre.z, 16);
    }
}
--- indice
`record Position(int x, int y, int z) { … }` : les méthodes se déclarent entre les accolades.
--- indice
Dans le record, on lit directement `x`, `y`, `z` ; pour l'autre position : `autre.x` (ou `autre.x()`).
===

=== quiz
? Que fait `new Joueur("Steve")` ?
+ Crée un objet et appelle le constructeur
- Déclare une variable de type Joueur
- Appelle une méthode statique
> new réserve l'objet en mémoire et l'initialise avec le constructeur.

? Après `Joueur j = steve; j.subirDegats(5);`, les PV de `steve` ont-ils changé ?
+ Oui, j et steve désignent le même objet
- Non, j est une copie
> Les variables objets contiennent des références.

? Pourquoi rendre les champs `private` ?
+ Pour que seule la classe puisse modifier son état et garantir ses règles
- Pour que le programme soit plus rapide
- Parce que Java l'impose
> C'est l'encapsulation.

? Une méthode `static` peut-elle utiliser `this` ?
+ Non
- Oui
> Elle appartient à la classe, pas à un objet.

? Si on redéfinit `equals`, que faut-il aussi redéfinir ?
= hashCode
> Sinon HashMap et HashSet ne retrouvent pas les objets égaux.

? Qu'est-ce qu'un record génère automatiquement ?
+ Constructeur, accesseurs, equals, hashCode et toString
- Des setters pour modifier les champs
- Une méthode main
> Un record est immuable : pas de setters.
===

=== cartes
Q: Classe vs objet ?
R: La classe est le plan ; l'objet (instance) est construit avec `new` d'après ce plan.
Q: Rôle de `this` ?
R: Désigne l'objet en cours (`this.pv = pv;`).
Q: Encapsulation ?
R: Champs `private` + méthodes qui garantissent des règles (bornes, validations).
Q: static ?
R: Appartient à la classe (partagé, appelé par `Classe.methode()`), pas à un objet.
Q: Que vérifie `@Override` ?
R: Que la méthode redéfinit bien une méthode existante du parent.
Q: Record ?
R: `record Position(int x, int y, int z) {}` : type de données immuable, tout est généré.
===
