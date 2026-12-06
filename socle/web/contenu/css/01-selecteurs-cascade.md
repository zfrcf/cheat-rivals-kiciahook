---
id: css-01
langage: css
ordre: 1
titre: Sélecteurs, cascade et couleurs
resume: Cibler les bons éléments, comprendre qui gagne quand deux règles se contredisent, manier couleurs, polices et unités.
duree: 40
objectifs: écrire une règle CSS et la relier à une page; utiliser les sélecteurs de type, classe, id, descendant et pseudo-classe; prédire le résultat de la cascade avec la spécificité; exprimer une couleur en hex, rgb et hsl; choisir entre px, rem, em et %
---
## Une règle CSS

CSS (*Cascading Style Sheets*) décrit l'**apparence** d'une page. Une règle a toujours cette forme :

```css
h1 {
  color: #2e7d32;
  font-size: 2rem;
}
```

- `h1` : le **sélecteur** (à qui s'applique la règle) ;
- `color: #2e7d32;` : une **déclaration** = une **propriété** + une **valeur**, terminée par `;`.

Trois façons de relier du CSS à une page :

```html
<link rel="stylesheet" href="style.css">     <!-- fichier séparé : la bonne méthode -->
<style> h1 { color: green; } </style>        <!-- dans le <head> : pratique pour tester -->
<h1 style="color: green">…</h1>              <!-- attribut style : à éviter -->
```

Un fichier séparé sert à toutes les pages du site et se met en cache : on le change une fois, tout le site suit.

## Les sélecteurs

```html essai
<style>
  p { color: #555; }                    /* type : tous les <p> */
  .alerte { color: #c62828; }           /* classe : tous les éléments class="alerte" */
  #titre { text-transform: uppercase; } /* id : l'élément id="titre" */
  nav a { text-decoration: none; }      /* descendant : les <a> à l'intérieur d'un <nav> */
  h2, h3 { font-family: Georgia, serif; } /* groupe : h2 ET h3 */
  a:hover { text-decoration: underline; } /* pseudo-classe : au survol */
  li:nth-child(odd) { background: #eef; } /* 1er, 3e, 5e… élément */
</style>
<h1 id="titre">Serveur</h1>
<nav><a href="#">Accueil</a> · <a href="#">Règles</a></nav>
<h2>Annonce</h2>
<p>Mise à jour ce soir.</p>
<p class="alerte">Redémarrage à 22 h.</p>
<ul><li>Sodium</li><li>Iris</li><li>Lithium</li></ul>
```

| Sélecteur | Cible |
|---|---|
| `p` | tous les éléments `p` |
| `.carte` | tous les éléments avec la classe `carte` |
| `#menu` | l'élément avec `id="menu"` |
| `nav a` | les `a` **descendants** d'un `nav` (à n'importe quelle profondeur) |
| `ul > li` | les `li` **enfants directs** d'un `ul` |
| `a.actif` | les `a` qui ont **aussi** la classe `actif` (pas d'espace !) |
| `input[type="email"]` | sélecteur d'**attribut** |
| `*` | tout |

Pseudo-classes courantes : `:hover` (survol), `:focus-visible` (focus clavier), `:active` (pendant l'appui), `:first-child`, `:last-child`, `:nth-child(2n)`, `:not(.actif)`, `:checked`, `:disabled`.

Un élément peut avoir **plusieurs classes** : `class="carte importante"`. Les classes sont l'outil de base : on style presque tout par classe, rarement par id.

## La cascade : qui gagne ?

Quand deux règles donnent une valeur différente à la même propriété du même élément, le navigateur départage dans cet ordre :

1. **Importance** : `!important` gagne (à éviter : c'est une rustine qui en appelle d'autres).
2. **Spécificité** : le sélecteur le plus précis gagne.
3. **Ordre** : à spécificité égale, la **dernière** règle écrite gagne.

La spécificité se compte en trois colonnes **(id, classe, type)** :

| Sélecteur | Spécificité |
|---|---|
| `p` | (0, 0, 1) |
| `nav a` | (0, 0, 2) |
| `.note` | (0, 1, 0) |
| `p.note` | (0, 1, 1) |
| `#cle` | (1, 0, 0) |
| attribut `style="…"` | bat tous les sélecteurs |

On compare colonne par colonne, de gauche à droite : **une seule classe bat dix balises**, un id bat cent classes.

```html essai
<style>
  .note { color: blue; }
  p { color: gray; }          /* écrite après, mais moins spécifique : perd */
  p.note { color: green; }    /* plus spécifique que .note : gagne */
</style>
<p class="note">De quelle couleur suis-je ?</p>
```

### L'héritage

Certaines propriétés passent du parent aux enfants : surtout celles du **texte** (`color`, `font-family`, `font-size`, `line-height`, `text-align`). D'autres non : `margin`, `padding`, `border`, `background`, `width`. C'est pourquoi on règle la police une seule fois sur `body`.

## Les couleurs

```css
color: #2e7d32;               /* hexadécimal : rouge, vert, bleu de 00 à ff */
color: #2e7d3280;             /* + transparence (80 ≈ 50 %) */
color: rgb(46 125 50);        /* rouge, vert, bleu de 0 à 255 */
color: rgb(46 125 50 / 0.5);  /* + opacité */
color: hsl(123 46% 34%);      /* teinte (0-360°), saturation, luminosité */
color: tomato;                /* une des ~140 couleurs nommées */
```

`hsl` est le plus pratique pour créer une palette : on garde la teinte et on joue sur la luminosité pour une version plus claire ou plus foncée.

Contraste : un texte doit se lire facilement sur son fond. Gris clair sur blanc, c'est joli et illisible au soleil sur un téléphone.

## Le texte et les unités

```css
body {
  font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
  font-size: 1rem;
  line-height: 1.5;
}
h1 { font-size: 2rem; font-weight: 700; text-align: center; }
```

`font-family` donne une **liste** : le navigateur prend la première police disponible ; on termine par une famille générique (`sans-serif`, `serif`, `monospace`).

| Unité | Relative à | Usage |
|---|---|---|
| `px` | rien (pixel CSS) | bordures, petits détails |
| `rem` | taille de police de la racine (16 px par défaut) | tailles de texte, espacements |
| `em` | taille de police de l'élément lui-même | espacement proportionnel au texte |
| `%` | le parent | largeurs |
| `vw` / `vh` | 1 % de la largeur / hauteur de la fenêtre | grandes zones |

Préfère `rem` pour les tailles de texte : si l'utilisateur agrandit la police de son téléphone, ta page suit. `line-height: 1.5` (sans unité) est un multiple de la taille du texte, recommandé pour la lisibilité.

=== exercice css-01-e1 | Premiers sélecteurs
type: dom
Écris le CSS pour que :
- tous les `h1` soient de couleur `#2e7d32` ;
- les éléments de classe `alerte` aient un fond `#ffebee` ;
- l'élément d'id `version` soit en gras (`font-weight: bold`) ;
- les liens **du menu** (`nav`) ne soient pas soulignés (`text-decoration: none`), mais les autres liens ne changent pas.
--- html
<nav><a href="#">Accueil</a> <a href="#">Règles</a></nav>
<h1>Bordeaux Craft</h1>
<p>Version : <span id="version">1.21.4</span></p>
<p class="alerte">Redémarrage à 22 h.</p>
<p>Voir le <a class="ext" href="#">wiki</a>.</p>
--- depart
/* Ton CSS ici */
--- tests
egal(style("h1", "color"), "rgb(46, 125, 50)", "h1 en #2e7d32")
egal(style(".alerte", "background-color"), "rgb(255, 235, 238)", "fond de .alerte en #ffebee")
egal(style("#version", "font-weight"), "700", "#version en gras")
ok($$("nav a").every(a => style(a, "text-decoration-line") === "none"), "liens du nav non soulignés")
egal(style("a.ext", "text-decoration-line"), "underline", "le lien hors du nav reste souligné")
--- solution
h1 { color: #2e7d32; }
.alerte { background-color: #ffebee; }
#version { font-weight: bold; }
nav a { text-decoration: none; }
--- indice
Classe : `.alerte { … }` ; id : `#version { … }` ; descendant : `nav a { … }`.
===

=== exercice css-01-e2 | Duel de spécificité
type: dom
La page utilise une feuille fixe (voir « CSS de la page »), que tu ne peux pas modifier. **Ta feuille est chargée après elle.** Sans `!important` et sans toucher au HTML, fais en sorte que :
- les paragraphes de classe `note` soient bleus `#1565c0` ;
- le paragraphe d'id `cle` soit vert `#2e7d32` ;
- les autres paragraphes restent rouges.

Le code de départ ne marche pas : comprends pourquoi avant de corriger.
--- html
<main>
  <p>Paragraphe normal.</p>
  <p class="note">Une note.</p>
  <p class="note" id="cle">La note clé.</p>
</main>
--- css
main p { color: #c62828; }
main .note { color: #6a1b9a; }
--- depart
.note { color: #1565c0; }
--- tests
egal(style("main p:not(.note)", "color"), "rgb(198, 40, 40)", "le paragraphe normal reste rouge")
egal(style(".note:not(#cle)", "color"), "rgb(21, 101, 192)", ".note est bleue")
egal(style("#cle", "color"), "rgb(46, 125, 50)", "#cle est verte")
--- solution
main .note { color: #1565c0; }
#cle { color: #2e7d32; }
--- indice
Compte les spécificités : `.note` vaut (0, 1, 0) et `main .note` vaut (0, 1, 1). Qui gagne ?
--- indice
À spécificité **égale**, la dernière règle écrite gagne, et ta feuille est chargée après : `main .note { … }` suffit.
--- indice
Pour `#cle`, un id (1, 0, 0) bat tout le reste.
===

=== exercice css-01-e3 | Typographie lisible
type: dom
Mets en forme le texte :
- sur `body` : police `system-ui, sans-serif`, interligne `1.6` (sans unité) ;
- les `h1` : taille `2rem`, centrés, en majuscules (`text-transform`) ;
- la classe `discret` : couleur `hsl(0 0% 40%)` et taille `0.875rem`.
--- html
<h1>Règles du serveur</h1>
<p>Respecte les autres joueurs et leurs constructions.</p>
<p class="discret">Dernière mise à jour : décembre.</p>
--- depart
body {
}
--- tests
ok(/system-ui/.test(style("body", "font-family")), "body : police system-ui")
egal(style("p", "line-height"), (16 * 1.6) + "px", "interligne 1.6 hérité par les paragraphes")
egal(style("h1", "font-size"), "32px", "h1 : 2rem = 32px")
egal(style("h1", "text-align"), "center", "h1 centré")
egal(style("h1", "text-transform"), "uppercase", "h1 en majuscules")
egal(style(".discret", "color"), "rgb(102, 102, 102)", ".discret : hsl(0 0% 40%)")
egal(style(".discret", "font-size"), "14px", ".discret : 0.875rem = 14px")
--- solution
body {
  font-family: system-ui, sans-serif;
  line-height: 1.6;
}
h1 {
  font-size: 2rem;
  text-align: center;
  text-transform: uppercase;
}
.discret {
  color: hsl(0 0% 40%);
  font-size: 0.875rem;
}
--- indice
`line-height` se met sur `body` : les paragraphes en héritent.
--- indice
`text-transform: uppercase;` et `text-align: center;`.
===

=== quiz
? Quel sélecteur cible les éléments qui ont la classe `carte` ?
+ `.carte`
- `#carte`
- `carte`
> Point = classe, dièse = id, rien = type de balise.

? Que cible `nav a` ?
+ Les liens situés n'importe où à l'intérieur d'un `nav`
- Les `nav` et les `a`
- Les liens qui ont la classe nav
> L'espace est le combinateur « descendant ». La virgule ferait un groupe.

? Quelle règle gagne : `p.note` ou `.note`, écrites dans cet ordre ?
+ `p.note`
- `.note`, car elle est écrite après
> (0,1,1) bat (0,1,0) ; l'ordre ne départage qu'à spécificité égale.

? Laquelle de ces propriétés n'est PAS héritée ?
- `color`
- `font-family`
+ `padding`
> Les propriétés de texte s'héritent ; celles de la boîte, non.

? Combien de pixels vaut `1.5rem` avec les réglages par défaut ?
= 24
> 1rem = 16 px par défaut.

? Que vaut `#ff0000` ?
+ Rouge
- Vert
- Bleu
> Les deux premiers chiffres hexadécimaux sont le rouge, au maximum (ff).
===

=== cartes
Q: Anatomie d'une règle CSS ?
R: `sélecteur { propriété: valeur; }`
Q: Ordre de la cascade ?
R: Importance, puis spécificité, puis ordre d'écriture (la dernière gagne).
Q: Spécificité de `#a .b p` ?
R: (1, 1, 1)
Q: Différence `nav a` / `nav > a` ?
R: Descendant à n'importe quelle profondeur / enfant direct.
Q: rem vs em ?
R: rem : relatif à la police de la racine (html) ; em : relatif à la police de l'élément.
Q: Propriétés héritées ?
R: Surtout celles du texte : color, font-*, line-height, text-align. Pas margin, padding, border, background.
===
