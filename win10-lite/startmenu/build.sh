#!/usr/bin/env bash
# Compile LiteStart.exe (menu Démarrer façon Windows 11) avec LLVM-MinGW.
# Usage : startmenu/build.sh <sortie.exe> <dossier llvm-mingw>
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="$1"; TC="$2"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
cp "$HERE/LiteStart.rc" "$HERE/LiteStart.manifest" "$TMP/"
python3 -I "$HERE/../assets/make_starticon.py" "$TMP/demarrer.ico" >/dev/null
( cd "$TMP" && "$TC/bin/x86_64-w64-mingw32-windres" -c 65001 LiteStart.rc -O coff -o res.o )
"$TC/bin/x86_64-w64-mingw32-clang++" -std=c++17 -O2 -municode -mwindows -static -s -Wall -Wno-unknown-pragmas \
  -o "$OUT" "$HERE/LiteStart.cpp" "$TMP/res.o" \
  -ld2d1 -ldwrite -lwindowscodecs -lshell32 -lshlwapi -lole32 -loleaut32 -luuid -luxtheme \
  -lpowrprof -lshcore -lsecur32 -lgdi32 -luser32 -ladvapi32
echo "LiteStart.exe : $(stat -c %s "$OUT") octets"
