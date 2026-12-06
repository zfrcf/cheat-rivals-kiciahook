---
id: js-05
langage: javascript
ordre: 5
titre: Le DOM et les événements
resume: Lire et modifier la page depuis JavaScript, réagir aux clics, aux saisies et aux formulaires.
duree: 50
objectifs: sélectionner des éléments avec querySelector; modifier texte, attributs et classes; créer et insérer des éléments; écouter un événement avec addEventListener; intercepter l'envoi d'un formulaire avec preventDefault; utiliser la délégation d'événements et les attributs data-
---
## Le DOM : la page vue par JavaScript

Quand le navigateur lit le HTML, il construit un **arbre d'objets** : le DOM (*Document Object Model*). Chaque balise devient un objet que JavaScript peut lire et modifier ; la page se met à jour instantanément.

```html essai
<h1 id="titre">Bordeaux Craft</h1>
<p class="statut">Serveur : inconnu</p>
<script>
  const titre = document.querySelector("#titre");
  titre.textContent = "Bordeaux Craft ⛏";
  const statut = document.querySelector(".statut");
  statut.textContent = "Serveur : en ligne";
  statut.style.color = "green";
</script>
```

Le `<script>` est placé **en fin de `<body>`** : au moment où il s'exécute, les éléments au-dessus existent déjà. (Dans un vrai projet : `<script src="app.js" defer></script>` dans le `<head>`, qui attend aussi la fin de la lecture du HTML.)

## Sélectionner

| Méthode | Renvoie |
|---|---|
| `document.querySelector("sélecteur CSS")` | le **premier** élément correspondant, ou `null` |
| `document.querySelectorAll("sélecteur")` | **tous** les éléments (une `NodeList`, parcourable avec `for…of`) |
| `document.getElementById("id")` | l'élément avec cet id (sans `#`) |
| `element.querySelector(...)` | cherche seulement **à l'intérieur** de cet élément |

Les sélecteurs sont exactement ceux du CSS : `"nav a"`, `".carte.active"`, `"input[type=email]"`.

Si `querySelector` ne trouve rien, il renvoie `null`, et la ligne suivante plante avec `TypeError: Cannot read properties of null`. C'est l'erreur DOM la plus fréquente : vérifie le sélecteur (faute de frappe, `#` oublié, script placé avant l'élément).

## Modifier

```javascript
el.textContent = "Nouveau texte";        // le texte (sûr)
el.innerHTML = "<strong>gras</strong>";  // du HTML (danger avec du texte venu d'un utilisateur !)
el.value                                 // le contenu d'un champ de formulaire
el.setAttribute("href", "regles.html");  // un attribut
el.hidden = true;                        // cacher
el.disabled = true;                      // désactiver un bouton ou un champ
el.classList.add("actif");               // classes : add, remove, toggle, contains
el.style.color = "red";                  // style en ligne (préférer les classes)
el.dataset.id                            // lit l'attribut data-id="…"
```

> **Sécurité.** N'utilise jamais `innerHTML` avec un texte saisi par quelqu'un : s'il contient `<img src=x onerror="…">`, son code s'exécute dans la page. C'est une faille XSS. Pour du texte, `textContent`, toujours.

Changer l'apparence en ajoutant ou retirant une **classe** (définie dans le CSS) vaut mieux que de toucher à `style` : le CSS reste au même endroit, et c'est réversible avec `classList.toggle`.

## Créer des éléments

```html essai
<ul id="liste"></ul>
<script>
  const liste = document.querySelector("#liste");
  for (const mod of ["Sodium", "Iris", "Lithium"]) {
    const li = document.createElement("li");
    li.textContent = mod;
    liste.append(li);
  }
  liste.firstElementChild.remove();   // supprime le premier
</script>
```

`append` ajoute à la fin, `prepend` au début, `before` / `after` à côté, `remove()` supprime l'élément.

## Les événements

Un **événement** est quelque chose qui arrive : un clic, une touche, une saisie, l'envoi d'un formulaire. On s'y abonne avec `addEventListener(type, callback)` :

```html essai
<button id="bouton">Miner</button>
<p>Blocs minés : <span id="n">0</span></p>
<script>
  let n = 0;
  const bouton = document.querySelector("#bouton");
  bouton.addEventListener("click", () => {
    n++;
    document.querySelector("#n").textContent = n;
  });
</script>
```

Événements courants :

| Type | Quand |
|---|---|
| `click` | clic ou toucher (et Entrée/Espace sur un bouton) |
| `input` | à chaque modification d'un champ |
| `change` | quand la valeur est validée (case cochée, liste choisie, champ quitté) |
| `submit` | envoi d'un formulaire (sur le `<form>`) |
| `keydown` | appui sur une touche (`event.key` vaut `"Enter"`, `"a"`…) |
| `DOMContentLoaded` | le HTML est entièrement lu |

Le callback reçoit un objet **événement** : `event.target` est l'élément touché, `event.key` la touche, etc.

## Intercepter un formulaire

Par défaut, envoyer un formulaire **recharge la page**. Pour traiter les données en JavaScript, on l'en empêche :

```html essai
<form id="ajout">
  <label for="mod">Mod</label>
  <input id="mod" required>
  <button>Ajouter</button>
</form>
<ul id="mods"></ul>
<script>
  document.querySelector("#ajout").addEventListener("submit", (event) => {
    event.preventDefault();                       // pas de rechargement
    const champ = document.querySelector("#mod");
    const li = document.createElement("li");
    li.textContent = champ.value.trim();
    document.querySelector("#mods").append(li);
    champ.value = "";
    champ.focus();
  });
</script>
```

On écoute `submit` sur le **formulaire**, pas `click` sur le bouton : ainsi, la touche Entrée dans le champ fonctionne aussi, et la validation HTML (`required`) est respectée.

## La délégation d'événements

Plutôt que d'ajouter un écouteur à chaque élément d'une liste (y compris ceux créés plus tard), on en met **un seul sur le parent** et on regarde ce qui a été touché :

```html essai
<ul id="liste">
  <li data-nom="Sodium">Sodium <button class="suppr">✕</button></li>
  <li data-nom="Iris">Iris <button class="suppr">✕</button></li>
</ul>
<script>
  document.querySelector("#liste").addEventListener("click", (event) => {
    const bouton = event.target.closest(".suppr");
    if (!bouton) return;                       // clic ailleurs : on ignore
    const li = bouton.closest("li");
    console.log("Suppression de", li.dataset.nom);
    li.remove();
  });
</script>
```

- Les événements **remontent** (*bubbling*) de l'élément touché vers ses parents : le clic sur le bouton arrive aussi au `ul`.
- `event.target.closest(sélecteur)` trouve l'ancêtre le plus proche (ou l'élément lui-même) qui correspond.
- Les attributs `data-…` stockent des données dans le HTML ; on les lit avec `dataset`.

=== exercice js-05-e1 | Compteur limité
type: dom
Écris le script :
- chaque clic sur `#miner` augmente de 1 le nombre affiché dans `#compte` ;
- quand le compte atteint `10`, le bouton est désactivé (`disabled`) et `#message` affiche `Inventaire plein`.
--- html
<!DOCTYPE html>
<html lang="fr">
<head><meta charset="utf-8"></head>
<body>
  <button id="miner">Miner un bloc</button>
  <p>Blocs : <span id="compte">0</span></p>
  <p id="message"></p>
</body>
</html>
--- depart
const bouton = document.querySelector("#miner");
--- tests
clic("#miner")
egal($("#compte").textContent, "1", "1 clic → 1")
for (let i = 0; i < 8; i++) clic("#miner")
egal($("#compte").textContent, "9", "9 clics → 9")
egal($("#miner").disabled, false, "le bouton est encore actif à 9")
clic("#miner")
egal($("#compte").textContent, "10", "10 clics → 10")
egal($("#miner").disabled, true, "désactivé à 10")
egal($("#message").textContent, "Inventaire plein", "message affiché")
clic("#miner")
egal($("#compte").textContent, "10", "on ne dépasse pas 10")
--- solution
const bouton = document.querySelector("#miner");
const compte = document.querySelector("#compte");
let n = 0;
bouton.addEventListener("click", () => {
  n++;
  compte.textContent = n;
  if (n >= 10) {
    bouton.disabled = true;
    document.querySelector("#message").textContent = "Inventaire plein";
  }
});
--- indice
Garde le compte dans une variable `let n = 0;` et écris-le dans `#compte` avec `textContent`.
--- indice
Un bouton désactivé ne déclenche plus l'événement `click` : `bouton.disabled = true;`.
===

=== exercice js-05-e2 | Ajouter à la liste
type: dom
Quand on envoie le formulaire `#ajout` :
- la page ne doit pas se recharger ;
- le texte du champ `#objet`, sans espaces autour, est ajouté à la fin de `#liste` dans un nouveau `li` ;
- un texte vide (ou seulement des espaces) n'ajoute rien ;
- le champ est vidé après l'ajout.

Utilise `textContent` (jamais `innerHTML` avec une saisie).
--- html
<!DOCTYPE html>
<html lang="fr">
<head><meta charset="utf-8"></head>
<body>
  <form id="ajout">
    <label for="objet">Objet</label>
    <input id="objet">
    <button>Ajouter</button>
  </form>
  <ul id="liste"><li>Pioche</li></ul>
</body>
</html>
--- depart
const form = document.querySelector("#ajout");
form.addEventListener("click", () => {
});
--- tests
const envoyer = () => { const ev = new win.Event("submit", { bubbles: true, cancelable: true }); $("#ajout").dispatchEvent(ev); return ev }
saisir("#objet", "  Torche  ")
const ev = envoyer()
ok(ev.defaultPrevented, "preventDefault appelé (pas de rechargement)")
egal($$("#liste li").map(li => li.textContent), ["Pioche", "Torche"], "Torche ajoutée sans espaces")
egal($("#objet").value, "", "champ vidé")
saisir("#objet", "   ")
envoyer()
egal($$("#liste li").length, 2, "texte vide : rien ajouté")
saisir("#objet", "<b>gras</b>")
envoyer()
egal($$("#liste li b").length, 0, "pas de HTML interprété (textContent)")
egal($$("#liste li").at(-1).textContent, "<b>gras</b>", "le texte est affiché tel quel")
--- solution
const form = document.querySelector("#ajout");
const champ = document.querySelector("#objet");
const liste = document.querySelector("#liste");
form.addEventListener("submit", (event) => {
  event.preventDefault();
  const texte = champ.value.trim();
  if (texte === "") return;
  const li = document.createElement("li");
  li.textContent = texte;
  liste.append(li);
  champ.value = "";
});
--- indice
On écoute `"submit"` sur le formulaire, et la première ligne du callback est `event.preventDefault();`.
--- indice
`document.createElement("li")`, puis `li.textContent = texte;` et `liste.append(li);`.
===

=== exercice js-05-e3 | Recherche en direct
type: dom
À **chaque saisie** dans `#filtre`, cache (`hidden = true`) les éléments de `#mods` dont le texte ne contient pas ce qui est tapé, sans tenir compte des majuscules. Les autres sont visibles (`hidden = false`). Un filtre vide montre tout.
--- html
<!DOCTYPE html>
<html lang="fr">
<head><meta charset="utf-8"></head>
<body>
  <label for="filtre">Filtrer</label>
  <input id="filtre" type="search">
  <ul id="mods">
    <li>Sodium</li><li>Iris</li><li>Lithium</li><li>Mod Menu</li><li>Litematica</li>
  </ul>
</body>
</html>
--- depart
const filtre = document.querySelector("#filtre");
--- tests
const visibles = () => $$("#mods li").filter(li => style(li, "display") !== "none").map(li => li.textContent)
saisir("#filtre", "li")
egal(visibles(), ["Lithium", "Litematica"], "« li » → Lithium, Litematica")
saisir("#filtre", "MOD")
egal(visibles(), ["Mod Menu"], "« MOD » → Mod Menu (sans tenir compte des majuscules)")
saisir("#filtre", "i")
egal(visibles(), ["Sodium", "Iris", "Lithium", "Litematica"], "« i »")
saisir("#filtre", "")
egal(visibles().length, 5, "filtre vide → tout visible")
--- solution
const filtre = document.querySelector("#filtre");
filtre.addEventListener("input", () => {
  const cherche = filtre.value.toLowerCase();
  for (const li of document.querySelectorAll("#mods li")) {
    li.hidden = !li.textContent.toLowerCase().includes(cherche);
  }
});
--- indice
L'événement de chaque frappe est `"input"`.
--- indice
`li.hidden = !li.textContent.toLowerCase().includes(cherche);`
===

=== exercice js-05-e4 | Délégation
type: dom
Avec **un seul** écouteur posé sur `#liste`, fais en sorte qu'un clic sur un bouton `.suppr` supprime son `li`, et affiche dans la console `Supprimé : ` suivi de la valeur de l'attribut `data-nom` du `li`.

Cela doit marcher aussi pour les éléments ajoutés **après** le chargement de la page.
--- html
<!DOCTYPE html>
<html lang="fr">
<head><meta charset="utf-8"></head>
<body>
  <ul id="liste">
    <li data-nom="sodium">Sodium <button class="suppr">✕</button></li>
    <li data-nom="iris">Iris <button class="suppr">✕</button></li>
  </ul>
</body>
</html>
--- depart
for (const b of document.querySelectorAll(".suppr")) {
  b.addEventListener("click", () => b.parentElement.remove());
}
--- tests
clic('li[data-nom="iris"] .suppr')
egal($$("#liste li").map(li => li.dataset.nom), ["sodium"], "iris supprimé")
const li = doc.createElement("li"); li.dataset.nom = "lithium"; li.innerHTML = 'Lithium <button class="suppr">✕</button>'; $("#liste").append(li)
clic('li[data-nom="lithium"] .suppr')
egal($$("#liste li").map(li => li.dataset.nom), ["sodium"], "un élément ajouté après coup se supprime aussi")
clic("#liste li")
egal($$("#liste li").length, 1, "cliquer sur le texte du li ne supprime rien")
egal(sortie(), "Supprimé : iris\nSupprimé : lithium", "messages dans la console")
--- solution
document.querySelector("#liste").addEventListener("click", (event) => {
  const bouton = event.target.closest(".suppr");
  if (!bouton) return;
  const li = bouton.closest("li");
  console.log("Supprimé : " + li.dataset.nom);
  li.remove();
});
--- indice
Un seul `addEventListener("click", …)` sur `#liste` : le clic sur un bouton remonte jusqu'à lui.
--- indice
`event.target.closest(".suppr")` renvoie le bouton cliqué, ou `null` si on a cliqué ailleurs.
===

=== quiz
? Que renvoie `document.querySelector(".absent")` s'il n'y a aucun élément `.absent` ?
= null
> D'où l'erreur « Cannot read properties of null » à la ligne suivante.

? Pour afficher un texte saisi par un utilisateur, on utilise…
+ `textContent`
- `innerHTML`
> innerHTML interpréterait du HTML (et du code) : faille XSS.

? Quel événement écouter pour traiter un formulaire ?
+ `submit` sur le formulaire
- `click` sur le bouton
> submit marche aussi avec Entrée et respecte la validation.

? À quoi sert `event.preventDefault()` dans un écouteur `submit` ?
+ Empêcher le rechargement de la page
- Arrêter la propagation vers les parents
- Vider le formulaire
> stopPropagation, lui, arrête la remontée.

? Comment lire l'attribut `data-id="42"` d'un élément `el` ?
+ `el.dataset.id`
- `el.data.id`
- `el.id`
> Les attributs data-* sont dans dataset.

? Quel est l'avantage de la délégation d'événements ?
+ Un seul écouteur, qui fonctionne aussi pour les éléments ajoutés plus tard
- Les événements vont plus vite
- Elle évite d'écrire du HTML
> Le clic remonte jusqu'au parent qui écoute.
===

=== cartes
Q: Sélectionner le premier / tous les éléments ?
R: `document.querySelector(sel)` / `document.querySelectorAll(sel)`
Q: Créer et insérer un élément ?
R: `const li = document.createElement("li"); li.textContent = "x"; liste.append(li);`
Q: Écouter un clic ?
R: `el.addEventListener("click", (event) => { … });`
Q: Traiter un formulaire sans recharger ?
R: Écouter `submit` sur le form et appeler `event.preventDefault()`.
Q: textContent vs innerHTML ?
R: textContent : texte brut, sûr. innerHTML : interprète le HTML, dangereux avec une saisie.
Q: Délégation d'événements ?
R: Un écouteur sur le parent + `event.target.closest(sel)` pour trouver l'élément visé.
===
