# Latence — mesures et méthode

## Ce qui a été mesuré (28/11/2026)

**Banc** : passerelle + Chromium sans écran sur la **même machine** (conteneur Linux, 4 cœurs partagés),
source = **mire de test** (`BRIDGE_SOURCE=mock`) qui encode en H.264 High avec libx264
`superfast/zerolatency`, à un débit réaliste (8–11 Mb/s). Chaque image porte en haut un code-barres
contenant l'heure de sa **création** (avant encodage) ; le navigateur le relit au moment prévu
d'**affichage** (`requestVideoFrameCallback.expectedDisplayTime`).

**Mesuré** = création de l'image → encodage → passerelle → paquets RTP/SRTP → réseau local → tampon de gigue →
décodage → composition/affichage. **Pas mesuré** : la capture + l'encodage **matériel** de la PS5 et le lien
PS5 → passerelle (impossible sans la console).

3 sessions de 30 s par configuration, valeurs = médiane des 3 sessions.

### Résultat final (audio et vidéo découplés, réglage par défaut)

| | 720p 60 ips | 1080p 60 ips |
|---|---|---|
| **Latence création → affichage, p50** | **30,1 ms** | **47,3 ms** |
| p95 | 40,6 ms | 60,5 ms |
| max | 50,1 ms | 69,1 ms |
| Temps interne passerelle (réception image → paquetiseur RTP) | 0,1 ms | 1,4 ms |
| Tampon de gigue navigateur | 8,4 ms | 8,8 ms |
| Décodage navigateur (logiciel ici) | 3,7 ms | 7,4 ms |
| Ping DataChannel aller-retour | 1,3 ms | 2,3 ms |
| **Entrée manette : aller-retour navigateur ↔ passerelle** | **0,9 ms** | 1,5 ms |
| Images/s affichées | 60 | 48 ⚠️ |
| Débit | 8,4 Mb/s | 10,5 Mb/s |
| Temps jusqu'à la 1ʳᵉ image après « Jouer » | 3,0 s | 3,1 s |

⚠️ En 1080p la **mire** plafonne à ~48–52 ips : c'est l'encodeur logiciel de test qui manque de CPU sur ce banc
(4 cœurs partagés avec Chromium), pas la chaîne de relais. Avec la PS5, l'encodage est matériel et ne pèse
pas sur la passerelle.

### Optimisation mesurée : découplage audio / vidéo

aiortc place l'audio et la vidéo dans le même flux WebRTC ; le navigateur retarde alors la vidéo pour la
synchroniser sur le tampon audio. La passerelle donne maintenant un flux distinct à l'audio
(`BRIDGE_AV_SYNC=0`, défaut).

| | avant (synchronisé) | après (découplé) | gain |
|---|---|---|---|
| 1080p60 p50 | 61,6 ms | 47,3 ms | **−14,3 ms** |
| 1080p60 p95 | 79,5 ms | 60,5 ms | −19,0 ms |
| 1080p60 tampon de gigue | 19,8 ms | 8,8 ms | −11,0 ms |
| 720p60 p50 | 31,9 ms | 30,1 ms | −1,8 ms |

Contrepartie : l'audio peut être décalé de quelques ms par rapport à l'image (imperceptible en jeu).

### Autres optimisations en place

- **Aucun ré-encodage** : le H.264 de la PS5 est seulement découpé en paquets (0,1–1,4 ms).
- `jitterBufferTarget = 0` / `playoutDelayHint = 0` sur les récepteurs.
- File vidéo bornée à 3 images ; au-delà purge + demande d'image clé (jamais d'accumulation de retard).
- Entrées en DataChannel non fiable/non ordonné à 120 Hz, paquets obsolètes ignorés.
- Aucun STUN/TURN : chemin direct LAN ou Tailscale.

## Estimation pour la vraie PS5 (à confirmer chez toi)

| Étape | Estimation |
|---|---|
| Capture + encodage matériel PS5 | 8–16 ms (≈ ½ à 1 image) |
| PS5 → passerelle en Ethernet + réassemblage chiaki-ng (FEC) | 1–3 ms |
| Passerelle → téléphone en Wi-Fi 5 GHz (vs ~1 ms sur le banc) | +2–8 ms |
| Décodage **matériel** du téléphone (vs logiciel sur le banc) | 3–8 ms |
| Reste de la chaîne (mesuré) | ≈ 25 ms en 720p |
| **Total estimé, 720p60 en local** | **≈ 40–60 ms** → objectif < 80 ms atteignable |

En 1080p60, compter ≈ 55–75 ms. En 4G via Tailscale, ajouter le RTT/2 de l'opérateur (typiquement 15–40 ms).

## Mesurer la vraie latence chez toi (caméra ralenti)

1. Téléviseur branché sur la PS5 **et** téléphone côte à côte ; caméra en mode ralenti 240 i/s (un
   autre téléphone suffit) filmant les deux écrans et la manette.
2. Lance un jeu avec un retour visuel immédiat (menu PS5 : déplacer la sélection avec la croix).
3. Appuie franchement sur un bouton plusieurs fois.
4. Dans la vidéo, compte les images entre l'appui sur la manette et le changement à l'écran du téléphone :
   `latence (ms) = nombre d'images × 1000 / 240` (≈ 4,2 ms par image).
5. Fais de même pour la TV (référence = latence propre de la PS5 + TV). La différence = coût du streaming.

L'overlay donne en continu une estimation « hors PS5 » (réseau aller + passerelle + gigue + décodage).
