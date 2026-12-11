#!/usr/bin/env bash
# Spicetify (CLI + Marketplace) compilé depuis les sources OFFICIELLES, version et commit épinglés.
# Même recette que le workflow de publication officiel (cli/.github/workflows/build.yml) : wrapper JS
# (esbuild, contrôlé identique au dépôt), puis compilation Go croisée pour Windows x64, puis le même zip.
# Le Marketplace est construit comme son « build:local » officiel (spicetify-creator).
# Usage : tools/build-spicetify.sh <dossier_sortie> <dossier_travail>
# Prérequis : git, go >= 1.21 (télécharge seul la version exigée par go.mod), node >= 18, pnpm, zip
set -euo pipefail
OUT="$1"; W="$2"
CLI_VER=2.46.7;  CLI_SHA=867df4af012a07f0b9d5c6b4bc8d7c29badb8ca9
MKT_VER=1.0.12;  MKT_SHA=f95ad8b763a793383be696b016b8f664c4af0008
CLI_ZIP="$OUT/spicetify-$CLI_VER-windows-x64.zip"
MKT_ZIP="$OUT/spicetify-marketplace-$MKT_VER.zip"
[[ -f "$CLI_ZIP" && -f "$MKT_ZIP" ]] && { echo "  ok (cache) Spicetify $CLI_VER + Marketplace $MKT_VER"; exit 0; }
mkdir -p "$OUT" "$W"
PNPM=(pnpm); command -v pnpm >/dev/null || PNPM=(corepack pnpm)

src() {   # dépôt version commit -> dossier vérifié
  local d="$W/spicetify-$1"
  [[ -d "$d/.git" ]] || git clone -q --depth 1 --branch "v$2" "https://github.com/spicetify/$1" "$d"
  [[ "$(git -C "$d" rev-parse HEAD)" == "$3" ]] || { echo "spicetify/$1 v$2 : commit inattendu" >&2; exit 1; }
  echo "$d"
}
# zip reproductible (dates fixes, ordre trié)
pack() { local z="$1"; shift; rm -f "$z"; find "$@" -exec touch -h -d '2026-01-01 00:00:00' {} +
  find "$@" \( -type f -o -type d \) -print | LC_ALL=C sort | zip -q -X -9 -D "$z" -@; }

echo "  compilation Spicetify $CLI_VER (sources officielles, commit ${CLI_SHA:0:12})"
C="$(src cli "$CLI_VER" "$CLI_SHA")"
( cd "$C" && COREPACK_ENABLE_DOWNLOAD_PROMPT=0 "${PNPM[@]}" install --frozen-lockfile >/dev/null \
  && "${PNPM[@]}" -s build:wrapper && "${PNPM[@]}" -s check:wrapper \
  && git diff --quiet -- jsHelper \
  && GOOS=windows GOARCH=amd64 CGO_ENABLED=0 GOTOOLCHAIN=auto \
     go build -trimpath -ldflags "-s -w -X main.version=$CLI_VER" -o spicetify.exe )
( cd "$C" && pack "$CLI_ZIP.tmp" spicetify.exe CustomApps Extensions Themes jsHelper globals.d.ts css-map.json \
  && mv -f "$CLI_ZIP.tmp" "$CLI_ZIP" )

echo "  compilation Marketplace $MKT_VER (sources officielles, commit ${MKT_SHA:0:12})"
M="$(src marketplace "$MKT_VER" "$MKT_SHA")"
( cd "$M" && HUSKY=0 COREPACK_ENABLE_DOWNLOAD_PROMPT=0 "${PNPM[@]}" install --frozen-lockfile >/dev/null \
  && "${PNPM[@]}" -s build:local >/dev/null )
# marketplace\ -> %APPDATA%\spicetify\CustomApps\marketplace ; theme\color.ini -> Themes\marketplace (comme install.ps1)
S="$W/marketplace-pack"; rm -rf "$S"; mkdir -p "$S/marketplace" "$S/theme"
cp "$M"/dist/* "$S/marketplace/"; cp "$M/resources/color.ini" "$S/theme/"
( cd "$S" && pack "$MKT_ZIP.tmp" marketplace theme && mv -f "$MKT_ZIP.tmp" "$MKT_ZIP" )
ls -l "$CLI_ZIP" "$MKT_ZIP"
