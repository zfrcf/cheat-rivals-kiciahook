# CastLibre — suivi

## État au 06/12/2026 — version 1.0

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
