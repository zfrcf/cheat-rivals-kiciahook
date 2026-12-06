---
id: css-05
langage: css
ordre: 5
titre: Responsive, variables et transitions
resume: Une seule page qui s'adapte du téléphone à l'écran large ; des thèmes avec les variables CSS ; des animations sobres.
duree: 45
objectifs: écrire des media queries en mobile d'abord; rendre les images fluides; adapter une taille avec clamp; déclarer et réutiliser des variables CSS; changer de thème en redéfinissant des variables; animer un changement d'état avec transition
---
## Mobile d'abord

Plus de la moitié des visites web se font sur téléphone. La méthode recommandée, **mobile first** :

1. écrire le CSS de base pour un **petit écran** (souvent une seule colonne, c'est le plus simple) ;
2. **ajouter** des règles pour les écrans plus larges avec des media queries `min-width`.

```css
/* Base : téléphone */
.colonnes { display: grid; gap: 12px; }

/* À partir de 600 px de large : deux colonnes */
@media (min-width: 600px) {
  .colonnes { grid-template-columns: 1fr 1fr; }
}

/* À partir de 1000 px : trois colonnes */
@media (min-width: 1000px) {
  .colonnes { grid-template-columns: repeat(3, 1fr); }
}
```

Une **media query** applique son contenu seulement si la condition est vraie. Elle ne change pas la spécificité : comme elle est écrite **après** la règle de base, elle gagne à égalité.

Ouvre l'essai, puis tourne ton téléphone : la mise en page change.

```html essai
<style>
  .colonnes { display: grid; gap: 8px; }
  .colonnes div { background: #e8f5e9; padding: 14px; border-radius: 8px; }
  @media (min-width: 500px) {
    .colonnes { grid-template-columns: 1fr 1fr; }
  }
</style>
<div class="colonnes"><div>Règles</div><div>Mods</div><div>Événements</div><div>Équipe</div></div>
```

Autres conditions utiles :

| Media query | Vraie quand… |
|---|---|
| `(min-width: 600px)` | la fenêtre fait au moins 600 px |
| `(max-width: 599px)` | au plus 599 px (approche « desktop first », moins recommandée) |
| `(orientation: landscape)` | paysage |
| `(prefers-color-scheme: dark)` | le système est en thème sombre |
| `(prefers-reduced-motion: reduce)` | l'utilisateur a demandé moins d'animations |
| `(hover: hover)` | l'appareil a un vrai survol (souris) |

Rappel indispensable : sans `<meta name="viewport" content="width=device-width, initial-scale=1">` dans le HTML, le téléphone fait semblant d'avoir 980 px de large et aucune de tes media queries ne se déclenche.

## Des images et des tailles fluides

```css
img {
  max-width: 100%;   /* jamais plus large que son conteneur */
  height: auto;      /* garde les proportions */
}
```

Ces deux lignes évitent l'erreur la plus courante sur mobile : une image trop large qui fait défiler toute la page horizontalement.

Pour les tailles de texte, `clamp(min, idéal, max)` borne une valeur fluide :

```css
h1 { font-size: clamp(1.5rem, 5vw, 3rem); }
```

Le titre vaut 5 % de la largeur de la fenêtre, mais jamais moins de `1.5rem` ni plus de `3rem`. Fini les titres géants sur PC et minuscules sur téléphone, sans une seule media query. Même principe avec `min()` et `max()` : `width: min(100%, 700px)`.

## Les variables CSS

Une **propriété personnalisée** commence par `--`. On la déclare (souvent sur `:root`, la racine du document) et on la lit avec `var()` :

```css
:root {
  --accent: #2e7d32;
  --fond: #ffffff;
  --rayon: 10px;
}
.bouton {
  background: var(--accent);
  border-radius: var(--rayon);
}
a { color: var(--accent); }
```

On change la couleur d'accent **à un seul endroit**, tout le site suit. Une valeur de secours est possible : `var(--accent, green)`.

Les variables **s'héritent** et peuvent être redéfinies dans une partie de la page. C'est la base des thèmes :

```html essai
<style>
  :root { --accent: #2e7d32; --fond: #f1f8e9; }
  .nether { --accent: #c62828; --fond: #ffebee; }
  .bloc { background: var(--fond); border-left: 6px solid var(--accent); padding: 10px; margin: 6px 0; }
  .bloc h3 { color: var(--accent); margin: 0; }
</style>
<div class="bloc"><h3>Overworld</h3></div>
<div class="bloc nether"><h3>Nether</h3></div>
```

Thème sombre automatique, en ne redéfinissant que les variables :

```css
@media (prefers-color-scheme: dark) {
  :root { --fond: #12141a; --texte: #e9eaf0; }
}
```

(Cette appli est construite exactement comme ça : regarde le début de sa feuille de style dans le dépôt.)

## Les transitions

Une transition anime le passage d'une valeur à une autre, par exemple au survol ou au focus :

```html essai
<style>
  .bouton {
    background: #2e7d32; color: white; border: 0; padding: 12px 20px; border-radius: 8px;
    transition: background-color 200ms ease, transform 200ms ease;
  }
  .bouton:hover, .bouton:focus-visible { background: #1b5e20; transform: translateY(-2px); }
  .bouton:active { transform: translateY(1px); }
</style>
<button class="bouton">Rejoindre le serveur</button>
```

`transition: propriété durée courbe;` On peut lister plusieurs propriétés séparées par des virgules. Les plus fluides à animer sont `transform` et `opacity` : le navigateur n'a pas à recalculer la mise en page.

Animations plus complexes : `@keyframes` + `animation` (pour un chargement qui tourne, par exemple). Respecte `prefers-reduced-motion` : certaines personnes ont des nausées avec les animations.

```css
@media (prefers-reduced-motion: reduce) {
  * { transition: none !important; animation: none !important; }
}
```

## Méthode de travail

1. Construis d'abord pour 360 px de large.
2. Élargis la fenêtre (ou tourne le téléphone) jusqu'à ce que ce soit moche : c'est là que tu poses un point de rupture (`min-width`), pas à une taille d'appareil précise.
3. Teste avec le zoom texte du téléphone au maximum.
4. Sur ordinateur, le mode « appareil » des outils de développement (F12 puis Ctrl+Maj+M) simule n'importe quel écran.

=== exercice css-05-e1 | Mobile d'abord
type: dom
Écris le CSS en **mobile d'abord** pour `.colonnes` :
- de base : une grille d'**une seule colonne**, avec `12px` d'espace ;
- à partir de `600px` de large : **deux colonnes** égales ;
- à partir de `900px` : **trois colonnes** égales.
--- html
<div class="colonnes">
  <section>Règles</section>
  <section>Mods</section>
  <section>Événements</section>
</div>
--- css
* { box-sizing: border-box; }
body { margin: 0; padding: 8px; }
section { background: #e8f5e9; padding: 14px; border-radius: 8px; }
--- depart
.colonnes {
  display: grid;
  grid-template-columns: 1fr 1fr;
}
--- tests
const ncols = () => style(".colonnes", "grid-template-columns").split(" ").length
await largeur(400)
egal(ncols(), 1, "1 colonne sur 400 px")
egal(style(".colonnes", "row-gap"), "12px", "gap de 12px")
await largeur(700)
egal(ncols(), 2, "2 colonnes sur 700 px")
await largeur(1000)
egal(ncols(), 3, "3 colonnes sur 1000 px")
--- solution
.colonnes {
  display: grid;
  gap: 12px;
}
@media (min-width: 600px) {
  .colonnes { grid-template-columns: 1fr 1fr; }
}
@media (min-width: 900px) {
  .colonnes { grid-template-columns: repeat(3, 1fr); }
}
--- indice
La règle de base ne définit pas de colonnes : une grille a une seule colonne par défaut.
--- indice
`@media (min-width: 600px) { .colonnes { … } }`, puis la même chose pour 900 px, écrite après.
===

=== exercice css-05-e2 | Thèmes avec des variables
type: dom
1. Sur `:root`, déclare `--accent` valant `#2e7d32` et `--fond` valant `#f1f8e9`.
2. Utilise-les : `.bloc` a pour fond `var(--fond)` ; les `h3` ont pour couleur `var(--accent)` ; `.bouton` a pour fond `var(--accent)`.
3. Dans `.nether`, redéfinis `--accent` en `#c62828` et `--fond` en `#ffebee`.

Ne mets **aucune couleur en dur** ailleurs que dans les déclarations de variables.
--- html
<div class="bloc"><h3>Overworld</h3><button class="bouton">Y aller</button></div>
<div class="bloc nether"><h3>Nether</h3><button class="bouton">Y aller</button></div>
--- css
.bloc { padding: 10px; margin: 6px 0; }
.bouton { color: white; border: 0; padding: 8px 12px; }
--- depart
.bloc { background: #f1f8e9; }
h3 { color: #2e7d32; }
--- tests
egal(win.getComputedStyle(doc.documentElement).getPropertyValue("--accent").trim().toLowerCase(), "#2e7d32", "--accent déclarée sur :root")
egal(style(".bloc:not(.nether) h3", "color"), "rgb(46, 125, 50)", "titre Overworld vert")
egal(style(".bloc:not(.nether)", "background-color"), "rgb(241, 248, 233)", "fond Overworld")
egal(style(".bloc:not(.nether) .bouton", "background-color"), "rgb(46, 125, 50)", "bouton Overworld vert")
egal(style(".nether h3", "color"), "rgb(198, 40, 40)", "titre Nether rouge")
egal(style(".nether", "background-color"), "rgb(255, 235, 238)", "fond Nether")
egal(style(".nether .bouton", "background-color"), "rgb(198, 40, 40)", "bouton Nether rouge")
--- solution
:root {
  --accent: #2e7d32;
  --fond: #f1f8e9;
}
.nether {
  --accent: #c62828;
  --fond: #ffebee;
}
.bloc { background: var(--fond); }
h3 { color: var(--accent); }
.bouton { background: var(--accent); }
--- indice
Déclaration : `:root { --accent: #2e7d32; }` ; lecture : `color: var(--accent);`.
--- indice
Le thème Nether ne redéfinit que les variables : `.nether { --accent: …; --fond: …; }`. Les autres règles restent les mêmes.
===

=== exercice css-05-e3 | Titre fluide et bouton animé
type: dom
- Le `h1` a une taille fluide : `clamp(1.5rem, 5vw, 3rem)`.
- Les images ne dépassent jamais leur conteneur (`max-width: 100%`) et gardent leurs proportions (`height: auto`).
- `.bouton` a une transition sur `background-color` de `200ms`, et au survol (`:hover`) son fond devient `#1b5e20`.
--- html
<h1>Bordeaux Craft</h1>
<img src="data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='900' height='300'%3E%3Crect width='900' height='300' fill='%234c9be8'/%3E%3C/svg%3E" alt="Bannière bleue" width="900" height="300">
<button class="bouton">Rejoindre</button>
--- css
* { box-sizing: border-box; }
body { margin: 0; padding: 10px; font-size: 16px; }
.bouton { background: #2e7d32; color: white; border: 0; padding: 10px 16px; }
--- depart
h1 { font-size: 3rem; }
--- tests
await largeur(300)
egal(style("h1", "font-size"), "24px", "sur un petit écran : 1.5rem minimum (24px)")
await largeur(1200)
egal(style("h1", "font-size"), "48px", "sur un grand écran : 3rem maximum (48px)")
await largeur(700)
const fs = parseFloat(style("h1", "font-size"))
ok(fs > 24 && fs < 48, "entre les deux, la taille suit la largeur (" + fs + "px)")
await largeur(400)
const img = $("img").getBoundingClientRect(), body = doc.body.getBoundingClientRect()
ok(img.width <= body.width - 20 + 0.5, "l'image ne dépasse pas")
ok(Math.abs(img.width / img.height - 3) < 0.05, "l'image garde ses proportions")
ok(/background-color/.test(style(".bouton", "transition-property")) && style(".bouton", "transition-duration") === "0.2s", "transition background-color 200ms")
const survol = [...doc.styleSheets].some(f => { try { return [...f.cssRules].some(r => r.selectorText && /\.bouton:hover/.test(r.selectorText) && /27, 94, 32|#1b5e20/i.test(r.style.backgroundColor + r.cssText)) } catch (e) { return false } })
ok(survol, "règle .bouton:hover avec le fond #1b5e20")
--- solution
h1 {
  font-size: clamp(1.5rem, 5vw, 3rem);
}
img {
  max-width: 100%;
  height: auto;
}
.bouton {
  transition: background-color 200ms;
}
.bouton:hover {
  background: #1b5e20;
}
--- indice
`clamp(MIN, IDÉAL, MAX)` : ici `clamp(1.5rem, 5vw, 3rem)`.
--- indice
L'image a des attributs `width` et `height` : sans `height: auto`, elle serait écrasée en largeur mais garderait 300 px de haut.
--- indice
`transition: background-color 200ms;` sur `.bouton`, et une règle séparée `.bouton:hover { … }`.
===

=== quiz
? En mobile d'abord, quelle condition utilise-t-on surtout ?
+ `min-width`
- `max-width`
- `orientation`
> On part du petit écran et on ajoute des règles quand l'écran s'élargit.

? Sans la balise meta viewport, que se passe-t-il sur téléphone ?
+ La page est affichée comme sur un écran de 980 px, et les media queries mobiles ne se déclenchent pas
- Rien de particulier
- La page ne s'affiche pas
> Le viewport dit au navigateur mobile d'utiliser la vraie largeur de l'écran.

? Que vaut `clamp(16px, 10vw, 40px)` sur un écran de 300 px ?
= 30px
> 10vw = 30 px, compris entre 16 et 40.

? Comment lire la variable `--rayon` ?
+ `var(--rayon)`
- `$rayon`
- `--rayon()`
> var() lit une propriété personnalisée.

? Pourquoi les variables CSS sont-elles idéales pour les thèmes ?
+ Elles s'héritent et peuvent être redéfinies pour une partie de la page
- Elles sont plus rapides que les couleurs normales
- Elles remplacent les media queries
> Redéfinir quelques variables suffit à changer tout un thème.

? Quelles propriétés sont les plus fluides à animer ?
+ transform et opacity
- width et height
- margin et padding
> Elles ne forcent pas le recalcul de la mise en page.
===

=== cartes
Q: Mobile first, en une phrase ?
R: CSS de base pour petit écran, puis `@media (min-width: …)` pour élargir.
Q: Image fluide ?
R: `img { max-width: 100%; height: auto; }`
Q: Taille de titre fluide bornée ?
R: `font-size: clamp(1.5rem, 5vw, 3rem);`
Q: Déclarer et lire une variable CSS ?
R: `:root { --accent: #2e7d32; }` puis `color: var(--accent);`
Q: Thème sombre automatique ?
R: `@media (prefers-color-scheme: dark) { :root { --fond: …; } }`
Q: Transition au survol ?
R: `transition: background-color 200ms;` sur l'élément + règle `:hover`.
===
