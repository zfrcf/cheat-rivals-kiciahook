---
id: rust-05
langage: rust
ordre: 5
titre: Structs, enums et match
resume: Créer ses propres types : structs avec méthodes (impl), derive, enums porteurs de données et filtrage exhaustif avec match.
duree: 50
objectifs: définir une struct et l'instancier; écrire des méthodes et fonctions associées dans un bloc impl; choisir entre &self, &mut self et self; dériver Debug, Clone et PartialEq; définir une enum dont les variantes portent des données; traiter chaque variante avec match
---
## Les structs

Une **struct** regroupe des champs nommés : c'est l'équivalent d'une classe sans héritage.

```rust essai
#[derive(Debug, Clone, PartialEq)]
struct Joueur {
    pseudo: String,
    pv: u32,
    niveau: u32,
}

fn main() {
    let mut steve = Joueur {
        pseudo: String::from("Steve"),
        pv: 20,
        niveau: 1,
    };
    steve.niveau += 1;                      // possible car `steve` est mut
    println!("{} niveau {}", steve.pseudo, steve.niveau);
    println!("{:?}", steve);                // grâce à derive(Debug)
    println!("{:#?}", steve);               // version indentée

    let alex = Joueur { pseudo: String::from("Alex"), ..steve.clone() };  // reste copié de steve
    println!("{}", alex == steve);
}
```

`#[derive(...)]` demande au compilateur de **générer** des comportements :

| Derive | Donne |
|---|---|
| `Debug` | l'affichage `{:?}` |
| `Clone` | la méthode `.clone()` |
| `Copy` | copie implicite (seulement si tous les champs sont Copy) |
| `PartialEq` | les comparaisons `==` et `!=` |
| `Default` | `Joueur::default()` avec des valeurs par défaut |
| `Hash`, `Eq` | utilisable comme clé de `HashMap` |

Les champs sont **privés** en dehors du module où la struct est définie (sauf `pub`). Dans un seul fichier, tout est visible.

## Les méthodes : impl

```rust essai
#[derive(Debug)]
struct Joueur {
    pseudo: String,
    pv: u32,
}

impl Joueur {
    const PV_MAX: u32 = 20;

    // Fonction associée (pas de self) : un « constructeur »
    fn new(pseudo: &str) -> Self {
        Self { pseudo: pseudo.to_string(), pv: Self::PV_MAX }
    }

    // &self : lit l'objet
    fn est_vivant(&self) -> bool {
        self.pv > 0
    }

    // &mut self : modifie l'objet
    fn subir_degats(&mut self, d: u32) {
        self.pv = self.pv.saturating_sub(d);
    }

    // self : consomme l'objet (il n'existe plus après)
    fn into_pseudo(self) -> String {
        self.pseudo
    }
}

fn main() {
    let mut j = Joueur::new("Steve");
    j.subir_degats(7);
    println!("{:?} vivant : {}", j, j.est_vivant());
    let nom = j.into_pseudo();
    println!("{nom}");
    // println!("{:?}", j);   // erreur : j a été consommé
}
```

- `Joueur::new(...)` : fonction **associée**, appelée sur le type (comme `String::from`). `new` n'est qu'une convention, pas un mot-clé.
- `Self` désigne le type en cours (`Joueur`).
- Le premier paramètre dit ce que la méthode fait de l'objet : `&self` (lire), `&mut self` (modifier), `self` (consommer). Les règles d'emprunt du chapitre précédent s'appliquent.

## Les enums : un type « l'un ou l'autre »

Une **enum** liste les **variantes** possibles d'une valeur. En Rust, chaque variante peut **porter des données** différentes :

```rust essai
#[derive(Debug)]
enum Bloc {
    Air,
    Pierre,
    Minerai { nom: String, valeur: u32 },
    Coffre(Vec<String>),
}

fn decrire(b: &Bloc) -> String {
    match b {
        Bloc::Air => String::from("rien"),
        Bloc::Pierre => String::from("de la pierre"),
        Bloc::Minerai { nom, valeur } => format!("du {nom} ({valeur} pièces)"),
        Bloc::Coffre(objets) if objets.is_empty() => String::from("un coffre vide"),
        Bloc::Coffre(objets) => format!("un coffre avec {} objets", objets.len()),
    }
}

fn main() {
    let blocs = vec![
        Bloc::Pierre,
        Bloc::Minerai { nom: String::from("diamant"), valeur: 50 },
        Bloc::Coffre(vec![String::from("pain")]),
        Bloc::Air,
    ];
    for b in &blocs {
        println!("{:?} → {}", b, decrire(b));
    }
}
```

Le `match` **déstructure** chaque variante et récupère ses données. Il doit traiter **toutes** les variantes : si tu ajoutes plus tard `Bloc::Lave`, le compilateur te montre **chaque** `match` à compléter. C'est l'un des grands atouts de Rust pour faire évoluer un programme sans rien oublier.

`if let` sert quand une seule variante t'intéresse :

```rust
if let Bloc::Minerai { nom, .. } = &bloc {
    println!("Tu as trouvé du {nom} !");
}
```

(`..` ignore les champs restants.)

## Une enum avec des méthodes

Les enums ont aussi des blocs `impl` :

```rust essai
#[derive(Debug, Clone, Copy, PartialEq)]
enum Direction { Nord, Est, Sud, Ouest }

impl Direction {
    fn tourner_droite(self) -> Direction {
        match self {
            Direction::Nord => Direction::Est,
            Direction::Est => Direction::Sud,
            Direction::Sud => Direction::Ouest,
            Direction::Ouest => Direction::Nord,
        }
    }

    fn vecteur(self) -> (i32, i32) {
        match self {
            Direction::Nord => (0, -1),
            Direction::Sud => (0, 1),
            Direction::Est => (1, 0),
            Direction::Ouest => (-1, 0),
        }
    }
}

fn main() {
    let d = Direction::Nord.tourner_droite().tourner_droite();
    println!("{:?} {:?}", d, d.vecteur());
}
```

Dans le code de Minecraft (en Java), `Direction` est justement une enum avec exactement ces méthodes.

=== exercice rust-05-e1 | La struct Joueur
Complète la struct `Joueur` (champs `pseudo: String` et `pv: u32`) et son bloc `impl` :
- `fn new(pseudo: &str) -> Self` : 20 PV au départ ;
- `fn subir_degats(&mut self, d: u32)` : sans descendre sous 0 ;
- `fn soigner(&mut self, n: u32)` : sans dépasser 20 ;
- `fn est_vivant(&self) -> bool`.

Ajoute `#[derive(Debug, Clone, PartialEq)]` sur la struct.
--- depart
struct Joueur {
    pseudo: String,
}

impl Joueur {
}
--- tests
let mut s = Joueur::new("Steve");
egal(s.pv, 20, "20 PV au départ");
egal(s.pseudo.as_str(), "Steve", "pseudo");
s.subir_degats(7);
egal(s.pv, 13, "après 7 dégâts");
s.soigner(50);
egal(s.pv, 20, "soin plafonné à 20");
let copie = s.clone();
s.subir_degats(100);
egal(s.pv, 0, "pas sous 0");
egal(s.est_vivant(), false, "mort");
egal(copie.pv, 20, "le clone est indépendant");
egal(copie, Joueur { pseudo: String::from("Steve"), pv: 20 }, "PartialEq");
--- solution
#[derive(Debug, Clone, PartialEq)]
struct Joueur {
    pseudo: String,
    pv: u32,
}

impl Joueur {
    fn new(pseudo: &str) -> Self {
        Self { pseudo: pseudo.to_string(), pv: 20 }
    }

    fn subir_degats(&mut self, d: u32) {
        self.pv = self.pv.saturating_sub(d);
    }

    fn soigner(&mut self, n: u32) {
        self.pv = (self.pv + n).min(20);
    }

    fn est_vivant(&self) -> bool {
        self.pv > 0
    }
}
--- indice
`fn new(pseudo: &str) -> Self { Self { pseudo: pseudo.to_string(), pv: 20 } }`
--- indice
`saturating_sub` s'arrête à 0 (une soustraction normale ferait un panic en dessous de 0 sur un `u32`).
===

=== exercice rust-05-e2 | Blocs et minerais
Avec l'enum fournie, écris `fn valeur(bloc: &Bloc) -> u32` :
- `Air` et `Pierre` valent 0 ;
- `Minerai { valeur, .. }` vaut sa valeur ;
- `Coffre(objets)` vaut 5 par objet.

Puis `fn valeur_totale(blocs: &[Bloc]) -> u32`.
--- depart
#[derive(Debug)]
enum Bloc {
    Air,
    Pierre,
    Minerai { nom: String, valeur: u32 },
    Coffre(Vec<String>),
}

fn valeur(bloc: &Bloc) -> u32 {
    match bloc {
        Bloc::Air => 0,
    }
}
--- tests
egal(valeur(&Bloc::Air), 0, "Air");
egal(valeur(&Bloc::Pierre), 0, "Pierre");
egal(valeur(&Bloc::Minerai { nom: String::from("diamant"), valeur: 50 }), 50, "diamant");
egal(valeur(&Bloc::Coffre(vec![String::from("pain"), String::from("seau")])), 10, "coffre de 2 objets");
let mine = vec![Bloc::Pierre, Bloc::Minerai { nom: String::from("fer"), valeur: 8 }, Bloc::Coffre(vec![String::from("x")]), Bloc::Air];
egal(valeur_totale(&mine), 13, "valeur totale");
egal(valeur_totale(&[]), 0, "aucun bloc");
--- solution
#[derive(Debug)]
enum Bloc {
    Air,
    Pierre,
    Minerai { nom: String, valeur: u32 },
    Coffre(Vec<String>),
}

fn valeur(bloc: &Bloc) -> u32 {
    match bloc {
        Bloc::Air | Bloc::Pierre => 0,
        Bloc::Minerai { valeur, .. } => *valeur,
        Bloc::Coffre(objets) => 5 * objets.len() as u32,
    }
}

fn valeur_totale(blocs: &[Bloc]) -> u32 {
    let mut total = 0;
    for b in blocs {
        total += valeur(b);
    }
    total
}
--- indice
Le `match` doit couvrir les quatre variantes. `Bloc::Air | Bloc::Pierre => 0` en regroupe deux.
--- indice
Comme `bloc` est un emprunt, `valeur` récupéré dans le motif est un `&u32` : renvoie `*valeur`.
===

=== exercice rust-05-e3 | Direction et déplacement
Avec l'enum `Direction` fournie, écris :
- `fn tourner_droite(self) -> Direction` et `fn tourner_gauche(self) -> Direction` dans un `impl Direction` ;
- `fn avancer(pos: (i32, i32), dir: Direction, pas: i32) -> (i32, i32)` : Nord diminue `z` (le second nombre), Sud l'augmente, Est augmente `x`, Ouest le diminue.
--- depart
#[derive(Debug, Clone, Copy, PartialEq)]
enum Direction { Nord, Est, Sud, Ouest }
--- tests
egal(Direction::Nord.tourner_droite(), Direction::Est, "Nord → droite = Est");
egal(Direction::Ouest.tourner_droite(), Direction::Nord, "Ouest → droite = Nord");
egal(Direction::Nord.tourner_gauche(), Direction::Ouest, "Nord → gauche = Ouest");
egal(Direction::Sud.tourner_gauche().tourner_gauche(), Direction::Nord, "demi-tour");
egal(avancer((0, 0), Direction::Nord, 3), (0, -3), "3 pas au nord");
egal(avancer((5, 5), Direction::Est, 2), (7, 5), "2 pas à l'est");
egal(avancer((5, 5), Direction::Ouest.tourner_gauche(), 4), (5, 9), "4 pas au sud");
--- solution
#[derive(Debug, Clone, Copy, PartialEq)]
enum Direction { Nord, Est, Sud, Ouest }

impl Direction {
    fn tourner_droite(self) -> Direction {
        match self {
            Direction::Nord => Direction::Est,
            Direction::Est => Direction::Sud,
            Direction::Sud => Direction::Ouest,
            Direction::Ouest => Direction::Nord,
        }
    }

    fn tourner_gauche(self) -> Direction {
        self.tourner_droite().tourner_droite().tourner_droite()
    }
}

fn avancer(pos: (i32, i32), dir: Direction, pas: i32) -> (i32, i32) {
    let (x, z) = pos;
    match dir {
        Direction::Nord => (x, z - pas),
        Direction::Sud => (x, z + pas),
        Direction::Est => (x + pas, z),
        Direction::Ouest => (x - pas, z),
    }
}
--- indice
`impl Direction { fn tourner_droite(self) -> Direction { match self { … } } }` : `self` suffit car `Direction` est `Copy`.
--- indice
Tourner à gauche = tourner trois fois à droite (ou un second `match`).
===

=== quiz
? Quel premier paramètre pour une méthode qui modifie l'objet ?
= &mut self
> &self lit, self consomme.

? Comment appelle-t-on `fn new(...) -> Self` sans self ?
+ `Joueur::new(...)`
- `joueur.new(...)`
- `new Joueur(...)`
> C'est une fonction associée, appelée sur le type.

? Que se passe-t-il si un `match` sur une enum oublie une variante ?
+ Erreur de compilation
- La variante est ignorée
- Panic à l'exécution
> Le match doit être exhaustif.

? Que permet `#[derive(Debug)]` ?
+ Afficher la valeur avec `{:?}`
- Déboguer pas à pas
- Désactiver les erreurs
> Le code d'affichage est généré.

? Une variante d'enum peut-elle contenir des données ?
+ Oui, comme `Minerai { nom: String, valeur: u32 }` ou `Coffre(Vec<String>)`
- Non, ce sont juste des constantes
> C'est ce qui rend les enums de Rust si expressives.

? Que fait `..` dans le motif `Bloc::Minerai { nom, .. }` ?
+ Ignore les autres champs
- Copie tous les champs
- Crée un intervalle
> On ne récupère que ce qui nous intéresse.
===

=== cartes
Q: Struct avec constructeur ?
R: `struct J { pv: u32 }` + `impl J { fn new() -> Self { Self { pv: 20 } } }`
Q: &self / &mut self / self ?
R: Lire / modifier / consommer l'objet.
Q: Derive courants ?
R: `#[derive(Debug, Clone, PartialEq)]` (+ Copy, Default, Eq, Hash selon les besoins).
Q: Enum avec données ?
R: `enum Bloc { Air, Minerai { nom: String }, Coffre(Vec<String>) }`
Q: Traiter une seule variante ?
R: `if let Bloc::Minerai { nom, .. } = &b { … }`
Q: Avantage du match exhaustif ?
R: Ajouter une variante fait signaler par le compilateur chaque match à compléter.
===
