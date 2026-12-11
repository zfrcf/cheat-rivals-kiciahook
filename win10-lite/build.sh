#!/usr/bin/env bash
# Win10 Lite FR — construit une ISO Windows 10 22H2 allégée, style Windows 11, compatible Windhawk,
# à partir des fichiers OFFICIELS Microsoft (catalogue de l'outil de création de média).
#
# Prérequis (Ubuntu/Debian) : wimtools genisoimage python3-pil python3-numpy curl iconv mtools dosfstools
#                             p7zip-full cabextract xz-utils zip git golang nodejs (+ pnpm)
#   (aria2 conseillé : téléchargements en 16 connexions, bien plus rapides)
# Usage : ./build.sh [dossier_de_travail]      (défaut : ./work ; ~25 Go libres nécessaires)
# Sortie : <travail>/out/Win10Lite_22H2_FR_x64.iso (+ testkit.img pour la VM de test)
set -euo pipefail

KIT="$(cd "$(dirname "$0")" && pwd)"
WORK="$(mkdir -p "${1:-$KIT/work}" && cd "${1:-$KIT/work}" && pwd)"
DL="$WORK/downloads"; ISO="$WORK/iso"; TMP="$WORK/tmp"; OUT="$WORK/out"
LABEL="W10LITE_FR"
ISO_NAME="Win10Lite_22H2_FR_x64.iso"
# Index dans l'ESD 19045.3803 fr-fr : 4 = Famille, 6 = Famille Langue unique, 9 = Professionnel
EDITIONS=(4 6 9)
log() { printf '\n\033[1;34m==> %s\033[0m\n' "$*"; }
mkdir -p "$DL" "$TMP" "$OUT"

# ---------------------------------------------------------------------------------------------
log "1/7 Téléchargements vérifiés (empreintes épinglées dans downloads.lock)"
grep -vE '^\s*(#|$)' "$KIT/downloads.lock" | while read -r name url sum; do
  f="$DL/$name"; mkdir -p "$(dirname "$f")"
  if [[ "$sum" == sha1:* ]]; then algo=sha1sum; sum=${sum#sha1:}; else algo=sha256sum; fi
  if [[ -f "$f" ]] && [[ "$($algo "$f" | cut -d' ' -f1)" == "$sum" ]]; then echo "  ok (cache) $name"; continue; fi
  echo "  téléchargement $name"
  if command -v aria2c >/dev/null; then   # 16 connexions : l'ESD de 4,4 Go passe de ~3 h à < 1 min
    aria2c -q -x 16 -s 16 -k 16M --file-allocation=none --max-tries=5 --retry-wait=5 \
      --allow-overwrite=true -d "$(dirname "$f")" -o "$(basename "$f")" "$url"
  else
    curl -fL --retry 5 -C - -o "$f" "$url"
  fi
  got="$($algo "$f" | cut -d' ' -f1)"
  [[ "$got" == "$sum" ]] || { echo "EMPREINTE INVALIDE pour $name : $got" >&2; exit 1; }
  echo "  ok $name"
done
ESD="$DL/win10_fr.esd"
bash "$KIT/tools/build-spicetify.sh" "$DL/Apps" "$WORK/src"   # Spicetify + Marketplace depuis les sources

# ---------------------------------------------------------------------------------------------
log "2/7 Arborescence du support d'installation + boot.wim"
rm -rf "$ISO"; mkdir -p "$ISO"
wimlib-imagex apply "$ESD" 1 "$ISO" >/dev/null
rm -f "$ISO/sources/boot.wim"
wimlib-imagex export "$ESD" 2 "$ISO/sources/boot.wim" --compress=LZX >/dev/null
wimlib-imagex export "$ESD" 3 "$ISO/sources/boot.wim" --boot >/dev/null

# ---------------------------------------------------------------------------------------------
log "3/7 Préparation de la charge utile (scripts, registre UTF-16, applis, fond d'écran)"
PAY="$TMP/payload"; rm -rf "$PAY"; mkdir -p "$PAY/Scripts/Apps" "$PAY/wall"
cp "$KIT"/payload/Scripts/*.ps1 "$KIT"/payload/Scripts/taskbarx-args.txt "$PAY/Scripts/"
cp "$KIT"/config/*.txt "$PAY/Scripts/"
for r in machine defaultuser; do   # reg.exe exige de l'UTF-16 LE avec BOM et des fins de ligne CRLF
  { printf '\xFF\xFE'; sed 's/$/\r/' "$KIT/payload/Scripts/$r.reg" | iconv -f UTF-8 -t UTF-16LE; } > "$PAY/Scripts/$r.reg"
done
cp "$DL/windhawk_setup_offline.exe" "$DL/TaskbarX_x64.zip" "$PAY/Scripts/Apps/"
# Menu Démarrer LiteStart (startmenu/LiteStart.cpp), compilé ici avec LLVM-MinGW
TC="$WORK/tools/llvm-mingw"
if [[ ! -x "$TC/bin/x86_64-w64-mingw32-clang++" ]]; then
  rm -rf "$TC"; mkdir -p "$TC"; tar -xJf "$DL/Tools/llvm-mingw.tar.xz" -C "$TC" --strip-components=1
fi
bash "$KIT/startmenu/build.sh" "$PAY/Scripts/Apps/LiteStart.exe" "$TC"
# Apparence Windows 11 (tools/w11assets.sh) : thème aero11, icônes, mod Windhawk Resource Redirect, sons, fond
W11="$TMP/w11"
bash "$KIT/tools/w11assets.sh" "$DL/Win11/win11_fr.esd" "$DL/windhawk_setup_offline.exe" "$TC" "$W11"
cp -r "$W11/Mods" "$PAY/Scripts/Mods"                       # installé dans Windhawk au premier démarrage
cp -r "$DL/Runtimes" "$PAY/Scripts/Apps/Runtimes"            # Visual C++ 2005-2022, DirectX 9
mkdir -p "$PAY/Scripts/sxs"                                   # .NET Framework 3.5 (cabs du support officiel)
cp "$ISO"/sources/sxs/*[Nn]et[Ff]x3* "$PAY/Scripts/sxs/"
# Fond d'écran : une variante par fichier d'origine (mêmes noms/tailles que Windows)
mapfile -t WALLS < <(wimlib-imagex dir "$ESD" 9 --path=/Windows/Web/4K/Wallpaper/Windows | grep -oE 'img0_[0-9]+x[0-9]+\.jpg$')
specs=(img0.jpg=1920x1200 img100.jpg=1920x1080)
for w in "${WALLS[@]}"; do s=${w#img0_}; specs+=("$w=${s%.jpg}"); done
python3 -I "$KIT/assets/make_wallpaper.py" --source "$W11/bloom-sombre.jpg" "$PAY/wall" "${specs[@]}"

UPD="$TMP/update.txt"
{
  echo "add '$PAY/Scripts' '/Windows/Setup/Scripts'"
  # Barre des tâches : seul « Démarrer » est épinglé (Windows 10 place toujours Edge et l'Explorateur en tête
  # s'ils sont épinglés : vérifié en VM). Pas de commentaire XML dans ce fichier : la partie barre serait ignorée.
  echo "add '$KIT/payload/LayoutModification.xml' '/Users/Default/AppData/Local/Microsoft/Windows/Shell/LayoutModification.xml'"
  echo "add '$PAY/wall/img0.jpg' '/Windows/Web/Wallpaper/Windows/img0.jpg'"
  echo "add '$PAY/wall/img100.jpg' '/Windows/Web/Screen/img100.jpg'"
  for w in "${WALLS[@]}"; do echo "add '$PAY/wall/$w' '/Windows/Web/4K/Wallpaper/Windows/$w'"; done
  echo "add '$KIT/payload/Themes/win10lite.theme' '/Windows/Resources/Themes/win10lite.theme'"
  echo "add '$W11/aero11' '/Windows/Resources/Themes/aero11'"
  echo "add '$W11/W11Icons' '/Windows/Resources/W11Icons'"
  for f in "$W11"/Media/*.wav; do                            # sons de Windows 11, mêmes noms que ceux de Windows 10
    echo "add '$f' '/Windows/Media/$(basename "$f")'"
  done
  echo "delete --force '/Windows/SysWOW64/OneDriveSetup.exe'"
} > "$UPD"

# ---------------------------------------------------------------------------------------------
log "4/7 Extraction des éditions ${EDITIONS[*]} et personnalisation hors ligne"
WIM="$TMP/install.wim"; rm -f "$WIM"
for i in "${EDITIONS[@]}"; do wimlib-imagex export "$ESD" "$i" "$WIM" --compress=fast >/dev/null; done
n=$(wimlib-imagex info "$WIM" | awk '/^Image Count:/{print $3}')
for ((i = 1; i <= n; i++)); do
  wimlib-imagex update "$WIM" "$i" < "$UPD" >/dev/null
  dn=$(wimlib-imagex info "$WIM" "$i" | awk -F': *' '/^Display Name:/{print $2}')
  wimlib-imagex info "$WIM" "$i" --image-property "DISPLAYNAME=$dn (Lite)" \
    --image-property "DISPLAYDESCRIPTION=$dn allégé, style Windows 11, compatible Windhawk" >/dev/null
  echo "  édition $i : $dn (Lite)"
done

# ---------------------------------------------------------------------------------------------
log "5/7 Compression solide LZMS -> install.esd (long : 20-60 min)"
rm -f "$ISO/sources/install.esd" "$ISO/sources/install.wim"
wimlib-imagex export "$WIM" all "$ISO/sources/install.esd" --solid
rm -f "$WIM"
# Clés USB en FAT32 : un fichier ne peut pas dépasser 4 Gio - 1 octet
sz=$(stat -c %s "$ISO/sources/install.esd")
(( sz < 4294967295 )) || { echo "install.esd dépasse 4 Gio ($sz octets) : incompatible FAT32" >&2; exit 1; }
echo "  install.esd : $((sz / 1048576)) Mio (limite FAT32 respectée)"

# ---------------------------------------------------------------------------------------------
log "6/7 Pack de pilotes, outils et applis, fichier de réponses + LISEZMOI"
bash "$KIT/drivers/build-drivers.sh" "$DL" "$ISO" "$TMP"
# Outils de développement et applis : dossier Apps du support (installés par Specialize.ps1 et FirstLogon.ps1)
mkdir -p "$ISO/Apps"; cp "$DL"/Apps/*.exe "$DL"/Apps/*.msi "$DL"/Apps/*.zip "$ISO/Apps/"
( cd "$ISO/Apps" && { echo "Win10 Lite FR - installeurs officiels (SHA-256), installés automatiquement"; \
  sha256sum -- *.exe *.msi *.zip; } | sed 's/$/\r/' > win10lite-apps.txt )
cp "$KIT/unattend/autounattend.xml" "$ISO/autounattend.xml"
sed 's/$/\r/' "$KIT/LISEZMOI-ISO.txt" > "$ISO/LISEZMOI.txt"

log "7/7 Création de l'ISO (UEFI + BIOS, UDF)"
# Pas de -boot-info-table : il écrit 56 octets DANS etfsboot.com (prévu pour isolinux) et casse
# l'amorçage en BIOS hérité (écran noir après « Booting from DVD/CD »). Contrôlé juste après.
cp "$ISO/boot/etfsboot.com" "$TMP/etfsboot.ref"
genisoimage -quiet -b boot/etfsboot.com -no-emul-boot -boot-load-size 8 \
  -eltorito-alt-boot -e efi/microsoft/boot/efisys.bin -no-emul-boot \
  -udf -iso-level 3 -allow-limited-size -hide '*' -V "$LABEL" -o "$OUT/$ISO_NAME.tmp" "$ISO"
python3 -I "$KIT/tools/eltorito.py" check "$OUT/$ISO_NAME.tmp" "$TMP/etfsboot.ref"
mv -f "$OUT/$ISO_NAME.tmp" "$OUT/$ISO_NAME"   # remplacement atomique (une VM peut lire l'ancienne)
( cd "$OUT" && sha256sum "$ISO_NAME" > "$ISO_NAME.sha256" )

# Kit de test (clé USB virtuelle) : fichier de réponses 100 % automatique + mod-témoin Windhawk
if [[ -f "$KIT/test/build-testkit.sh" ]]; then bash "$KIT/test/build-testkit.sh" "$WORK"; fi

ls -lh "$OUT"
log "Terminé : $OUT/$ISO_NAME"
