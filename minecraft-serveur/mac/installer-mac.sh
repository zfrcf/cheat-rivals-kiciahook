#!/bin/bash
# Installe tout en local sur le Mac : Java 25 (fourni), le serveur 26.3 (déjà complet), le mod client 1.21.11.
# Usage : bash installer-mac.sh [dossier mods du client 1.21.11]
set -e
ICI="$(cd "$(dirname "$0")" && pwd)"; cd "$ICI"
log() { echo "[$(date +%H:%M:%S)] $*" | tee -a "$ICI/installation.log"; }
xattr -dr com.apple.quarantine "$ICI" 2>/dev/null || true

# 1. Java 25 (Temurin JRE, fourni dans le zip, pas besoin d'internet)
case "$(uname -m)" in arm64) A=aarch64 ;; *) A=x64 ;; esac
JAVA="$ICI/java/jre/Contents/Home/bin/java"
if [ ! -x "$JAVA" ]; then
  log "Installation de Java 25 ($A)…"
  mkdir -p "$ICI/java/jre"
  tar xzf "$ICI/java/jre-$A.tar.gz" -C "$ICI/java/jre" --strip-components 1
fi
"$JAVA" -version 2>&1 | head -1 | tee -a "$ICI/installation.log"

# 2. Serveur : rien à télécharger, tout est dans serveur/
chmod +x "$ICI/Lancer-serveur.command"
log "Serveur prêt dans $ICI/serveur"

# 3. Pare-feu macOS (si activé) : autoriser Java
FW=/usr/libexec/ApplicationFirewall/socketfilterfw
if $FW --getglobalstate 2>/dev/null | grep -qi "enabled\|activ"; then
  log "Pare-feu actif : autorisation de Java (mot de passe du Mac demandé)"
  sudo $FW --add "$JAVA" && sudo $FW --unblockapp "$JAVA" || log "Pare-feu : à autoriser à la main au 1er lancement"
fi

# 4. Client Java 1.21.11 : Fabric + mod Menu Troll (F10)
MC="$HOME/Library/Application Support/minecraft"
MODS="${1:-$MC/mods}"
if [ -z "$1" ] && ! ls -d "$MC"/versions/fabric-loader-*-1.21.11 >/dev/null 2>&1; then
  log "Installation de Fabric pour Minecraft 1.21.11 (launcher officiel)…"
  mkdir -p "$MC"
  "$JAVA" -jar "$ICI/client/fabric-installer.jar" client -mcversion 1.21.11 -dir "$MC" >>"$ICI/installation.log" 2>&1 \
    && log "Profil « fabric-loader-1.21.11 » ajouté au launcher" || log "Fabric client : échec (voir installation.log)"
fi
mkdir -p "$MODS"
rm -f "$MODS"/troll-menu*.jar
cp "$ICI"/client/troll-menu-client-1.21.11-*.jar "$MODS/"
ls "$MODS"/fabric-api-*1.21.11*.jar >/dev/null 2>&1 || cp "$ICI"/client/fabric-api-*.jar "$MODS/"
log "Mod client copié dans : $MODS"
log "Terminé. Lance le serveur : double-clic sur Lancer-serveur.command (ou bash Lancer-serveur.command)"
