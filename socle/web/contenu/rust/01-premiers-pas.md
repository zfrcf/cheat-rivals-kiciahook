---
id: rust-01
langage: rust
ordre: 1
titre: Premiers pas en Rust
resume: cargo, fn main, println!, variables immuables par défaut, mut, masquage, types numériques et chaînes.
duree: 40
objectifs: comprendre le rôle de cargo et de rustc; afficher avec println! et ses formats; déclarer des variables immuables et mutables; utiliser le masquage (shadowing); choisir un type numérique et convertir avec as; écrire une fonction qui renvoie une valeur
---
## Pourquoi Rust ?

Rust est un langage **compilé**, aussi rapide que C ou C++, mais qui garantit à la compilation l'absence de toute une famille de bugs : accès mémoire invalides, variables partagées modifiées en même temps par deux fils d'exécution, valeurs « null » oubliées. Le prix : un compilateur exigeant, qui refuse beaucoup de programmes. Ses messages d'erreur sont parmi les meilleurs qui existent : **lis-les en entier**, ils proposent souvent la correction.

On l'utilise pour les outils en ligne de commande, les serveurs, les moteurs de jeu, les systèmes embarqués… et pour des projets comme un moteur voxel à la Minecraft.

## cargo

`cargo` est l'outil tout-en-un de Rust :

```texte
cargo new mon_projet     # crée un projet (Cargo.toml + src/main.rs)
cargo run                # compile et lance
cargo build --release    # compile en version optimisée (target/release/)
cargo check              # vérifie sans produire d'exécutable (rapide)
cargo test               # lance les tests
cargo add serde          # ajoute une bibliothèque (une « crate »)
```

`Cargo.toml` décrit le projet et ses dépendances ; le code est dans `src/`. Les bibliothèques se trouvent sur crates.io. Ici, l'appli envoie ton code au compilateur officiel en ligne (Rust Playground) : il faut donc Internet pour exécuter du Rust.

## Le premier programme

```rust essai
fn main() {
    println!("Bonjour depuis Rust !");
    let pseudo = "Steve";
    let niveau = 7;
    println!("{} est niveau {}", pseudo, niveau);
    println!("{pseudo} est niveau {niveau}");         // noms dans les accolades
    println!("{:.2} | {:>6} | {:03}", 3.14159, "ok", 7);
    println!("{:?}", (1, "deux", 3.0));               // format de débogage
}
```

- `fn main()` : le point d'entrée.
- `println!` finit par `!` : c'est une **macro**, pas une fonction (elle vérifie à la compilation que le format et les arguments correspondent).
- `{}` affiche une valeur « pour l'utilisateur », `{:?}` « pour le développeur » (débogage), `{:.2}` deux décimales, `{:>6}` aligné à droite sur 6 caractères, `{:03}` complété par des zéros.
- `format!(...)` fonctionne pareil mais **renvoie** un `String` au lieu d'afficher.

## Les variables sont immuables par défaut

```rust essai
fn main() {
    let pv = 20;
    // pv = 15;            // erreur : cannot assign twice to immutable variable
    let mut faim = 20;     // mut : modifiable
    faim -= 3;
    println!("pv {pv}, faim {faim}");

    // Masquage (shadowing) : un nouveau `let` avec le même nom
    let saisie = "42";
    let saisie: i32 = saisie.parse().unwrap();   // nouvelle variable, autre type
    println!("{}", saisie + 1);
}
```

En Rust, une variable ne change pas, sauf si tu le dis avec `mut`. C'est l'inverse de la plupart des langages, et c'est voulu : en lisant le code, tu sais immédiatement ce qui peut bouger.

Le **masquage** crée une nouvelle variable qui cache l'ancienne : pratique pour transformer une valeur étape par étape (texte → nombre) sans inventer `saisie2`, `saisie_nombre`…

## Les types

Rust **déduit** le type la plupart du temps, mais chaque variable a un type fixé à la compilation.

| Type | Contient |
|---|---|
| `i32` (défaut), `i8`, `i16`, `i64`, `i128` | entiers signés (négatifs possibles) |
| `u8`, `u16`, `u32`, `u64`, `usize` | entiers **non signés** (≥ 0) ; `usize` sert aux indices et tailles |
| `f64` (défaut), `f32` | nombres à virgule |
| `bool` | `true`, `false` |
| `char` | un caractère Unicode, entre apostrophes : `'é'`, `'🦀'` |
| `&str` | une vue sur du texte (les littéraux `"..."`) |
| `String` | du texte qui t'appartient et peut grandir |
| `(i32, &str)` | tuple |
| `[i32; 3]` | tableau de taille fixe |

Annotation explicite : `let graine: u64 = 8_675_309_123;`

### Pas de conversion implicite

```rust essai
fn main() {
    let blocs: u32 = 200;
    let largeur: f64 = 2.5;
    // let total = blocs * largeur;          // refusé : u32 * f64
    let total = blocs as f64 * largeur;     // as : conversion explicite obligatoire
    println!("{total}");
    println!("{}", 300_i32 as u8);   // 44 : `as` tronque sans prévenir, attention
    println!("{}", 7 / 2);           // 3 : division entière
    println!("{}", 7.0 / 2.0);       // 3.5
    println!("{}", -7 % 3);          // -1
    println!("{}", (-7_i32).rem_euclid(3));  // 2 : reste toujours positif
}
```

Mélanger `u32` et `f64` (ou même `u32` et `i32`) est **refusé** : on convertit avec `as`. En mode debug, un dépassement d'entier (`255_u8 + 1`) provoque un **panic** (arrêt du programme) au lieu de donner un résultat faux en silence.

## Les fonctions

```rust essai
fn aire(largeur: u32, hauteur: u32) -> u32 {
    largeur * hauteur          // pas de point-virgule : c'est la valeur renvoyée
}

fn stacks(blocs: u32) -> (u32, u32) {
    (blocs / 64, blocs % 64)   // renvoie un tuple
}

fn main() {
    println!("{}", aire(3, 4));
    let (pleins, reste) = stacks(200);
    println!("{pleins} stacks et {reste} blocs");
}
```

- Les types des paramètres sont **obligatoires**, le type de retour s'écrit après `->`.
- La **dernière expression** d'un bloc, **sans `;`**, est sa valeur : c'est la façon idiomatique de renvoyer. `return` existe pour sortir plus tôt.
- Ajouter un `;` à la fin transforme l'expression en instruction, qui vaut `()` (« rien ») : l'erreur `expected u32, found ()` vient presque toujours de là.

=== exercice rust-01-e1 | Afficher avec format
type: sortie
Avec les variables fournies, affiche exactement :

```texte
Steve | niveau 07 | 18.50 PV
Position : (10, 64, -5)
```

Le niveau sur deux chiffres (`{:02}`), les PV avec deux décimales (`{:.2}`).
--- depart
fn main() {
    let pseudo = "Steve";
    let niveau = 7;
    let pv = 18.5;
    let (x, y, z) = (10, 64, -5);
    println!("{} {} {}", pseudo, niveau, pv);
}
--- sortie
Steve | niveau 07 | 18.50 PV
Position : (10, 64, -5)
--- solution
fn main() {
    let pseudo = "Steve";
    let niveau = 7;
    let pv = 18.5;
    let (x, y, z) = (10, 64, -5);
    println!("{pseudo} | niveau {niveau:02} | {pv:.2} PV");
    println!("Position : ({x}, {y}, {z})");
}
--- indice
On peut écrire le nom et le format ensemble : `{niveau:02}`, `{pv:.2}`.
===

=== exercice rust-01-e2 | Temps de jeu
Écris `fn duree(secondes: u32) -> String` qui renvoie la durée au format `mm:ss` (minutes et secondes sur deux chiffres). Au-delà de 99 minutes, les minutes prennent simplement plus de chiffres.

`duree(75)` → `"01:15"`. Utilise `format!`.
--- depart
fn duree(secondes: u32) -> String {
    format!("{}", secondes);
}
--- tests
egal(duree(75), String::from("01:15"), "75 s");
egal(duree(0), String::from("00:00"), "0 s");
egal(duree(3599), String::from("59:59"), "3599 s");
egal(duree(6000), String::from("100:00"), "6000 s");
--- solution
fn duree(secondes: u32) -> String {
    let minutes = secondes / 60;
    let reste = secondes % 60;
    format!("{minutes:02}:{reste:02}")
}
--- indice
Le code de départ ne compile pas : `format!(…);` avec un `;` final ne renvoie rien. Enlève le point-virgule.
--- indice
Minutes : `secondes / 60` ; secondes restantes : `secondes % 60` ; format : `{:02}`.
===

=== exercice rust-01-e3 | Stacks et conversion
Écris :
- `fn stacks(blocs: u32) -> (u32, u32)` qui renvoie le nombre de stacks de 64 et le reste ;
- `fn temps_minage(blocs: u32, secondes_par_bloc: f64) -> f64` qui renvoie le temps total en secondes.
--- depart
fn stacks(blocs: u32) -> (u32, u32) {
    (0, 0)
}

fn temps_minage(blocs: u32, secondes_par_bloc: f64) -> f64 {
    blocs * secondes_par_bloc
}
--- tests
egal(stacks(200), (3, 8), "stacks(200)");
egal(stacks(64), (1, 0), "stacks(64)");
egal(stacks(5), (0, 5), "stacks(5)");
egal(temps_minage(100, 0.75), 75.0, "100 blocs × 0.75 s");
egal(temps_minage(0, 2.0), 0.0, "0 bloc");
--- solution
fn stacks(blocs: u32) -> (u32, u32) {
    (blocs / 64, blocs % 64)
}

fn temps_minage(blocs: u32, secondes_par_bloc: f64) -> f64 {
    blocs as f64 * secondes_par_bloc
}
--- indice
Un tuple se renvoie entre parenthèses : `(blocs / 64, blocs % 64)`.
--- indice
`u32 * f64` est refusé : convertis avec `blocs as f64`.
===

=== quiz
? Que faut-il ajouter pour pouvoir modifier une variable ?
= mut
> `let mut x = 0;`

? Pourquoi `println!` se termine-t-il par `!` ?
+ C'est une macro
- C'est une fonction dangereuse
- Pour afficher en gras
> Les macros sont développées à la compilation.

? Que vaut le bloc `{ let a = 2; a * 3 }` ?
= 6
> La dernière expression sans point-virgule est la valeur du bloc.

? Peut-on écrire `let x: f64 = 2.5; let y: u32 = 4; x * y` ?
+ Non, il faut convertir avec `as`
- Oui, y est converti automatiquement
> Rust ne fait aucune conversion numérique implicite.

? Quel format affiche une valeur pour le débogage ?
+ `{:?}`
- `{}`
- `{:d}`
> Debug, utilisable sur les tuples, les Vec, les structs avec #[derive(Debug)]…

? Quelle commande vérifie le code sans produire d'exécutable ?
+ `cargo check`
- `cargo run`
- `cargo new`
> Plus rapide que build : idéal pendant qu'on écrit.
===

=== cartes
Q: Créer et lancer un projet Rust ?
R: `cargo new nom` puis `cargo run` (et `cargo build --release` pour la version optimisée).
Q: Variable modifiable ?
R: `let mut x = 0;` (immuable par défaut).
Q: Masquage (shadowing) ?
R: Redéclarer avec `let` le même nom, éventuellement avec un autre type.
Q: Renvoyer une valeur d'une fonction ?
R: Dernière expression sans `;` (ou `return x;` pour sortir plus tôt) ; type après `->`.
Q: Conversion numérique ?
R: Explicite avec `as` : `n as f64` (attention, `as` tronque sans prévenir entre entiers).
Q: Formats de println! ?
R: `{}` affichage, `{:?}` débogage, `{:.2}` décimales, `{:02}` zéros, `{nom}` variable directe.
===
