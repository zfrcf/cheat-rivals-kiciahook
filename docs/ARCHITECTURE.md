# Architecture et choix techniques

```
 Téléphone (Chrome Android / Safari iOS)                 Maison
 ┌──────────────────────────────┐   Tailscale (WireGuard)  ┌──────────────────────────────────────────┐
 │ PWA                          │  HTTPS : connexion,      │ Passerelle (Pi 5 / mini-PC / Mac)        │
 │  • <video> WebRTC            │  signalisation           │                                          │
 │  • Gamepad API 120 Hz ───────┼─ DataChannel non fiable ─┼─▶ aiohttp + aiortc (Python)              │
 │  • overlay, tactile, réglages│◀─ RTP H.264 + Opus ──────┼── relais sans ré-encodage                │
 └──────────────────────────────┘   (UDP direct 100.x)     │        ▲ stdin/stdout (binaire)          │
        ▲ Bluetooth                                       │        ▼                                 │
   DualSense / Xbox                                       │  ps5rp (C) + librairie chiaki-ng ────────┼─▶ PS5
                                                          └──────────────────────────────────────────┘ Remote Play
                                                                                                        (Takion/UDP chiffré)
```

## Choix, avec la raison de chacun

| Choix | Pourquoi |
|---|---|
| **Librairie chiaki-ng** (C) pour le protocole Remote Play | Référence open source maintenue (commit de nov. 2026), compatible firmwares PS5 récents, gère FEC, chiffrement, gâchettes analogiques et vibrations — pyremoteplay (dernière version 2023) ne gère ni gâchettes analogiques ni vibrations. |
| **Binaire `ps5rp` séparé** piloté par stdin/stdout | Isole le code C : un plantage protocole ne fait pas tomber le serveur web, et la passerelle Python reste simple (aucune liaison C/Python à maintenir). |
| **Secrets PS5 passés par variables d'environnement** à `ps5rp` | N'apparaissent pas dans `ps`/l'historique ; jamais dans le code ni dans Git. |
| **Python + aiohttp + aiortc** pour WebRTC | aiortc sait envoyer des paquets **déjà encodés** (`av.Packet`) : le H.264 de la PS5 est seulement découpé en paquets RTP, jamais décodé ni ré-encodé. |
| **Passthrough H.264** | Zéro coût CPU d'encodage, zéro perte de qualité, latence ajoutée ≈ 1–3 ms. Le ré-encodage matériel n'est donc pas nécessaire (et il n'est pas implémenté). |
| **H.264 uniquement** (pas HEVC/HDR) | Seul codec décodé matériellement en WebRTC à la fois par Chrome Android et Safari iOS. |
| **Annonce SDP du profil High** (`64…`) | La PS5 envoie du H.264 High ; le SDP décrit honnêtement le flux relayé. Si le navigateur ne propose que Main/Baseline, le décodeur décode quand même le flux (vérifié en test). |
| **Ré-injection SPS/PPS devant chaque IDR** | chiaki-ng livre l'entête vidéo à part ; un décodeur WebRTC exige SPS+PPS+IDR dans la même image. |
| **PLI navigateur → demande d'IDR à la PS5** | Sans ré-encodage, seule la console peut produire une image clé ; `chiaki_session_request_idr` est appelé (limité à 2/s). |
| **File vidéo max 3 images** puis purge + IDR | Si le lien sature, on préfère sauter à une image fraîche plutôt que d'accumuler du retard. |
| **Opus relayé tel quel** | La PS5 envoie déjà de l'Opus 48 kHz (trames de 10 ms) : c'est le codec audio natif de WebRTC. |
| **DataChannel `ordered:false, maxRetransmits:0`** à 120 Hz | Un état manette perdu est remplacé 8 ms plus tard par le suivant ; aucune retransmission ni blocage de file. Les paquets plus anciens que le dernier appliqué sont ignorés (numéro de séquence). |
| **Paquet manette de 24 octets** dont 20 octets identiques à l'état attendu par `ps5rp` | Pas de conversion côté passerelle ; décodage trivial et testable. |
| **`enable_dualsense = false`** côté session PS5 | La PS5 envoie alors des vibrations « 2 moteurs », jouables par `vibrationActuator` ; l'haptique HD/gâchettes adaptatives ne sont pas pilotables depuis un navigateur. |
| **Une session PS5 par connexion WebRTC**, gardée 15 s après déconnexion | Le premier écran est une IDR propre ; une reconnexion rapide (changement d'appli, coupure 4G courte) ne relance pas la session. |
| **Aucun serveur STUN par défaut** | Avec Tailscale, l'adresse 100.x de la passerelle est directement joignable ; aucune fuite d'IP vers un STUN public. TURN optionnel pour Cloudflare. |
| **Mot de passe Argon2id + TOTP** | Deux facteurs, identique sur Android et iOS, sans dépendre d'un nom de domaine fixe comme les passkeys. Anti-rejeu du code TOTP, verrouillage après 5 échecs/IP et 20 échecs/heure au total. |
| **Cookie de session `HttpOnly; Secure; SameSite=Strict`** + contrôle d'`Origin` + JSON obligatoire | Protège contre le vol de session par script et le CSRF. |
| **CSP stricte (`script-src 'self'`)**, pas de JS inline | Limite l'impact d'une éventuelle injection. |
| **Écoute sur 127.0.0.1** + `tailscale serve` | Aucun port ouvert sur la box ; seul ton tailnet atteint la passerelle, en HTTPS avec un vrai certificat. |
| **Docker `network_mode: host`** | WebRTC utilise des ports UDP dynamiques et la PS5 se découvre en UDP sur le LAN : le NAT Docker casserait les deux. |
| **Conteneur non-root, lecture seule, `cap_drop: ALL`** | Réduit la surface en cas de faille. |
| **PWA sans framework** (ES modules) | Moins de 40 Ko de JS, pas de build, chargement instantané, CSP simple. |
| **Mire de test intégrée** (`BRIDGE_SOURCE=mock`) | Valide toute la chaîne (WebRTC, manette, vibration, latence) sans PS5, et sert de référence de mesure. |
