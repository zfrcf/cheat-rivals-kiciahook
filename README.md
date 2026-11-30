# PS5 Remote Web

Jouer à **ta** PS5 depuis le navigateur de ton téléphone (Chrome Android, Safari iOS), avec une manette
DualSense ou Xbox appairée en Bluetooth au téléphone. Une passerelle à la maison parle le protocole
Remote Play à la console (librairie **chiaki-ng**) et relaie la vidéo **H.264 sans ré-encodage** et l'audio
**Opus** en **WebRTC**. Les entrées manette remontent par un DataChannel non fiable à 120 Hz.

- Mono-utilisateur, mono-console. Mot de passe + code TOTP.
- Aucun port ouvert sur la box : accès via **Tailscale** (recommandé).
- Interface entièrement en français.

Détails et justification de chaque choix : [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) ·
Mesures de latence : [`docs/LATENCE.md`](docs/LATENCE.md)

```
/bridge     passerelle : ps5rp (C, chiaki-ng) + serveur Python (aiohttp, aiortc)
/web        PWA (HTML/CSS/JS sans framework)
/tests/e2e  tests de bout en bout Playwright (mire de test)
/scripts    compilation de ps5rp hors Docker
docker-compose.yml, .env.example
```

---

## ⚠️ Limites à connaître avant de commencer

| Limite | Effet | Contournement |
|---|---|---|
| **Rien n'a pu être testé avec une vraie PS5** : le développement s'est fait dans un conteneur cloud sans accès à ton réseau. | Le jalon 1 (réveil, enregistrement, session) est codé sur l'API de chiaki-ng, compile et a été testé sur ses chemins d'erreur, mais **sa validation réelle se fait chez toi** (étape 6). | Lance `test-session` et envoie-moi les logs en cas d'échec. |
| **iPhone : pas d'API plein écran** (seul l'iPad l'a) et **pas de verrouillage paysage**. | Dans Safari, les barres restent visibles. | **Ajouter à l'écran d'accueil** (Partager → « Sur l'écran d'accueil ») : l'appli s'ouvre alors sans barres. Un message demande de tourner le téléphone en paysage. |
| **iPhone : pas de vibration manette** (`vibrationActuator` absent de Safari). | Pas de retour de force sur iOS. | Aucun côté web. Sur Android/Chrome la vibration est détectée et utilisée si disponible. |
| **Fonctions DualSense avancées** : gâchettes adaptatives, haptique HD, gyroscope, haut-parleur, micro. | Non transmises (un navigateur ne peut pas les piloter). | Vibrations classiques 2 moteurs uniquement. |
| **Pavé tactile de la DualSense** : le navigateur ne donne que le **clic**, pas la position du doigt. | Glisser sur le pavé impossible depuis la manette. | Zone tactile en haut de l'écran (contrôles tactiles). |
| **Android 10 (ex. Huawei P30) + DualSense** : mapping souvent « non standard » (boutons mélangés). | Touches inversées. | Bouton **« Configurer les boutons de la manette »** sur l'accueil (assistant, mémorisé par manette). |
| **Cloudflare Tunnel ne transporte pas l'UDP**. | La vidéo WebRTC ne passe pas par le tunnel. | Il faut en plus un relais **TURN** (`BRIDGE_TURN_*`). Non testé ici → **Tailscale fortement recommandé**. |
| **Une seule session Remote Play à la fois** (limite PS5). | Si l'appli PlayStation officielle est connectée, la connexion est refusée (« déjà utilisée »). | Fermer l'autre session. |
| **Latence côté console non mesurable ici**. | Les chiffres de `docs/LATENCE.md` excluent l'encodage PS5 et le Wi-Fi console. | Méthode de mesure réelle (caméra ralenti) décrite dans `docs/LATENCE.md`. |
| **Licence** : chiaki-ng est sous AGPL-3.0 ; `ps5rp` qui la lie l'est donc aussi. | Usage personnel : aucun souci. Si tu redistribues/héberges pour d'autres, tu dois publier les sources. | — |

---

## Matériel conseillé

- **Passerelle** : Raspberry Pi 5 (4 Go suffisent) ou mini-PC, **en Ethernet** (le Wi-Fi ajoute de la gigue).
- **PS5 en Ethernet** de préférence, avec une **IP fixe** (réservation DHCP dans ta box).
- Téléphone en **Wi-Fi 5 GHz** à la maison.

---

## Installation express (PC Linux) — recommandé

Sur le PC Linux de la maison (Debian, Ubuntu, Mint, Raspberry Pi OS), dans un terminal :

```bash
curl -fsSL https://raw.githubusercontent.com/zfrcf/cheat-rivals-kiciahook/claude/ps5-remote-play-browser-25nq13/scripts/install-linux.sh | bash
```

Le script installe Docker et Tailscale, construit l'image, puis te demande dans l'ordre : le mot de passe,
le scan du QR code TOTP, l'IP de la PS5, la connexion PlayStation (identifiant PSN) et le code à 8 chiffres
de la PS5. Il lance ensuite le test réel de session (jalon 1), démarre la passerelle et l'expose via
Tailscale. Il affiche à la fin l'adresse à ouvrir sur le téléphone. Relançable sans risque.

**PC pas allumé en permanence** : la passerelle redémarre seule avec le PC, mais il doit être allumé pour
jouer à distance. Pour l'allumer de loin, active le *Wake-on-LAN* dans le BIOS et utilise la fonction de
réveil de ta box (Freebox, Livebox, Bbox, SFR l'ont dans leur appli).

## Installation pas à pas (manuelle)

### 0. Préparer la PS5 (une fois)

1. *Paramètres → Système → Lecture à distance* : **Activer la lecture à distance**.
2. *Paramètres → Système → Économie d'énergie → Fonctions disponibles en mode repos* :
   **Rester connecté à Internet** + **Activer la mise sous tension de la PS5 depuis le réseau**.
3. Note l'IP de la PS5 : *Paramètres → Réseau → Afficher l'état de la connexion*. Réserve-la dans ta box.

### 1. Installer Docker et récupérer le projet (sur la passerelle)

```bash
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER   # puis se déconnecter/reconnecter
git clone https://github.com/zfrcf/cheat-rivals-kiciahook.git ps5-remote-web
cd ps5-remote-web
git checkout claude/ps5-remote-play-browser-25nq13
cp .env.example .env
```

### 2. Construire l'image

```bash
docker compose build        # compile chiaki-ng + ps5rp : ~3 min sur PC, ~10 min sur Pi 5
```

### 3. Créer l'accès sécurisé (mot de passe + TOTP)

```bash
docker compose run --rm -it bridge hash-password   # colle la ligne BRIDGE_PASSWORD_HASH=... dans .env
docker compose run --rm bridge totp-setup          # colle BRIDGE_TOTP_SECRET=... et scanne le QR code
```

Le QR code s'ajoute dans Google Authenticator, Aegis, 1Password, etc.

### 4. Obtenir ton identifiant PSN (`PSN_ACCOUNT_ID`)

```bash
docker compose run --rm -it bridge psn-account-id
```

Ouvre le lien affiché, connecte-toi à ton compte PlayStation, puis colle l'adresse de la page « redirect ».
Copie la ligne `PSN_ACCOUNT_ID=...` dans `.env`. Renseigne aussi `PS5_HOST=` (IP de la PS5).

### 5. Lier la passerelle à la PS5 (enregistrement)

1. PS5 allumée : *Paramètres → Système → Lecture à distance → Lier un appareil* → un **code à 8 chiffres** s'affiche.
2. Dans les 5 minutes :

```bash
docker compose run --rm bridge register --pin 12345678
```

3. Copie `PS5_REGIST_KEY=...` et `PS5_RP_KEY=...` dans `.env`.

### 6. ✅ Jalon 1 — réveil, session, logs

```bash
docker compose run --rm bridge check                      # configuration complète ?
docker compose run --rm bridge discover                   # PS5 allumée / en veille ?
docker compose run --rm bridge wake                       # mets la PS5 en veille avant pour tester le réveil
docker compose run --rm bridge test-session --seconds 15  # ouvre une vraie session Remote Play
```

Résultat attendu de `test-session` :

```
INFO passerelle.source : Session Remote Play ouverte ✅
INFO passerelle.test : Session ouverte : oui ✅
INFO passerelle.test : Première image après 1.8 s
INFO passerelle.test : Images vidéo : 900 (60.0 ips), dont 1 IDR, débit moyen 9.8 Mbit/s
INFO passerelle.test : Flux H.264 : profil High, niveau 4.2 (profile-level-id 64002a)
INFO passerelle.test : Trames audio Opus : 1500
```

(Les valeurs exactes varieront ; l'important : session ouverte, images > 0, audio > 0.)
Pour des logs détaillés du protocole : `docker compose run --rm -e PS5RP_VERBOSE=1 bridge test-session`.

### 7. Démarrer la passerelle

```bash
docker compose up -d
docker compose logs -f bridge
```

Elle écoute sur `127.0.0.1:8080` uniquement (invisible depuis le réseau, c'est voulu).

### 8. Accès sécurisé via Tailscale (maison **et** 4G)

Sur la passerelle :

```bash
curl -fsSL https://tailscale.com/install.sh | sh
sudo tailscale up
sudo tailscale serve --bg http://127.0.0.1:8080
tailscale serve status      # affiche https://<passerelle>.<ton-tailnet>.ts.net
```

Dans la console d'administration Tailscale (*DNS*) : active **MagicDNS** et **HTTPS Certificates**.

Sur le téléphone : installe l'appli **Tailscale**, connecte-toi au même compte, puis ouvre
`https://<passerelle>.<ton-tailnet>.ts.net`.

- Le HTTPS (certificat valide) est obligatoire : manette, verrouillage d'écran et installation PWA ne marchent qu'en contexte sécurisé.
- La vidéo passe en UDP **directement** entre le téléphone et la passerelle (adresse 100.x), chiffrée par WireGuard **et** DTLS-SRTP.
- Garde Tailscale actif aussi à la maison : il choisit tout seul le chemin local direct.
- En 4G, si Tailscale passe par un relais « DERP » (`tailscale status` affiche `relay`), la latence augmente : c'est le NAT de l'opérateur.

### 9. Installer l'appli sur le téléphone

- **Android / Chrome** : menu ⋮ → **Installer l'application**.
- **iPhone / Safari** : Partager → **Sur l'écran d'accueil** (indispensable pour le plein écran).

### 10. Manette

- **DualSense** : maintenir **PS + Créer** 3 s (la barre clignote), puis appairer dans les réglages Bluetooth du téléphone.
- **Manette Xbox** : maintenir le bouton d'appairage, puis appairer.
- Ouvre l'appli, **appuie sur un bouton** (le navigateur ne signale la manette qu'après une pression).
- Si les boutons sont mélangés : **« Configurer les boutons de la manette »**.

---

## Utilisation

- **▶ Jouer** : réveille la PS5 si besoin (jusqu'à 45 s), passe en plein écran paysage et garde l'écran allumé.
- **Overlay** (haut de l'écran) : ping, images/s, débit, latence estimée, manette ; boutons **PS**, **Share**, **Options** (maintenus tant que le doigt reste appuyé), 📊 (statistiques), ✕ (quitter).
- **Contrôles tactiles** : affichés automatiquement sans manette (réglable : Auto / Toujours / Jamais).
- **Réglages** : 720p/1080p, 30/60 ips, débit (auto = 10 Mb/s en 720p, 15 Mb/s en 1080p), zone morte des sticks, vibration du téléphone en secours.
- **Mettre en veille** : envoie la PS5 en mode repos.

Conseil latence : **720p 60 ips** est le meilleur compromis sur téléphone (encodage PS5 plus rapide, moins de données).

---

## Sans Docker (Mac, ou Linux natif)

```bash
./scripts/build-ps5rp.sh                       # dépendances listées en tête du script
python3 -m venv .venv && . .venv/bin/activate
pip install -r bridge/requirements.txt
set -a && . ./.env && set +a
export PS5RP_BIN=$PWD/bridge/build/ps5rp
cd bridge && python -m app check && python -m app serve
```

Sur Mac, Docker Desktop ne fournit pas un vrai réseau « host » : l'installation native est préférable.
⚠️ La compilation macOS n'a pas pu être testée ici (Linux uniquement).

---

## Tests

| Test | Commande | Ce qu'il vérifie |
|---|---|---|
| Unitaires passerelle | `cd bridge && pip install -r requirements-dev.txt && pytest` | H.264 (SPS/PPS, IDR), paquets manette, ordre/doublons, auth (TOTP, anti-rejeu, verrouillage), API, en-têtes de sécurité |
| Bout en bout (mire) | `BRIDGE_SOURCE=mock` puis `node tests/e2e/e2e.cjs` | Connexion, vidéo décodée, audio Opus, manette → passerelle, vibration → manette, overlay, latences |
| Manette non standard | `node tests/e2e/remap.cjs` | Assistant de configuration (boutons permutés, croix « hat », gâchettes sur axes) |
| Jalon 1 réel | `python -m app test-session` | Réveil + session PS5 + réception vidéo/audio |

Les tests E2E demandent `npm i playwright` (ou un Playwright déjà installé) et les variables
`BRIDGE_URL`, `RP_PASSWORD`, `RP_TOTP_SECRET`.

---

## Dépannage

| Symptôme | Piste |
|---|---|
| `PS5 injoignable` | Mauvaise `PS5_HOST`, PS5 éteinte (pas en veille), ou passerelle sur un autre sous-réseau/VLAN. |
| Le réveil ne marche pas | Vérifie l'étape 0.2 (mise sous tension depuis le réseau). |
| `Session Request: Connection Refused` | Clés d'enregistrement invalides : refais l'étape 5. |
| `déjà utilisée` | Ferme l'appli PS Remote Play officielle / une autre session. |
| `Version Mismatch` | Firmware PS5 plus récent que chiaki-ng figé : mets à jour `CHIAKI_NG_COMMIT` dans `bridge/Dockerfile` et reconstruis. |
| Écran noir, son OK | Ouvre 📊 : si `0 ips`, regarde les logs (`docker compose logs bridge`) ; une demande d'image clé est envoyée automatiquement. |
| WebRTC « connexion perdue » en 4G | `tailscale status` sur le téléphone ; vérifier que la passerelle est en ligne. |
| La manette n'apparaît pas | Appuie sur un bouton après l'ouverture de la page ; l'API Gamepad exige HTTPS. |
| Saccades | Baisse le débit ou passe en 720p ; vérifie le Wi-Fi 5 GHz du téléphone. |

---

## Sécurité

- Secrets uniquement dans `.env` (ignoré par Git) et transmis à `ps5rp` par l'environnement.
- Mot de passe haché Argon2id, code TOTP à usage unique (anti-rejeu), verrouillage après 5 échecs par IP
  (15 min) et 20 échecs par heure au total (1 h).
- Session : cookie `HttpOnly; Secure; SameSite=Strict`, 12 h par défaut ; contrôle d'origine sur les POST.
- CSP stricte, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, HSTS derrière HTTPS.
- Conteneur non-root, système de fichiers en lecture seule, toutes capabilities retirées.
- Aucun port ouvert sur la box ; la passerelle n'écoute que sur `127.0.0.1`.
