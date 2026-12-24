# Mirage Visuals

Mod client Fabric pour Minecraft Java **1.21.11** : il change ce que **toi seul** vois à l'écran (faux solde, faux paiements, objets remplacés, faux spawners, fausse base…) pour tes vidéos et tes délires. Le serveur et les autres joueurs ne voient rien.

## Installation

1. Installer [Fabric](https://fabricmc.net/use/installer/) pour Minecraft 1.21.11 (loader 0.17.3 ou plus récent).
2. Télécharger [Fabric API](https://modrinth.com/mod/fabric-api) pour 1.21.11.
3. Mettre les deux fichiers dans le dossier `mods` du profil :
   - `fabric-api-….jar`
   - `mirage-visuals-1.21.11-1.5.0.jar`
4. Lancer le jeu, entrer dans un monde, taper **`/mirage`** (ou Maj droite).

À l'installation, **tout est coupé** : le jeu reste normal tant que tu n'actives rien.

## Commandes et touches

| Commande | Action |
|---|---|
| `/mirage` | Ouvrir le menu |
| `/mirage stop` | Tout couper d'un coup |
| `/mirage base <nom>` | Afficher une fausse base devant toi (`/mirage base retirer` pour l'enlever, `/mirage base sortir` pour revenir à ton personnage) |
| `/mirage spawner <nombre>` | Poser une pile de faux spawners |
| `/mirage voler` | Décoller (plastron en cuivre porté) |
| `/mirage solde` | Ouvrir le menu sur le faux solde |
| `/mirage paiements` | Pluie de paiements : marche / arrêt |
| `/mirage tp` | Pluie de demandes de TP : marche / arrêt |

| Touche | Action |
|---|---|
| Maj droite | Ouvrir le menu |
| O | Activer / couper le faux `/pay` |
| K / J | Pluie de paiements : marche-arrêt / un seul (module activé) |
| I / U | Demandes de TP : marche-arrêt / une seule (module activé) |

Si un autre mod utilise déjà une de ces touches (Iris prend O et K), Mirage la lui laisse : passe par les commandes ou choisis une autre touche dans Options → Contrôles.

## Modules

| Module | Effet |
|---|---|
| Faux butin | Remplace un objet par un autre (icône, nom, prix, objet porté), avec 3 packs tout prêts : Richesse, Nether, End. Ajoute un faux `/sell`. |
| Faux solde | Répond à `/bal` et te place dans un faux `/baltop`. |
| Faux /pay | Simule `/pay Joueur 100M` avec la taxe et un son. Rien n'est envoyé au serveur. |
| Solde des autres | Choisis ce que `/bal Joueur` affiche. Tes faux paiements s'y ajoutent. |
| Fausses stats | Change les valeurs du tableau du serveur en gardant ses icônes (ou affiche le sien s'il n'y en a pas). `/stats` et `/stats Joueur` ouvrent une fausse fenêtre. 4 profils, taille, fond et hauteur réglables. |
| Faux média | Pseudo et badge (MEDIA, YOUTUBE, TIKTOK, TWITCH ou au choix, 9 couleurs) dans la liste Tab, le chat et l'étiquette. |
| Faux spawners | 7 créatures : squelette, zombie, creeper, araignée, blaze, golem de fer, enderman. Empilables, avec leur butin, sa valeur et le gain par heure. |
| Vol elytra | Le plastron en cuivre prend l'apparence des élytres. Il faut le porter pour voler. Saut, puis saut en l'air, fusée au clic droit, puissance réglable. |
| Fausse base | 17 bases fournies, ou tes `.schem`, `.litematic` et `.nbt`. Blocs solides, coffres et portes qui s'ouvrent, spawners avec leur interface. Tu peux poser et casser des blocs (clic molette : 64 du bloc visé) et enregistrer le résultat dans un nouveau `.schem`. |
| Retouche d'objet | Change le nom, sa couleur, la quantité, la brillance et les enchantements de l'objet en main. |
| Commandes | Faux menu `/order` où livrer tes faux objets, et ton pseudo remplacé dans les menus d'ordres. |
| Pluies | Faux paiements (avec son) et fausses demandes de TP, vers toi ou vers eux. |

Côté « Client » : réglages (sons, musiques, langue des messages), avatar et 13 thèmes.

Pour ajouter tes constructions : `.minecraft/mirage/schematics` (bouton « Ouvrir le dossier »).

## Limites voulues

- **Serveurs publics** : une petite mention « MIRAGE · visuels fictifs » s'affiche tant que de faux montants sont visibles. Elle évite qu'une capture serve à arnaquer quelqu'un. Elle n'apparaît ni en solo, ni en LAN, ni sur une adresse locale.
- **Vol** : seulement visuel. Ton vrai personnage reste sur place et tu y reviens en te posant. Sur un serveur public, tu restes à moins de 40 blocs de lui, et ton client ne peut rien toucher pendant ce temps. Un réglage permet de vraiment voler en solo.
- **Extérieur caché** : une fois dans la base, une paroi de roche l'entoure et rien du dehors ne se voit (ciel, terrain, joueurs, animaux). On la traverse pour sortir. De l'extérieur, la façade reste visible. Se coupe avec « Cacher l'extérieur ». La minicarte Xaero, ses repères et la position dans F3 sont masqués aussi (réglage « Cacher carte et coordonnées »). La grande carte Xaero (touche M) reste accessible.
- **Personnage immobile** : dès que tu y entres, ton personnage s'immobilise à l'entrée pour le serveur et seul ton écran se promène. En sortant, tu reprends là où il attend. Pendant ce temps, tu ne peux pas agir sur le vrai monde ; des dégâts te ramènent à lui. Sur un serveur public, tu ne t'éloignes pas de plus de 80 blocs. Attention : le serveur te voit inactif, il peut donc t'expulser pour inactivité.
- Même purement visuel, ce type de mod peut être interdit par le règlement d'un serveur public. À vérifier avant de l'utiliser.

## Pour développer

Java 25 est requis pour compiler (le mod tourne avec Java 21).

```
./gradlew build                                  # crée build/libs/mirage-visuals-….jar
./gradlew runClientGameTest -Ppartie=menu        # parcours automatique avec captures (menu, jeu, serveur, base, galerie)
./gradlew essaiTests -Ppartie=jeu -PautresMods=X # même parcours avec le vrai .jar et d'autres mods
./gradlew essaiJar                               # lance le vrai .jar dans un jeu normal
python3 outils/generer_ressources.py             # régénère textures et sons
python3 outils/generer_bases.py                  # régénère les 17 fausses bases
```

Images, sons et musiques générés pour ce projet.
