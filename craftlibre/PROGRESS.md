# CraftLibre — avancement

## Fait (26/12/2026)
- Appli complète : création, installation, plusieurs serveurs, console, commandes à icônes, mods et plugins, réglages, sauvegardes.
- 7 loaders installés et démarrés pour de vrai : Paper, Purpur, Fabric, Quilt, NeoForge, Forge, Vanilla (de 1.8 à 26.4.1).
- Essai de bout en bout sur Android 10 (émulateur) : Fabric 26.4.1 (Java 25), Paper 1.21.11 et NeoForge 1.21.1 (Java 21), Forge 1.20.1 (Java 17), deux serveurs à la fois.
- Toutes les versions Java sur Paper : connexions réelles en 1.8.9, 1.12.2, 1.16.5, 1.20.2 et 1.21.1 sur un serveur 26.4.1.
- Protocole bore vérifié contre un vrai relais local.

## Jamais vérifié
- Le vrai P30, l'adresse publique par playit.gg (il faut le compte d'Antoine) et par bore.pub.

## À faire : Bedrock (Switch, consoles, mobiles)
Depuis Bedrock 26.60, tout passe par NetherNet (WebRTC). Il faut :
1. compiler `libdatachannel-java` (version utilisée par Geyser) pour Android : la version officielle de Maven Central n'a pas 9 fonctions dont Geyser a besoin ;
2. un Geyser avec les demandes de fusion GeyserMC/Geyser#6896 et CloudburstMC/Network#115, pour apparaître dans « Parties en réseau local ». Un utilisateur a confirmé cette combinaison sur une Switch en 1.26.71, un autre sur une PS5 ;
3. pour les joueurs Bedrock par Internet : un tunnel playit de type `nethernet` et son jeton (voir `ServiceTunnels.java` du plugin playit-minecraft-plugin).
