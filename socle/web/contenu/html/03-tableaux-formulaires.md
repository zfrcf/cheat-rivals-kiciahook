---
id: html-03
langage: html
ordre: 3
titre: Tableaux et formulaires
resume: Présenter des données en tableau ; recueillir des informations avec des formulaires accessibles et validés par le navigateur.
duree: 45
objectifs: construire un tableau avec caption, thead, tbody, th et td; fusionner des cellules; créer un formulaire avec label relié à chaque champ; choisir le bon type d'input; utiliser la validation native (required, minlength, min, pattern); grouper des boutons radio
---
## Les tableaux : pour des données, pas pour la mise en page

Un tableau sert à présenter des **données à deux dimensions** (lignes × colonnes). Autrefois, on s'en servait pour placer les blocs d'une page : c'est fini, c'est le travail du CSS (flexbox, grid).

```html essai
<table>
  <caption>Mods installés</caption>
  <thead>
    <tr><th>Mod</th><th>Version</th><th>Côté</th></tr>
  </thead>
  <tbody>
    <tr><td>Sodium</td><td>0.6.5</td><td>client</td></tr>
    <tr><td>Lithium</td><td>0.14.3</td><td>les deux</td></tr>
    <tr><td>Fabric API</td><td>0.110.0</td><td>les deux</td></tr>
  </tbody>
</table>
```

| Balise | Rôle |
|---|---|
| `<table>` | le tableau |
| `<caption>` | son titre (premier enfant du `table`) |
| `<thead>` / `<tbody>` / `<tfoot>` | en-tête, corps, pied |
| `<tr>` | une ligne (*table row*) |
| `<th>` | une cellule d'**en-tête** |
| `<td>` | une cellule de **donnée** |

Les `<th>` ne sont pas juste « en gras » : un lecteur d'écran annonce l'en-tête de colonne avant chaque cellule (« Version : 0.6.5 »). On peut le préciser avec `scope="col"` ou `scope="row"`.

Fusionner des cellules : `colspan="2"` (sur deux colonnes) ou `rowspan="2"` (sur deux lignes).

```html essai
<table>
  <tr><th>Jour</th><th colspan="2">Créneaux</th></tr>
  <tr><td>Samedi</td><td>14 h</td><td>21 h</td></tr>
  <tr><td>Dimanche</td><td colspan="2">fermé</td></tr>
</table>
```

## Les formulaires

Un formulaire recueille des informations et les envoie (à un serveur, ou à du JavaScript).

```html essai
<form action="/inscription" method="post">
  <label for="pseudo">Pseudo</label>
  <input id="pseudo" name="pseudo" required minlength="3">

  <label for="courriel">Adresse e-mail</label>
  <input id="courriel" name="courriel" type="email" required>

  <label for="age">Âge</label>
  <input id="age" name="age" type="number" min="13" max="120">

  <label><input type="checkbox" name="regles" required> J'accepte les règles</label>

  <button type="submit">S'inscrire</button>
</form>
```

- `action` : l'adresse qui recevra les données ; `method` : `get` (données dans l'URL, pour une recherche) ou `post` (dans le corps de la requête, pour tout le reste).
- `name` : le nom sous lequel la valeur est envoyée. **Sans `name`, un champ n'est pas envoyé.**
- `id` : sert à relier le `label`.

### Toujours un `<label>`

Le `label` dit ce que le champ attend. Deux façons de le relier :

```html
<label for="pseudo">Pseudo</label> <input id="pseudo">     <!-- for = id du champ -->
<label><input type="checkbox"> J'accepte</label>            <!-- champ à l'intérieur -->
```

Avantages : le lecteur d'écran lit le label quand le champ a le focus, et **toucher le label active le champ** (bien pratique sur téléphone pour les petites cases à cocher). Un `placeholder` ne remplace pas un label : il disparaît dès qu'on tape.

### Le bon type de champ

| `type` | Pour | Bonus sur mobile |
|---|---|---|
| `text` | texte libre (par défaut) | |
| `email` | adresse e-mail | clavier avec `@`, vérification du format |
| `password` | mot de passe | caractères masqués |
| `number` | nombre (`min`, `max`, `step`) | clavier numérique |
| `tel` | téléphone | clavier téléphonique |
| `url` | adresse web | clavier avec `.com`, `/` |
| `date`, `time` | date, heure | sélecteur natif |
| `checkbox` | case à cocher (oui/non, plusieurs choix) | |
| `radio` | un seul choix parmi plusieurs | |
| `search` | recherche | touche « Rechercher » |

Autres champs : `<textarea>` (texte sur plusieurs lignes), `<select>` avec des `<option>` (liste déroulante).

### Validation native

Sans une ligne de JavaScript, le navigateur refuse d'envoyer un formulaire invalide et affiche un message :

| Attribut | Contrainte |
|---|---|
| `required` | champ obligatoire |
| `minlength` / `maxlength` | longueur du texte |
| `min` / `max` / `step` | bornes d'un nombre ou d'une date |
| `pattern="[A-Za-z0-9_]{3,16}"` | expression régulière à respecter |
| `type="email"`, `type="url"` | format |

> La validation côté navigateur aide l'utilisateur, mais n'importe qui peut la contourner (en modifiant la page avec F12). Un vrai serveur **revérifie toujours** les données reçues.

### Boutons radio et listes

```html essai
<form>
  <fieldset>
    <legend>Mode de jeu</legend>
    <label><input type="radio" name="mode" value="survie" checked> Survie</label>
    <label><input type="radio" name="mode" value="creatif"> Créatif</label>
    <label><input type="radio" name="mode" value="aventure"> Aventure</label>
  </fieldset>

  <label for="version">Version</label>
  <select id="version" name="version">
    <option value="1.21.4">1.21.4</option>
    <option value="1.21.1" selected>1.21.1</option>
  </select>

  <label for="message">Message</label>
  <textarea id="message" name="message" rows="4"></textarea>
</form>
```

- Les radios d'un même groupe partagent le **même `name`** : c'est ce qui rend les choix exclusifs.
- `value` est ce qui est envoyé (le texte affiché peut être différent).
- `<fieldset>` + `<legend>` regroupent des champs liés et donnent un titre au groupe.

=== exercice html-03-e1 | Tableau des mods
type: dom
Construis un tableau complet :
- un titre (`caption`) : `Mods du serveur` ;
- un `thead` avec une ligne de trois en-têtes : `Mod`, `Version`, `Côté` ;
- un `tbody` avec ces trois lignes : `Sodium / 0.6.5 / client`, `Lithium / 0.14.3 / serveur`, `Fabric API / 0.110.0 / les deux`.
--- depart
<table>
</table>
--- tests
egal($("table caption") && $("table caption").textContent.trim(), "Mods du serveur", "caption")
egal($$("thead th").map(e => e.textContent.trim()), ["Mod", "Version", "Côté"], "en-têtes th dans le thead")
const lignes = $$("tbody tr").map(tr => [...tr.querySelectorAll("td")].map(td => td.textContent.trim()))
egal(lignes, [["Sodium", "0.6.5", "client"], ["Lithium", "0.14.3", "serveur"], ["Fabric API", "0.110.0", "les deux"]], "les trois lignes de td dans le tbody")
--- solution
<table>
  <caption>Mods du serveur</caption>
  <thead>
    <tr><th>Mod</th><th>Version</th><th>Côté</th></tr>
  </thead>
  <tbody>
    <tr><td>Sodium</td><td>0.6.5</td><td>client</td></tr>
    <tr><td>Lithium</td><td>0.14.3</td><td>serveur</td></tr>
    <tr><td>Fabric API</td><td>0.110.0</td><td>les deux</td></tr>
  </tbody>
</table>
--- indice
Ordre : `<caption>` d'abord, puis `<thead><tr><th>…</th>…</tr></thead>`, puis `<tbody>` avec une `<tr>` par ligne.
===

=== exercice html-03-e2 | Formulaire d'inscription
type: dom
Complète le formulaire pour qu'il soit accessible et validé par le navigateur :
- chaque champ a un `label` relié (attribut `for` égal à l'`id` du champ) ;
- `pseudo` est obligatoire et fait au moins 3 caractères ;
- `courriel` est de type e-mail et obligatoire ;
- `mdp` est un mot de passe d'au moins 8 caractères, obligatoire ;
- chaque champ a un `name` identique à son `id`.
--- depart
<form>
  Pseudo <input id="pseudo">
  E-mail <input id="courriel">
  Mot de passe <input id="mdp">
  <button type="submit">S'inscrire</button>
</form>
--- tests
for (const id of ["pseudo", "courriel", "mdp"]) {
  const c = doc.getElementById(id)
  ok(c && c.labels && c.labels.length > 0, "le champ #" + id + " a un label relié")
  egal(c && c.getAttribute("name"), id, "name du champ #" + id)
  ok(c && c.required, "#" + id + " est obligatoire")
}
egal($("#pseudo") && $("#pseudo").minLength, 3, "pseudo : minlength 3")
egal($("#courriel") && $("#courriel").type, "email", "courriel : type email")
egal($("#mdp") && $("#mdp").type, "password", "mdp : type password")
egal($("#mdp") && $("#mdp").minLength, 8, "mdp : minlength 8")
saisir("#pseudo", ""); ok($("#pseudo") && !$("#pseudo").checkValidity(), "un pseudo vide est refusé")
saisir("#courriel", "pas-un-mail"); ok($("#courriel") && !$("#courriel").checkValidity(), "« pas-un-mail » est refusé")
--- solution
<form>
  <label for="pseudo">Pseudo</label>
  <input id="pseudo" name="pseudo" required minlength="3">
  <label for="courriel">E-mail</label>
  <input id="courriel" name="courriel" type="email" required>
  <label for="mdp">Mot de passe</label>
  <input id="mdp" name="mdp" type="password" required minlength="8">
  <button type="submit">S'inscrire</button>
</form>
--- indice
Un label relié : `<label for="pseudo">Pseudo</label>` puis `<input id="pseudo" …>`.
--- indice
Contraintes : `required`, `minlength="3"`, `type="email"`, `type="password"`.
===

=== exercice html-03-e3 | Choix du mode de jeu
type: dom
Dans le `fieldset`, ajoute trois boutons **radio** du même groupe `mode`, avec les valeurs `survie`, `creatif` et `hardcore`, chacun dans un `label` (texte libre). `survie` est coché par défaut.

Ajoute ensuite une liste déroulante `select` avec `name="difficulte"` et trois options de valeurs `facile`, `normal`, `difficile` ; `normal` est sélectionnée par défaut.
--- depart
<form>
  <fieldset>
    <legend>Mode de jeu</legend>
  </fieldset>
</form>
--- tests
const radios = $$('fieldset input[type="radio"]')
egal(radios.length, 3, "trois boutons radio dans le fieldset")
ok(radios.every(r => r.name === "mode"), "tous ont name=\"mode\"")
egal(radios.map(r => r.value), ["survie", "creatif", "hardcore"], "les valeurs")
ok(radios.every(r => r.labels && r.labels.length > 0), "chaque radio a un label")
const coche = radios.find(r => r.checked)
egal(coche && coche.value, "survie", "survie coché par défaut")
if (radios[2]) { radios[2].click(); egal(radios.filter(r => r.checked).length, 1, "un seul choix possible à la fois") }
const sel = $('select[name="difficulte"]')
ok(sel, "un select name=\"difficulte\"")
egal(sel ? [...sel.options].map(o => o.value) : [], ["facile", "normal", "difficile"], "valeurs des options")
egal(sel && sel.value, "normal", "normal sélectionné par défaut")
--- solution
<form>
  <fieldset>
    <legend>Mode de jeu</legend>
    <label><input type="radio" name="mode" value="survie" checked> Survie</label>
    <label><input type="radio" name="mode" value="creatif"> Créatif</label>
    <label><input type="radio" name="mode" value="hardcore"> Hardcore</label>
  </fieldset>
  <label for="difficulte">Difficulté</label>
  <select id="difficulte" name="difficulte">
    <option value="facile">Facile</option>
    <option value="normal" selected>Normale</option>
    <option value="difficile">Difficile</option>
  </select>
</form>
--- indice
`<label><input type="radio" name="mode" value="survie" checked> Survie</label>` : l'input est à l'intérieur du label.
--- indice
L'option par défaut porte l'attribut `selected`.
===

=== quiz
? Quelle balise pour une cellule d'en-tête ?
+ `th`
- `td`
- `thead`
> `th` = *table header cell* ; `thead` est le groupe de lignes d'en-tête.

? Un champ sans attribut `name`…
+ n'est pas envoyé avec le formulaire
- provoque une erreur
- est envoyé sous le nom de son id
> Seuls les champs nommés sont envoyés.

? Comment rendre des boutons radio exclusifs entre eux ?
- Les mettre dans le même `label`
+ Leur donner le même `name`
- Leur donner le même `id`
> Le groupe est défini par le `name` (et les id doivent rester uniques).

? Quel type de champ affiche un clavier avec `@` sur téléphone ?
= email
> `type="email"` adapte le clavier et vérifie le format.

? La validation HTML (`required`, `pattern`…) suffit-elle à protéger un serveur ?
- Oui
+ Non, le serveur doit revérifier
> N'importe qui peut modifier la page ou envoyer une requête à la main.

? À quoi sert `colspan="2"` ?
+ Étendre une cellule sur deux colonnes
- Créer deux colonnes vides
- Doubler la largeur du tableau
> `rowspan` fait la même chose sur les lignes.
===

=== cartes
Q: Structure d'un tableau complet ?
R: `table` > `caption`, `thead` (tr > th), `tbody` (tr > td).
Q: Deux façons de relier un label ?
R: `<label for="id">` + `<input id="id">`, ou l'input à l'intérieur du label.
Q: GET ou POST ?
R: GET : données dans l'URL (recherche) ; POST : dans le corps (inscription, envoi de données).
Q: Attributs de validation native ?
R: `required`, `minlength`/`maxlength`, `min`/`max`/`step`, `pattern`, `type="email"`.
Q: Grouper des champs avec un titre ?
R: `<fieldset><legend>Titre</legend>…</fieldset>`
Q: Option sélectionnée par défaut / case cochée par défaut ?
R: `selected` sur l'option ; `checked` sur la case ou le radio.
===
