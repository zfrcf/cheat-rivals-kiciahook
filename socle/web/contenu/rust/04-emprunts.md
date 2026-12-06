---
id: rust-04
langage: rust
ordre: 4
titre: Emprunts, références et tranches
resume: Prêter une valeur sans la donner : & et &mut, la règle « plusieurs lecteurs ou un seul rédacteur », Vec, tranches et durées de vie.
duree: 45
objectifs: passer une référence partagée avec &; modifier à travers une référence mutable &mut; appliquer la règle d'emprunt; manipuler un Vec et le parcourir avec iter et iter_mut; utiliser des tranches &[T] et &str; lire une annotation de durée de vie simple
---
## Emprunter au lieu de prendre

Une **référence** (`&valeur`) permet d'utiliser une valeur **sans en prendre possession**. On dit qu'on l'**emprunte**.

```rust essai
fn longueur(texte: &String) -> usize {
    texte.len()
}                                  // rien n'est libéré : texte n'était qu'un emprunt

fn main() {
    let pseudo = String::from("Herobrine");
    let n = longueur(&pseudo);     // on prête pseudo
    println!("{pseudo} fait {n} lettres");   // pseudo est toujours là
}
```

Pour **modifier** à travers un emprunt, il faut une référence **mutable**, `&mut`, sur une variable elle-même `mut` :

```rust essai
fn subir_degats(pv: &mut u32, degats: u32) {
    *pv = pv.saturating_sub(degats);    // * : la valeur pointée ; saturating_sub s'arrête à 0
}

fn main() {
    let mut pv = 20;
    subir_degats(&mut pv, 7);
    subir_degats(&mut pv, 50);
    println!("{pv}");
}
```

`*pv` désigne « la valeur vers laquelle pointe `pv` ». Pour appeler une méthode (`pv.saturating_sub(...)`), Rust ajoute le `*` tout seul.

## La règle d'or des emprunts

À un instant donné, pour une même valeur, tu peux avoir :

- **autant de références partagées `&` que tu veux** (plusieurs lecteurs),
- **ou une seule référence mutable `&mut`** (un seul rédacteur),
- **jamais les deux en même temps.**

```rust essai
fn main() {
    let mut inventaire = vec![String::from("pioche")];
    let premier = &inventaire[0];          // emprunt partagé
    // inventaire.push(String::from("pelle"));   // erreur : emprunt mutable pendant qu'un emprunt partagé est utilisé
    println!("{premier}");                 // dernier usage de `premier`
    inventaire.push(String::from("pelle"));   // OK maintenant
    println!("{:?}", inventaire);
}
```

Pourquoi ? `push` peut **déplacer** tout le contenu du `Vec` ailleurs en mémoire pour l'agrandir ; `premier` pointerait alors vers une zone libérée. En C++, ce bug compile et plante au hasard. En Rust, il ne compile pas.

Un emprunt dure jusqu'à sa **dernière utilisation**, pas jusqu'à la fin du bloc : réorganiser l'ordre des lignes suffit souvent à satisfaire le compilateur.

## Les vecteurs : Vec&lt;T&gt;

```rust essai
fn main() {
    let mut scores: Vec<u32> = Vec::new();
    scores.push(12);
    scores.push(45);
    let mut autres = vec![7, 30, 3];
    scores.append(&mut autres);

    println!("{:?} longueur {}", scores, scores.len());
    println!("{}", scores[1]);               // panic si l'indice n'existe pas
    println!("{:?}", scores.get(10));        // None : version sûre
    println!("{}", scores.contains(&45));

    for s in &scores {                        // emprunt partagé : lire
        print!("{s} ");
    }
    println!();
    for s in &mut scores {                    // emprunt mutable : modifier
        *s *= 2;
    }
    scores.sort();
    println!("{:?}", scores);
}
```

| Boucle | Type de `x` | Effet sur le Vec |
|---|---|---|
| `for x in &v` (ou `v.iter()`) | `&T` | lu |
| `for x in &mut v` (ou `v.iter_mut()`) | `&mut T` | modifiable |
| `for x in v` (ou `v.into_iter()`) | `T` | **consommé** (déplacé), inutilisable ensuite |

## Les tranches

Une **tranche** (*slice*) est un emprunt d'une partie contiguë d'une collection : `&[T]` pour un tableau ou un `Vec`, `&str` pour du texte.

```rust essai
fn somme(nombres: &[i32]) -> i32 {
    let mut s = 0;
    for n in nombres {
        s += n;
    }
    s
}

fn main() {
    let v = vec![1, 2, 3, 4, 5];
    let t = [10, 20, 30];
    println!("{}", somme(&v));        // un &Vec se convertit en &[i32]
    println!("{}", somme(&v[1..3]));  // seulement 2 et 3
    println!("{}", somme(&t));        // marche aussi avec un tableau
}
```

Bonne pratique : en paramètre, préfère `&[T]` à `&Vec<T>`, et `&str` à `&String`. La fonction accepte alors plus de choses (tableaux, tranches, littéraux) sans rien perdre.

## Durées de vie : une première rencontre

Quand une fonction **renvoie** une référence, Rust doit savoir de quel paramètre elle provient, pour vérifier qu'elle ne survivra pas à la valeur empruntée :

```rust essai
fn plus_long<'a>(a: &'a str, b: &'a str) -> &'a str {
    if a.len() >= b.len() { a } else { b }
}

fn main() {
    let s1 = String::from("Lithium");
    let resultat;
    {
        let s2 = String::from("Iris");
        resultat = plus_long(&s1, &s2);
        println!("{resultat}");
    }
    // println!("{resultat}");   // erreur : s2 ne vit pas assez longtemps
}
```

`'a` (lire « durée de vie a ») dit : « le résultat vit au plus aussi longtemps que **le plus court** des deux paramètres ». Ce n'est pas du code qui s'exécute, c'est une information pour le vérificateur. Dans la plupart des fonctions, Rust la **déduit** tout seul ; on ne l'écrit que lorsqu'il y a ambiguïté, comme ici (deux références en entrée, une en sortie).

`&'static str` (vu au chapitre 2) est une référence qui vit pendant **tout** le programme : les littéraux de texte sont stockés dans l'exécutable.

=== exercice rust-04-e1 | Modifier en place
Écris `fn soigner_tous(pv: &mut Vec<u32>, soin: u32)` qui ajoute `soin` à chaque valeur, **sans dépasser 20**. La fonction ne renvoie rien : elle modifie le vecteur emprunté.
--- depart
fn soigner_tous(pv: Vec<u32>, soin: u32) {
    for p in pv {
        p + soin;
    }
}
--- tests
let mut equipe = vec![5, 18, 20, 0];
soigner_tous(&mut equipe, 4);
egal(equipe.clone(), vec![9, 20, 20, 4], "soin de 4, plafonné à 20");
soigner_tous(&mut equipe, 0);
egal(equipe, vec![9, 20, 20, 4], "soin de 0 : rien ne change");
--- solution
fn soigner_tous(pv: &mut Vec<u32>, soin: u32) {
    for p in pv.iter_mut() {
        *p = (*p + soin).min(20);
    }
}
--- indice
Le paramètre doit être un emprunt mutable : `pv: &mut Vec<u32>`.
--- indice
`for p in pv.iter_mut()` donne des `&mut u32` ; modifie la valeur avec `*p = …;`. `.min(20)` plafonne.
===

=== exercice rust-04-e2 | Tranches de scores
Écris :
- `fn moyenne(scores: &[f64]) -> f64` qui renvoie la moyenne, ou `0.0` pour une tranche vide ;
- `fn meilleurs(scores: &[f64], n: usize) -> Vec<f64>` qui renvoie les `n` meilleurs scores, du plus grand au plus petit (ou tous s'il y en a moins de `n`). La tranche reçue ne doit pas être modifiée (elle ne peut pas l'être : copie-la avec `to_vec()`).

Pour trier des `f64` par ordre décroissant : `v.sort_by(|a, b| b.total_cmp(a));`.
--- depart
fn moyenne(scores: &Vec<f64>) -> f64 {
    0.0
}
--- tests
let s = [12.0, 45.5, 7.0, 30.0];
egal(moyenne(&s), 23.625, "moyenne d'un tableau");
egal(moyenne(&s[1..3]), 26.25, "moyenne d'une tranche");
egal(moyenne(&[]), 0.0, "tranche vide");
egal(meilleurs(&s, 2), vec![45.5, 30.0], "2 meilleurs");
egal(meilleurs(&s, 10), vec![45.5, 30.0, 12.0, 7.0], "plus que disponible");
egal(s, [12.0, 45.5, 7.0, 30.0], "le tableau d'origine n'a pas changé");
--- solution
fn moyenne(scores: &[f64]) -> f64 {
    if scores.is_empty() {
        return 0.0;
    }
    let mut total = 0.0;
    for s in scores {
        total += s;
    }
    total / scores.len() as f64
}

fn meilleurs(scores: &[f64], n: usize) -> Vec<f64> {
    let mut copie = scores.to_vec();
    copie.sort_by(|a, b| b.total_cmp(a));
    copie.truncate(n);
    copie
}
--- indice
Avec `&[f64]` en paramètre, la fonction accepte un tableau, un `Vec` et une tranche.
--- indice
`len()` renvoie un `usize` : convertis-le avec `as f64` pour diviser. Pour garder les `n` premiers : `copie.truncate(n);`.
===

=== exercice rust-04-e3 | Le premier mot
Écris `fn premier_mot(phrase: &str) -> &str` qui renvoie le premier mot de `phrase` (jusqu'au premier espace), **sans créer de nouvelle String** : c'est une tranche de `phrase`. Les espaces au début sont ignorés. Une phrase vide ou faite d'espaces donne `""`.

Écris aussi `fn plus_long<'a>(a: &'a str, b: &'a str) -> &'a str` qui renvoie le plus long des deux textes (le premier en cas d'égalité).
--- depart
fn premier_mot(phrase: &str) -> String {
    phrase.to_string()
}
--- tests
egal(premier_mot("/give Steve diamond"), "/give", "premier mot");
egal(premier_mot("   bonjour le monde"), "bonjour", "espaces au début");
egal(premier_mot("seul"), "seul", "un seul mot");
egal(premier_mot("   "), "", "que des espaces");
egal(plus_long("Iris", "Lithium"), "Lithium", "plus_long");
egal(plus_long("abc", "xyz"), "abc", "égalité : le premier");
--- solution
fn premier_mot(phrase: &str) -> &str {
    let t = phrase.trim_start();
    match t.find(' ') {
        Some(i) => &t[..i],
        None => t,
    }
}

fn plus_long<'a>(a: &'a str, b: &'a str) -> &'a str {
    if a.len() >= b.len() { a } else { b }
}
--- indice
`trim_start()` renvoie une tranche sans les espaces du début ; `find(' ')` renvoie `Some(indice)` ou `None`.
--- indice
`&t[..i]` est la tranche du début jusqu'à l'indice `i` exclu. (Autre solution : `t.split_whitespace().next().unwrap_or("")`.)
===

=== quiz
? Combien de références mutables `&mut` vers une même valeur peuvent exister en même temps ?
= 1
> Et aucune référence partagée ne doit être utilisée pendant ce temps.

? Pourquoi ne peut-on pas faire `v.push(x)` pendant qu'un emprunt `&v[0]` est encore utilisé ?
+ push peut déplacer le contenu du Vec en mémoire et invalider l'emprunt
- push est interdit sur un Vec emprunté pour toujours
- C'est une limite de performance
> Rust empêche à la compilation ce bug classique.

? Quel paramètre accepte un Vec, un tableau et une tranche d'entiers ?
+ `&[i32]`
- `&Vec<i32>`
- `Vec<i32>`
> Les tranches sont plus générales.

? Après `for x in v { … }`, peut-on encore utiliser `v` ?
+ Non, la boucle l'a consommé
- Oui
> Pour seulement lire : `for x in &v`.

? Que signifie `'a` dans `fn f<'a>(x: &'a str) -> &'a str` ?
+ Le résultat ne vit pas plus longtemps que x
- Une variable nommée a
- Un caractère
> Une annotation de durée de vie, vérifiée à la compilation.

? Comment modifier la valeur pointée par `p: &mut u32` ?
+ `*p = 5;`
- `p = 5;`
- `&p = 5;`
> * déréférence.
===

=== cartes
Q: Règle d'emprunt ?
R: Plusieurs `&` OU un seul `&mut` à la fois, jamais les deux.
Q: Modifier via une référence mutable ?
R: `fn f(x: &mut u32) { *x += 1; }` puis `f(&mut n);`
Q: Parcourir un Vec : lire / modifier / consommer ?
R: `for x in &v` / `for x in &mut v` / `for x in v`
Q: Paramètre idéal pour une liste d'entiers ?
R: `&[i32]` (accepte Vec, tableau, tranche).
Q: Tranche du début à l'indice i exclu ?
R: `&s[..i]` (texte ou collection).
Q: Durée de vie 'a ?
R: Indique au compilateur combien de temps une référence renvoyée reste valide.
===
