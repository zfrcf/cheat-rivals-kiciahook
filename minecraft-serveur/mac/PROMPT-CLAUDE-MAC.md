# Prompt à coller dans Claude Code sur le Mac (ouvert dans le dossier MinecraftServeur)

Parle-moi uniquement en français. Tu travailles en LOCAL sur ce Mac, dans le dossier
MinecraftServeur où se trouve ce fichier. Ne crée aucun dépôt GitHub, ne fais aucun git,
ne publie rien en ligne. Ne me pose de question que si tu es vraiment bloqué.

## Contexte
- Ce dossier contient un serveur Minecraft COMPLET (rien à télécharger) :
  - `serveur/` : Fabric 26.3 + Geyser + Floodgate (Bedrock) + ViaVersion/ViaBackwards
    (pour que le client Java 1.21.11 puisse entrer) + mod « Menu Troll » + extension
    MCXboxBroadcast (pour la Switch).
  - `java/` : Java 25 (Temurin JRE) pour Mac Apple Silicon (aarch64) et Intel (x64).
  - `client/` : installeur Fabric, mod client `troll-menu-client-1.21.11-1.0.0.jar`, Fabric API 1.21.11.
  - `installer-mac.sh` et `Lancer-serveur.command` : scripts prêts.
- Mon Minecraft Java sur ce Mac est en **1.21.11** (je ne peux pas le changer).
- Ma Switch est en Minecraft Bedrock **26.71** (je ne peux pas la changer).
- Je veux jouer en **réseau local uniquement** (même Wi-Fi), pas de serveur public, pas de Bedrock Connect.

## Ce que tu dois faire
1. Vérifie l'architecture (`uname -m`) et l'espace disque libre (≥ 2 Go).
2. Lance `bash installer-mac.sh` et lis `installation.log`. Corrige toute erreur :
   - Java : `java/jre/Contents/Home/bin/java -version` doit afficher 25.
   - Si `com.apple.quarantine` bloque, enlève-le avec `xattr -dr com.apple.quarantine .`
   - Le mod client doit être dans le dossier `mods` de mon profil Fabric 1.21.11.
     Par défaut : `~/Library/Application Support/minecraft/mods`. Si j'utilise un autre
     launcher (Prism, Modrinth, CurseForge, Lunar…), trouve le dossier `mods` de mon instance
     1.21.11 Fabric et relance `bash installer-mac.sh "<ce dossier>"`.
     Fabric Loader doit être installé pour 1.21.11 (l'installeur s'en charge pour le launcher officiel).
3. Lance le serveur dans un Terminal : `bash Lancer-serveur.command`
   (ou double-clic). Attends « Done » dans la console. Vérifie dans les logs
   (`serveur/logs/latest.log`) : « Menu Troll prêt (30 trolls) », « Started Geyser on UDP port 19132 »,
   « Enabled extension MCXboxBroadcast ». Aucune ligne ERROR bloquante.
4. Si macOS demande « Autoriser les connexions entrantes pour java ? » : je dois cliquer **Autoriser**.
   Sinon, ajoute Java au pare-feu :
   `sudo /usr/libexec/ApplicationFirewall/socketfilterfw --add <chemin java> --unblockapp <chemin java>`
5. Donne-moi l'IP locale du Mac (`ipconfig getifaddr en0`).
6. Dans la console du serveur, tape `op <mon pseudo Java>` (demande-moi mon pseudo si tu ne le trouves pas
   dans `serveur/usercache.json` après ma première connexion).

## Connexions à m'expliquer pas à pas
- **Java 1.21.11 (Mac)** : launcher > profil fabric-loader 1.21.11 > Multijoueur > Ajouter > IP du Mac.
  Touche **F10** en jeu : menu troll (réservé aux op).
- **Switch, option 1 (MCXboxBroadcast)** : la console affiche un code + `https://www.microsoft.com/link`.
  Je m'y connecte avec un compte Microsoft **secondaire** (le « bot »). Sur la Switch j'ajoute ce compte en
  ami, puis Jouer > Amis : le serveur apparaît. Le gamertag du bot est dans les logs après connexion.
- **Switch, option 2 (appli téléphone)** : BedrockTogether ou MC Companion sur le même Wi-Fi,
  IP du Mac + port 19132, puis Switch > Jouer > Amis > Parties LAN.

## Règles
- Ne modifie pas les versions des mods ni la version du serveur (26.3 obligatoire pour la Switch 26.71,
  ViaBackwards fait entrer le client 1.21.11).
- `online-mode=true` reste activé (sans triche, comptes officiels).
- Le Mac ne doit pas se mettre en veille pendant la partie (le script utilise `caffeinate`).
- Pour arrêter le serveur : taper `stop` dans la console (jamais fermer brutalement la fenêtre).
- À la fin, fais-moi un récapitulatif court : ce qui marche, ce qui reste à faire de mon côté.
