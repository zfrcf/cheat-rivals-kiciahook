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
1. `powershell -NoProfile -ExecutionPolicy Bypass -File installeur\Installer-Serveur.ps1 -ModsClient "<dossier mods du profil Fabric 26.3>"`
2. En administrateur : `installeur\Pare-feu.ps1` (TCP 25565, TCP+UDP 19132, UDP 19133).
3. Lancer `C:\MinecraftServeur\Lancer-serveur.bat`, puis dans la console : `op TonPseudo`.

## Se connecter (réseau local)
- **PC Java** : Multijoueur > Ajouter > adresse IP locale du PC (ex. 192.168.1.x).
- **Switch / Bedrock** : même Wi-Fi que le PC, puis onglet **Amis** > **Parties LAN**. Être connecté à un compte Microsoft sur la Switch.
- Geyser est en `transport: both` : RakNet sur UDP 19132 (détection LAN) + NetherNet sur UDP 19133.
- Si la Switch ne voit rien : lancer `CORRIGER-SWITCH.bat` (pare-feu + config).

## Menu Troll (F10)
30 trolls en 5 catégories : Mouvement, Effets, Frissons, Blocs & mobs, Écran & inventaire. Joueurs à gauche (badge JE = Java, BE = Bedrock), recherche, info-bulles, « Au hasard », « Tout arrêter ».
Aucun troll ne tue ni n'abîme le monde : blocs posés retirés automatiquement, mobs supprimés, casque rendu, protection anti-dégâts de chute — même en cas de déconnexion ou d'arrêt du serveur.
Le mod doit être dans le dossier `mods` du **serveur** et de **ton** profil client 26.3 (avec Fabric API).

## Recompiler le mod
JDK 25 requis : `cd troll-menu-mod && ./gradlew build` → `build/libs/troll-menu-1.0.0.jar`.
