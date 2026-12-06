---
id: java-06
langage: java
ordre: 6
titre: Héritage, interfaces et lambdas (vers Fabric)
resume: extends, super, classes abstraites, interfaces, polymorphisme et lambdas : exactement les outils qu'utilise un mod Fabric.
duree: 55
objectifs: créer une sous-classe avec extends et super; redéfinir une méthode avec @Override; écrire une classe abstraite; définir et implémenter une interface; profiter du polymorphisme; écrire des lambdas pour des interfaces fonctionnelles; lire la classe principale d'un mod Fabric
---
## L'héritage : extends

Une sous-classe **hérite** des champs et méthodes de sa classe parente, et peut en ajouter ou en **redéfinir** :

```java essai
class Entite {
    protected final String nom;
    protected int pv;

    Entite(String nom, int pv) {
        this.nom = nom;
        this.pv = pv;
    }

    String cri() {
        return "...";
    }

    String decrire() {
        return nom + " (" + pv + " PV) : " + cri();
    }
}

class Zombie extends Entite {
    Zombie() {
        super("Zombie", 20);          // appelle le constructeur du parent
    }

    @Override
    String cri() {
        return "Grrraaah";
    }
}

class Creeper extends Entite {
    private final boolean charge;

    Creeper(boolean charge) {
        super("Creeper", 20);
        this.charge = charge;
    }

    @Override
    String cri() {
        return charge ? "SSSSSS ⚡" : "Ssss…";
    }
}

class Main {
    public static void main(String[] args) {
        Entite[] monstres = { new Zombie(), new Creeper(true), new Entite("Pierre", 0) };
        for (Entite e : monstres) {
            System.out.println(e.decrire());
        }
    }
}
```

- `class Zombie extends Entite` : un Zombie **est une** Entite.
- `super(...)` appelle le constructeur parent ; c'est obligatoirement la première instruction.
- `decrire()` est écrite une seule fois dans `Entite`, mais appelle le `cri()` **de l'objet réel** : c'est le **polymorphisme**. Le tableau est de type `Entite[]`, et chaque objet répond à sa manière.
- `protected` : accessible aux sous-classes.

Java n'autorise qu'**un seul** parent par classe. Toutes les classes descendent au final de `Object` (d'où `toString`, `equals`…).

## Les classes abstraites

Une `Entite` « générique » n'a pas vraiment de sens. On la déclare **abstraite** : on ne peut plus l'instancier, et elle peut imposer des méthodes à ses sous-classes.

```java
abstract class Entite {
    abstract int degatsAttaque();      // pas de corps : chaque sous-classe DOIT l'écrire

    String decrire() {                 // une méthode normale, partagée
        return getClass().getSimpleName() + " inflige " + degatsAttaque();
    }
}

class Squelette extends Entite {
    @Override
    int degatsAttaque() { return 4; }
}
```

Oublier `degatsAttaque()` dans une sous-classe est une **erreur de compilation** : impossible de livrer un monstre incomplet.

## Les interfaces : un contrat

Une **interface** décrit ce qu'un objet **sait faire**, sans dire comment. Une classe peut implémenter **plusieurs** interfaces (contrairement à l'héritage).

```java essai
interface Combustible {
    int dureeDeCombustion();          // en ticks
}

interface Empilable {
    default int tailleMaxPile() {     // méthode par défaut : on peut la garder ou la redéfinir
        return 64;
    }
}

class Charbon implements Combustible, Empilable {
    public int dureeDeCombustion() { return 1600; }
}

class SeauDeLave implements Combustible {
    public int dureeDeCombustion() { return 20000; }
}

class Main {
    static int totalTicks(Combustible[] reserve) {
        int total = 0;
        for (Combustible c : reserve) total += c.dureeDeCombustion();
        return total;
    }

    public static void main(String[] args) {
        Combustible[] reserve = { new Charbon(), new Charbon(), new SeauDeLave() };
        System.out.println(totalTicks(reserve) + " ticks");
        System.out.println(new Charbon().tailleMaxPile());
    }
}
```

`totalTicks` ne connaît **aucune** classe concrète : il marche avec tout ce qui implémente `Combustible`, y compris des classes écrites plus tard par quelqu'un d'autre. C'est tout l'intérêt : programmer pour une interface, pas pour une implémentation.

Les méthodes d'une interface sont publiques : dans la classe qui les implémente, elles doivent être `public`.

## Les lambdas

Une interface qui n'a **qu'une seule** méthode abstraite est une **interface fonctionnelle**. On peut alors l'implémenter avec une **lambda**, une fonction anonyme très courte :

```java essai
import java.util.*;
import java.util.function.*;

class Main {
    public static void main(String[] args) {
        Function<Integer, Integer> doubler = x -> x * 2;
        Predicate<String> estLong = s -> s.length() > 5;
        Consumer<String> afficher = s -> System.out.println("> " + s);
        BiFunction<Integer, Integer, Integer> somme = (a, b) -> a + b;

        System.out.println(doubler.apply(21));
        System.out.println(estLong.test("Herobrine"));
        afficher.accept("Bonjour");
        System.out.println(somme.apply(2, 3));

        List<String> mods = new ArrayList<>(List.of("Sodium", "Iris", "Lithium", "JEI"));
        mods.removeIf(m -> m.length() <= 3);
        mods.sort(Comparator.comparing(String::length));   // référence de méthode
        mods.forEach(System.out::println);
    }
}
```

| Interface | Méthode | Rôle |
|---|---|---|
| `Function<T, R>` | `R apply(T)` | transforme |
| `Predicate<T>` | `boolean test(T)` | teste |
| `Consumer<T>` | `void accept(T)` | utilise sans rien renvoyer |
| `Supplier<T>` | `T get()` | fournit |
| `Runnable` | `void run()` | action sans paramètre |

`String::length` est une **référence de méthode**, un raccourci pour `s -> s.length()`.

## Dans un mod Fabric

Tout ce chapitre se retrouve dès la première classe d'un mod. Voici la classe principale typique :

```java
package fr.steve.monmod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MonMod implements ModInitializer {           // une interface
    public static final String MOD_ID = "monmod";        // constante static final
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override                                              // redéfinition vérifiée
    public void onInitialize() {                           // le « main » d'un mod
        LOGGER.info("Mon mod est chargé !");

        ServerTickEvents.END_SERVER_TICK.register(server -> {   // une lambda
            // appelé 20 fois par seconde
        });
    }
}
```

Et dans `fabric.mod.json`, Fabric apprend quelle classe charger :

```json
{
  "schemaVersion": 1,
  "id": "monmod",
  "version": "1.0.0",
  "entrypoints": {
    "main": ["fr.steve.monmod.MonMod"]
  }
}
```

Ce qui se passe au démarrage du jeu :

1. Fabric lit le `fabric.mod.json` de chaque mod ;
2. il crée un objet de la classe indiquée, en sachant seulement qu'elle **implémente `ModInitializer`** ;
3. il appelle `onInitialize()` sur chacun : polymorphisme pur.

Les **événements** de Fabric API (`ServerTickEvents`, `UseBlockCallback`…) sont des listes de callbacks : tu y enregistres une lambda avec `register`, et Fabric l'appelle au bon moment. Les blocs et objets du jeu, eux, sont des classes que tu **étends** (`extends Block`, `extends Item`) en redéfinissant des méthodes.

> **Versions.** Depuis Minecraft 26.1, le jeu est distribué **sans obfuscation** (les noms de classes et de méthodes sont lisibles) et le développement de mods demande **Java 25**, avec Loom 1.15 et Gradle 9.4 d'après le blog officiel de Fabric. Les noms exacts des classes du jeu changent d'une version à l'autre : réfère-toi toujours à la documentation Fabric de **ta** version (docs.fabricmc.net) plutôt qu'à un vieux tutoriel.

=== exercice java-06-e1 | Monstres polymorphes
Écris :
- une classe **abstraite** `Monstre` avec un constructeur `Monstre(String nom)`, une méthode `getNom()` et une méthode abstraite `int degats()` ;
- `Zombie` (nom `"Zombie"`, 3 dégâts), `Squelette` (nom `"Squelette"`, 4 dégâts) et `Creeper` (nom `"Creeper"`, 22 dégâts) qui étendent `Monstre` ;
- dans `Monstre`, une méthode **statique** `int totalDegats(List<Monstre> vague)` qui renvoie la somme des dégâts de la vague.
--- depart
import java.util.*;

class Monstre {
}
--- tests
List<Monstre> vague = List.of(new Zombie(), new Zombie(), new Squelette(), new Creeper());
egal(Monstre.totalDegats(vague), 32, "3 + 3 + 4 + 22 = 32");
egal(Monstre.totalDegats(List.of()), 0, "vague vide");
egal(new Squelette().getNom(), "Squelette", "nom du squelette");
ok(java.lang.reflect.Modifier.isAbstract(Monstre.class.getModifiers()), "Monstre est abstraite");
ok(Monstre.class.isAssignableFrom(Creeper.class), "Creeper étend Monstre");
--- solution
import java.util.*;

abstract class Monstre {
    private final String nom;

    Monstre(String nom) {
        this.nom = nom;
    }

    String getNom() {
        return nom;
    }

    abstract int degats();

    static int totalDegats(List<Monstre> vague) {
        int total = 0;
        for (Monstre m : vague) {
            total += m.degats();
        }
        return total;
    }
}

class Zombie extends Monstre {
    Zombie() { super("Zombie"); }

    @Override
    int degats() { return 3; }
}

class Squelette extends Monstre {
    Squelette() { super("Squelette"); }

    @Override
    int degats() { return 4; }
}

class Creeper extends Monstre {
    Creeper() { super("Creeper"); }

    @Override
    int degats() { return 22; }
}
--- indice
`abstract class Monstre { … abstract int degats(); }` puis `class Zombie extends Monstre { Zombie() { super("Zombie"); } @Override int degats() { return 3; } }`.
--- indice
`totalDegats` parcourt la liste et appelle `m.degats()` : chaque monstre répond avec sa propre valeur.
===

=== exercice java-06-e2 | Un mini chargeur de mods
Reproduis le principe des points d'entrée de Fabric :
- une interface `PointEntree` avec une méthode `void initialiser(List<String> journal)` ;
- deux classes `ModCarte` et `ModStockage` qui l'implémentent : la première ajoute `"carte prête"` au journal, la seconde ajoute `"stockage prêt"` ;
- une classe `Chargeur` avec une méthode statique `List<String> charger(List<PointEntree> mods)` qui crée un journal vide, appelle `initialiser` sur chaque mod **dans l'ordre**, et renvoie le journal.
--- depart
import java.util.*;

class Chargeur {
    static List<String> charger(List<Object> mods) {
        return new ArrayList<>();
    }
}
--- tests
egal(Chargeur.charger(List.of(new ModCarte(), new ModStockage())), List.of("carte prête", "stockage prêt"), "deux mods dans l'ordre");
egal(Chargeur.charger(List.of(new ModStockage())), List.of("stockage prêt"), "un seul mod");
PointEntree perso = journal -> journal.add("mod perso");
egal(Chargeur.charger(List.of(perso, new ModCarte())), List.of("mod perso", "carte prête"), "un mod écrit en lambda marche aussi");
ok(PointEntree.class.isInterface(), "PointEntree est une interface");
--- solution
import java.util.*;

interface PointEntree {
    void initialiser(List<String> journal);
}

class ModCarte implements PointEntree {
    public void initialiser(List<String> journal) {
        journal.add("carte prête");
    }
}

class ModStockage implements PointEntree {
    public void initialiser(List<String> journal) {
        journal.add("stockage prêt");
    }
}

class Chargeur {
    static List<String> charger(List<PointEntree> mods) {
        List<String> journal = new ArrayList<>();
        for (PointEntree mod : mods) {
            mod.initialiser(journal);
        }
        return journal;
    }
}
--- indice
`interface PointEntree { void initialiser(List<String> journal); }` ; dans les classes qui l'implémentent, la méthode doit être `public`.
--- indice
Le chargeur ne connaît que l'interface : `for (PointEntree mod : mods) mod.initialiser(journal);`.
===

=== exercice java-06-e3 | Un système d'événements
Les événements de Fabric API fonctionnent ainsi : on **enregistre** des callbacks (souvent des lambdas), puis le jeu **déclenche** l'événement, ce qui appelle tous les callbacks dans l'ordre d'enregistrement.

Écris la classe générique `Evenement<T>` :
- `void register(Consumer<T> callback)` ;
- `void declencher(T valeur)` : appelle chaque callback avec `valeur` ;
- `int nombreDEcouteurs()`.
--- depart
import java.util.*;
import java.util.function.*;

class Evenement<T> {
}
--- tests
Evenement<String> connexion = new Evenement<>();
List<String> journal = new ArrayList<>();
connexion.register(p -> journal.add("Bienvenue " + p));
connexion.register(p -> journal.add(p + " a rejoint la partie"));
connexion.declencher("Steve");
egal(journal, List.of("Bienvenue Steve", "Steve a rejoint la partie"), "les deux callbacks, dans l'ordre");
egal(connexion.nombreDEcouteurs(), 2, "deux écouteurs");
Evenement<Integer> tick = new Evenement<>();
int[] total = {0};
tick.register(n -> total[0] += n);
for (int i = 1; i <= 20; i++) tick.declencher(i);
egal(total[0], 210, "20 ticks cumulés : 210");
new Evenement<Double>().declencher(1.0);
ok(true, "déclencher sans écouteur ne plante pas");
--- solution
import java.util.*;
import java.util.function.*;

class Evenement<T> {
    private final List<Consumer<T>> ecouteurs = new ArrayList<>();

    void register(Consumer<T> callback) {
        ecouteurs.add(callback);
    }

    void declencher(T valeur) {
        for (Consumer<T> c : ecouteurs) {
            c.accept(valeur);
        }
    }

    int nombreDEcouteurs() {
        return ecouteurs.size();
    }
}
--- indice
Garde les callbacks dans une `List<Consumer<T>>` privée.
--- indice
Déclencher : `for (Consumer<T> c : ecouteurs) c.accept(valeur);`.
===

=== quiz
? Combien de classes parentes une classe Java peut-elle avoir ?
= 1
> Mais elle peut implémenter plusieurs interfaces.

? Que doit être la première instruction d'un constructeur de sous-classe qui appelle le constructeur parent ?
+ `super(...)`
- `this.parent = ...`
- `extends(...)`
> super appelle le constructeur de la classe parente.

? Peut-on écrire `new Monstre()` si `Monstre` est abstraite ?
+ Non
- Oui
> Une classe abstraite ne s'instancie pas directement.

? Qu'est-ce qu'une interface fonctionnelle ?
+ Une interface avec une seule méthode abstraite, implémentable par une lambda
- Une interface qui contient du code
- Une classe sans champs
> Exemples : Runnable, Consumer, Function, ModInitializer.

? Dans un mod Fabric, qui appelle `onInitialize()` ?
+ Fabric, au chargement du jeu
- Le joueur, avec une commande
- La méthode main du mod
> Fabric instancie les classes listées dans les entrypoints de fabric.mod.json.

? Quelle version de Java faut-il pour développer des mods pour Minecraft 26.1 ?
= 25
> D'après le blog de Fabric (mars 2026).
===

=== cartes
Q: Héritage en Java ?
R: `class B extends A` ; `super(...)` en première ligne du constructeur ; un seul parent.
Q: Classe abstraite ?
R: Non instanciable ; peut déclarer des méthodes `abstract` que les sous-classes doivent écrire.
Q: Interface ?
R: Un contrat de méthodes ; `class X implements I1, I2` ; méthodes publiques.
Q: Polymorphisme ?
R: Une variable du type parent ou interface appelle la méthode de l'objet réel.
Q: Lambda pour un Consumer<String> ?
R: `Consumer<String> c = s -> System.out.println(s);`
Q: Les 3 pièces de base d'un mod Fabric ?
R: `fabric.mod.json` (entrypoints) ; une classe qui `implements ModInitializer` ; sa méthode `onInitialize()`.
===
