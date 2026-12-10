#!/usr/bin/env bash
# Pilote la VM de test QEMU (émulation TCG : pas de KVM nécessaire, mais lent).
#   vm.sh start <iso> <testkit.flp> <dossier>   démarre l'installation non surveillée (UEFI)
#   vm.sh boot  <cd> <testkit.flp> <dossier>    redémarre la VM installée (disque d'abord, <cd> en lecteur)
#   vm.sh shot  <dossier> <nom>                 capture d'écran PNG
#   vm.sh mon   <dossier> "<commande monitor>"   commande QEMU (ex : "sendkey ret", "system_powerdown")
#   vm.sh log   <dossier>                        lignes de test reçues sur le port série
# VM_FW=bios : BIOS hérité (SeaBIOS) au lieu de l'UEFI, comme l'ASUS M5A78L-M LX3 (prendre testkit-bios.flp)
# VM_SMP=n : processeurs virtuels (3 par défaut : en émulation TCG, laisser un cœur libre à QEMU
#            évite les plantages « redémarrage inattendu » de Windows sur une machine à 4 cœurs)
set -euo pipefail
cmd=$1; shift
monitor() { python3 -I -c '
import socket,sys,time
s=socket.socket(socket.AF_UNIX); s.connect(sys.argv[1]); time.sleep(0.2); s.recv(65536)
s.sendall((sys.argv[2]+"\n").encode()); time.sleep(0.5)
try: print(s.recv(65536).decode(errors="replace").splitlines()[-1] if False else "", end="")
except Exception: pass
s.close()' "$1/mon.sock" "$2"; }
case $cmd in
start|boot)
  ISO=$(realpath "$1"); KITIMG=$(realpath "$2"); D=$3; mkdir -p "$D"; D=$(realpath "$D")
  # boot : redémarre une VM déjà installée sur son disque (le CD passe en second, aucune touche envoyée)
  if [[ $cmd == boot ]]; then BD=0; BC=1; else BD=1; BC=0; fi
  [[ -f "$D/disk.qcow2" ]] || qemu-img create -q -f qcow2 "$D/disk.qcow2" 48G
  FW=()
  if [[ ${VM_FW:-uefi} != bios ]]; then
    cp --update=none /usr/share/OVMF/OVMF_VARS_4M.fd "$D/vars.fd"
    FW=(-drive if=pflash,format=raw,readonly=on,file=/usr/share/OVMF/OVMF_CODE_4M.fd -drive if=pflash,format=raw,file="$D/vars.fd")
  fi
  qemu-system-x86_64 -name w10lite-test -machine pc -accel tcg,thread=multi,tb-size=1024 \
    -cpu qemu64,+ssse3,+sse4.1,+sse4.2,+popcnt,+3dnowprefetch -smp "${VM_SMP:-3}" -m 4096 -rtc base=localtime \
    "${FW[@]}" \
    -drive file="$D/disk.qcow2",if=none,id=d0,format=qcow2,cache=unsafe,discard=unmap \
    -device ide-hd,drive=d0,bus=ide.0,bootindex=$BD \
    -drive file="$ISO",if=none,id=cd0,media=cdrom,readonly=on \
    -device ide-cd,drive=cd0,bus=ide.1,bootindex=$BC \
    -usb -device usb-tablet \
    -drive file="$KITIMG",if=floppy,index=0,format=raw \
    -nic none -vga std -display none \
    -monitor unix:"$D/mon.sock",server,nowait -serial file:"$D/serial.log" \
    -pidfile "$D/qemu.pid" -daemonize
  # Appuyer sur une touche pour l'invite « Press any key to boot from CD or DVD »
  [[ $cmd == boot ]] || for i in $(seq 1 40); do sleep 1; monitor "$D" "sendkey ret" || true; done
  echo "VM démarrée (pid $(cat "$D/qemu.pid"))" ;;
shot) D=$(realpath "$1"); monitor "$D" "screendump $D/$2.ppm"; sleep 1; convert "$D/$2.ppm" "$D/$2.png" && rm -f "$D/$2.ppm"; echo "$D/$2.png" ;;
mon) monitor "$1" "$2"; echo ;;
log) grep -a 'W10L|' "$1/serial.log" 2>/dev/null | sed 's/^.*W10L| //' || true ;;
esac
