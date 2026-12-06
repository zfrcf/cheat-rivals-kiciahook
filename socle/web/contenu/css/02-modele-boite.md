---
id: css-02
langage: css
ordre: 2
titre: Le modèle de boîte
resume: Chaque élément est une boîte : contenu, padding, bordure, marge. Maîtriser tailles, espacements et types d'affichage.
duree: 40
objectifs: décrire les quatre couches d'une boîte; régler padding, border et margin avec les raccourcis; utiliser box-sizing border-box; distinguer display block, inline et inline-block; centrer un bloc horizontalement; gérer le débordement avec overflow
---
## Tout est une boîte

Pour le navigateur, chaque élément est un rectangle composé de quatre couches, de l'intérieur vers l'extérieur :

```text
┌──────────── margin (marge, transparente) ────────────┐
│  ┌──────────── border (bordure) ──────────────────┐  │
│  │  ┌──────── padding (rembourrage) ───────────┐  │  │
│  │  │                                          │  │  │
│  │  │            contenu (width × height)      │  │  │
│  │  │                                          │  │  │
│  │  └──────────────────────────────────────────┘  │  │
│  └────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────┘
```

- **padding** : espace **intérieur**, entre le contenu et la bordure ; il prend la couleur de fond ;
- **border** : le trait autour ;
- **margin** : espace **extérieur**, qui écarte la boîte de ses voisines ; toujours transparent.

Dans les outils de développement (F12), survoler un élément affiche ces couches en couleurs : c'est le meilleur moyen de comprendre un espacement inattendu.

```html essai
<style>
  .carte {
    width: 220px;
    padding: 16px;
    border: 4px solid #2e7d32;
    margin: 24px;
    background: #e8f5e9;
  }
</style>
<div class="carte">Une carte de 220 px de large… vraiment ?</div>
```

## Les raccourcis

Une valeur pour les quatre côtés, ou côté par côté, **dans le sens des aiguilles d'une montre** en partant du haut :

```css
padding: 10px;                 /* les 4 côtés */
padding: 10px 20px;            /* haut-bas | gauche-droite */
padding: 10px 20px 5px;        /* haut | gauche-droite | bas */
padding: 10px 20px 5px 0;      /* haut | droite | bas | gauche */
padding-top: 10px;             /* un seul côté */

border: 2px solid #333;        /* épaisseur style couleur */
border-bottom: 1px dashed red;
border-radius: 12px;           /* coins arrondis ; 50 % sur un carré = cercle */
```

## Le piège de la largeur : `box-sizing`

Par défaut (`box-sizing: content-box`), `width` ne compte **que le contenu**. La carte ci-dessus mesure en réalité :

220 (contenu) + 2 × 16 (padding) + 2 × 4 (bordure) = **260 px**.

C'est contre-intuitif. Presque tous les projets commencent donc par :

```css
*, *::before, *::after {
  box-sizing: border-box;
}
```

Avec `border-box`, `width` inclut padding et bordure : une carte de `width: 220px` mesure 220 px, point. Le contenu se réduit pour faire de la place.

## Les types d'affichage

```html essai
<style>
  span, a { background: #fff3e0; padding: 6px; margin: 6px; }
  div { background: #e3f2fd; margin: 6px; }
  .badge { display: inline-block; width: 90px; padding: 6px; background: #ede7f6; }
</style>
<div>Un bloc</div>
<div>Un autre bloc</div>
<p>Du texte avec un <span>span</span> et un <a href="#">lien</a> dedans.</p>
<p><span class="badge">badge</span><span class="badge">badge</span></p>
```

| `display` | Comportement | Exemples par défaut |
|---|---|---|
| `block` | prend toute la largeur disponible, commence sur une nouvelle ligne ; accepte `width`, `height`, marges | `div`, `p`, `h1`, `section`, `ul` |
| `inline` | reste dans le flux du texte ; **ignore** `width` et `height`, marges verticales sans effet | `span`, `a`, `strong`, `em` |
| `inline-block` | dans le texte comme `inline`, mais accepte `width`, `height` et toutes les marges | boutons, badges |
| `none` | l'élément disparaît complètement (ne prend plus de place) | |
| `flex`, `grid` | mises en page modernes (chapitres suivants) | |

`visibility: hidden` cache aussi un élément, mais **il garde sa place**.

## Centrer un bloc horizontalement

```css
.page {
  max-width: 700px;
  margin: 0 auto;     /* 0 en haut et en bas, auto à gauche et à droite */
}
```

`margin: auto` partage l'espace restant à parts égales : le bloc se retrouve centré. Il faut une largeur (sinon le bloc prend déjà toute la place). `max-width` plutôt que `width` : sur un petit écran, le bloc rétrécit au lieu de déborder.

Pour centrer le **texte** à l'intérieur, c'est `text-align: center`, une autre propriété.

## Les marges qui fusionnent

Les marges **verticales** de deux blocs qui se suivent ne s'additionnent pas : elles **fusionnent**, et c'est la plus grande qui l'emporte. Un `h2` avec `margin-bottom: 20px` suivi d'un `p` avec `margin-top: 10px` sont séparés de 20 px, pas 30. Ça surprend une fois, puis on le sait. (Dans un conteneur flex ou grid, cette fusion n'a pas lieu.)

## Quand le contenu dépasse

```css
.boite {
  height: 100px;
  overflow: auto;       /* barre de défilement si nécessaire */
}
```

Valeurs : `visible` (par défaut : déborde par-dessus la suite), `hidden` (coupe), `auto` (défile si besoin), `scroll` (défile toujours). Bonne pratique : éviter les `height` fixes sur des blocs de texte ; laisser la hauteur s'adapter au contenu.

=== exercice css-02-e1 | Une carte qui fait vraiment 300 px
type: dom
Style la `.carte` pour qu'elle ait :
- une largeur **totale** de 300 px (bordure comprise) ;
- un padding de `16px` ;
- une bordure de `2px`, pleine (`solid`), couleur `#2e7d32` ;
- des coins arrondis de `12px` ;
- un fond `#e8f5e9`.
--- html
<div class="carte">
  <h2>Sodium</h2>
  <p>Optimise le rendu du jeu.</p>
</div>
--- depart
.carte {
  width: 300px;
  padding: 16px;
}
--- tests
const c = $(".carte")
egal(c && c.getBoundingClientRect().width, 300, "largeur totale (avec bordure) de 300 px")
egal(style(".carte", "padding-left"), "16px", "padding de 16px")
egal(style(".carte", "border-top-width"), "2px", "bordure de 2px")
egal(style(".carte", "border-top-style"), "solid", "bordure solid")
egal(style(".carte", "border-top-color"), "rgb(46, 125, 50)", "bordure #2e7d32")
egal(style(".carte", "border-top-left-radius"), "12px", "coins arrondis de 12px")
egal(style(".carte", "background-color"), "rgb(232, 245, 233)", "fond #e8f5e9")
--- solution
.carte {
  box-sizing: border-box;
  width: 300px;
  padding: 16px;
  border: 2px solid #2e7d32;
  border-radius: 12px;
  background: #e8f5e9;
}
--- indice
Avec le comportement par défaut, la largeur totale serait 300 + 2×16 + 2×2 = 336 px.
--- indice
`box-sizing: border-box;` fait entrer padding et bordure dans `width`.
===

=== exercice css-02-e2 | Centrer la page
type: dom
Fais en sorte que `.page` :
- ne dépasse jamais `320px` de large ;
- soit centrée horizontalement dans la fenêtre ;
- ait un padding de `0 12px` (haut-bas 0, gauche-droite 12 px).

Et que les titres `h1` aient leur texte centré.
--- html
<div class="page">
  <h1>Bordeaux Craft</h1>
  <p>Serveur survie entre amis, mods Fabric.</p>
</div>
--- css
* { box-sizing: border-box; }
body { margin: 0; }
.page { background: #f1f8e9; }
--- depart
.page {
}
--- tests
await largeur(400)
const r = $(".page").getBoundingClientRect()
ok(r.width <= 320, "la page fait au plus 320 px (" + r.width + ")")
ok(Math.abs(r.left - (doc.documentElement.clientWidth - r.right)) < 1, "autant d'espace à gauche qu'à droite (centrée)")
egal(style(".page", "padding-left"), "12px", "padding gauche 12px")
egal(style(".page", "padding-top"), "0px", "padding haut 0")
egal(style("h1", "text-align"), "center", "titre centré")
await largeur(260)
egal(Math.round($(".page").getBoundingClientRect().width), doc.documentElement.clientWidth, "sur un écran étroit, la page rétrécit (max-width, pas width)")
--- solution
.page {
  max-width: 320px;
  margin: 0 auto;
  padding: 0 12px;
}
h1 {
  text-align: center;
}
--- indice
Centrer un bloc : une largeur maximale + `margin: 0 auto;`.
--- indice
`max-width` plutôt que `width` : la page doit pouvoir rétrécir sur un écran plus étroit.
--- indice
Centrer le texte du titre, c'est une autre propriété : `text-align`.
===

=== exercice css-02-e3 | Badges en ligne
type: dom
Les `.badge` sont des `span` : par défaut, `width` et les marges verticales n'ont aucun effet sur eux. Fais-en des blocs **en ligne** de `80px` de large, avec un padding de `4px` et une marge de `4px`, texte centré. Cache complètement (sans garder la place) l'élément `.secret`.
--- html
<p>Mods : <span class="badge">Sodium</span><span class="badge">Iris</span><span class="secret">debug</span><span class="badge">Lithium</span></p>
--- css
.badge { background: #ede7f6; border-radius: 6px; }
--- depart
.badge {
  width: 80px;
}
--- tests
egal(style(".badge", "display"), "inline-block", ".badge en inline-block")
const b = $$(".badge")
ok(b.length === 3 && b.every(x => Math.round(x.getBoundingClientRect().width) === 88), "chaque badge mesure 80 px + 2×4 px de padding = 88 px")
egal(style(".badge", "margin-top"), "4px", "marge de 4px")
egal(style(".badge", "text-align"), "center", "texte centré")
egal(style(".secret", "display"), "none", ".secret ne prend plus de place")
ok(Math.abs(b[1].getBoundingClientRect().top - b[0].getBoundingClientRect().top) < 1, "les badges restent sur la même ligne")
--- solution
.badge {
  display: inline-block;
  width: 80px;
  padding: 4px;
  margin: 4px;
  text-align: center;
}
.secret {
  display: none;
}
--- indice
`display: inline-block;` : en ligne, mais avec une largeur.
--- indice
`visibility: hidden` garde la place ; `display: none` la supprime.
===

=== quiz
? Quelle couche prend la couleur de fond de l'élément ?
+ Le padding
- La marge
- Aucune des deux
> La marge est toujours transparente.

? Avec `box-sizing: content-box`, `width: 200px; padding: 10px; border: 5px solid;` donne une largeur totale de…
= 230
> 200 + 2×10 + 2×5 = 230 px.

? Que signifie `margin: 10px 20px;` ?
+ 10 px en haut et en bas, 20 px à gauche et à droite
- 10 px à gauche, 20 px à droite
- 10 px en haut, 20 px partout ailleurs
> Deux valeurs : vertical puis horizontal.

? Pourquoi `width: 100px` n'a-t-il aucun effet sur un `span` ?
+ Parce qu'un span est `inline` par défaut
- Parce qu'il faut écrire `100 px`
- Parce que les span n'ont pas de boîte
> Les éléments inline ignorent width et height ; passe-les en inline-block.

? Un `h2` avec `margin-bottom: 30px` est suivi d'un `p` avec `margin-top: 20px`. Espace entre eux ?
+ 30 px
- 50 px
- 20 px
> Les marges verticales fusionnent : la plus grande l'emporte.

? Comment centrer horizontalement un bloc de largeur maximale 600 px ?
+ `max-width: 600px; margin: 0 auto;`
- `text-align: center;`
- `align: center;`
> `text-align` centre le contenu en ligne, pas le bloc lui-même.
===

=== cartes
Q: Les quatre couches d'une boîte, de l'intérieur vers l'extérieur ?
R: Contenu, padding, border, margin.
Q: Pourquoi `box-sizing: border-box` partout ?
R: Pour que `width` inclue padding et bordure : la taille écrite est la taille réelle.
Q: Ordre des 4 valeurs de `padding: a b c d` ?
R: Haut, droite, bas, gauche (sens des aiguilles d'une montre).
Q: block / inline / inline-block ?
R: Pleine largeur, nouvelle ligne / dans le texte, ignore width-height / dans le texte avec width-height.
Q: Centrer un bloc ?
R: Une largeur (max-width) + `margin: 0 auto;`
Q: display: none vs visibility: hidden ?
R: none supprime l'élément de la mise en page ; hidden le cache en gardant sa place.
===
