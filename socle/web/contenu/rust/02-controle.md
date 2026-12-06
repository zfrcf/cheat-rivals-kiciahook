---
id: rust-02
langage: rust
ordre: 2
titre: if, match et boucles
resume: En Rust, if et match sont des expressions ; match est exhaustif ; loop, while et for avec des intervalles.
duree: 40
objectifs: utiliser if comme une expression; écrire un match exhaustif avec motifs, intervalles et gardes; répéter avec loop, while et for; parcourir un intervalle avec .. et ..=; sortir d'une boucle avec une valeur ou une étiquette
---
## if est une expression

La condition n'a pas de parenthèses, mais les accolades sont **obligatoires**. Et surtout, `if` **produit une valeur** :

```rust essai
fn main() {
    let pv = 6;
    if pv <= 0 {
        println!("Mort");
    } else if pv < 8 {
        println!("En danger");
    } else {
        println!("En forme");
    }

    let etat = if pv > 10 { "en forme" } else { "blessé" };   // pas de ternaire : if suffit
    println!("{etat}");
}
```

Les deux branches doivent avoir le **même type**. Comme en Java, la condition doit être un `bool` : `if pv { … }` est refusé.

## match : le switch surpuissant

```rust essai
fn danger(dimension: &str) -> u8 {
    match dimension {
        "overworld" => 1,
        "nether" => 3,
        "end" => 5,
        _ => 0,                  // _ : tout le reste
    }
}

fn zone(y: i32) -> &'static str {
    match y {
        i32::MIN..=-65 => "vide",
        -64..=-1 => "deepslate",
        0..=62 => "pierre",
        _ => "surface",
    }
}

fn main() {
    println!("{} {}", danger("nether"), zone(-30));

    let n = 15;
    let texte = match n {
        0 => String::from("zéro"),
        1 | 2 | 3 => String::from("petit"),            // plusieurs valeurs
        x if x % 2 == 0 => format!("{x} est pair"),     // garde
        x => format!("{x} est impair"),                 // capture
    };
    println!("{texte}");
}
```

- `match` est **exhaustif** : le compilateur refuse un `match` qui oublie un cas possible. D'où le `_` final quand on ne peut pas tout énumérer.
- Les motifs : valeurs, `|` (ou), intervalles `a..=b`, gardes `x if condition`, captures.
- Les branches sont testées **dans l'ordre** ; la première qui correspond gagne.

Le `&'static str` du type de retour de `zone` signifie « un texte écrit en dur dans le programme, valable tout le temps » ; on y reviendra au chapitre sur les emprunts.

`match` prendra toute sa puissance avec les `enum`, `Option` et `Result` (chapitres 5 et 6).

## Les boucles

```rust essai
fn main() {
    // for sur un intervalle : 1..4 exclut 4, 1..=4 l'inclut
    for i in 1..=3 {
        println!("Tour {i}");
    }
    for i in (1..=3).rev() {
        println!("Compte à rebours : {i}");
    }

    // for sur une collection
    let mods = ["Sodium", "Iris", "Lithium"];
    for m in mods {
        println!("{m}");
    }
    for (i, m) in mods.iter().enumerate() {
        println!("{i} : {m}");
    }

    // while
    let mut faim = 3;
    while faim > 0 {
        faim -= 1;
    }

    // loop : boucle infinie, dont on sort avec break… qui peut renvoyer une valeur
    let mut essais = 0;
    let resultat = loop {
        essais += 1;
        if essais * essais > 50 {
            break essais;
        }
    };
    println!("premier carré > 50 : {resultat}² ");
}
```

| Boucle | Quand |
|---|---|
| `for x in collection` ou `for i in 0..n` | le cas le plus courant |
| `while condition` | tant qu'une condition tient |
| `loop` | « jusqu'à ce que » ; boucle principale d'un jeu ou d'un serveur |

Il n'y a **pas** de `for (i = 0; i < n; i++)` en Rust : on écrit `for i in 0..n`.

### Étiquettes

Pour sortir de deux boucles imbriquées d'un coup :

```rust
'recherche: for x in 0..16 {
    for z in 0..16 {
        if est_diamant(x, z) {
            println!("Diamant en {x}, {z}");
            break 'recherche;
        }
    }
}
```

=== exercice rust-02-e1 | Dégâts par arme
Écris `fn degats(arme: &str) -> u32` avec un `match` : `"epee_bois"` → 4, `"epee_fer"` → 6, `"epee_diamant"` et `"epee_netherite"` → 7 (une seule branche avec `|`), `"hache_diamant"` → 9, tout le reste → 1.
--- depart
fn degats(arme: &str) -> u32 {
    match arme {
        "epee_bois" => 4,
    }
}
--- tests
egal(degats("epee_bois"), 4, "epee_bois");
egal(degats("epee_fer"), 6, "epee_fer");
egal(degats("epee_diamant"), 7, "epee_diamant");
egal(degats("epee_netherite"), 7, "epee_netherite");
egal(degats("hache_diamant"), 9, "hache_diamant");
egal(degats("poisson"), 1, "objet inconnu");
--- solution
fn degats(arme: &str) -> u32 {
    match arme {
        "epee_bois" => 4,
        "epee_fer" => 6,
        "epee_diamant" | "epee_netherite" => 7,
        "hache_diamant" => 9,
        _ => 1,
    }
}
--- indice
Le code de départ ne compile pas : le `match` n'est pas exhaustif. Il manque une branche `_ => …`.
===

=== exercice rust-02-e2 | Suite de Syracuse
La suite de Syracuse part d'un entier `n > 0` : si `n` est pair, on le divise par 2, sinon on le remplace par `3n + 1`. On s'arrête quand on atteint 1.

Écris `fn etapes(n: u64) -> u32` qui renvoie le nombre d'étapes pour atteindre 1 (0 si `n` vaut déjà 1).
--- depart
fn etapes(n: u64) -> u32 {
    let mut compte = 0;
    compte
}
--- tests
egal(etapes(1), 0, "etapes(1)");
egal(etapes(2), 1, "etapes(2)");
egal(etapes(6), 8, "etapes(6) : 6 3 10 5 16 8 4 2 1");
egal(etapes(27), 111, "etapes(27)");
--- solution
fn etapes(n: u64) -> u32 {
    let mut n = n;
    let mut compte = 0;
    while n != 1 {
        n = if n % 2 == 0 { n / 2 } else { 3 * n + 1 };
        compte += 1;
    }
    compte
}
--- indice
Les paramètres sont immuables : masque-le avec `let mut n = n;` pour pouvoir le modifier.
--- indice
`n = if n % 2 == 0 { n / 2 } else { 3 * n + 1 };` dans une boucle `while n != 1`.
===

=== exercice rust-02-e3 | Coordonnées de chunk
type: sortie
Affiche, pour chaque coordonnée de bloc `x` de `-18` à `18` **de 6 en 6** (`-18, -12, …, 18`), le chunk et la position dans le chunk, au format `x=-18 chunk=-2 pos=14`.

Utilise `(-18..=18).step_by(6)`, `div_euclid(16)` et `rem_euclid(16)`.
--- depart
fn main() {
    for x in -18..18 {
        println!("x={} chunk={} pos={}", x, x / 16, x % 16);
    }
}
--- sortie
x=-18 chunk=-2 pos=14
x=-12 chunk=-1 pos=4
x=-6 chunk=-1 pos=10
x=0 chunk=0 pos=0
x=6 chunk=0 pos=6
x=12 chunk=0 pos=12
x=18 chunk=1 pos=2
--- solution
fn main() {
    for x in (-18_i32..=18).step_by(6) {
        println!("x={} chunk={} pos={}", x, x.div_euclid(16), x.rem_euclid(16));
    }
}
--- indice
`..=` inclut la borne de fin ; `.step_by(6)` saute de 6 en 6 (l'intervalle doit être entre parenthèses).
--- indice
`/` et `%` arrondissent vers zéro : pour les négatifs, il faut `div_euclid` et `rem_euclid`.
===

=== quiz
? Quelle est la valeur de `let a = if true { 1 } else { 2 };` ?
= 1
> if est une expression.

? Que se passe-t-il si un `match` sur un `u8` ne traite que 0 et 1 ?
+ Erreur de compilation : match non exhaustif
- Les autres valeurs sont ignorées
- Panic à l'exécution
> Il faut couvrir tous les cas, souvent avec `_`.

? Que parcourt `for i in 0..5` ?
+ 0, 1, 2, 3, 4
- 0 à 5 inclus
- 1 à 5
> `..` exclut la borne de fin ; `..=` l'inclut.

? Comment renvoyer une valeur depuis une boucle `loop` ?
+ `break valeur;`
- `return valeur;` uniquement
- C'est impossible
> `let r = loop { … break 42; };`

? Que vaut `(-1_i32).rem_euclid(16)` ?
= 15
> Le reste euclidien est toujours positif.

? Peut-on écrire `if n { … }` avec `n: i32` ?
+ Non
- Oui, si n est différent de 0
> La condition doit être un bool.
===

=== cartes
Q: if comme expression ?
R: `let etat = if pv > 10 { "ok" } else { "blessé" };`
Q: Motifs de match ?
R: valeur, `a | b`, intervalle `1..=9`, garde `x if x > 0`, capture `x`, `_`.
Q: Intervalles ?
R: `0..n` exclut n, `0..=n` l'inclut ; `.rev()`, `.step_by(k)`.
Q: Indice et valeur dans un for ?
R: `for (i, x) in v.iter().enumerate()`
Q: Sortir de deux boucles ?
R: Étiquette : `'ext: for … { for … { break 'ext; } }`
Q: Division et reste pour des coordonnées négatives ?
R: `x.div_euclid(16)` et `x.rem_euclid(16)`.
===
