---
id: html-01
langage: html
ordre: 1
titre: Structure d'une page
resume: Balises, attributs, squelette d'un document, titres et paragraphes : ce que le navigateur lit vraiment.
duree: 30
objectifs: écrire le squelette complet d'une page HTML5; comprendre balise, élément, attribut et imbrication; structurer un texte avec h1 à h6 et p; mettre en valeur avec strong et em; savoir ce que fait chaque ligne du head
---
## HTML décrit, il ne décore pas

HTML (*HyperText Markup Language*) dit au navigateur **ce qu'est** chaque morceau de contenu : un titre, un paragraphe, un lien, une image. L'apparence, c'est le rôle du CSS ; le comportement, celui du JavaScript.

Tout se fait avec des **balises** :

```html
<p>Le serveur redémarre à 4 h.</p>
```

- `<p>` est la balise **ouvrante**, `</p>` la balise **fermante**.
- L'ensemble (balises + contenu) forme un **élément**.
- Certains éléments n'ont pas de contenu, donc pas de balise fermante : `<br>`, `<img>`, `<meta>`, `<input>`.

## Les attributs

Un **attribut** précise un élément. Il s'écrit dans la balise ouvrante, sous la forme `nom="valeur"` :

```html
<html lang="fr">
<a href="https://fabricmc.net">Site de Fabric</a>
<img src="logo.png" alt="Logo du serveur">
```

Les guillemets sont recommandés, toujours. Certains attributs sont **booléens** : leur simple présence suffit (`<input required>`).

## Le squelette d'une page

Toute page HTML5 a cette forme. Appuie sur « Essayer » puis modifie-la :

```html essai
<!DOCTYPE html>
<html lang="fr">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Mon serveur Minecraft</title>
</head>
<body>
  <h1>Bienvenue sur le serveur</h1>
  <p>Version 1.21, mods Fabric autorisés.</p>
</body>
</html>
```

Ligne par ligne :

| Ligne | Rôle |
|---|---|
| `<!DOCTYPE html>` | « ceci est du HTML moderne » : sans lui, le navigateur passe en mode de compatibilité avec les vieux sites |
| `<html lang="fr">` | racine de la page ; `lang` aide la synthèse vocale, la traduction et le référencement |
| `<head>` | informations **sur** la page, invisibles dans la fenêtre |
| `<meta charset="utf-8">` | l'encodage : sans lui, les accents peuvent devenir des « Ã© » |
| `<meta name="viewport" …>` | indispensable sur mobile : sans lui, le téléphone affiche la page comme sur un écran de PC, en tout petit |
| `<title>` | le texte de l'onglet, des favoris et des résultats de recherche |
| `<body>` | tout ce qui s'affiche |

## Imbrication

Les éléments s'emboîtent comme des poupées russes, **sans jamais se croiser** :

```html
<p>Un mot <strong>important</strong> ici.</p>      <!-- correct -->
<p>Un mot <strong>important</p></strong>           <!-- faux : croisé -->
```

On indente le code pour voir l'emboîtement d'un coup d'œil. Le navigateur, lui, ignore les espaces et les retours à la ligne en trop : plusieurs espaces s'affichent comme un seul.

Les **commentaires** s'écrivent `<!-- ... -->` : ils ne s'affichent pas, mais restent visibles par n'importe qui dans le code source. N'y mets jamais de mot de passe.

## Titres et paragraphes

Six niveaux de titres, de `<h1>` (le plus important) à `<h6>`. Ils forment le **plan** de la page :

```html essai
<h1>Guide du serveur</h1>
<h2>Règles</h2>
<p>Pas de grief, pas de triche.</p>
<h2>Installation</h2>
<h3>Sur PC</h3>
<p>Installe Fabric Loader puis copie les mods.</p>
<h3>Sur Mac</h3>
<p>Même chose, avec Java 21 minimum.</p>
```

Règles d'or :

- **un seul `<h1>`** par page : le sujet principal ;
- on ne saute pas de niveau (`h2` puis `h4`) ;
- on choisit un titre pour son **rang dans le plan**, jamais pour sa taille : la taille se règle en CSS.

Les lecteurs d'écran (utilisés par les personnes aveugles) permettent de sauter de titre en titre : un plan propre, c'est une page navigable.

## Mettre en valeur

| Balise | Sens | Affichage par défaut |
|---|---|---|
| `<strong>` | important | gras |
| `<em>` | accentué (on insisterait à l'oral) | italique |
| `<br>` | retour à la ligne forcé (adresse, poème) | — |
| `<code>` | bout de code | police à chasse fixe |

`<b>` et `<i>` existent encore, mais ne portent pas de sens : préfère `strong` et `em`.

## Voir le HTML de n'importe quel site

Sur un ordinateur, clic droit → « Inspecter » (ou F12) ouvre les outils de développement : tu vois l'arbre HTML de la page et tu peux le modifier en direct. C'est le meilleur moyen d'apprendre en regardant comment les vrais sites sont faits.

=== exercice html-01-e1 | Compléter le squelette
type: dom
Complète cette page pour qu'elle soit correcte :
- la langue de la page doit être le français (`lang="fr"`) ;
- l'encodage doit être `utf-8` ;
- ajoute la balise `viewport` pour mobile ;
- le titre de l'onglet doit être exactement `Mon serveur`.
--- depart
<!DOCTYPE html>
<html>
<head>
</head>
<body>
  <h1>Bienvenue</h1>
</body>
</html>
--- tests
egal(doc.documentElement.getAttribute("lang"), "fr", "la page est en français (lang)")
ok($("meta[charset]") && $("meta[charset]").getAttribute("charset").toLowerCase() === "utf-8", "meta charset utf-8 présent")
const vp = $('meta[name="viewport"]')
ok(vp && /width=device-width/.test(vp.getAttribute("content") || ""), "meta viewport avec width=device-width")
egal(doc.title, "Mon serveur", "titre de l'onglet")
--- solution
<!DOCTYPE html>
<html lang="fr">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Mon serveur</title>
</head>
<body>
  <h1>Bienvenue</h1>
</body>
</html>
--- indice
L'attribut `lang` se met sur la balise `<html>`.
--- indice
Les trois balises manquantes vont dans le `<head>` : `<meta charset="utf-8">`, `<meta name="viewport" content="width=device-width, initial-scale=1">` et `<title>…</title>`.
===

=== exercice html-01-e2 | Un plan propre
type: dom
Transforme ce texte brut en une page bien structurée :
- `Guide du serveur` est le titre principal (`h1`) ;
- `Règles` et `Installation` sont des sous-titres (`h2`) ;
- chaque phrase est un paragraphe (`p`) placé sous son sous-titre.
--- depart
<body>
Guide du serveur
Règles
Pas de grief, pas de triche.
Installation
Installe Fabric puis copie les mods.
</body>
--- tests
const h1 = $$("h1")
egal(h1.length, 1, "un seul h1")
egal(h1[0] && h1[0].textContent.trim(), "Guide du serveur", "texte du h1")
const h2 = $$("h2").map(e => e.textContent.trim())
egal(h2, ["Règles", "Installation"], "les deux h2 dans l'ordre")
const p = $$("p").map(e => e.textContent.trim())
egal(p.length, 2, "deux paragraphes")
const h2s = $$("h2")
ok(h2s[0] && h2s[0].nextElementSibling && h2s[0].nextElementSibling.tagName === "P", "un paragraphe juste après « Règles »")
ok(h2s[1] && h2s[1].nextElementSibling && h2s[1].nextElementSibling.tagName === "P", "un paragraphe juste après « Installation »")
--- solution
<body>
  <h1>Guide du serveur</h1>
  <h2>Règles</h2>
  <p>Pas de grief, pas de triche.</p>
  <h2>Installation</h2>
  <p>Installe Fabric puis copie les mods.</p>
</body>
--- indice
Entoure chaque ligne de la bonne balise : `<h1>…</h1>`, `<h2>…</h2>`, `<p>…</p>`.
===

=== exercice html-01-e3 | Important et accentué
type: dom
Dans le paragraphe :
- mets `ne partagez jamais` dans un `strong` ;
- mets `vraiment` dans un `em`.

Ne change pas le reste du texte.
--- depart
<p>Votre mot de passe, ne partagez jamais : c'est vraiment personnel.</p>
--- tests
const p = $("p")
egal(p && p.textContent, "Votre mot de passe, ne partagez jamais : c'est vraiment personnel.", "le texte n'a pas changé")
egal($("p strong") && $("p strong").textContent, "ne partagez jamais", "strong autour de « ne partagez jamais »")
egal($("p em") && $("p em").textContent, "vraiment", "em autour de « vraiment »")
--- solution
<p>Votre mot de passe, <strong>ne partagez jamais</strong> : c'est <em>vraiment</em> personnel.</p>
--- indice
`<strong>` et `<em>` s'insèrent au milieu du texte, sans ajouter d'espace : `c'est <em>vraiment</em> personnel`.
===

=== quiz
? Où se place la balise `<title>` ?
+ Dans le `<head>`
- Dans le `<body>`
- Avant `<!DOCTYPE html>`
> Le `<head>` contient les informations sur la page, dont son titre d'onglet.

? Que se passe-t-il souvent sans `<meta charset="utf-8">` ?
- La page ne s'affiche pas
+ Les accents peuvent s'afficher mal
- Les images ne chargent pas
> Sans encodage déclaré, le navigateur peut deviner faux : « é » devient « Ã© ».

? Combien de `<h1>` dans une page bien construite ?
= 1
> Un seul titre principal : le sujet de la page.

? Laquelle de ces écritures est correcte ?
- `<p><em>texte</p></em>`
+ `<p><em>texte</em></p>`
- `<p><em>texte</p>`
> Les éléments s'emboîtent sans se croiser : on ferme d'abord le dernier ouvert.

? Pourquoi choisir `<h2>` plutôt que `<h4>` ?
+ Pour son rang dans le plan du document
- Parce qu'il est plus gros
- Parce qu'il est plus rapide à charger
> La taille se règle en CSS ; le niveau de titre exprime la structure.

? Quelle balise empêche une page d'apparaître minuscule sur téléphone ?
+ `<meta name="viewport" …>`
- `<meta charset="utf-8">`
- `<html lang="fr">`
> Le viewport dit au mobile d'utiliser la largeur réelle de l'écran.
===

=== cartes
Q: Squelette minimal d'une page HTML5 ?
R: `<!DOCTYPE html>`, `<html lang="fr">`, `<head>` (charset, viewport, title), `<body>`.
Q: Rôle de `<meta name="viewport" content="width=device-width, initial-scale=1">` ?
R: Faire afficher la page à la largeur réelle d'un écran mobile.
Q: Différence balise / élément / attribut ?
R: Balise = `<p>` ; élément = balise ouvrante + contenu + fermante ; attribut = `nom="valeur"` dans la balise ouvrante.
Q: strong vs b ?
R: `strong` porte le sens « important » ; `b` ne fait que mettre en gras.
Q: Règles des titres h1–h6 ?
R: Un seul h1, pas de niveau sauté, on choisit le niveau pour le plan, jamais pour la taille.
Q: Écrire un commentaire HTML ?
R: `<!-- commentaire -->` (visible dans le code source !)
===
