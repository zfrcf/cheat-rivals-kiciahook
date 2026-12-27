# CraftLibre — avancement

## Fait (26/12/2026)
- Appli complète : création, installation, plusieurs serveurs, console, commandes à icônes, mods et plugins, réglages, sauvegardes.
- 7 loaders installés et démarrés pour de vrai : Paper, Purpur, Fabric, Quilt, NeoForge, Forge, Vanilla (de 1.8 à 26.4.1).
- Essai de bout en bout sur Android 10 (émulateur) : Fabric, Paper, NeoForge, Forge, deux serveurs à la fois.
- Toutes les versions Java sur Paper : connexions réelles en 1.8.9, 1.12.2, 1.16.5, 1.20.2 et 1.21.1 sur un serveur 26.4.1.
- Bedrock : Geyser corrigé et bibliothèque WebRTC compilés ; une fausse console en protocole 2259 (Switch 26.71) trouve le serveur, ouvre la connexion et reçoit la réponse de Geyser.
- Protocole bore vérifié contre un vrai relais local.

## Jamais vérifié
- Une vraie Switch : la connexion d'un vrai compte Xbox en monde local ne peut pas être simulée.
- Le vrai P30, l'adresse publique par playit.gg (Java et Bedrock) et par bore.pub.

## Retour réel du 27/12/2026 (P30, Fabric 1.21.11)
- Le serveur tourne sur le P30 et un PC l'a rejoint par l'adresse playit.gg : la liaison et le tunnel Java marchent.
- Dès que PojavLauncher passait à l'écran, le PC tombait en 6 à 16 s, sans ralentissement du serveur. L'appli était gelée 50 s et plus. Constaté : économie d'énergie active et CraftLibre « gérée automatiquement » par Huawei. Passée en gestion manuelle le 27/12 : à 13:20 UTC, le PC et PojavLauncher (sur le même téléphone) étaient connectés ensemble, sans gel ni coupure.

## Limites connues
- Fabric et Quilt : les jeux Java d'avant la 1.21 ne passent pas.
- Un seul serveur à la fois sur le port de recherche 7551.
