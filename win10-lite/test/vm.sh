#!/usr/bin/env bash
# Pilote la VM de test QEMU (émulation TCG : pas de KVM nécessaire, mais lent).
#   vm.sh start <iso> <testkit.flp> <dossier>   démarre l'installation non surveillée (UEFI)
#   vm.sh boot  <cd> <testkit.flp> <dossier>    redémarre la VM installée (disque d'abord, <cd> en lecteur)
#   vm.sh shot  <dossier> <nom>                 capture d'écran PNG
#   vm.sh mon   <dossier> "<commande monitor>"   commande QEMU (ex : "sendkey ret", "system_powerdown")
#   vm.sh log   <dossier>                        lignes de test reçues sur le port série
# VM_FW=bios : BIOS hérité (SeaBIOS) au lieu de l'UEFI, comme l'ASUS M5A78L-M LX3 (prendre testkit-bios.flp)
#   vm.sh save  <dossier>                        point de reprise (disque + mémoire), 2 emplacements alternés
# VM_LOADVM=chkA|chkB : reprend la VM au point de reprise (même commande start/boot qu'au départ).
#   Sert quand le conteneur redémarre en plein test (un disque coupé en pleine installation est perdu).
#   Les points de reprise exigent un kit en qcow2 : qemu-img convert -O qcow2 testkit.flp kit.qcow2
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
# commande monitor qui attend la fin et affiche la réponse (savevm peut prendre une minute)
monr() { python3 -I -c '
import socket,sys,time,re
s=socket.socket(socket.AF_UNIX); s.connect(sys.argv[1]); s.settimeout(1)
def lire(fin):
    b=b""; t=time.time()+fin
    while time.time()<t:
        try:
            d=s.recv(65536)
            if not d: break
            b+=d
            if b.rstrip().endswith(b"(qemu)"): break
        except socket.timeout: pass
    return re.sub(r"\x1b\[[0-9;]*[A-Za-z]","",b.decode(errors="replace"))
lire(5); s.sendall((sys.argv[2]+"\n").encode())
print("\n".join(l for l in lire(900).splitlines()[1:] if l.strip() and l.strip()!="(qemu)"))' "$1/mon.sock" "$2"; }
case $cmd in
start|boot)
  ISO=$(realpath "$1"); KITIMG=$(realpath "$2"); D=$3; mkdir -p "$D"; D=$(realpath "$D")
  # boot : redémarre une VM déjà installée sur son disque (le CD passe en second, aucune touche envoyée)
  if [[ $cmd == boot ]]; then BD=0; BC=1; else BD=1; BC=0; fi
  [[ -f "$D/disk.qcow2" ]] || qemu-img create -q -f qcow2 "$D/disk.qcow2" 48G
  KITFMT=raw; [[ $KITIMG == *.qcow2 ]] && KITFMT=qcow2
  LOAD=()
  if [[ -n ${VM_LOADVM:-} ]]; then
    # le port série repart à zéro à chaque lancement : garder ce qui a déjà été reçu
    cat "$D/serial.log" >> "$D/serial-avant.log" 2>/dev/null || true
    qemu-img check -q -r leaks "$D/disk.qcow2" || true
    LOAD=(-loadvm "$VM_LOADVM")
  fi
  FW=()
  if [[ ${VM_FW:-uefi} != bios ]]; then
    # variables UEFI en qcow2 : un pflash en raw (accessible en écriture) bloque savevm, donc les points de reprise
    [[ -f "$D/vars.qcow2" ]] || qemu-img convert -O qcow2 /usr/share/OVMF/OVMF_VARS_4M.fd "$D/vars.qcow2"
    FW=(-drive if=pflash,format=raw,readonly=on,file=/usr/share/OVMF/OVMF_CODE_4M.fd -drive if=pflash,format=qcow2,file="$D/vars.qcow2")
  fi
  qemu-system-x86_64 -name w10lite-test -machine pc -accel tcg,thread=multi,tb-size=1024 \
    -cpu qemu64,+ssse3,+sse4.1,+sse4.2,+popcnt,+3dnowprefetch -smp "${VM_SMP:-3}" -m 4096 -rtc base=utc \
    "${FW[@]}" \
    -drive file="$D/disk.qcow2",if=none,id=d0,format=qcow2,cache=unsafe,discard=unmap \
    -device ide-hd,drive=d0,bus=ide.0,bootindex=$BD \
    -drive file="$ISO",if=none,id=cd0,media=cdrom,readonly=on \
    -device ide-cd,drive=cd0,bus=ide.1,bootindex=$BC \
    -usb -device usb-tablet \
    -drive file="$KITIMG",if=floppy,index=0,format=$KITFMT \
    -nic none -vga std -display none \
    -monitor unix:"$D/mon.sock",server,nowait -serial file:"$D/serial.log" \
    -pidfile "$D/qemu.pid" -daemonize "${LOAD[@]}"
  # Appuyer sur une touche pour l'invite « Press any key to boot from CD or DVD »
  [[ $cmd == boot || -n ${VM_LOADVM:-} ]] || for i in $(seq 1 40); do sleep 1; monitor "$D" "sendkey ret" || true; done
  echo "VM démarrée (pid $(cat "$D/qemu.pid"))" ;;
shot) D=$(realpath "$1"); monitor "$D" "screendump $D/$2.ppm"; sleep 1; convert "$D/$2.ppm" "$D/$2.png" && rm -f "$D/$2.ppm"; echo "$D/$2.png" ;;
mon) monitor "$1" "$2"; echo ;;
save)
  D=$(realpath "$1"); AV=$(df -B1G --output=avail "$D" | tail -1 | tr -d ' ')
  if (( AV < 10 )); then echo "point de reprise sauté : ${AV} Go libres"; exit 0; fi
  # nouvel emplacement d'abord (l'ancien reste valable si la sauvegarde est coupée), puis l'ancien est
  # supprimé : garder deux points de reprise retient deux fois les blocs réécrits (disque saturé le 11/12)
  CUR=$(cat "$D/chk.last" 2>/dev/null || echo chkB); NXT=chkA; [[ $CUR == chkA ]] && NXT=chkB
  monr "$D" "delvm $NXT" >/dev/null
  R=$(monr "$D" "savevm $NXT")
  if [[ -n $R ]]; then echo "échec savevm $NXT : $R"; exit 1; fi
  sync; echo "$NXT" > "$D/chk.last"; sync
  monr "$D" "delvm $CUR" >/dev/null; echo "point de reprise $NXT" ;;
log) cat "$1/serial-avant.log" "$1/serial.log" 2>/dev/null | grep -a 'W10L|'  | sed 's/^.*W10L| //' || true ;;
esac
