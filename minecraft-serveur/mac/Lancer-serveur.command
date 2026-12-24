#!/bin/bash
# Lance le serveur Minecraft (Java 26.3 + Bedrock via Geyser) en réseau local.
ICI="$(cd "$(dirname "$0")" && pwd)"
JAVA="$ICI/java/jre/Contents/Home/bin/java"
[ -x "$JAVA" ] || { echo "Lance d'abord : bash \"$ICI/installer-mac.sh\""; read -r; exit 1; }
cd "$ICI/serveur"
IP=$(ipconfig getifaddr en0 2>/dev/null || ipconfig getifaddr en1 2>/dev/null)
CFG=config/Geyser-Fabric/extensions/mcxboxbroadcast/config.yml
if [ -n "$IP" ] && [ -f "$CFG" ]; then
  sed -i '' -E "s/^  remote-address: .*/  remote-address: $IP/; s/^  remote-port: .*/  remote-port: 19132/" "$CFG"
fi
echo "=================================================================="
echo "  IP du Mac sur ton réseau : ${IP:-introuvable}"
echo "  Java 1.21.11 : $IP     Bedrock / appli téléphone : $IP port 19132"
echo "  Switch : Jouer > Amis (compte bot) ou Parties LAN (appli téléphone)"
echo "  Pour te donner le menu troll, tape dans cette console : op TonPseudo"
echo "  Pour arrêter proprement : stop"
echo "=================================================================="
# caffeinate : empêche le Mac de se mettre en veille tant que le serveur tourne
exec caffeinate -i "$JAVA" -Xms2G -Xmx4G -jar fabric-server.jar nogui
