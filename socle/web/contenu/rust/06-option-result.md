---
id: rust-06
langage: rust
ordre: 6
titre: Option, Result et la gestion d'erreurs
resume: Pas de null ni d'exceptions en Rust : Option pour l'absence, Result pour l'échec, l'opérateur ? et des erreurs typées.
duree: 50
objectifs: représenter une valeur absente avec Option; traiter Some et None avec match, if let et unwrap_or; renvoyer une erreur avec Result; convertir du texte avec parse; propager une erreur avec l'opérateur ?; définir sa propre enum d'erreur; savoir quand unwrap est acceptable
---
## Pas de null

En Java, une variable objet peut valoir `null`, et oublier de le vérifier donne une `NullPointerException`. Son inventeur l'a appelé son « erreur à un milliard de dollars ». Rust n'a **pas** de null. Une valeur qui peut manquer a un type différent : `Option<T>`.

```rust
enum Option<T> {
    Some(T),   // il y a une valeur
    None,      // il n'y en a pas
}
```

C'est une simple enum de la bibliothèque standard. Comme `Option<u32>` n'est **pas** un `u32`, le compilateur t'**oblige** à traiter le cas `None` avant d'utiliser la valeur.

```rust essai
fn trouver(joueurs: &[&str], pseudo: &str) -> Option<usize> {
    for (i, j) in joueurs.iter().enumerate() {
        if *j == pseudo {
            return Some(i);
        }
    }
    None
}

fn main() {
    let liste = ["Steve", "Alex", "Notch"];

    match trouver(&liste, "Alex") {
        Some(i) => println!("Alex est à la place {i}"),
        None => println!("Alex n'est pas connecté"),
    }

    if let Some(i) = trouver(&liste, "Notch") {
        println!("Notch : {i}");
    }

    let place = trouver(&liste, "Herobrine").unwrap_or(999);
    println!("{place}");

    println!("{:?}", liste.iter().position(|j| *j == "Steve"));   // la version toute faite
}
```

Beaucoup de méthodes renvoient une `Option` : `v.get(i)`, `v.first()`, `v.iter().max()`, `s.find(...)`, `map.get(&cle)`, `s.chars().next()`.

Outils pratiques sur une `Option` :

| Méthode | Effet |
|---|---|
| `unwrap_or(defaut)` | la valeur, ou `defaut` |
| `unwrap_or_default()` | la valeur, ou 0, "", etc. |
| `map(f)` | transforme la valeur si elle existe |
| `is_some()`, `is_none()` | tester |
| `ok_or(erreur)` | transforme en `Result` |
| `unwrap()` | la valeur, ou **panic** si `None` |

## Result : réussir ou échouer

Une opération qui peut **échouer** renvoie un `Result` :

```rust
enum Result<T, E> {
    Ok(T),    // succès, avec la valeur
    Err(E),   // échec, avec l'erreur
}
```

```rust essai
fn main() {
    let essais = ["25565", "-1", "abc", "70000"];
    for e in essais {
        match e.parse::<u16>() {
            Ok(port) => println!("{e} → port {port}"),
            Err(erreur) => println!("{e} → invalide ({erreur})"),
        }
    }
}
```

`parse::<u16>()` renvoie un `Result<u16, ParseIntError>` : `-1` et `70000` ne tiennent pas dans un `u16` (0 à 65 535), `abc` n'est pas un nombre. Il n'y a pas d'exceptions en Rust : l'erreur est une **valeur** de retour, visible dans la signature, impossible à ignorer par mégarde (le compilateur avertit si on ne fait rien d'un `Result`).

## L'opérateur ?

Écrire un `match` à chaque étape serait pénible. `?` fait ceci : si c'est `Ok(v)`, il donne `v` ; si c'est `Err(e)`, il **renvoie immédiatement** `Err(e)` depuis la fonction en cours.

```rust essai
fn lire_coordonnees(texte: &str) -> Result<(i32, i32, i32), std::num::ParseIntError> {
    let morceaux: Vec<&str> = texte.split(',').collect();
    let x = morceaux[0].trim().parse::<i32>()?;
    let y = morceaux[1].trim().parse::<i32>()?;
    let z = morceaux[2].trim().parse::<i32>()?;
    Ok((x, y, z))
}

fn main() {
    println!("{:?}", lire_coordonnees("10, 64, -5"));
    println!("{:?}", lire_coordonnees("10, haut, -5"));
}
```

`?` ne s'utilise que dans une fonction qui renvoie elle-même un `Result` (ou une `Option`). Attention : `morceaux[1]` ferait un **panic** si le texte contenait moins de trois morceaux. L'exercice 3 corrige ça proprement.

## Ses propres erreurs

Pour un programme sérieux, on décrit les erreurs possibles avec une enum :

```rust essai
#[derive(Debug, PartialEq)]
enum ErreurCommande {
    Vide,
    Inconnue(String),
    ArgumentManquant(&'static str),
    NombreInvalide(String),
}

fn quantite(arg: Option<&str>) -> Result<u32, ErreurCommande> {
    let texte = arg.ok_or(ErreurCommande::ArgumentManquant("quantité"))?;
    texte.parse::<u32>().map_err(|_| ErreurCommande::NombreInvalide(texte.to_string()))
}

fn main() {
    println!("{:?}", quantite(Some("64")));
    println!("{:?}", quantite(Some("beaucoup")));
    println!("{:?}", quantite(None));
}
```

- `ok_or(e)` transforme une `Option` en `Result` (None devient `Err(e)`).
- `map_err(f)` convertit le type d'erreur, pour pouvoir utiliser `?` avec la nôtre.

Dans les vrais projets, les crates `thiserror` (pour une bibliothèque) et `anyhow` (pour une application) simplifient beaucoup ce travail.

## unwrap : quand est-ce acceptable ?

`unwrap()` et `expect("message")` donnent la valeur ou provoquent un **panic** (arrêt du programme avec un message). Acceptables :

- dans les tests et les petits essais ;
- quand l'échec est **impossible** par construction (et alors `expect("explication")` documente pourquoi).

Dans le code d'une application, une entrée de l'utilisateur, un fichier ou le réseau peuvent **toujours** échouer : traite le `Result`.

=== exercice rust-06-e1 | Meilleur joueur
Écris `fn meilleur(scores: &[(String, u32)]) -> Option<&str>` qui renvoie le pseudo qui a le plus haut score (le premier en cas d'égalité), ou `None` si la liste est vide.

Puis `fn score_de(scores: &[(String, u32)], pseudo: &str) -> u32` qui renvoie le score du joueur, ou 0 s'il est absent (utilise une méthode qui renvoie une `Option`, puis `unwrap_or` ou `map`).
--- depart
fn meilleur(scores: &[(String, u32)]) -> &str {
    &scores[0].0
}
--- tests
let s = vec![(String::from("Steve"), 120), (String::from("Alex"), 300), (String::from("Notch"), 300)];
egal(meilleur(&s), Some("Alex"), "Alex a le meilleur score (premier ex æquo)");
egal(meilleur(&[]), None, "liste vide → None");
egal(score_de(&s, "Steve"), 120, "score de Steve");
egal(score_de(&s, "Herobrine"), 0, "absent → 0");
--- solution
fn meilleur(scores: &[(String, u32)]) -> Option<&str> {
    let mut best: Option<&(String, u32)> = None;
    for entree in scores {
        match best {
            Some(b) if b.1 >= entree.1 => {}
            _ => best = Some(entree),
        }
    }
    best.map(|(pseudo, _)| pseudo.as_str())
}

fn score_de(scores: &[(String, u32)], pseudo: &str) -> u32 {
    scores
        .iter()
        .find(|(p, _)| p == pseudo)
        .map(|(_, s)| *s)
        .unwrap_or(0)
}
--- indice
Garde le meilleur vu dans une variable `Option`, qui part de `None` ; à la fin, transforme-la avec `.map(...)`.
--- indice
`scores.iter().find(|(p, _)| p == pseudo)` renvoie une `Option<&(String, u32)>`.
===

=== exercice rust-06-e2 | Lire un port
Écris `fn lire_port(texte: &str) -> Result<u16, String>` :
- les espaces autour sont ignorés ;
- si le texte n'est pas un nombre valide pour un `u16`, renvoie `Err` avec le message `"port invalide : <texte>"` (le texte sans les espaces autour) ;
- le port `0` est refusé : `Err("port 0 interdit")` ;
- sinon `Ok(port)`.
--- depart
fn lire_port(texte: &str) -> Result<u16, String> {
    Ok(texte.parse().unwrap())
}
--- tests
egal(lire_port("25565"), Ok(25565), "25565");
egal(lire_port("  8080 "), Ok(8080), "espaces autour");
egal(lire_port("abc"), Err(String::from("port invalide : abc")), "pas un nombre");
egal(lire_port("70000"), Err(String::from("port invalide : 70000")), "trop grand pour un u16");
egal(lire_port("0"), Err(String::from("port 0 interdit")), "port 0");
--- solution
fn lire_port(texte: &str) -> Result<u16, String> {
    let t = texte.trim();
    let port: u16 = t.parse().map_err(|_| format!("port invalide : {t}"))?;
    if port == 0 {
        return Err(String::from("port 0 interdit"));
    }
    Ok(port)
}
--- indice
`unwrap()` fait un panic sur une entrée invalide : il faut transformer l'erreur avec `map_err` puis la propager avec `?`.
--- indice
`let port: u16 = t.parse().map_err(|_| format!("port invalide : {t}"))?;`
===

=== exercice rust-06-e3 | Analyser une commande
Avec les types fournis, écris `fn analyser(ligne: &str) -> Result<Commande, ErreurCommande>` qui comprend deux commandes :
- `give <joueur> <objet> <quantité>` → `Commande::Give { joueur, objet, quantite }` ;
- `tp <joueur> <x> <y> <z>` → `Commande::Tp { joueur, x, y, z }` (des `i32`).

Erreurs : ligne vide (ou que des espaces) → `Vide` ; premier mot inconnu → `Inconnue(mot)` ; argument manquant → `ArgumentManquant` ; nombre illisible → `NombreInvalide(texte)`. Utilise `?`.

Astuce : `let mut mots = ligne.split_whitespace();` puis `mots.next()` renvoie une `Option<&str>` pour chaque mot.
--- depart
#[derive(Debug, PartialEq)]
enum Commande {
    Give { joueur: String, objet: String, quantite: u32 },
    Tp { joueur: String, x: i32, y: i32, z: i32 },
}

#[derive(Debug, PartialEq)]
enum ErreurCommande {
    Vide,
    Inconnue(String),
    ArgumentManquant,
    NombreInvalide(String),
}

fn analyser(ligne: &str) -> Result<Commande, ErreurCommande> {
    Err(ErreurCommande::Vide)
}
--- tests
egal(analyser("give Steve diamant 64"), Ok(Commande::Give { joueur: String::from("Steve"), objet: String::from("diamant"), quantite: 64 }), "give");
egal(analyser("  tp Alex 10 64 -5 "), Ok(Commande::Tp { joueur: String::from("Alex"), x: 10, y: 64, z: -5 }), "tp");
egal(analyser("   "), Err(ErreurCommande::Vide), "ligne vide");
egal(analyser("fly Steve"), Err(ErreurCommande::Inconnue(String::from("fly"))), "commande inconnue");
egal(analyser("give Steve diamant"), Err(ErreurCommande::ArgumentManquant), "quantité manquante");
egal(analyser("tp Alex 10 64"), Err(ErreurCommande::ArgumentManquant), "z manquant");
egal(analyser("give Steve pain beaucoup"), Err(ErreurCommande::NombreInvalide(String::from("beaucoup"))), "quantité illisible");
egal(analyser("tp Alex 10 haut 3"), Err(ErreurCommande::NombreInvalide(String::from("haut"))), "coordonnée illisible");
--- solution
#[derive(Debug, PartialEq)]
enum Commande {
    Give { joueur: String, objet: String, quantite: u32 },
    Tp { joueur: String, x: i32, y: i32, z: i32 },
}

#[derive(Debug, PartialEq)]
enum ErreurCommande {
    Vide,
    Inconnue(String),
    ArgumentManquant,
    NombreInvalide(String),
}

fn argument<'a>(mots: &mut impl Iterator<Item = &'a str>) -> Result<&'a str, ErreurCommande> {
    mots.next().ok_or(ErreurCommande::ArgumentManquant)
}

fn nombre<T: std::str::FromStr>(texte: &str) -> Result<T, ErreurCommande> {
    texte.parse::<T>().map_err(|_| ErreurCommande::NombreInvalide(texte.to_string()))
}

fn analyser(ligne: &str) -> Result<Commande, ErreurCommande> {
    let mut mots = ligne.split_whitespace();
    let nom = mots.next().ok_or(ErreurCommande::Vide)?;
    match nom {
        "give" => {
            let joueur = argument(&mut mots)?.to_string();
            let objet = argument(&mut mots)?.to_string();
            let quantite = nombre(argument(&mut mots)?)?;
            Ok(Commande::Give { joueur, objet, quantite })
        }
        "tp" => {
            let joueur = argument(&mut mots)?.to_string();
            let x = nombre(argument(&mut mots)?)?;
            let y = nombre(argument(&mut mots)?)?;
            let z = nombre(argument(&mut mots)?)?;
            Ok(Commande::Tp { joueur, x, y, z })
        }
        autre => Err(ErreurCommande::Inconnue(autre.to_string())),
    }
}
--- indice
Premier mot : `let nom = mots.next().ok_or(ErreurCommande::Vide)?;` puis un `match nom { "give" => …, "tp" => …, autre => Err(…) }`.
--- indice
Chaque argument : `mots.next().ok_or(ErreurCommande::ArgumentManquant)?`.
--- indice
Chaque nombre : `texte.parse::<u32>().map_err(|_| ErreurCommande::NombreInvalide(texte.to_string()))?`. Deux petites fonctions auxiliaires évitent de répéter ces lignes.
===

=== quiz
? Que vaut `vec![1, 2, 3].get(10)` ?
= None
> get renvoie une Option ; `v[10]` ferait un panic.

? Peut-on additionner directement un `Option<u32>` et un `u32` ?
+ Non, il faut d'abord traiter le cas None
- Oui
> C'est tout l'intérêt : impossible d'oublier l'absence.

? Que fait `?` sur un `Err(e)` ?
+ Renvoie immédiatement `Err(e)` depuis la fonction
- Fait un panic
- Ignore l'erreur
> Sur Ok(v), il donne v.

? Que renvoie `"70000".parse::<u16>()` ?
+ Un `Err`, car 70000 dépasse la capacité d'un u16
- `Ok(70000)`
- `Ok(4464)`
> Un u16 va de 0 à 65 535.

? Quand `unwrap()` est-il acceptable ?
+ Dans les tests, les essais, ou quand l'échec est impossible par construction
- Toujours, c'est plus court
- Jamais
> Sinon, traite le Result.

? Quelle méthode transforme une `Option` en `Result` ?
= ok_or
> `opt.ok_or(erreur)` : None devient Err(erreur).
===

=== cartes
Q: Option<T> ?
R: `Some(valeur)` ou `None` : remplace null, le compilateur oblige à traiter None.
Q: Result<T, E> ?
R: `Ok(valeur)` ou `Err(erreur)` : remplace les exceptions.
Q: Opérateur ? ?
R: Donne la valeur d'un Ok/Some, ou renvoie aussitôt l'Err/None depuis la fonction.
Q: Valeur par défaut d'une Option ?
R: `opt.unwrap_or(defaut)` (ou `unwrap_or_default()`).
Q: Convertir une erreur pour utiliser ? ?
R: `.map_err(|e| MonErreur::…)?` ; `Option` → `Result` avec `.ok_or(e)?`.
Q: Texte en nombre ?
R: `"42".parse::<i32>()` renvoie un Result.
===
