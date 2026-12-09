#!/usr/bin/env python3
"""Côté hôte du test des raccourcis : lit les demandes de l'agent sur le port série de la VM
(KEY <touches> / TYPE <texte> / SHOT <nom>) et les exécute via le moniteur QEMU. S'arrête à KEYSDONE."""
import os, socket, subprocess, sys, time
D = sys.argv[1]
K = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))   # dossier test/ (vm-type.py, vm.sh)

def mon(cmd):
    s = socket.socket(socket.AF_UNIX); s.connect(D + '/mon.sock'); time.sleep(0.15); s.recv(65536)
    s.sendall((cmd + '\n').encode()); time.sleep(0.3); s.close()

f = open(D + '/serial.log', 'rb'); f.seek(0, 2)
buf = b''; t0 = time.time()
while True:
    buf += f.read()
    while b'\n' in buf:
        line, buf = buf.split(b'\n', 1)
        s = line.decode('utf-8', 'replace').strip()
        i = s.find('W10L| ')
        if i < 0: continue
        s = s[i + 6:]
        print(time.strftime('%H:%M:%S'), s, flush=True)
        if s.startswith('KEY '): mon('sendkey ' + s[4:].strip())
        elif s.startswith('TYPE '): subprocess.run(['python3', '-I', K + '/vm-type.py', D, s[5:]])
        elif s.startswith('SHOT '): subprocess.run(['bash', K + '/vm.sh', 'shot', D, s[5:].strip()], stdout=subprocess.DEVNULL)
        elif s == 'KEYSDONE': sys.exit(0)
    time.sleep(0.2)
