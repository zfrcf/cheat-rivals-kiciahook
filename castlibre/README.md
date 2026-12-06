# CastLibre — caster du téléphone vers n'importe quelle TV

Application Android (7.0 et plus) en français pour envoyer sur la TV :
**photos** (une ou en diaporama), **vidéos**, **musique**, **fichiers** (PDF page par page, images, vidéos),
**YouTube**, **Internet** (pages web et vidéos en ligne) et la **recopie de l'écran** du téléphone.

**Télécharger** : <https://github.com/zfrcf/cheat-rivals-kiciahook/releases/download/castlibre-v1.1/CastLibre.apk>
(sur le téléphone : ouvrir le lien, puis autoriser l'installation depuis le navigateur).

## Compatibilité TV

| Ta TV / ton boîtier | Comment CastLibre lui parle | Photos · vidéos · musique | YouTube | Sites web · recopie |
|---|---|---|---|---|
| Chromecast, Google TV, TV Android (Sony, Philips, TCL, Hisense…) | Google Cast (protocole recodé, sans Google Play) | oui | oui (appli YouTube de la TV) | via le navigateur de la TV |
| Samsung, LG, Sony, Philips, Panasonic, Hisense, TCL, box opérateur… | DLNA / UPnP | oui | oui si la TV accepte DIAL | via le navigateur de la TV |
| Roku, TV Roku | ECP | oui (chaîne « Play on Roku ») | oui | — |
| Fire TV, consoles, toute TV avec un navigateur | **Mode universel** : la TV ouvre `adresse-du-téléphone:8765` | oui | oui (lecteur intégré) | oui |
| Vieille TV sans réseau | — | il faut un boîtier (Chromecast, Fire TV…) ou un câble HDMI | | |

Le téléphone et la TV doivent être sur le **même Wi-Fi**. Le téléphone sert lui-même les fichiers à la TV
(rien ne passe par Internet, aucun compte).

## Utilisation

1. Ouvrir CastLibre → la TV apparaît en haut (sinon « Choisir la TV »).
2. Toucher Photos, Vidéos, Musique, Fichiers, YouTube, Internet ou Recopie d'écran.
3. Depuis une autre appli (YouTube, Galerie, Chrome, Fichiers) : **Partager › Caster sur la TV**.
4. Pendant la lecture : barre en bas (lecture/pause, ±10 s, position) ; **touches volume du téléphone = volume de la TV**.

## Honor 90 / MagicOS 9 / Android 15

Version 1.1 réglée pour ces téléphones (marche aussi sur Huawei EMUI et tout Android 7 à 15) :

- **Une seule fois, à l'ouverture** : la carte violette de l'accueil propose
  1. « Batterie : sans restriction » (fenêtre Android, répondre Autoriser) ;
  2. « Lancement des applis : manuel » → CastLibre → désactiver « Gérer automatiquement »,
     laisser « Lancement auto », « Lancement secondaire » et « Exécution en arrière-plan » activés.
  Sans cela, MagicOS coupe la diffusion quelques minutes après l'extinction de l'écran.
- **Wi-Fi+** (Paramètres › Wi-Fi › Wi-Fi+) : à désactiver si la TV disparaît — il bascule en 5G/4G quand le Wi-Fi faiblit.
- **TV introuvable** : « Choisir la TV » › « Ajouter une TV par son adresse IP » (adresse lue dans les réglages réseau de la TV).
  La recherche utilise aussi le service mDNS d'Android, plus fiable que le multicast sur MagicOS.
- **Projection avec le son** : Centre de contrôle (glisser depuis le haut à droite) › « Projection » (Miracast intégré).
- **Recopie CastLibre** : Android 15 propose « Une seule appli » ou « Tout l'écran » ; les deux marchent. La recopie
  peut s'arrêter quand l'écran se verrouille (selon la version d'Android) : l'appli le signale alors.
- Affichage bord à bord d'Android 15, geste retour prédictif, icône à thème (MagicOS « icônes monochromes »).

## Limites (à connaître)

- **iPhone** : non couvert. Une version iOS demande un Mac et un compte développeur Apple.
- **YouTube sur TV** : lancement à distance par les mêmes voies que l'appli YouTube officielle, mais non documentées :
  Google peut les modifier. Solution de repli : mode universel (lecteur YouTube dans le navigateur de la TV).
- **Netflix, Disney+, Canal+…** (contenus protégés) : non diffusables, ni par recopie navigateur.
- **Formats** : c'est la TV qui décode. Une vidéo HEVC/H.265 peut être refusée par une TV ancienne → recopie d'écran.
- **Recopie d'écran CastLibre** : image seule, ~12 images/s, petit décalage. Pour le son et la fluidité,
  le bouton « projection d'Android » ouvre Smart View / Miracast / Cast intégré au téléphone.

## Technique

- `core/` : moteur en Kotlin pur, testé sur PC — serveur HTTP (requêtes Range + en-têtes DLNA), DLNA/UPnP (SOAP),
  Google Cast v2 (TLS + protobuf écrit à la main), DIAL + API « Lounge » YouTube, Roku ECP, découverte SSDP + mDNS,
  page récepteur HTML compatible vieux navigateurs de TV (ES5, long-polling), flux MJPEG pour la recopie.
- `app/` : appli Android Jetpack Compose (service au premier plan pour garder le téléphone joignable, MediaProjection).
- Tests : `./gradlew :core:test` (16 tests dont un faux Chromecast et l'ajout par IP), `:core:runHarness` contre un vrai renderer DLNA
  (gmediarender), banc Playwright de la page récepteur (`:core:runReceiverDemo`).
- Compilation et publication : `.github/workflows/castlibre.yml` (un commit contenant `[publier vX.Y]` crée la release).
