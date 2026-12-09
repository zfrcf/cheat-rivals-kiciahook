#!/usr/bin/env bash
# Apparence Windows 11 : tire du support OFFICIEL Windows 11 (ESD fr-fr du catalogue Microsoft) le style
# visuel, les icônes, les sons et le fond d'écran, et compile le mod Windhawk « Resource Redirect »
# (mods/icon-resource-redirect.wh.cpp, GPL-3.0, auteur m417z) qui affiche ces icônes sans toucher aux
# fichiers système. Rien n'est remplacé dans Windows : tout est ajouté à côté (thème « aero11 »,
# dossier W11Icons), donc réversible depuis Personnalisation et Windhawk.
#
# Usage : tools/w11assets.sh <win11.esd> <windhawk_setup_offline.exe> <llvm-mingw> <sortie>
# Sortie : <sortie>/aero11/            style visuel (aero11.msstyles + fr-FR + Shell)
#          <sortie>/W11Icons/          DLL d'icônes seules + theme.ini (règles de redirection)
#          <sortie>/Mods/64|32/        mod compilé (64 et 32 bits : applis 32 bits aussi)
#          <sortie>/Mods/icon-resource-redirect.wh.cpp   source (montrée par Windhawk)
#          <sortie>/Media/             sons de Windows 11 (mêmes noms que ceux de Windows 10)
#          <sortie>/bloom-sombre.jpg   fond d'écran « Bloom » sombre de Windows 11
set -euo pipefail
KIT="$(cd "$(dirname "$0")/.." && pwd)"
ESD="$(realpath "$1")"; WHSETUP="$(realpath "$2")"; TC="$(realpath "$3")"; OUT="$(realpath -m "$4")"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
rm -rf "$OUT"; mkdir -p "$OUT"

# Index de l'édition Professionnel dans l'ESD (les fichiers d'apparence sont identiques entre éditions)
IDX=$(wimlib-imagex info "$ESD" | awk -F': *' '/^Index:/{i=$2} /^Edition ID:/{if ($2=="Professional") {print i; exit}}')
[[ -n "$IDX" ]] || { echo "ESD Windows 11 : édition Professionnel introuvable" >&2; exit 1; }
cat > "$T/list" <<'EOF'
/Windows/Resources/Themes/aero/aero.msstyles
/Windows/Resources/Themes/aero/fr-FR
/Windows/Resources/Themes/aero/Shell
/Windows/SystemResources/imageres.dll.mun
/Windows/SystemResources/shell32.dll.mun
/Windows/SystemResources/zipfldr.dll.mun
/Windows/SystemResources/stobject.dll.mun
/Windows/Media
/Windows/Web/Wallpaper/Windows/img19.jpg
EOF
wimlib-imagex extract "$ESD" "$IDX" @"$T/list" --dest-dir="$T/x" --preserve-dir-structure --no-acls >/dev/null
X="$T/x/Windows"

# 1) Style visuel : un thème à part (aero11), le aero.msstyles de Windows 10 reste en place
A="$OUT/aero11"; mkdir -p "$A/fr-FR"
cp "$X/Resources/Themes/aero/aero.msstyles" "$A/aero11.msstyles"
cp "$X/Resources/Themes/aero/fr-FR/aero.msstyles.mui" "$A/fr-FR/aero11.msstyles.mui"
cp -r "$X/Resources/Themes/aero/Shell" "$A/"

# 2) Icônes : DLL ne contenant QUE les icônes (les .mun de Windows 11 contiennent aussi des interfaces
#    DirectUI propres à l'Explorateur de Windows 11, qui casseraient celui de Windows 10)
B="$TC/bin"; I="$OUT/W11Icons"; mkdir -p "$I"
printf '#include <windows.h>\nBOOL WINAPI DllMainCRTStartup(HINSTANCE h, DWORD r, LPVOID p) { return TRUE; }\n' > "$T/stub.c"
{ printf '[redirections]\r\n'
  for f in imageres shell32 zipfldr stobject; do
    python3 -I "$KIT/tools/w11icons.py" "$X/SystemResources/$f.dll.mun" "$T/ico/$f" >/dev/null
    ( cd "$T/ico/$f" && "$B/x86_64-w64-mingw32-windres" icons.rc -O coff -o icons.o )
    "$B/x86_64-w64-mingw32-clang" -O2 -shared -nostdlib -Wl,-e,DllMainCRTStartup -o "$I/$f.dll" "$T/stub.c" "$T/ico/$f/icons.o" -lkernel32
    printf '%%SystemRoot%%\\System32\\%s.dll=%s.dll\r\n%%SystemRoot%%\\SysWOW64\\%s.dll=%s.dll\r\n' "$f" "$f" "$f" "$f"
  done
} > "$I/theme.ini"

# 3) Mod Windhawk Resource Redirect, compilé avec les en-têtes de Windhawk (même version que l'installeur)
W="$T/wh"; mkdir -p "$W"
7z x -y -o"$W" "$WHSETUP" 'Compiler/include/wil/*' 'Compiler/include/winrt/*' 'Compiler/include/windhawk_*' \
  'Compiler/include/windows.foundation.h' 'Engine/$R1/64/windhawk.lib' 'Engine/$R1/32/windhawk.lib' >/dev/null
mkdir -p "$OUT/Mods/64" "$OUT/Mods/32"
cp "$KIT/mods/icon-resource-redirect.wh.cpp" "$OUT/Mods/"
VER=$(sed -n 's|^// @version *||p' "$KIT/mods/icon-resource-redirect.wh.cpp" | head -1)
for arch in 64:x86_64 32:i686; do
  bits=${arch%%:*}; tri=${arch#*:}
  "$B/$tri-w64-mingw32-clang++" -std=c++23 -O2 -shared -DUNICODE -D_UNICODE -DWINVER=0x0A00 -D_WIN32_WINNT=0x0A00 \
    -D_WIN32_IE=0x0A00 -DNTDDI_VERSION=0x0A000008 -D__USE_MINGW_ANSI_STDIO=0 -DWH_MOD \
    '-DWH_MOD_ID=L"icon-resource-redirect"' "-DWH_MOD_VERSION=L\"$VER\"" "$W/Engine/\$R1/$bits/windhawk.lib" \
    -x c++ "$KIT/mods/icon-resource-redirect.wh.cpp" -include windhawk_api.h -I "$W/Compiler/include" \
    -static-libstdc++ -static-libgcc -Wl,--export-all-symbols -lcomctl32 -lgdi32 -lole32 -loleaut32 \
    -o "$OUT/Mods/$bits/icon-resource-redirect_${VER}_100001.dll"
  "$B/$tri-w64-mingw32-strip" "$OUT/Mods/$bits/icon-resource-redirect_${VER}_100001.dll"
done

# 4) Sons et fond d'écran
mkdir -p "$OUT/Media"; cp "$X"/Media/*.wav "$OUT/Media/"
cp "$X/Web/Wallpaper/Windows/img19.jpg" "$OUT/bloom-sombre.jpg"
echo "  apparence Windows 11 : $(du -sh "$OUT" | cut -f1) (thème, $(ls "$I"/*.dll | wc -l) DLL d'icônes, mod $VER 64+32 bits, $(ls "$OUT/Media" | wc -l) sons)"
