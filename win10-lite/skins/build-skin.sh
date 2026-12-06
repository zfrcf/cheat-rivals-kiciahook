#!/usr/bin/env bash
# Regénère skins/Win10 Lite 11.skin7 (DLL de ressources Open-Shell) ; nécessite llvm-mingw dans le PATH
# (https://github.com/mstorsjo/llvm-mingw) ou LLVM_MINGW=<dossier bin>.
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"; T="${LLVM_MINGW:+$LLVM_MINGW/}"
B="$(mktemp -d)"; trap 'rm -rf "$B"' EXIT
python3 -I "$HERE/make_skin.py" "$B/skin"
python3 -I "$HERE/../assets/make_starticon.py" "$B/skin/demarrer.ico"
printf 'int __stdcall DllMainCRTStartup(void *h, unsigned r, void *p) { (void)h; (void)r; (void)p; return 1; }\n' > "$B/stub.c"
( cd "$B/skin" && "${T}x86_64-w64-mingw32-windres" skin.rc -O coff -o ../skin.res )
"${T}x86_64-w64-mingw32-clang" -O2 -shared -nostdlib "$B/stub.c" "$B/skin.res" -o "$HERE/Win10 Lite 11.skin7"
echo "OK : $HERE/Win10 Lite 11.skin7"
