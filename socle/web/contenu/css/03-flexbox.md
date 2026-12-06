---
id: css-03
langage: css
ordre: 3
titre: Flexbox
resume: Aligner et répartir des éléments sur une ligne ou une colonne : barres de menu, cartes, centrage parfait.
duree: 45
objectifs: activer flexbox sur un conteneur; choisir l'axe avec flex-direction; répartir avec justify-content et aligner avec align-items; espacer avec gap; autoriser le retour à la ligne avec flex-wrap; faire grandir ou rétrécir les éléments avec flex
---
## Un conteneur, des éléments

Flexbox range les **enfants directs** d'un conteneur le long d'un axe. Tout commence par une seule ligne :

```css
.barre { display: flex; }
```

Les enfants de `.barre` deviennent des **éléments flex** : ils se mettent côte à côte, en ligne.

```html essai
<style>
  .barre { display: flex; gap: 8px; padding: 8px; background: #263238; }
  .barre a { color: white; padding: 8px 12px; background: #37474f; border-radius: 6px; text-decoration: none; }
</style>
<nav class="barre">
  <a href="#">Accueil</a>
  <a href="#">Règles</a>
  <a href="#">Mods</a>
</nav>
```

Les propriétés se partagent en deux familles :

- sur le **conteneur** : `flex-direction`, `justify-content`, `align-items`, `flex-wrap`, `gap` ;
- sur les **éléments** : `flex`, `align-self`, `order`.

## Les deux axes

```text
flex-direction: row (par défaut)

  axe principal  ───────────────────────►
  ┌──────┐ ┌──────┐ ┌──────┐
  │  1   │ │  2   │ │  3   │      │ axe
  └──────┘ └──────┘ └──────┘      │ secondaire
                                  ▼
```

- `flex-direction: row` : axe principal **horizontal** (par défaut) ;
- `flex-direction: column` : axe principal **vertical**.

Tout le reste dépend de l'axe :

- `justify-content` : répartition le long de l'axe **principal** ;
- `align-items` : alignement sur l'axe **secondaire**.

En `column`, les rôles s'inversent visuellement : `justify-content` agit verticalement. C'est la source de confusion n°1 : demande-toi toujours « quel est mon axe principal ? ».

## justify-content : répartir

```html essai
<style>
  .ligne { display: flex; background: #eceff1; margin: 6px 0; padding: 4px; }
  .ligne span { background: #4c9be8; color: white; padding: 6px 10px; margin: 2px; }
</style>
<div class="ligne" style="justify-content: flex-start"><span>1</span><span>2</span><span>3</span></div>
<div class="ligne" style="justify-content: center"><span>1</span><span>2</span><span>3</span></div>
<div class="ligne" style="justify-content: flex-end"><span>1</span><span>2</span><span>3</span></div>
<div class="ligne" style="justify-content: space-between"><span>1</span><span>2</span><span>3</span></div>
<div class="ligne" style="justify-content: space-around"><span>1</span><span>2</span><span>3</span></div>
<div class="ligne" style="justify-content: space-evenly"><span>1</span><span>2</span><span>3</span></div>
```

`space-between` est le plus utilisé : premier élément collé à gauche, dernier collé à droite, l'espace réparti entre eux. Parfait pour un en-tête « logo à gauche, menu à droite ».

## align-items : aligner

```html essai
<style>
  .boite { display: flex; height: 90px; background: #eceff1; margin: 6px 0; gap: 4px; }
  .boite span { background: #9b6cf0; color: white; padding: 4px 8px; }
  .boite span:nth-child(2) { font-size: 1.6rem; }
</style>
<div class="boite" style="align-items: stretch"><span>stretch</span><span>B</span><span>C</span></div>
<div class="boite" style="align-items: center"><span>center</span><span>B</span><span>C</span></div>
<div class="boite" style="align-items: flex-end"><span>flex-end</span><span>B</span><span>C</span></div>
```

Par défaut, `align-items: stretch` étire les éléments sur toute la hauteur. `center` est l'alignement le plus courant (une icône et un texte bien alignés).

### Le centrage parfait

Le problème historique du CSS (« comment centrer une div ? ») se règle en trois lignes :

```css
.ecran {
  display: flex;
  justify-content: center;   /* horizontalement */
  align-items: center;       /* verticalement */
  min-height: 100vh;
}
```

## gap : espacer

`gap: 12px` met 12 px **entre** les éléments, jamais avant le premier ni après le dernier. C'est bien plus simple que de jouer avec des marges. `gap: 12px 8px` donne un espacement différent entre les lignes et entre les colonnes.

## flex-wrap : passer à la ligne

Par défaut, flexbox garde tout sur **une seule ligne**, quitte à écraser les éléments. Avec `flex-wrap: wrap`, ils passent à la ligne suivante quand il n'y a plus la place : la base des grilles de cartes qui s'adaptent à la largeur de l'écran.

## flex : grandir et rétrécir

Sur un élément, `flex` dit comment il se partage la place restante :

```css
.recherche input { flex: 1; }        /* prend toute la place restante */
.colonne { flex: 1 1 200px; }        /* base 200 px, peut grandir et rétrécir */
```

`flex: 1 1 200px` signifie : `flex-grow: 1` (peut grandir), `flex-shrink: 1` (peut rétrécir), `flex-basis: 200px` (taille de départ). Avec `flex-wrap: wrap`, ça donne des cartes d'environ 200 px qui s'étalent pour remplir chaque ligne.

```html essai
<style>
  .recherche { display: flex; gap: 6px; }
  .recherche input { flex: 1; padding: 8px; }
  .cartes { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
  .cartes div { flex: 1 1 120px; background: #fff3e0; padding: 12px; border-radius: 8px; }
</style>
<form class="recherche"><input placeholder="Chercher un mod"><button>OK</button></form>
<div class="cartes"><div>Sodium</div><div>Iris</div><div>Lithium</div><div>Mod Menu</div><div>Litematica</div></div>
```

Autres propriétés d'élément : `align-self` (alignement d'un seul élément), `order` (change l'ordre d'affichage ; à utiliser avec prudence, car l'ordre de lecture au clavier ne change pas), `margin-left: auto` (pousse l'élément et ses suivants complètement à droite).

## Flexbox ou Grid ?

- **Flexbox** : une dimension. Des éléments en ligne **ou** en colonne, dont la taille dépend du contenu (barre de menu, boutons, liste de cartes).
- **Grid** (chapitre suivant) : deux dimensions. Des lignes **et** des colonnes définies à l'avance (mise en page d'ensemble, galerie régulière).

Les deux se combinent très bien : une grille pour la page, du flex dans chaque zone.

=== exercice css-03-e1 | En-tête : logo à gauche, menu à droite
type: dom
Style l'en-tête :
- `header` : flexbox, logo collé à gauche et menu collé à droite (`space-between`), éléments centrés verticalement ;
- `nav` : flexbox aussi, avec `12px` d'espace entre les liens.
--- html
<header>
  <strong class="logo">Bordeaux Craft</strong>
  <nav>
    <a href="#">Règles</a>
    <a href="#">Mods</a>
    <a href="#">Discord</a>
  </nav>
</header>
--- css
* { box-sizing: border-box; }
body { margin: 0; font-family: system-ui, sans-serif; }
header { background: #263238; color: white; padding: 10px 14px; height: 64px; }
.logo { font-size: 1.3rem; }
nav a { color: #b0bec5; }
--- depart
header {
}
nav {
}
--- tests
await largeur(400)
egal(style("header", "display"), "flex", "header en flex")
egal(style("header", "justify-content"), "space-between", "header : space-between")
egal(style("header", "align-items"), "center", "header : centré verticalement")
egal(style("nav", "display"), "flex", "nav en flex")
egal(style("nav", "column-gap"), "12px", "nav : gap 12px")
const h = $("header").getBoundingClientRect(), n = $("nav").getBoundingClientRect(), l = $(".logo").getBoundingClientRect()
ok(n.width < h.width / 2 && Math.abs(n.right - (h.right - 14)) < 1, "le menu est collé à droite")
ok(Math.abs((l.top + l.bottom) / 2 - (h.top + h.bottom) / 2) < 2, "le logo est centré verticalement")
--- solution
header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
nav {
  display: flex;
  gap: 12px;
}
--- indice
Sur le conteneur : `display: flex; justify-content: space-between; align-items: center;`.
--- indice
Le `nav` est lui-même un conteneur flex pour ses liens : `display: flex; gap: 12px;`.
===

=== exercice css-03-e2 | Centrage parfait
type: dom
Centre la `.fenetre` horizontalement **et** verticalement dans `.ecran` avec flexbox.
--- html
<div class="ecran">
  <div class="fenetre">Connexion au serveur…</div>
</div>
--- css
body { margin: 0; }
.ecran { height: 300px; background: #eceff1; }
.fenetre { background: white; padding: 16px; border-radius: 10px; box-shadow: 0 2px 8px #0003; }
--- depart
.ecran {
}
--- tests
const e = $(".ecran").getBoundingClientRect(), f = $(".fenetre").getBoundingClientRect()
ok(f.width < e.width - 20, "la fenêtre ne prend pas toute la largeur")
ok(Math.abs((f.left + f.right) / 2 - (e.left + e.right) / 2) < 1, "centrée horizontalement")
ok(Math.abs((f.top + f.bottom) / 2 - (e.top + e.bottom) / 2) < 1, "centrée verticalement")
egal(style(".ecran", "display"), "flex", "avec flexbox")
--- solution
.ecran {
  display: flex;
  justify-content: center;
  align-items: center;
}
--- indice
Trois lignes sur le conteneur : `display`, `justify-content` et `align-items`.
===

=== exercice css-03-e3 | Cartes qui s'adaptent
type: dom
Fais de `.cartes` une rangée flex qui **passe à la ligne** quand il manque de place, avec `10px` d'espace entre les cartes. Chaque `.carte` part d'une base de `150px` et peut grandir pour remplir la ligne (`flex: 1 1 150px`).

Résultat attendu : sur un écran large de 400 px, deux cartes par ligne ; sur 700 px, quatre.
--- html
<div class="cartes">
  <div class="carte">Sodium</div>
  <div class="carte">Iris</div>
  <div class="carte">Lithium</div>
  <div class="carte">Mod Menu</div>
</div>
--- css
* { box-sizing: border-box; }
body { margin: 0; padding: 10px; }
.carte { background: #fff3e0; padding: 12px; border-radius: 8px; }
--- depart
.cartes {
  display: flex;
}
--- tests
egal(style(".cartes", "flex-wrap"), "wrap", "flex-wrap: wrap")
egal(style(".cartes", "row-gap"), "10px", "gap de 10px")
egal(style(".carte", "flex-basis"), "150px", "base de 150px")
egal(style(".carte", "flex-grow"), "1", "les cartes peuvent grandir")
const parLigne = () => { const c = $$(".carte"); const t = c[0].getBoundingClientRect().top; return c.filter(x => Math.abs(x.getBoundingClientRect().top - t) < 1).length }
await largeur(400)
egal(parLigne(), 2, "2 cartes par ligne sur 400 px")
await largeur(700)
egal(parLigne(), 4, "4 cartes par ligne sur 700 px")
const c = $$(".carte").map(x => x.getBoundingClientRect())
ok(Math.abs(c[0].width - c[3].width) < 1, "les cartes d'une ligne ont la même largeur")
--- solution
.cartes {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.carte {
  flex: 1 1 150px;
}
--- indice
Sur le conteneur : `flex-wrap: wrap;` et `gap: 10px;`.
--- indice
Sur chaque carte : `flex: 1 1 150px;` (grandir, rétrécir, base).
===

=== quiz
? À quels éléments s'applique la mise en page de `display: flex` ?
+ Aux enfants directs du conteneur
- À tous les descendants
- Au conteneur seulement
> Les petits-enfants ne sont pas concernés (sauf si leur parent est lui-même flex).

? En `flex-direction: row`, quelle propriété centre verticalement ?
+ `align-items: center`
- `justify-content: center`
- `vertical-align: middle`
> align-items agit sur l'axe secondaire, vertical en row.

? En `flex-direction: column`, `justify-content: center` centre…
+ verticalement
- horizontalement
> En column, l'axe principal est vertical.

? Quelle valeur colle le premier élément à gauche et le dernier à droite ?
= space-between
> L'espace restant est réparti entre les éléments.

? Que fait `flex: 1` sur un champ de recherche dans une barre flex ?
+ Il prend toute la place restante
- Il fait 1 px de large
- Il passe en première position
> flex-grow: 1 lui donne l'espace libre.

? Par défaut, que font des éléments flex trop larges pour leur conteneur ?
+ Ils rétrécissent et restent sur une ligne
- Ils passent à la ligne
- Ils sont cachés
> Il faut `flex-wrap: wrap` pour le retour à la ligne.
===

=== cartes
Q: Centrer parfaitement un élément avec flexbox ?
R: Sur le parent : `display: flex; justify-content: center; align-items: center;`
Q: justify-content vs align-items ?
R: Répartition sur l'axe principal / alignement sur l'axe secondaire.
Q: Espacer les éléments flex ?
R: `gap: 12px;` sur le conteneur.
Q: Que signifie `flex: 1 1 200px` ?
R: grow 1, shrink 1, basis 200 px : part de 200 px, peut grandir et rétrécir.
Q: Pousser un élément tout à droite dans une barre flex ?
R: `margin-left: auto;` sur cet élément.
Q: Flexbox ou Grid ?
R: Flex : une dimension, taille selon le contenu. Grid : deux dimensions, grille définie à l'avance.
===
