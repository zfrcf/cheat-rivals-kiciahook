#!/usr/bin/env bash
# Compile Geyser avec la prise en charge des « parties en réseau local » de Bedrock 26.60 et plus.
#
#  - CloudburstMC/Network, demande de fusion #115 : accusés de réception exigés par la Switch
#    depuis la 26.70 (vérifié par ses auteurs sur une vraie Switch en 1.26.71).
#  - GeyserMC/Geyser, demande de fusion #6896 : réponse aux recherches sur le port UDP 7551.
#
# À abandonner dès que Geyser intègre les deux : il suffira alors du Geyser officiel.
# Usage : construire-geyser.sh <dossier de sortie>
set -euo pipefail
ICI="$(cd "$(dirname "$0")" && pwd)"; SORTIE="$(realpath -m "$1")"; mkdir -p "$SORTIE"
RESEAU=025864f                 # branche develop du 16/12/2026
CORRECTIFS="6287061 b3e4ee0"   # les deux commits de la demande de fusion #115
GEYSER="$(cat "$ICI/geyser.commit")"
cd "$(mktemp -d)"

git clone -q https://github.com/CloudburstMC/Network reseau
(cd reseau && git fetch -q origin pull/115/head && git checkout -q "$RESEAU"
 git -c user.name=craftlibre -c user.email=craftlibre@localhost cherry-pick $CORRECTIFS >/dev/null
 NETWORK_PUBLISH_VERSION=2.0.0.CR6-craftlibre ./gradlew -q --no-daemon publishToMavenLocal -x test -x javadoc)

git clone -q https://github.com/GeyserMC/Geyser geyser
cd geyser && git checkout -q "$GEYSER" && git submodule update -q --init --recursive
git apply --index "$ICI/geyser-monde-local.patch"
sed -i 's/^network = .*/network = "2.0.0.CR6-craftlibre"/' gradle/libs.versions.toml
./gradlew --no-daemon -q :spigot:build :fabric:build :neoforge:build -x test
cp bootstrap/spigot/build/libs/Geyser-Spigot.jar bootstrap/mod/fabric/build/libs/Geyser-Fabric.jar bootstrap/mod/neoforge/build/libs/Geyser-NeoForge.jar "$SORTIE/"
ls -l "$SORTIE"
