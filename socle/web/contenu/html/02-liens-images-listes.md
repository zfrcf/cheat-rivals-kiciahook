---
id: html-02
langage: html
ordre: 2
titre: Liens, images et listes
resume: Relier les pages entre elles, afficher des images accessibles, organiser l'information en listes.
duree: 35
objectifs: créer des liens absolus, relatifs et vers une ancre; ouvrir un lien dans un nouvel onglet en sécurité; insérer une image avec un texte alternatif utile; choisir entre ul, ol et dl; imbriquer des listes
---
## Les liens : `<a href>`

Le « H » de HTML, c'est l'**hypertexte** : des documents reliés par des liens.

```html essai
<p>Télécharge <a href="https://fabricmc.net/use/installer/">l'installeur Fabric</a>.</p>
<p>Voir aussi la <a href="regles.html">page des règles</a>.</p>
<p><a href="#faq">Aller à la FAQ</a></p>
<p><a href="mailto:admin@exemple.fr">Écrire à l'admin</a></p>
<h2 id="faq">FAQ</h2>
<p>Les questions fréquentes…</p>
```

Trois sortes d'adresses dans `href` :

| Sorte | Exemple | Va vers |
|---|---|---|
| **absolue** | `https://fabricmc.net/` | un autre site |
| **relative** | `regles.html`, `docs/install.html`, `../index.html` | un fichier du même site, à partir du dossier de la page actuelle (`..` = dossier parent) |
| **ancre** | `#faq` | l'élément de la page qui a `id="faq"` |

Un `id` doit être **unique** dans la page.

### Ouvrir dans un nouvel onglet

```html
<a href="https://modrinth.com" target="_blank" rel="noopener">Modrinth</a>
```

`target="_blank"` ouvre un nouvel onglet. `rel="noopener"` empêche la page ouverte de manipuler la tienne (les navigateurs récents le font d'office, mais l'écrire reste une bonne habitude). Ne l'utilise pas partout : c'est à l'utilisateur de choisir où s'ouvre un lien, sauf vraie raison.

### Un bon texte de lien

« Cliquez ici » est un mauvais lien : sorti de son contexte (un lecteur d'écran peut lister tous les liens d'une page), il ne veut rien dire. Le texte du lien doit dire **où il mène** : « l'installeur Fabric ».

## Les images : `<img>`

```html essai
<img src="https://picsum.photos/id/1018/320/180" alt="Montagnes enneigées au-dessus d'une forêt" width="320" height="180">
```

| Attribut | Rôle |
|---|---|
| `src` | chemin de l'image (mêmes règles que `href`) |
| `alt` | **texte alternatif** : lu par les lecteurs d'écran, affiché si l'image ne charge pas, utilisé par les moteurs de recherche |
| `width` / `height` | dimensions réelles : le navigateur réserve la place et la page ne « saute » pas pendant le chargement |

Écrire un bon `alt` :

- décris ce que l'image **apporte**, pas « image de… » ;
- une image purement décorative reçoit `alt=""` (vide, mais présent) : le lecteur d'écran la saute ;
- un `alt` absent est une erreur : le lecteur d'écran lit alors le nom du fichier.

Formats courants : **JPEG** pour les photos, **PNG** pour la transparence et les captures, **WebP / AVIF** plus légers, **SVG** pour les logos et icônes (vectoriel, net à toutes les tailles).

### Image avec légende

```html essai
<figure>
  <img src="https://picsum.photos/id/1043/320/200" alt="Lac entouré de sapins" width="320" height="200">
  <figcaption>Le spawn du serveur, version 2026.</figcaption>
</figure>
```

## Les listes

```html essai
<h3>Mods conseillés</h3>
<ul>
  <li>Sodium</li>
  <li>Iris</li>
  <li>Mod Menu</li>
</ul>

<h3>Installation</h3>
<ol>
  <li>Installer Java 21</li>
  <li>Lancer l'installeur Fabric
    <ul>
      <li>choisir la version du jeu</li>
      <li>cocher « créer un profil »</li>
    </ul>
  </li>
  <li>Copier les mods dans <code>.minecraft/mods</code></li>
</ol>

<h3>Lexique</h3>
<dl>
  <dt>Loader</dt>
  <dd>Programme qui charge les mods au démarrage du jeu.</dd>
  <dt>Mixin</dt>
  <dd>Technique pour modifier le code du jeu sans le recopier.</dd>
</dl>
```

- `<ul>` : liste **non ordonnée** (l'ordre n'a pas de sens) ;
- `<ol>` : liste **ordonnée** (étapes, classement) ; `start="5"` ou `reversed` changent la numérotation ;
- `<li>` : un élément de liste, seul enfant autorisé de `ul` et `ol` ;
- `<dl>`, `<dt>`, `<dd>` : liste de **définitions** (terme, puis explication).

Une sous-liste se place **à l'intérieur** d'un `<li>`, jamais directement dans le `<ul>`.

> Les menus de navigation des sites sont presque toujours des `<ul>` de liens : c'est une liste de destinations. Le CSS se charge ensuite de les aligner horizontalement.

=== exercice html-02-e1 | Menu avec ancres
type: dom
Crée en haut de la page un menu : une liste `ul` de trois liens qui mènent aux sections `#regles`, `#mods` et `#contact`, avec les textes `Règles`, `Mods` et `Contact`.

Puis donne à chaque `h2` l'`id` correspondant pour que les liens fonctionnent.
--- depart
<ul>
  <li>Règles</li>
  <li>Mods</li>
  <li>Contact</li>
</ul>
<h2>Règles</h2>
<p>Pas de triche.</p>
<h2>Mods</h2>
<p>Fabric uniquement.</p>
<h2>Contact</h2>
<p>Sur Discord.</p>
--- tests
const liens = $$("ul li a")
egal(liens.length, 3, "trois liens dans la liste")
egal(liens.map(a => a.getAttribute("href")), ["#regles", "#mods", "#contact"], "les href des liens")
egal(liens.map(a => a.textContent.trim()), ["Règles", "Mods", "Contact"], "les textes des liens")
for (const id of ["regles", "mods", "contact"]) {
  const cible = doc.getElementById(id)
  ok(cible && cible.tagName === "H2", "un h2 avec id=" + id)
}
--- solution
<ul>
  <li><a href="#regles">Règles</a></li>
  <li><a href="#mods">Mods</a></li>
  <li><a href="#contact">Contact</a></li>
</ul>
<h2 id="regles">Règles</h2>
<p>Pas de triche.</p>
<h2 id="mods">Mods</h2>
<p>Fabric uniquement.</p>
<h2 id="contact">Contact</h2>
<p>Sur Discord.</p>
--- indice
Un lien vers une ancre : `<a href="#regles">Règles</a>`, placé dans le `<li>`.
--- indice
La cible : `<h2 id="regles">Règles</h2>` (sans le `#` dans l'id).
===

=== exercice html-02-e2 | Image accessible et lien externe
type: dom
Complète la page :
- l'image doit avoir un texte alternatif **non vide** et des dimensions `width="320"` et `height="180"` ;
- le lien vers Modrinth doit s'ouvrir dans un **nouvel onglet**, avec `rel="noopener"` ;
- le logo décoratif (`deco.svg`) doit avoir un `alt` **vide**, pour être ignoré par les lecteurs d'écran.
--- depart
<img src="https://picsum.photos/id/1018/320/180">
<p>Les mods se trouvent sur <a href="https://modrinth.com">Modrinth</a>.</p>
<img src="deco.svg" class="deco">
--- tests
const photo = $('img[src*="picsum"]')
ok(photo && (photo.getAttribute("alt") || "").trim().length > 3, "la photo a un alt descriptif")
egal(photo && photo.getAttribute("width"), "320", "width=320")
egal(photo && photo.getAttribute("height"), "180", "height=180")
const a = $('a[href="https://modrinth.com"]')
egal(a && a.getAttribute("target"), "_blank", "target=_blank sur le lien")
ok(a && /noopener/.test(a.getAttribute("rel") || ""), "rel=noopener sur le lien")
const deco = $("img.deco")
ok(deco && deco.hasAttribute("alt") && deco.getAttribute("alt") === "", "le logo décoratif a alt=\"\"")
--- solution
<img src="https://picsum.photos/id/1018/320/180" alt="Montagnes enneigées au-dessus d'une forêt" width="320" height="180">
<p>Les mods se trouvent sur <a href="https://modrinth.com" target="_blank" rel="noopener">Modrinth</a>.</p>
<img src="deco.svg" class="deco" alt="">
--- indice
Les attributs s'ajoutent dans la balise ouvrante, séparés par des espaces : `<img src="…" alt="…" width="320" height="180">`.
--- indice
Pour une image décorative, l'attribut est présent mais vide : `alt=""`.
===

=== exercice html-02-e3 | Étapes d'installation
type: dom
Écris une liste **ordonnée** de trois étapes :
1. `Installer Java 21`
2. `Lancer l'installeur Fabric`, avec une **sous-liste non ordonnée** de deux éléments : `choisir la version` et `créer un profil`
3. `Copier les mods`
--- depart
<h2>Installation</h2>
--- tests
const ol = $("ol")
ok(ol, "une liste ol existe")
const etapes = ol ? [...ol.children] : []
egal(etapes.length, 3, "trois étapes directes dans le ol")
ok(etapes.every(e => e.tagName === "LI"), "chaque enfant du ol est un li")
const premier = (li) => li ? li.childNodes[0].textContent.trim() : ""
egal(etapes.map(premier), ["Installer Java 21", "Lancer l'installeur Fabric", "Copier les mods"], "texte des étapes")
const sous = etapes[1] && etapes[1].querySelector("ul")
ok(sous, "la sous-liste ul est DANS la 2e étape")
egal(sous ? [...sous.querySelectorAll("li")].map(e => e.textContent.trim()) : [], ["choisir la version", "créer un profil"], "éléments de la sous-liste")
--- solution
<h2>Installation</h2>
<ol>
  <li>Installer Java 21</li>
  <li>Lancer l'installeur Fabric
    <ul>
      <li>choisir la version</li>
      <li>créer un profil</li>
    </ul>
  </li>
  <li>Copier les mods</li>
</ol>
--- indice
La sous-liste se place à l'intérieur du deuxième `<li>`, juste après son texte, avant le `</li>`.
===

=== quiz
? Que fait `<a href="#faq">` ?
+ Il mène à l'élément qui a `id="faq"` dans la page
- Il ouvre le fichier faq.html
- Il ne fait rien sans JavaScript
> `#` désigne une ancre dans la page actuelle.

? Depuis `docs/install.html`, quel lien mène à `index.html` situé à la racine ?
- `index.html`
+ `../index.html`
- `/docs/index.html`
> `..` remonte d'un dossier.

? Quel `alt` pour une image purement décorative ?
+ `alt=""`
- Pas d'attribut alt
- `alt="image décorative"`
> Un alt vide dit au lecteur d'écran d'ignorer l'image ; un alt absent lui fait lire le nom du fichier.

? Pourquoi indiquer `width` et `height` sur une image ?
- Pour la compresser
+ Pour réserver sa place et éviter que la page saute au chargement
- C'est obligatoire, sinon elle ne s'affiche pas
> Le navigateur connaît le rapport largeur/hauteur avant d'avoir téléchargé l'image.

? Quelle liste pour un classement des meilleurs joueurs ?
+ `ol`
- `ul`
- `dl`
> L'ordre a un sens : liste ordonnée.

? Où se place une sous-liste ?
+ Dans un `li`
- Directement dans le `ul`, entre deux `li`
- Après le `</ul>`
> Seuls les `li` sont des enfants valides de `ul`/`ol`.
===

=== cartes
Q: Lien vers une section de la même page ?
R: `<a href="#id">` et la cible porte `id="id"`.
Q: Lien vers un autre onglet, en sécurité ?
R: `target="_blank" rel="noopener"`
Q: Trois règles d'un bon alt ?
R: Décrire ce que l'image apporte ; `alt=""` si décorative ; jamais absent.
Q: Image avec légende ?
R: `<figure><img …><figcaption>…</figcaption></figure>`
Q: ul / ol / dl ?
R: Non ordonnée / ordonnée / définitions (dt + dd).
Q: Chemin relatif vers le dossier parent ?
R: `../fichier.html`
===
