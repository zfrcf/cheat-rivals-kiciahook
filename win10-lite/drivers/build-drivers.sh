#!/usr/bin/env bash
# Pack de pilotes pour le PC cible (RTX 2060 + Intel AX210) -> <iso>/Drivers/drivers.wim
# Usage : build-drivers.sh <dossier_downloads> <racine_iso> <dossier_tmp>
# Les pilotes restent HORS de install.esd (limite FAT32 de 4 Gio) ; Specialize.ps1 les trouve sur
# le support d'installation grâce au fichier témoin Drivers\win10lite-drivers.txt.
set -euo pipefail
DL="$1/Drivers"; ISO="$2"; T="$3/drivers"
rm -rf "$T"; mkdir -p "$T/NVIDIA" "$T/Intel/WiFi" "$T/Intel/Bluetooth" "$T/Apps"

# NVIDIA 621.47 DCH : seuls les pilotes (affichage, audio HDMI/DP, USB-C de la carte).
# Pas de télémétrie, pas de NVIDIA App/GeForce Experience/ShadowPlay. Le panneau de configuration
# NVIDIA arrive tout seul par le Microsoft Store (directive AddSoftware de l'INF DCH).
7z x -y -bso0 -bsp0 -o"$T/NVIDIA" "$DL/nvidia_621.47.exe" Display.Driver HDAudio PPC
( cd "$T/NVIDIA/Display.Driver"
  # Un seul INF utile pour une carte de bureau (les autres sont des variantes OEM : Acer, Dell, HP...)
  find . -maxdepth 1 -iname '*.inf' ! -iname 'nv_dispi.inf' -delete
  # Fichiers non référencés par nv_dispi.inf : inutiles (le catalogue NV_DISP.CAT ne vérifie que
  # les fichiers réellement copiés)
  awk 'BEGIN{IGNORECASE=1} /^\[/{s=($0 ~ /^\[SourceDisksFiles/)} s && /=/{sub(/[ \t]*=.*/,""); print tolower($0)}' \
    nv_dispi.inf | sort -u > ../keep.txt
  for f in *; do
    lf=$(tr 'A-Z' 'a-z' <<< "$f")
    [[ "$lf" == nv_dispi.inf || "$lf" == nv_disp.cat ]] && continue
    grep -qxF "$lf" ../keep.txt || rm -rf -- "$f"
  done
  rm -f ../keep.txt )
find "$T/NVIDIA" \( -iname '*.nvi' -o -iname '*Ext.dll' -o -iname '*Ext64.dll' \) -delete   # programme d'installation NVIDIA, inutile avec pnputil

# Intel Wi-Fi 6E AX210 24.70.0.3 et Bluetooth 24.80.0.2 (catalogue Microsoft Update, signés WHQL)
cabextract -q -d "$T/Intel/WiFi" "$DL/intel_wifi_24.70.0.3.cab" 2>/dev/null
cabextract -q -d "$T/Intel/Bluetooth" "$DL/intel_bt_24.80.0.2.cab" 2>/dev/null

# PhysX (anciens jeux à effets physiques GPU)
cp "$DL/physx_9.23.1019.exe" "$T/Apps/PhysX_SystemSoftware.exe"

mkdir -p "$ISO/Drivers"
rm -f "$ISO/Drivers/drivers.wim"
wimlib-imagex capture "$T" "$ISO/Drivers/drivers.wim" "Pilotes Win10 Lite" --solid >/dev/null
cat > "$ISO/Drivers/win10lite-drivers.txt" <<'EOF'
Pack de pilotes Win10 Lite (installé automatiquement pendant l'installation de Windows) :
- NVIDIA GeForce 621.47 DCH (RTX 2060) : affichage, audio HDMI/DisplayPort, USB-C de la carte
- Intel Wi-Fi 6E AX210 24.70.0.3
- Intel Bluetooth (AX210) 24.80.0.2
- NVIDIA PhysX 9.23.1019
Les autres composants (chipset AMD 760G/SB710, audio Realtek ALC887, Ethernet Atheros QCA8171)
utilisent les pilotes intégrés à Windows ; Windows Update les met à jour automatiquement.
EOF
sed -i 's/$/\r/' "$ISO/Drivers/win10lite-drivers.txt"
rm -rf "$T"
echo "  drivers.wim : $(( $(stat -c %s "$ISO/Drivers/drivers.wim") / 1048576 )) Mio"
