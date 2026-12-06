# CastLibre — suivi

## État au 06/12/2026 — version 1.1 (Honor 90 / MagicOS 9 / Android 15)

Fait et vérifié dans le conteneur cloud :
- targetSdk 35 (Android 15) : bord à bord + marges (barre de lecture, clavier), retour prédictif, icône monochrome.
- MagicOS/EMUI : carte batterie (ignorer l'optimisation + « Lancement des applications » Honor `com.hihonor.systemmanager`),
  conseils Wi-Fi+ / VPN, ouverture de la « Projection » Honor.
- Ajout d'une TV par IP (`DeviceProbe`) : port 8009 + nom eureka_info (Chromecast), 8060 (Roku), M-SEARCH direct.
  Trouvé en test : libupnp ne répond à un M-SEARCH direct que si `HOST: 239.255.255.250:1900` → on envoie les 2 formes.
- Découverte Chromecast doublée par NsdManager (mDNS système), fusion par adresse IP.
- Recopie : `onCapturedContentResize` (partage d'une seule appli, Android 14+), WindowMetrics, redimensionnement sans
  recréer l'écran virtuel (interdit depuis Android 14), arrêt par Android signalé à l'utilisateur.
- Notification « Arrêter » → service (plus d'ouverture d'activité depuis l'arrière-plan).
- Tests : 16 tests `core` OK ; DLNA de bout en bout + ajout par IP contre gmediarender OK ; lint Android : 0 erreur.

Jamais testé : sur un vrai Honor 90 (MagicOS 9). Les écrans Honor visés par les boutons (`StartupNormalAppListActivity`,
`com.hihonor.android.airsharing`) sont repris de la doc communautaire : s'ils n'existent pas, l'appli bascule sur la fiche
de l'appli / le message « Centre de contrôle › Projection ».


## Version 1.0 (06/12/2026)

Fait et vérifié dans le conteneur cloud :
- Moteur `core/` : 13 tests unitaires OK (protobuf Cast, liens YouTube, Range HTTP, description UPnP, mDNS, SSDP,
  serveur HTTP, long-polling, faux Chromecast complet : lancement, chargement, pause, avance, volume, arrêt).
- DLNA de bout en bout contre gmediarender : découverte SSDP, lecture, pause, avance à 12 s, volume 30 %, arrêt → OK.
- Page récepteur (navigateur TV simulé Samsung/Tizen sous Chromium) : 16 vérifications OK (photo, vidéo, pause, avance,
  volume, recopie MJPEG, page web, YouTube intégré, retour accueil, rechargement, blocage du son avant « OK »).
- APK release R8 : 1,6 Mo, minSdk 24, targetSdk 34.

Jamais testé (impossible depuis le cloud) :
- Vraie TV (Samsung/LG/Sony…), vrai Chromecast, Roku, Fire TV.
- Lancement YouTube distant (API Lounge + DIAL) : dépend de Google.
- Recopie d'écran sur un vrai téléphone (MediaProjection), découverte sur un vrai Wi-Fi domestique.

## Prochaines étapes
1. Test réel chez Antoine : TV du salon (marque ?), photos, vidéo, YouTube, recopie → noter ce qui coince.
2. Selon les retours : file de lecture (plusieurs vidéos/musiques), sous-titres .srt, conversion HEVC→H.264 si TV ancienne.
3. Version iPhone : nécessite le Mac (Xcode) et un compte Apple.
