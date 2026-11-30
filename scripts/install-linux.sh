#!/usr/bin/env bash
# Installation complète de la passerelle PS5 Remote Web sur un PC Linux (Debian/Ubuntu/Mint/Raspberry Pi OS).
#
#   curl -fsSL https://raw.githubusercontent.com/zfrcf/cheat-rivals-kiciahook/claude/ps5-remote-play-browser-25nq13/scripts/install-linux.sh | bash
#
# Relançable sans risque : chaque étape déjà faite est sautée.
set -euo pipefail

REPO="https://github.com/zfrcf/cheat-rivals-kiciahook.git"
BRANCH="claude/ps5-remote-play-browser-25nq13"
DIR="${PS5RW_DIR:-$HOME/ps5-remote-web}"

bleu() { printf '\n\033[1;34m▶ %s\033[0m\n' "$*"; }
ok()   { printf '\033[1;32m✔ %s\033[0m\n' "$*"; }
warn() { printf '\033[1;33m⚠ %s\033[0m\n' "$*"; }
die()  { printf '\033[1;31m✖ %s\033[0m\n' "$*" >&2; exit 1; }

# Les questions lisent le terminal même si le script arrive par « curl | bash ».
exec 3</dev/tty || die "Lance ce script depuis un terminal."
demander() { local r; printf '%s' "$1" >&2; read -r r <&3; printf '%s' "$r"; }

[ "$(uname -s)" = "Linux" ] || die "Ce script est prévu pour Linux."
command -v sudo >/dev/null || die "sudo est nécessaire."

# ------------------------------------------------------------------ 1. Logiciels
bleu "1/8 Logiciels (git, Docker, Tailscale)"
if ! command -v git >/dev/null || ! command -v curl >/dev/null; then
  sudo apt-get update -qq && sudo apt-get install -y -qq git curl
fi
if ! command -v docker >/dev/null; then
  curl -fsSL https://get.docker.com | sudo sh
  sudo usermod -aG docker "$USER" || true
fi
if ! command -v tailscale >/dev/null; then
  curl -fsSL https://tailscale.com/install.sh | sudo sh
fi
if docker info >/dev/null 2>&1; then DOCKER=(docker); else DOCKER=(sudo docker); fi
ok "Docker et Tailscale présents"

# ------------------------------------------------------------------ 2. Code
bleu "2/8 Récupération du projet dans $DIR"
if [ -d "$DIR/.git" ]; then
  git -C "$DIR" fetch -q origin "$BRANCH" && git -C "$DIR" checkout -q "$BRANCH" && git -C "$DIR" pull -q --ff-only
else
  git clone -q --branch "$BRANCH" "$REPO" "$DIR"
fi
cd "$DIR"
[ -f .env ] || { cp .env.example .env; }
chmod 600 .env
ok "Projet à jour"

DC=("${DOCKER[@]}" compose)
env_get() { grep -E "^$1=" .env | tail -n1 | cut -d= -f2- | sed "s/^'//; s/'$//"; }
env_set() {  # env_set "CLÉ=valeur" (ligne complète, guillemets compris)
  local key="${1%%=*}"
  grep -vE "^${key}=" .env > .env.tmp || true
  printf '%s\n' "$1" >> .env.tmp
  mv .env.tmp .env && chmod 600 .env
}
run() { "${DC[@]}" run --rm -T -e RP_SCRIPT=1 bridge "$@"; }

# ------------------------------------------------------------------ 3. Image
bleu "3/8 Construction de l'image (compile chiaki-ng : 3 à 10 min la première fois)"
"${DC[@]}" build -q bridge
ok "Image construite"

# ------------------------------------------------------------------ 4. Accès sécurisé
bleu "4/8 Mot de passe + code TOTP"
if [ -z "$(env_get BRIDGE_PASSWORD_HASH)" ]; then
  while :; do
    printf 'Choisis le mot de passe de la passerelle (12 caractères min.) : ' >&2; read -rs P1 <&3; echo >&2
    printf 'Confirme : ' >&2; read -rs P2 <&3; echo >&2
    LINE=$(printf '%s\n%s\n' "$P1" "$P2" | run hash-password | grep '^BRIDGE_PASSWORD_HASH=' || true)
    unset P1 P2
    [ -n "$LINE" ] && { env_set "$LINE"; break; }
    warn "Refusé (trop court ou différent), recommence."
  done
fi
if [ -z "$(env_get BRIDGE_TOTP_SECRET)" ]; then
  echo "Scanne ce QR code avec ton application d'authentification (Google Authenticator, Aegis…) :" >&2
  LINE=$(run totp-setup | grep '^BRIDGE_TOTP_SECRET=')
  env_set "$LINE"
  demander "Appuie sur Entrée quand le compte est ajouté dans l'application… " >/dev/null
fi
ok "Accès sécurisé configuré"

# ------------------------------------------------------------------ 5. PS5
bleu "5/8 Console"
if [ -z "$(env_get PS5_HOST)" ] || [ "$(env_get PS5_HOST)" = "192.168.1.50" ]; then
  echo "Sur la PS5 : Paramètres > Réseau > Afficher l'état de la connexion > « Adresse IPv4 »." >&2
  IP=$(demander "Adresse IP de la PS5 : ")
  env_set "PS5_HOST=$IP"
fi
if [ -z "$(env_get PSN_ACCOUNT_ID)" ]; then
  echo "Connexion à ton compte PlayStation pour obtenir ton identifiant (une seule fois) :" >&2
  LINE=$(run psn-account-id | grep '^PSN_ACCOUNT_ID=' || true)
  [ -n "$LINE" ] || die "Identifiant PSN non obtenu. Relance le script pour réessayer."
  env_set "$LINE"
fi
if [ -z "$(env_get PS5_REGIST_KEY)" ] || [ -z "$(env_get PS5_RP_KEY)" ]; then
  echo "Sur la PS5 allumée : Paramètres > Système > Lecture à distance > Lier un appareil." >&2
  PIN=$(demander "Code à 8 chiffres affiché par la PS5 : ")
  OUT=$(run register --pin "$PIN" || true)
  REG=$(printf '%s\n' "$OUT" | grep '^PS5_REGIST_KEY=' || true)
  RPK=$(printf '%s\n' "$OUT" | grep '^PS5_RP_KEY=' || true)
  [ -n "$REG" ] && [ -n "$RPK" ] || die "Enregistrement refusé (code expiré ?). Relance le script."
  env_set "$REG"; env_set "$RPK"
fi
ok "PS5 liée"

# ------------------------------------------------------------------ 6. Jalon 1
bleu "6/8 Test réel : réveil + session Remote Play (15 s)"
"${DC[@]}" run --rm -T bridge check
if "${DC[@]}" run --rm -T bridge test-session --seconds 15 2>&1 | tee /tmp/ps5rw-test-session.log; then
  ok "Session PS5 validée (journal : /tmp/ps5rw-test-session.log)"
else
  warn "Le test de session a échoué : envoie /tmp/ps5rw-test-session.log à Claude. On continue l'installation."
fi

# ------------------------------------------------------------------ 7. Démarrage
bleu "7/8 Démarrage de la passerelle (redémarre seule avec le PC)"
"${DC[@]}" up -d bridge
ok "Passerelle lancée sur 127.0.0.1:8080"

# ------------------------------------------------------------------ 8. Tailscale
bleu "8/8 Accès depuis partout via Tailscale"
if ! tailscale status >/dev/null 2>&1; then
  echo "Connecte ce PC au MÊME compte Tailscale que ton téléphone (lien ci-dessous) :" >&2
  sudo tailscale up
fi
echo "Si Tailscale affiche un lien pour activer HTTPS, ouvre-le et accepte, puis reviens ici." >&2
sudo tailscale serve --bg http://127.0.0.1:8080
NAME=$(tailscale status --json | sed -n 's/.*"DNSName": *"\([^"]*\)\.".*/\1/p' | head -n1)
printf '\n\033[1;32m🎮 Terminé ! Sur ton téléphone (Tailscale activé), ouvre :\n   https://%s\033[0m\n' "${NAME:-<nom-du-pc>.<tailnet>.ts.net}"
echo "Puis menu ⋮ de Chrome → « Installer l'application »."
