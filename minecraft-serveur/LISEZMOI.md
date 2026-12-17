# Serveur Minecraft des potes — Java + Bedrock (Switch) + Menu Troll

## Ce qu'il y a dedans
- **Fabric 26.3** (version la plus récente gérée par Geyser-Fabric ; la 1.21.11 n'est plus compatible avec le Bedrock à jour de la Switch).
- **Geyser + Floodgate** : les joueurs Bedrock (Switch, mobile, Xbox, PC Bedrock) rejoignent avec leur compte Xbox, sans compte Java.
- Mods serveur (aucun à installer chez les joueurs) : Lithium, FerriteCore (perfs), Universal Graves (tombe à la mort), Ledger (journal des blocs + retour arrière anti-grief), Chunky, spark, No Chat Reports.
- **Menu Troll** (mod maison, `troll-menu-mod/`) : **F10** sur PC Java ouvre le menu. Réservé aux opérateurs. Rien sur Switch (pas de mods possibles sur Bedrock).

## Client Java 1.21.11
Le serveur tourne en 26.3 (obligatoire pour la Switch en Bedrock 26.71) ; **ViaVersion + ViaBackwards** laissent entrer les clients Java 1.21.11.
Le menu F10 côté client est `troll-menu-client-1.21.11` (dossier `mod-client`, avec Fabric API 1.21.11), à mettre dans le dossier `mods` du profil 1.21.11.

## « Sans triche »
- Jeu en réseau local uniquement (pas de redirection de ports), comptes officiels obligatoires (online-mode), mode survie forcé.
- Personne d'autre que toi n'est opérateur → pas de commandes, pas de menu troll pour les autres.
- Ledger : `/ledger inspect`, `/ledger rollback` pour annuler un grief.

## Installation (Windows)
1. Double-cliquer `INSTALLER.bat` (accepter la demande administrateur pour le pare-feu).
2. Lancer `C:\MinecraftServeur\Lancer-serveur.bat`, puis dans la console : `op TonPseudo`.
   L'adresse IP locale du PC s'affiche en haut de la console.

## Se connecter (réseau local)
- **PC Java 1.21.11** : Multijoueur > Ajouter > l'IP affichée dans la console.

### Switch — option 1 : onglet Amis (MCXboxBroadcast)
La Switch n'affiche plus les « Parties LAN » d'un serveur Geyser : on passe par un compte « bot ».
1. Créer un compte Microsoft **secondaire** (gratuit) — pas ton compte principal.
2. Au 1er lancement, la console affiche un lien `microsoft.com/link` + un code : s'y connecter avec le compte secondaire.
3. Sur la Switch, ajouter ce compte en ami (son gamertag) ; il t'ajoute en retour automatiquement.
4. Minecraft > **Jouer** > onglet **Amis** : le serveur apparaît, rejoindre.
La Switch se connecte ensuite directement à l'IP locale du PC (port 19132).

### Switch — option 2 : appli téléphone (même Wi-Fi)
1. Installer **BedrockTogether** (Android/iOS) ou **MC Companion**.
2. Saisir l'IP locale du PC et le port **19132**, lancer.
3. Sur la Switch : **Jouer** > **Amis** > **Parties LAN** : le serveur apparaît.
Le téléphone doit rester ouvert sur l'appli pendant la connexion.

- Si rien ne marche : `CORRIGER-SWITCH.bat` (pare-feu + config Geyser).

## Menu Troll (F10)
30 trolls en 5 catégories : Mouvement, Effets, Frissons, Blocs & mobs, Écran & inventaire. Joueurs à gauche (badge JE = Java, BE = Bedrock), recherche, info-bulles, « Au hasard », « Tout arrêter ».
Aucun troll ne tue ni n'abîme le monde : blocs posés retirés automatiquement, mobs supprimés, casque rendu, protection anti-dégâts de chute — même en cas de déconnexion ou d'arrêt du serveur.
Le mod doit être dans le dossier `mods` du **serveur** et de **ton** profil client 26.3 (avec Fabric API).

## Recompiler le mod
JDK 25 requis : `cd troll-menu-mod && ./gradlew build` → `build/libs/troll-menu-1.0.0.jar`.
