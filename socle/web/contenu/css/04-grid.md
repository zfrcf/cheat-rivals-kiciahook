---
id: css-04
langage: css
ordre: 4
titre: CSS Grid
resume: Construire des mises en page en lignes et colonnes : galeries régulières, gabarits de page avec zones nommées.
duree: 45
objectifs: activer une grille et définir ses colonnes; utiliser l'unité fr et repeat; placer un élément sur plusieurs colonnes ou lignes; nommer des zones avec grid-template-areas; créer une grille automatique avec auto-fill et minmax
---
## Une grille en deux lignes de CSS

```css
.galerie {
  display: grid;
  grid-template-columns: 1fr 1fr 1fr;
  gap: 10px;
}
```

Les enfants de `.galerie` se rangent automatiquement dans trois colonnes, ligne après ligne.

```html essai
<style>
  .galerie { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 8px; }
  .galerie div { background: #ede7f6; padding: 18px 0; text-align: center; border-radius: 6px; }
</style>
<div class="galerie">
  <div>1</div><div>2</div><div>3</div><div>4</div><div>5</div><div>6</div><div>7</div>
</div>
```

## L'unité `fr`

`fr` (*fraction*) partage l'espace **restant** :

```css
grid-template-columns: 1fr 1fr 1fr;     /* trois colonnes égales */
grid-template-columns: 2fr 1fr;         /* la première deux fois plus large */
grid-template-columns: 250px 1fr;       /* barre latérale fixe + contenu qui s'adapte */
grid-template-columns: repeat(4, 1fr);  /* raccourci pour 1fr 1fr 1fr 1fr */
```

Contrairement aux pourcentages, `fr` tient compte du `gap` : `repeat(3, 33.33%)` + un `gap` déborde, `repeat(3, 1fr)` jamais.

`grid-template-rows` fonctionne pareil pour les lignes ; souvent, on ne le précise pas et les lignes prennent la hauteur de leur contenu.

## Placer un élément sur plusieurs cases

Les lignes de la grille sont numérotées à partir de 1 :

```text
   1      2      3      4     ← lignes de colonnes
   │ col1 │ col2 │ col3 │
```

```html essai
<style>
  .g { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; }
  .g div { background: #e3f2fd; padding: 16px 6px; border-radius: 6px; }
  .large { grid-column: span 2; background: #bbdefb !important; }
  .haute { grid-row: span 2; background: #90caf9 !important; }
  .toute { grid-column: 1 / -1; background: #64b5f6 !important; }
</style>
<div class="g">
  <div class="toute">1 / -1 : toute la largeur</div>
  <div class="large">span 2</div><div class="haute">row span 2</div>
  <div>a</div><div>b</div>
</div>
```

- `grid-column: span 2` : occupe deux colonnes ;
- `grid-column: 1 / 3` : de la ligne 1 à la ligne 3 (donc colonnes 1 et 2) ;
- `grid-column: 1 / -1` : de la première à la **dernière** ligne, toute la largeur ;
- `grid-row: span 2` : deux lignes de haut.

## Gabarit de page avec des zones nommées

La façon la plus lisible de décrire une mise en page : on la **dessine** en texte.

```html essai
<style>
  body { margin: 0; }
  .page {
    display: grid;
    grid-template-columns: 110px 1fr;
    grid-template-areas:
      "entete entete"
      "menu   contenu"
      "pied   pied";
    gap: 6px;
    min-height: 260px;
  }
  header { grid-area: entete; background: #263238; color: white; }
  nav    { grid-area: menu;   background: #cfd8dc; }
  main   { grid-area: contenu; background: #eceff1; }
  footer { grid-area: pied;   background: #b0bec5; }
  .page > * { padding: 10px; }
</style>
<div class="page">
  <header>En-tête</header>
  <nav>Menu</nav>
  <main>Contenu principal</main>
  <footer>Pied de page</footer>
</div>
```

1. Sur le conteneur, `grid-template-areas` : une chaîne par ligne, un nom par case. Répéter un nom étend la zone.
2. Sur chaque enfant, `grid-area: nom` le place dans sa zone.

Un `.` désigne une case vide. Les zones doivent être des rectangles.

Avantage énorme : pour la version mobile, il suffit de **redessiner** les zones dans une media query (chapitre suivant), sans toucher au HTML.

## La grille automatique

La formule à connaître par cœur pour une galerie qui s'adapte à toutes les largeurs, **sans aucune media query** :

```css
.galerie {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));
  gap: 10px;
}
```

- `minmax(140px, 1fr)` : chaque colonne fait au moins 140 px, et au plus une part de l'espace ;
- `repeat(auto-fill, …)` : autant de colonnes que la largeur le permet.

Sur un téléphone, deux colonnes ; sur une tablette, quatre ; sur un grand écran, huit. Le navigateur fait le calcul.

(`auto-fit` est presque identique ; la différence n'apparaît que lorsqu'il y a moins d'éléments que de colonnes possibles : `auto-fit` étire alors les éléments, `auto-fill` garde des colonnes vides.)

## Aligner dans une grille

Les mêmes idées que flexbox :

- `justify-items` / `align-items` : alignement du contenu dans chaque case ;
- `place-items: center` : raccourci pour centrer dans les deux sens ;
- `justify-self` / `align-self` : pour un seul élément.

Astuce : `display: grid; place-items: center;` est une autre façon, encore plus courte, de centrer parfaitement un élément.

=== exercice css-04-e1 | Galerie de trois colonnes
type: dom
Fais de `.galerie` une grille de **trois colonnes égales** avec `8px` d'espace. La première image (`.une`) doit occuper **toute la largeur** de la grille.
--- html
<div class="galerie">
  <div class="une">À la une</div>
  <div>Spawn</div><div>Château</div><div>Ferme</div>
  <div>Nether</div><div>Port</div><div>Mine</div>
</div>
--- css
* { box-sizing: border-box; }
body { margin: 0; padding: 8px; }
.galerie div { background: #ede7f6; padding: 20px 4px; border-radius: 6px; text-align: center; }
--- depart
.galerie {
  display: grid;
}
--- tests
await largeur(400)
const cols = style(".galerie", "grid-template-columns").split(" ")
egal(cols.length, 3, "trois colonnes")
ok(cols.every(c => Math.abs(parseFloat(c) - parseFloat(cols[0])) < 0.5), "colonnes égales (" + cols.join(" ") + ")")
egal(style(".galerie", "column-gap"), "8px", "gap de 8px")
const g = $(".galerie").getBoundingClientRect(), u = $(".une").getBoundingClientRect()
ok(Math.abs(u.width - g.width) < 1, ".une occupe toute la largeur")
const d = $$(".galerie div")
ok(Math.abs(d[1].getBoundingClientRect().top - d[3].getBoundingClientRect().top) < 1, "Spawn, Château et Ferme sont sur la même ligne")
--- solution
.galerie {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}
.une {
  grid-column: 1 / -1;
}
--- indice
`grid-template-columns: repeat(3, 1fr);`
--- indice
Pour toute la largeur : `grid-column: 1 / -1;` (ou `span 3`).
===

=== exercice css-04-e2 | Gabarit de page
type: dom
Avec `grid-template-areas`, construis ce gabarit sur `.page` :

```text
entete   entete
menu     contenu
pied     pied
```

- la colonne de gauche fait `100px`, celle de droite prend le reste ;
- place `header`, `nav`, `main` et `footer` dans leurs zones (noms : `entete`, `menu`, `contenu`, `pied`).
--- html
<div class="page">
  <header>Bordeaux Craft</header>
  <nav>Menu</nav>
  <main>Bienvenue sur le serveur.</main>
  <footer>Non officiel</footer>
</div>
--- css
* { box-sizing: border-box; }
body { margin: 0; }
.page { gap: 4px; }
.page > * { padding: 8px; background: #eceff1; }
header { background: #263238; color: white; }
--- depart
.page {
  display: grid;
}
--- tests
await largeur(400)
const r = (s) => $(s).getBoundingClientRect()
const page = r(".page")
ok(Math.abs(r("header").width - page.width) < 1, "l'en-tête prend toute la largeur")
ok(Math.abs(r("footer").width - page.width) < 1, "le pied prend toute la largeur")
egal(Math.round(r("nav").width), 100, "le menu fait 100 px de large")
ok(Math.abs(r("nav").top - r("main").top) < 1, "menu et contenu sont sur la même ligne")
ok(r("main").left > r("nav").right, "le contenu est à droite du menu")
ok(r("footer").top > r("main").bottom - 1, "le pied est en bas")
ok(/entete/.test(style(".page", "grid-template-areas")), "grid-template-areas utilisé")
--- solution
.page {
  display: grid;
  grid-template-columns: 100px 1fr;
  grid-template-areas:
    "entete entete"
    "menu contenu"
    "pied pied";
}
header { grid-area: entete; }
nav { grid-area: menu; }
main { grid-area: contenu; }
footer { grid-area: pied; }
--- indice
Une chaîne entre guillemets par ligne : `grid-template-areas: "entete entete" "menu contenu" "pied pied";`
--- indice
Puis sur chaque enfant : `header { grid-area: entete; }`, etc. N'oublie pas `grid-template-columns: 100px 1fr;`.
===

=== exercice css-04-e3 | Galerie automatique
type: dom
Sans media query, fais de `.mods` une grille qui crée **autant de colonnes que possible**, chacune d'au moins `120px`, qui se partagent l'espace restant, avec `10px` d'espace.

Sur 300 px de large : 2 colonnes. Sur 700 px : 5 colonnes.
--- html
<div class="mods">
  <div>Sodium</div><div>Iris</div><div>Lithium</div><div>Mod Menu</div>
  <div>Litematica</div><div>JEI</div><div>Xaero</div><div>Carpet</div>
</div>
--- css
* { box-sizing: border-box; }
body { margin: 0; padding: 10px; }
.mods div { background: #fff3e0; padding: 14px 4px; border-radius: 6px; text-align: center; }
--- depart
.mods {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
}
--- tests
const ncols = () => style(".mods", "grid-template-columns").split(" ").length
await largeur(300)
egal(ncols(), 2, "2 colonnes sur 300 px")
await largeur(700)
egal(ncols(), 5, "5 colonnes sur 700 px")
egal(style(".mods", "column-gap"), "10px", "gap de 10px")
const d = $$(".mods div").map(x => x.getBoundingClientRect())
ok(d[0].width >= 120, "chaque colonne fait au moins 120 px")
const g = $(".mods").getBoundingClientRect()
ok(Math.abs(d[4].right - g.right) < 1, "les colonnes remplissent toute la largeur (1fr)")
--- solution
.mods {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(120px, 1fr));
  gap: 10px;
}
--- indice
La formule : `repeat(auto-fill, minmax(LARGEUR_MIN, 1fr))`.
===

=== quiz
? Que fait `grid-template-columns: 2fr 1fr` ?
+ Deux colonnes, la première deux fois plus large que la seconde
- Deux colonnes de 2 px et 1 px
- Trois colonnes
> fr partage l'espace restant en parts.

? Comment faire occuper à un élément toute la largeur de la grille, quel que soit le nombre de colonnes ?
+ `grid-column: 1 / -1`
- `grid-column: span all`
- `width: 100%`
> -1 désigne la dernière ligne de la grille.

? Dans `grid-template-areas`, que veut dire un `.` ?
+ Une case vide
- Une erreur
- La zone précédente continue
> Le point marque une cellule sans élément.

? Quelle propriété place un enfant dans la zone nommée `menu` ?
= grid-area
> `grid-area: menu;`

? Quel est l'intérêt de `repeat(auto-fill, minmax(140px, 1fr))` ?
+ Le nombre de colonnes s'adapte à la largeur, sans media query
- Toutes les colonnes font exactement 140 px
- Il crée 140 colonnes
> Au moins 140 px par colonne, autant de colonnes que possible.

? Pourquoi préférer `repeat(3, 1fr)` à `repeat(3, 33.33%)` avec un gap ?
+ fr tient compte du gap, les pourcentages débordent
- C'est plus court à écrire seulement
- Les pourcentages sont interdits en grid
> 3 × 33,33 % + 2 gaps > 100 %.
===

=== cartes
Q: Grille de 4 colonnes égales espacées de 10 px ?
R: `display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px;`
Q: L'unité fr ?
R: Une part de l'espace restant (après les tailles fixes et le gap).
Q: Élément sur 2 colonnes ?
R: `grid-column: span 2;`
Q: Gabarit avec zones nommées ?
R: Conteneur : `grid-template-areas: "a a" "b c";` ; enfants : `grid-area: a;`
Q: Galerie automatique sans media query ?
R: `grid-template-columns: repeat(auto-fill, minmax(140px, 1fr));`
Q: Centrer avec grid ?
R: `display: grid; place-items: center;`
===
