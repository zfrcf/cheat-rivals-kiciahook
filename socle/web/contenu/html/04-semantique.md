---
id: html-04
langage: html
ordre: 4
titre: Sémantique et accessibilité
resume: Choisir la balise qui a le bon sens : header, nav, main, article, footer, button… pour des pages lisibles par tous, humains et machines.
duree: 35
objectifs: découper une page avec header, nav, main, section, article, aside et footer; choisir entre button et a; nommer un bouton icône avec aria-label; utiliser time et les attributs utiles; vérifier l'accessibilité d'une page
---
## La « soupe de div »

On peut construire une page entière avec des `<div>` et des `<span>` (conteneurs **sans aucun sens**) et du CSS. Elle aura l'air correcte… pour les yeux. Mais :

- un lecteur d'écran ne sait pas où est le menu ni où commence le contenu ;
- un moteur de recherche ne sait pas ce qui est important ;
- le mode lecture du navigateur ne trouve pas l'article ;
- toi, dans six mois, tu ne t'y retrouves plus.

Les balises **sémantiques** disent le rôle de chaque zone.

## Les zones d'une page

```html essai
<header>
  <h1>Serveur Bordeaux Craft</h1>
  <nav aria-label="Menu principal">
    <ul>
      <li><a href="#actus">Actus</a></li>
      <li><a href="#regles">Règles</a></li>
    </ul>
  </nav>
</header>

<main>
  <section id="actus">
    <h2>Actualités</h2>
    <article>
      <h3>Passage en 1.21.4</h3>
      <p>Publié le <time datetime="2026-11-28">28 novembre</time>.</p>
      <p>Le serveur passe à la nouvelle version ce week-end.</p>
    </article>
  </section>
  <aside>
    <h2>Joueurs connectés</h2>
    <p>12 / 40</p>
  </aside>
</main>

<footer>
  <p>Serveur non officiel, non affilié à Mojang.</p>
</footer>
```

| Balise | Rôle |
|---|---|
| `<header>` | en-tête (de la page, ou d'un article) : logo, titre, menu |
| `<nav>` | un bloc de **liens de navigation** principaux |
| `<main>` | le contenu principal, **un seul** par page |
| `<section>` | une partie thématique, avec son propre titre |
| `<article>` | un contenu autonome, qui aurait du sens seul (billet, fiche produit, commentaire) |
| `<aside>` | contenu annexe (encadré, barre latérale) |
| `<footer>` | pied (de la page ou d'un article) : mentions, contact |
| `<time datetime="…">` | une date lisible par les machines |

Les lecteurs d'écran proposent ces zones comme des **repères** : « aller au contenu principal », « aller à la navigation ». Une seule balise `<main>` bien placée rend une page bien plus utilisable.

`<div>` reste utile : quand tu as besoin d'un conteneur **uniquement pour la mise en page** (regrouper pour le CSS), sans sens particulier.

## Bouton ou lien ?

La règle est simple :

- **`<a href>`** : on **va** quelque part (une autre page, une ancre) ;
- **`<button>`** : on **fait** quelque chose (envoyer, ouvrir un menu, lancer une action JavaScript).

Ne fais jamais un « bouton » avec une `<div>` cliquable :

```html
<div onclick="lancer()">Lancer</div>         <!-- mauvais -->
<button type="button" onclick="lancer()">Lancer</button>   <!-- bon -->
```

Le vrai `<button>` est gratuitement : atteignable au clavier (touche Tab), activable avec Entrée et Espace, annoncé « bouton » par les lecteurs d'écran. La `<div>` n'a rien de tout ça.

`type="button"` est important hors d'un formulaire d'envoi : par défaut, un bouton placé dans un `<form>` **envoie** le formulaire.

## Nommer ce qui n'a pas de texte

Un bouton qui ne contient qu'une icône n'a pas de nom pour un lecteur d'écran. On lui en donne un avec `aria-label` :

```html essai
<button type="button" aria-label="Fermer">✕</button>
<button type="button" aria-label="Rechercher">🔍</button>
```

ARIA (*Accessible Rich Internet Applications*) est un ensemble d'attributs qui complètent le HTML. Première règle d'ARIA : **si une balise HTML native fait le travail, utilise-la** plutôt qu'un attribut ARIA. `aria-label` sert surtout à nommer ce qui n'a pas de texte visible.

## Quelques balises de sens utiles

| Balise | Sens |
|---|---|
| `<abbr title="Application Programming Interface">API</abbr>` | abréviation |
| `<code>`, `<pre>`, `<kbd>` | code, bloc de code préformaté, touche du clavier |
| `<blockquote>`, `<q>`, `<cite>` | citation longue, courte, titre d'œuvre |
| `<mark>` | texte surligné (résultat de recherche) |
| `<details><summary>` | bloc dépliable, sans JavaScript |

```html essai
<p>Appuie sur <kbd>F3</kbd> pour afficher les coordonnées.</p>
<details>
  <summary>Pourquoi mon jeu plante au lancement ?</summary>
  <p>Souvent une version de Java trop ancienne, ou deux mods incompatibles.</p>
</details>
```

## Vérifier l'accessibilité

Liste de contrôle rapide pour chaque page :

1. `<html lang="fr">` et un `<title>` parlant.
2. Un seul `<h1>`, des titres sans saut de niveau.
3. Un `<main>` ; menus dans `<nav>`.
4. Chaque image a un `alt` (vide si décorative).
5. Chaque champ de formulaire a un `<label>`.
6. Les actions sont des `<button>`, les destinations des `<a>`.
7. Tout est utilisable **au clavier seul** (essaie avec Tab sur ordinateur).
8. Le texte reste lisible quand on zoome à 200 %.

Sur ordinateur, l'outil **Lighthouse** (F12 → onglet Lighthouse) note l'accessibilité d'une page et liste les problèmes.

=== exercice html-04-e1 | Sortir de la soupe de div
type: dom
Remplace les `div` par les balises sémantiques qui conviennent, **en gardant les classes** :
- `div.entete` → `header` ;
- `div.menu` → `nav` ;
- `div.contenu` → `main` ;
- chaque `div.billet` → `article` ;
- `div.pied` → `footer`.
--- depart
<div class="entete">
  <h1>Bordeaux Craft</h1>
  <div class="menu"><a href="#">Accueil</a> <a href="#regles">Règles</a></div>
</div>
<div class="contenu">
  <div class="billet"><h2>Mise à jour 1.21.4</h2><p>Ce week-end.</p></div>
  <div class="billet"><h2>Concours de build</h2><p>Thème : château.</p></div>
</div>
<div class="pied"><p>Serveur non officiel.</p></div>
--- tests
const tag = (s) => $(s) ? $(s).tagName.toLowerCase() : "absent"
egal(tag(".entete"), "header", ".entete est un header")
egal(tag(".menu"), "nav", ".menu est un nav")
egal(tag(".contenu"), "main", ".contenu est un main")
egal($$(".billet").map(e => e.tagName.toLowerCase()), ["article", "article"], "les deux billets sont des article")
egal(tag(".pied"), "footer", ".pied est un footer")
ok($("header nav"), "le nav est dans le header")
egal($$("main").length, 1, "un seul main")
egal($$("div").length, 0, "plus aucune div")
--- solution
<header class="entete">
  <h1>Bordeaux Craft</h1>
  <nav class="menu"><a href="#">Accueil</a> <a href="#regles">Règles</a></nav>
</header>
<main class="contenu">
  <article class="billet"><h2>Mise à jour 1.21.4</h2><p>Ce week-end.</p></article>
  <article class="billet"><h2>Concours de build</h2><p>Thème : château.</p></article>
</main>
<footer class="pied"><p>Serveur non officiel.</p></footer>
--- indice
Change à la fois la balise ouvrante **et** la balise fermante : `<div class="entete">…</div>` devient `<header class="entete">…</header>`.
===

=== exercice html-04-e2 | De vrais boutons
type: dom
Cette barre d'outils est inaccessible au clavier. Corrige-la :
- les deux `div` cliquables deviennent des `button` avec `type="button"` (garde leurs `onclick` et leurs classes) ;
- le bouton qui ne contient que `✕` reçoit `aria-label="Fermer"` ;
- le texte `Aide` mène vers la page `aide.html` : c'est un **lien**, pas un bouton.
--- depart
<div class="barre">
  <div class="sauver" onclick="console.log('sauvé')">Sauvegarder</div>
  <div class="fermer" onclick="console.log('fermé')">✕</div>
  <span class="aide" onclick="location.href='aide.html'">Aide</span>
</div>
--- tests
const sauver = $(".sauver"), fermer = $(".fermer"), aide = $(".aide")
egal(sauver && sauver.tagName, "BUTTON", ".sauver est un button")
egal(fermer && fermer.tagName, "BUTTON", ".fermer est un button")
ok(sauver && sauver.getAttribute("type") === "button" && fermer && fermer.getAttribute("type") === "button", "type=\"button\" sur les deux")
egal(fermer && fermer.getAttribute("aria-label"), "Fermer", "aria-label=\"Fermer\" sur le bouton ✕")
egal(aide && aide.tagName, "A", ".aide est un lien a")
egal(aide && aide.getAttribute("href"), "aide.html", "le lien mène à aide.html")
clic(".sauver"); clic(".fermer")
egal(sortie(), "sauvé\nfermé", "les clics fonctionnent toujours")
--- solution
<div class="barre">
  <button type="button" class="sauver" onclick="console.log('sauvé')">Sauvegarder</button>
  <button type="button" class="fermer" aria-label="Fermer" onclick="console.log('fermé')">✕</button>
  <a class="aide" href="aide.html">Aide</a>
</div>
--- indice
`<div class="sauver" onclick="…">` devient `<button type="button" class="sauver" onclick="…">`, et `</div>` devient `</button>`.
--- indice
Pour Aide, plus besoin de `onclick` : `<a class="aide" href="aide.html">Aide</a>`.
===

=== exercice html-04-e3 | Un article complet
type: dom
Écris un `article` qui contient, dans cet ordre :
- un `header` avec un `h2` : `Concours de build` et un paragraphe contenant une date `time` dont l'attribut `datetime` vaut `2026-12-20` ;
- un paragraphe de texte (libre) ;
- un bloc `details` dont le `summary` vaut `Règlement` et qui contient au moins un paragraphe.
--- depart
<main>
</main>
--- tests
const art = $("main article")
ok(art, "un article dans le main")
const h = art && art.querySelector("header h2")
egal(h && h.textContent.trim(), "Concours de build", "h2 dans le header de l'article")
const t = art && art.querySelector("header time")
egal(t && t.getAttribute("datetime"), "2026-12-20", "time avec datetime=2026-12-20 dans le header")
const enfants = art ? [...art.children].map(e => e.tagName) : []
ok(enfants[0] === "HEADER", "le header est le premier enfant de l'article")
ok(enfants.includes("P"), "un paragraphe de texte dans l'article")
const d = art && art.querySelector("details")
egal(d && d.querySelector("summary") && d.querySelector("summary").textContent.trim(), "Règlement", "summary « Règlement »")
ok(d && d.querySelector("p"), "un paragraphe dans le details")
--- solution
<main>
  <article>
    <header>
      <h2>Concours de build</h2>
      <p>Clôture le <time datetime="2026-12-20">20 décembre</time>.</p>
    </header>
    <p>Construisez le plus beau château du serveur.</p>
    <details>
      <summary>Règlement</summary>
      <p>Une participation par joueur, en survie uniquement.</p>
    </details>
  </article>
</main>
--- indice
Un `header` peut appartenir à un article : il se place à l'intérieur de `<article>`.
--- indice
`<time datetime="2026-12-20">20 décembre</time>` : la machine lit l'attribut, l'humain lit le texte.
===

=== quiz
? Combien de `<main>` par page ?
= 1
> Le contenu principal est unique.

? Pour ouvrir un menu en JavaScript, on utilise…
+ `<button type="button">`
- `<a href="#">`
- `<div onclick>`
> On fait une action : c'est un bouton.

? Que gagne-t-on avec `<button>` par rapport à une `<div>` cliquable ?
+ Le focus clavier, l'activation par Entrée/Espace et l'annonce « bouton »
- Rien, c'est seulement plus court à écrire
- Un style plus joli
> Tout ça est gratuit avec la bonne balise.

? À quoi sert `aria-label` sur un bouton ✕ ?
+ À lui donner un nom lisible par les lecteurs d'écran
- À afficher une info-bulle
- À changer son style
> Sans texte visible, le bouton n'a pas de nom accessible.

? Un billet de blog qui a du sens seul se met dans…
+ `article`
- `aside`
- `section`
> `article` = contenu autonome, réutilisable ailleurs.

? Dans un formulaire, un `<button>` sans attribut `type`…
+ envoie le formulaire
- ne fait rien
- vide le formulaire
> Le type par défaut est `submit`.
===

=== cartes
Q: Zones sémantiques d'une page ?
R: `header`, `nav`, `main` (un seul), `section`, `article`, `aside`, `footer`.
Q: Lien ou bouton ?
R: `<a href>` pour aller quelque part ; `<button>` pour faire une action.
Q: Bouton avec seulement une icône ?
R: `<button type="button" aria-label="Fermer">✕</button>`
Q: Première règle d'ARIA ?
R: Si une balise HTML native fait le travail, l'utiliser plutôt qu'ARIA.
Q: Bloc dépliable sans JavaScript ?
R: `<details><summary>Titre</summary>contenu</details>`
Q: Date lisible par les machines ?
R: `<time datetime="2026-12-20">20 décembre</time>`
===
