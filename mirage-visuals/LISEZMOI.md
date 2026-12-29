# Mirage Visuals

Mod client Fabric pour Minecraft Java **1.21.11** : il change ce que **toi seul** vois à l'écran (faux solde, faux paiements, objets remplacés, faux spawners, fausse base…) pour tes vidéos et tes délires. Le serveur et les autres joueurs ne voient rien.

## Installation

1. Installer [Fabric](https://fabricmc.net/use/installer/) pour Minecraft 1.21.11 (loader 0.17.3 ou plus récent).
2. Télécharger [Fabric API](https://modrinth.com/mod/fabric-api) pour 1.21.11.
3. Mettre les deux fichiers dans le dossier `mods` du profil :
   - `fabric-api-….jar`
   - `mirage-visuals-1.21.11-1.7.0.jar`
4. Lancer le jeu, entrer dans un monde, taper **`/mirage`** (ou Maj droite).

À l'installation, **tout est coupé** : le jeu reste normal tant que tu n'actives rien.

## Faire apparaître une base, comme en vidéo

1. Choisis une base dans `/mirage` → « Fausse base » (chacune a son image, les flèches passent de l'une à l'autre).
2. Mets-toi en vue F5 de face, champ de vision « Quake Pro ».
3. Appuie sur **M** (clavier AZERTY) : la base pousse du sol autour de toi, bloc par bloc, pendant que le vrai terrain s'efface. Tu ne bouges pas, et la salle s'ouvre du côté que montre la caméra.
4. Appuie encore sur **M** : elle rentre dans le sol et le terrain revient à l'identique. **ù** la remplace par la base suivante.

La durée (1 seconde au départ), les bruits, la clarté et le recul de la caméra se règlent au même endroit. Une machine sans salle où se tenir (auto regear seul, par exemple) pousse devant toi.

## Commandes et touches

| Commande | Action |
|---|---|
| `/mirage` | Ouvrir le menu |
| `/mirage stop` | Tout couper d'un coup |
| `/mirage base ici` | Faire apparaître la base choisie autour de toi (`retirer` : la faire rentrer dans le sol, `suivante` : passer à la suivante) |
| `/mirage base <nom>` | Afficher une fausse base ou un stash devant toi |
| `/mirage base entrer` | Te retrouver directement à l'intérieur, par un fondu (`sortir` : revenir à ton personnage) |
| `/mirage regear` | Enfiler le kit complet (`/mirage regear rendre` : revoir ton vrai inventaire) |
| `/mirage spawner <nombre>` | Poser une pile de faux spawners |
| `/mirage voler` | Décoller (plastron en cuivre porté) |
| `/mirage solde` | Ouvrir le menu sur le faux solde |
| `/mirage paiements` | Pluie de paiements : marche / arrêt |
| `/mirage tp` | Pluie de demandes de TP : marche / arrêt |

| Touche | Action |
|---|---|
| Maj droite | Ouvrir le menu |
| M (à droite du L) | Faire apparaître / disparaître la base |
| ù (à droite du M) | Passer à la base suivante |
| O | Activer / couper le faux `/pay` |
| K / J | Pluie de paiements : marche-arrêt / un seul (module activé) |
| I / U | Demandes de TP : marche-arrêt / une seule (module activé) |

Si un autre mod utilise déjà une de ces touches (Iris prend O et K), Mirage la lui laisse : passe par les commandes ou choisis une autre touche dans Options → Contrôles.

## Modules

| Module | Effet |
|---|---|
| Faux butin | Remplace un objet par un autre (icône, nom, objet porté), avec 3 packs tout prêts : Richesse, Nether, End. Le **prix s'affiche juste sous le nom** des faux objets, comme sur DonutSMP (et sous l'icône si tu veux). Ajoute un faux `/sell`. |
| Faux solde | Répond à `/bal`, te place dans un faux `/baltop`, et s'écrit sous ton pseudo en vue F5. |
| Faux /pay | Simule `/pay Joueur 100M` avec la taxe et un son. Rien n'est envoyé au serveur. |
| Solde des autres | Choisis ce que `/bal Joueur` affiche. Tes faux paiements s'y ajoutent. |
| Fausses stats | Change les valeurs du tableau du serveur en gardant ses icônes (ou affiche le sien s'il n'y en a pas). Temps de jeu, morts et éliminations avancent tout seuls. `/stats` et `/stats Joueur` ouvrent une fausse fenêtre. |
| Faux média | Pseudo et grade (caméra, +, ++, +++, couronne, étoile ou texte) dans la liste Tab, le chat et l'étiquette. |
| Faux spawners | 7 créatures : squelette, zombie, creeper, araignée, blaze, golem de fer, enderman. Empilables, avec leur butin, sa valeur et le gain par heure. Ils t'attendent si tu changes de dimension. |
| Vol elytra | Le plastron en cuivre prend l'apparence des élytres. Il faut le porter pour voler. Saut, puis saut en l'air, fusée au clic droit, puissance réglable. |
| Fausse base | **9 stashs et 18 bases**, dont une cathédrale. Chaque stash est une grande nef avec un monument au fond : totem, Warden, gardien ancien, renard, creeper, Wither, dragon, sapin, creaking. Station d'auto regear partout, coffre de l'Ender commun, bougies, cloches et étagères utilisables, panneaux à écrire. Coffres remplis (ceux qui ont un cadre contiennent l'objet montré), armures à enfiler, étagères, portes, leviers, spawners. Tu peux poser et casser des blocs (clic molette : 64 du bloc visé) et enregistrer le résultat. |
| Auto regear | Frappe le bloc musical (ou appuie sur le bouton) d'une station : les distributeurs enfilent l'armure, le totem arrive en main secondaire, puis la barre et l'inventaire se remplissent et le stock des coffres baisse. 3 kits : cristal, masse, minage. |
| Retouche d'objet | Change le nom, sa couleur, la quantité, la brillance et les enchantements de l'objet en main. |
| Commandes | Faux `/ah` (acheter, chercher, `/ah sell 11k`) et faux `/order`, avec les cours vus sur le serveur en décembre 2026. |
| Pluies | Faux paiements, fausses ventes et fausses demandes de TP. `/tpaccept` peut t'emmener dans la fausse base. |

Côté « Client » : réglages (sons, musiques, langue des messages), avatar et 13 thèmes.

## Ajouter des constructions

- **Glisse** un `.litematic`, un `.schem`, un `.nbt` ou un `.zip` sur la fenêtre du menu Mirage : il apparaît dans « Perso ».
- Le dossier de Litematica (`.minecraft/schematics`) est lu aussi : tout ce que tu télécharges avec Litematica ou le mod « Donut Schematics » est déjà là.
- Un auto regear téléchargé marche tout seul dès qu'il a au moins 4 distributeurs ou droppers autour du bloc musical, du bouton ou du levier.
- Les constructions d'un créateur restent les siennes : cite-le si tu montres son stash. Aucune n'est incluse dans ce dépôt, les 27 fournies sont originales (les monuments sont sculptés d'après les créatures du jeu).

## Limites voulues

- **Faux montants** : plus rien à l'écran ne signale qu'ils sont faux. S'en servir pour obtenir un objet ou de l'argent d'un joueur, ce serait une arnaque.
- **Vol** : seulement visuel. Ton vrai personnage reste sur place et tu y reviens en te posant. Sur un serveur public, tu restes à moins de 40 blocs de lui, et ton client ne peut rien toucher pendant ce temps. Un réglage permet de vraiment voler en solo.
- **Extérieur caché** : une fois dans la base, une paroi de roche l'entoure et rien du dehors ne se voit (ciel, terrain, joueurs, animaux). On la traverse pour sortir. De l'extérieur, la façade reste visible. Se coupe avec « Cacher l'extérieur ». La minicarte et la grande carte Xaero, leurs repères et la position dans F3 sont masqués aussi (réglage « Cacher cartes et coordonnées »).
- **Caves** : un stash enterré a besoin de profondeur. Tout près du fond ou du plafond du monde, la construction est décalée en hauteur pour tenir en entier : le mod t'y fait alors entrer par un fondu.
- **Personnage immobile** : dès que tu y entres, ton personnage s'immobilise à l'entrée pour le serveur et seul ton écran se promène. En sortant, tu reprends là où il attend. Pendant ce temps, tu ne peux pas agir sur le vrai monde ; des dégâts te ramènent à lui. Sur un serveur public, tu ne t'éloignes pas de plus de 80 blocs. Attention : le serveur te voit inactif, il peut donc t'expulser pour inactivité.
- Même purement visuel, ce type de mod peut être interdit par le règlement d'un serveur public. À vérifier avant de l'utiliser.

## Pour développer

Java 25 est requis pour compiler (le mod tourne avec Java 21).

```
./gradlew build                                  # crée build/libs/mirage-visuals-….jar
./gradlew runClientGameTest -Ppartie=menu        # parcours automatique avec captures (menu, jeu, serveur, base, galerie, vague, film, apercus)
./gradlew essaiTests -Ppartie=jeu -PautresMods=X # même parcours avec le vrai .jar et d'autres mods
./gradlew essaiJar                               # lance le vrai .jar dans un jeu normal
python3 outils/generer_ressources.py             # régénère textures et sons
python3 outils/generer_icones.py                 # régénère les icônes du tableau
python3 outils/stashs.py [nom]                   # régénère les 9 stashs (outils/nefs.py : moteur commun, outils/schem.py : boîte à outils et vérifications)
python3 outils/nefs.py                           # régénère la cathédrale
python3 outils/bases.py [nom]                    # régénère les 17 autres bases
MIRAGE_TEXTURES=… python3 outils/statues.py      # resculpte les monuments d'après les modèles du jeu
MIRAGE_TEXTURES=… python3 outils/apercu.py a.jpg 3 abm stash_quartz  # aperçu d'une construction sans lancer le jeu
```

Images, sons et musiques générés pour ce projet.
