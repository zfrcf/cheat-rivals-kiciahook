#!/usr/bin/env bash
# Essai de l'APK publié (réduit par R8) : il s'installe par-dessus, garde les serveurs et en démarre un.
set -u
P=app.craftlibre
adb install -r "$1" || exit 1
adb logcat -c
adb shell am start -W -n $P/app.craftlibre.android.MainActivity
sleep 5
lire() { adb shell uiautomator dump /sdcard/vue.xml >/dev/null 2>&1; adb shell cat /sdcard/vue.xml; }
centre() { python3 -c '
import re,sys
m=re.search(r"<node[^>]*(?:content-desc|text)=\"%s\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"" % re.escape(sys.argv[1]), sys.stdin.read())
print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2) if m else sys.exit(1)' "$1"; }
C=$(lire | centre "Démarrer") || { echo "bouton Démarrer introuvable"; lire | head -c 3000; adb logcat -d -s AndroidRuntime:E; exit 1; }
adb shell input tap $C
for i in $(seq 60); do
  sleep 3
  if lire | grep -q '"En ligne"'; then
    echo "APK publié : serveur en ligne après ~$((i*3)) s"
    adb exec-out screencap -p > release-en-ligne.png
    C=$(lire | centre "Arrêter") && adb shell input tap $C
    sleep 15
    exit 0
  fi
done
echo "APK publié : le serveur n'a pas démarré"; adb exec-out screencap -p > release-echec.png; adb logcat -d -s AndroidRuntime:E; exit 1
