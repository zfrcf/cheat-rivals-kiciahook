---
id: rust-03
langage: rust
ordre: 3
titre: La possession (ownership)
resume: L'idée centrale de Rust : chaque valeur a un seul propriétaire ; déplacement, clone, types Copy, String contre &str.
duree: 45
objectifs: énoncer les trois règles de la possession; reconnaître un déplacement (move) et l'erreur use of moved value; savoir quand utiliser clone; distinguer les types Copy des autres; distinguer String et &str; écrire des fonctions qui prennent ou rendent la possession
---
## Le problème que Rust résout

Un programme réserve de la mémoire (pour un texte, une liste…) et doit la **libérer** quand il n'en a plus besoin. Deux approches classiques :

- **à la main** (C, C++) : rapide, mais on oublie de libérer (fuite) ou on libère deux fois, ou on utilise une mémoire déjà libérée (plantages, failles de sécurité) ;
- **ramasse-miettes** (Java, Python, JavaScript) : sûr, mais un programme de fond surveille la mémoire et provoque des pauses (les petits « lags » de Minecraft quand le *garbage collector* se déclenche).

Rust choisit une troisième voie : des **règles de possession** vérifiées à la compilation. Pas de ramasse-miettes, pas d'oubli possible.

## Les trois règles

1. Chaque valeur a **un seul propriétaire** (une variable).
2. Quand le propriétaire sort de sa portée (fin du bloc `{ }`), la valeur est **libérée** automatiquement.
3. La possession peut être **transférée** (déplacée), mais il n'y a jamais deux propriétaires.

```rust essai
fn main() {
    {
        let pseudo = String::from("Steve");   // pseudo possède le texte
        println!("{pseudo}");
    }                                          // fin du bloc : le texte est libéré
    // println!("{pseudo}");                   // erreur : pseudo n'existe plus
}
```

## Le déplacement (move)

```rust essai
fn main() {
    let a = String::from("Steve");
    let b = a;                   // la possession passe de a à b
    // println!("{a}");          // erreur : borrow of moved value: `a`
    println!("{b}");
}
```

`let b = a;` ne copie pas le texte : il **déplace** la possession. `a` devient inutilisable. Sinon, à la fin du bloc, `a` et `b` voudraient tous deux libérer le même texte.

Même chose quand on passe une valeur à une fonction :

```rust essai
fn saluer(nom: String) {
    println!("Bonjour {nom}");
}                                 // nom est libéré ici

fn main() {
    let pseudo = String::from("Alex");
    saluer(pseudo);               // pseudo est déplacé dans la fonction
    // saluer(pseudo);            // erreur : value used after move
}
```

Le message du compilateur dans ce cas, `value used here after move`, est **l'erreur la plus fréquente** quand on débute en Rust. Trois façons de la résoudre :

1. **prêter** la valeur au lieu de la donner : `fn saluer(nom: &str)` et `saluer(&pseudo)` (chapitre suivant, la solution habituelle) ;
2. **cloner** : `saluer(pseudo.clone())` crée une copie complète (coûte de la mémoire et du temps) ;
3. faire **rendre** la valeur par la fonction : `let pseudo = traiter(pseudo);`.

## Les types Copy

```rust essai
fn main() {
    let x = 5;
    let y = x;               // copie : x reste utilisable
    println!("{x} {y}");

    let p = (10, 64);
    let q = p;               // un tuple d'entiers est Copy aussi
    println!("{:?} {:?}", p, q);
}
```

Les types simples de taille fixe (entiers, flottants, `bool`, `char`, et les tuples ou tableaux qui n'en contiennent que) sont **Copy** : les affecter ou les passer en argument les **copie**, sans déplacement. Les types qui possèdent de la mémoire réservée (`String`, `Vec`, la plupart des structs) sont **déplacés**.

## String et &str

| | `String` | `&str` |
|---|---|---|
| Quoi | un texte **possédé**, qui peut grandir | une **vue** (emprunt) sur un texte existant |
| Création | `String::from("x")`, `"x".to_string()`, `format!(...)` | littéral `"x"`, `&une_string`, `&s[0..3]` |
| Modifiable | oui (si `mut`) : `push_str`, `push` | non |
| Usage typique | stocker, construire, renvoyer du texte | paramètres de fonctions |

```rust essai
fn main() {
    let mut s = String::from("Bordeaux");
    s.push_str(" Craft");
    s.push('!');
    let vue: &str = &s;               // emprunt de tout le texte
    let debut: &str = &s[0..8];       // tranche (indices en octets !)
    println!("{s} | {vue} | {debut} | {}", s.len());
    let majuscules = s.to_uppercase(); // nouvelle String
    println!("{majuscules}");
}
```

Règle pratique : une fonction qui **lit** du texte prend un `&str` (elle accepte alors aussi bien `"littéral"` que `&ma_string`) ; une fonction qui **crée** du texte renvoie une `String`.

> Les indices de tranche comptent des **octets**, pas des caractères. `"été"[0..1]` provoque un panic, car `é` occupe 2 octets. Pour parcourir des caractères : `s.chars()`.

=== exercice rust-03-e1 | Use of moved value
Le code de départ ne compile pas : `annonce` prend possession de `pseudo`, qui ne peut donc plus être utilisé ensuite.

Corrige la **signature** de `annonce` pour qu'elle **emprunte** le texte (`&str`) au lieu de le prendre, et corrige `bienvenue` en conséquence. `bienvenue(pseudo)` doit renvoyer `"Bienvenue Steve ! (5 lettres)"` pour `"Steve"`.
--- depart
fn annonce(nom: String) -> String {
    format!("Bienvenue {nom} !")
}

fn bienvenue(pseudo: String) -> String {
    let texte = annonce(pseudo);
    format!("{} ({} lettres)", texte, pseudo.len())
}
--- tests
egal(bienvenue(String::from("Steve")), String::from("Bienvenue Steve ! (5 lettres)"), "bienvenue(Steve)");
egal(annonce("Alex"), String::from("Bienvenue Alex !"), "annonce accepte un littéral &str");
--- solution
fn annonce(nom: &str) -> String {
    format!("Bienvenue {nom} !")
}

fn bienvenue(pseudo: String) -> String {
    let texte = annonce(&pseudo);
    format!("{} ({} lettres)", texte, pseudo.len())
}
--- indice
Lis l'erreur du compilateur : elle indique la ligne où `pseudo` est déplacé, puis celle où il est réutilisé.
--- indice
`fn annonce(nom: &str)` et l'appel `annonce(&pseudo)`.
===

=== exercice rust-03-e2 | Construire une String
Écris `fn tag(pseudo: &str, niveau: u32, admin: bool) -> String` qui construit, à partir d'une `String` vide et avec `push_str` / `push` :
- `"[ADMIN] "` au début si `admin` est vrai ;
- puis le pseudo en majuscules ;
- puis `" #"` suivi du niveau.

`tag("steve", 7, true)` → `"[ADMIN] STEVE #7"`.
--- depart
fn tag(pseudo: &str, niveau: u32, admin: bool) -> String {
    let s = String::new();
    s
}
--- tests
egal(tag("steve", 7, true), String::from("[ADMIN] STEVE #7"), "admin");
egal(tag("Alex", 30, false), String::from("ALEX #30"), "non admin");
egal(tag("", 0, false), String::from(" #0"), "pseudo vide");
--- solution
fn tag(pseudo: &str, niveau: u32, admin: bool) -> String {
    let mut s = String::new();
    if admin {
        s.push_str("[ADMIN] ");
    }
    s.push_str(&pseudo.to_uppercase());
    s.push_str(" #");
    s.push_str(&niveau.to_string());
    s
}
--- indice
Pour modifier `s`, il faut `let mut s = String::new();`.
--- indice
`push_str` attend un `&str` : `s.push_str(&pseudo.to_uppercase());` (le `&` emprunte la String renvoyée par `to_uppercase`).
===

=== exercice rust-03-e3 | Prendre et rendre
Écris `fn ajouter_mod(mut liste: Vec<String>, nouveau: &str) -> Vec<String>` qui **prend possession** de la liste, y ajoute `nouveau` (converti en `String`) s'il n'y est pas déjà, puis la **rend**.

Écris aussi `fn total_lettres(liste: &Vec<String>) -> usize` qui **emprunte** la liste et renvoie la somme des longueurs des noms.
--- depart
fn ajouter_mod(liste: Vec<String>, nouveau: &str) -> Vec<String> {
    liste
}
--- tests
let mods = vec![String::from("sodium")];
let mods = ajouter_mod(mods, "iris");
let mods = ajouter_mod(mods, "sodium");
egal(mods.clone(), vec![String::from("sodium"), String::from("iris")], "iris ajouté, sodium pas en double");
egal(total_lettres(&mods), 10, "6 + 4 lettres");
egal(mods.len(), 2, "mods est toujours utilisable après l'emprunt");
--- solution
fn ajouter_mod(mut liste: Vec<String>, nouveau: &str) -> Vec<String> {
    if !liste.iter().any(|m| m == nouveau) {
        liste.push(nouveau.to_string());
    }
    liste
}

fn total_lettres(liste: &Vec<String>) -> usize {
    let mut total = 0;
    for m in liste {
        total += m.len();
    }
    total
}
--- indice
`mut liste` dans les paramètres rend la liste modifiable dans la fonction ; la dernière ligne `liste` la rend à l'appelant.
--- indice
Test de présence : `liste.iter().any(|m| m == nouveau)` (une `String` se compare directement à un `&str`).
===

=== quiz
? Après `let b = a;` avec `a: String`, peut-on encore utiliser `a` ?
+ Non, la possession a été déplacée vers b
- Oui, a et b partagent le texte
- Oui, a est une copie
> C'est un move.

? Après `let y = x;` avec `x: i32`, peut-on encore utiliser `x` ?
+ Oui, i32 est Copy
- Non
> Les types simples de taille fixe sont copiés.

? Quand une String est-elle libérée ?
+ Quand son propriétaire sort de sa portée
- Quand le ramasse-miettes passe
- Il faut appeler free()
> Pas de ramasse-miettes en Rust : la libération est déterminée à la compilation.

? Quel type de paramètre pour une fonction qui ne fait que lire un texte ?
= &str
> Il accepte les littéraux et les emprunts de String.

? Que fait `s.clone()` sur une String ?
+ Crée une copie complète, avec sa propre mémoire
- Crée un emprunt
- Déplace s
> Utile, mais coûteux : préfère emprunter quand c'est possible.

? Pourquoi `&"été"[0..1]` provoque-t-il un panic ?
+ Les indices comptent des octets et é occupe 2 octets
- Les tranches sont interdites sur les accents
> Pour les caractères : `.chars()`.
===

=== cartes
Q: Les 3 règles de la possession ?
R: Un seul propriétaire ; libération à la fin de sa portée ; la possession se déplace, ne se partage pas.
Q: Résoudre « value used after move » ?
R: Emprunter (`&x`), cloner (`x.clone()`) ou faire rendre la valeur par la fonction.
Q: Types Copy ?
R: Entiers, flottants, bool, char, et tuples/tableaux qui n'en contiennent que.
Q: String vs &str ?
R: String possède et peut grandir ; &str est une vue empruntée. Paramètres : &str ; retours construits : String.
Q: Construire une String ?
R: `let mut s = String::new(); s.push_str("…"); s.push('c');` ou `format!(…)`.
Q: Parcourir les caractères d'un texte ?
R: `for c in s.chars()` (les indices de tranche sont en octets).
===
