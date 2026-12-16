# Serveur Minecraft des potes — Java + Bedrock (Switch) + Menu Troll

## Ce qu'il y a dedans
- **Fabric 26.3** (version la plus récente gérée par Geyser-Fabric ; la 1.21.11 n'est plus compatible avec le Bedrock à jour de la Switch).
- **Geyser + Floodgate** : les joueurs Bedrock (Switch, mobile, Xbox, PC Bedrock) rejoignent avec leur compte Xbox, sans compte Java.
- Mods serveur (aucun à installer chez les joueurs) : Lithium, FerriteCore (perfs), Universal Graves (tombe à la mort), Ledger (journal des blocs + retour arrière anti-grief), Chunky, spark, No Chat Reports.
- **Menu Troll** (mod maison, `troll-menu-mod/`) : **F10** sur PC Java ouvre le menu. Réservé aux opérateurs. Rien sur Switch (pas de mods possibles sur Bedrock).

## « Sans triche »
- Liste blanche activée, comptes officiels obligatoires (online-mode), mode survie forcé.
- Personne d'autre que toi n'est opérateur → pas de commandes, pas de menu troll pour les autres.
- Ledger : `/ledger inspect`, `/ledger rollback` pour annuler un grief.

## Installation (Windows)
1. `powershell -NoProfile -ExecutionPolicy Bypass -File installeur\Installer-Serveur.ps1 -ModsClient "<dossier mods du profil Fabric 26.3>"`
2. En administrateur : `installeur\Pare-feu.ps1` (ports TCP 25565, TCP+UDP 19132).
3. Lancer `C:\MinecraftServeur\Lancer-serveur.bat`, puis dans la console : `op TonPseudo`.
4. Ajouter les amis : `whitelist add PseudoJava` / `fwhitelist add GamertagXbox` (Bedrock).

## Se connecter
- **PC Java** : adresse IP du PC (réseau local) ou IP publique + redirection du port 25565 sur la box.
- **Bedrock PC/mobile** : « Ajouter un serveur », même IP, port 19132. Au premier essai, accepter « Trust on First Use ».
- **Switch** : pas de bouton « Ajouter un serveur ». L'extension **MCXboxBroadcast** (installée) affiche le serveur dans l'onglet **Amis** : au 1er lancement, la console du serveur donne un code à valider sur microsoft.com/link avec un compte Microsoft « bot » (secondaire), puis ajouter ce compte en ami depuis la Switch. Plan B : appli BedrockTogether sur téléphone (même Wi-Fi).
- Pour jouer à distance : rediriger sur la box **TCP 25565** et **TCP + UDP 19132** vers le PC.

## Menu Troll (F10)
30 trolls en 5 catégories : Mouvement, Effets, Frissons, Blocs & mobs, Écran & inventaire. Joueurs à gauche (badge JE = Java, BE = Bedrock), recherche, info-bulles, « Au hasard », « Tout arrêter ».
Aucun troll ne tue ni n'abîme le monde : blocs posés retirés automatiquement, mobs supprimés, casque rendu, protection anti-dégâts de chute — même en cas de déconnexion ou d'arrêt du serveur.
Le mod doit être dans le dossier `mods` du **serveur** et de **ton** profil client 26.3 (avec Fabric API).

## Recompiler le mod
JDK 25 requis : `cd troll-menu-mod && ./gradlew build` → `build/libs/troll-menu-1.0.0.jar`.
