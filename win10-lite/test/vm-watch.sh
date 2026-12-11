#!/usr/bin/env bash
# Surveille la VM de test : point de reprise toutes les 15 min, capture toutes les 10 min, et relance de
# l'OOBE (« Suivant ») si l'écran « Pourquoi mon PC a-t-il redémarré ? » apparaît (contrôlé toutes les 2 min).
# Dossier de la VM : VMD (par défaut le test BIOS).
# Sort dès que le motif $1 apparaît sur le port série, si la VM s'arrête, ou après $2 secondes.
# usage : [VMD=<dossier>] test/vm-watch.sh '<motif grep -E>' <secondes>
cd "$(dirname "$0")/.." || exit 1
D=${VMD:-/home/user/w10build/vmtest-bios}
MOTIF=$1; END=$(( $(date +%s) + ${2:-6000} ))
NSHOT=$(( $(date +%s) + 600 )); NSAVE=$(( $(date +%s) + 900 )); NZDP=$(( $(date +%s) + 120 ))
i=$(ls $D/p*.png 2>/dev/null | sed 's/.*p\([0-9]*\)\.png/\1/' | sort -n | tail -1); i=$(( ${i:-0} + 1 ))
while [ $(date +%s) -lt $END ]; do
  if bash test/vm.sh log $D | grep -Eq "$MOTIF"; then echo "motif vu $(date -u +%H:%M)"; break; fi
  if ! kill -0 "$(cat $D/qemu.pid 2>/dev/null)" 2>/dev/null; then echo "VM arretee $(date -u +%H:%M)"; break; fi
  if [ $(date +%s) -ge $NSHOT ]; then bash test/vm.sh shot $D p$i >/dev/null 2>&1; i=$((i+1)); NSHOT=$(( $(date +%s) + 600 )); fi
  if [ $(date +%s) -ge $NZDP ]; then
    NZDP=$(( $(date +%s) + 120 ))
    if ! bash test/vm.sh log $D | grep -q 'PHASE1' && bash test/vm.sh shot $D zchk >/dev/null 2>&1 && python3 -I test/zdp.py $D/zchk.png >/dev/null; then
      cp $D/zchk.png $D/zdp-$(date -u +%H%M).png; bash test/vm.sh mon $D "sendkey ret" >/dev/null
      echo "$(date -u +%H:%M) écran ZDP : Suivant appuyé" | tee -a $D/reprise.log; NZDP=$(( $(date +%s) + 300 ))
    fi
  fi
  if [ $(date +%s) -ge $NSAVE ]; then bash test/vm.sh save $D 2>&1 | sed "s/^/$(date -u +%H:%M) /" >> $D/reprise.log; NSAVE=$(( $(date +%s) + 900 )); fi
  timeout 20 tail -f /dev/null || true
done
bash test/vm.sh shot $D fin >/dev/null 2>&1
echo "fin $(date -u +%H:%M) ; dernier point de reprise : $(cat $D/chk.last 2>/dev/null)"; tail -2 $D/reprise.log 2>/dev/null
bash test/vm.sh log $D | tail -12
