#!/usr/bin/env python3
"""Fichiers d'un paquet de pilotes réellement utilisés par ses INF.

  inf-files.py verify <dossier>          tous les fichiers demandés par chaque *.inf existent ?
  inf-files.py prune  <dossier> <inf>    supprime ce que <inf> ne demande pas (garde l'INF et son .cat)

Lit [SourceDisksNames*] (chemin du disque, 4e champ) et [SourceDisksFiles*]
(« fichier = disque[,sous-dossier] ») ; un fichier peut être livré compressé (nom.dl_). Les INF peuvent être en UTF-16 ou en UTF-8/ANSI ;
la casse des noms est ignorée, comme sous Windows.
"""
import os
import re
import sys


def read_inf(path):
    raw = open(path, 'rb').read()
    if raw[:2] in (b'\xff\xfe', b'\xfe\xff'):
        return raw.decode('utf-16')
    for enc in ('utf-8-sig', 'cp1252'):
        try:
            return raw.decode(enc)
        except UnicodeDecodeError:
            pass
    return raw.decode('latin-1')


def fields(value):
    out = []
    for f in value.split(','):
        f = f.split(';', 1)[0].strip().strip('"')
        out.append(f)
    return out


def referenced(inf_path):
    """Chemins relatifs (minuscules, '/') demandés par l'INF, plus l'INF et son catalogue."""
    text = read_inf(inf_path)
    section, disks, files = None, {}, []
    catalog = None
    for line in text.splitlines():
        line = line.split(';', 1)[0].strip()
        if not line:
            continue
        m = re.match(r'^\[(.+)\]$', line)
        if m:
            section = m.group(1).strip().lower()
            continue
        if '=' not in line:
            continue
        key, value = (s.strip() for s in line.split('=', 1))
        if section == 'version' and key.lower().startswith('catalogfile'):
            catalog = value.strip('"')
        elif section and section.startswith('sourcedisksnames'):
            f = fields(value)
            disks[key] = f[3] if len(f) > 3 else ''
        elif section and section.startswith('sourcedisksfiles'):
            f = fields(value)
            files.append((key.strip('"'), f[0] if f else '', f[1] if len(f) > 1 else ''))
    base = os.path.dirname(inf_path)
    paths = {os.path.relpath(inf_path, base)}
    if catalog:
        paths.add(catalog)
    for name, disk, sub in files:
        parts = [p for p in (disks.get(disk, ''), sub, name) if p and p not in ('.', '\\')]
        paths.add('/'.join(parts))
    out = set()
    for p in paths:
        p = p.replace('\\', '/').strip('/').lower()
        out.add(p)
        out.add(p[:-1] + '_')      # variante compressée acceptée par Windows (ex. .dl_)
    return out


def present(root):
    out = {}
    for d, _, names in os.walk(root):
        for n in names:
            full = os.path.join(d, n)
            out[os.path.relpath(full, root).replace(os.sep, '/').lower()] = full
    return out


def main():
    mode, root = sys.argv[1], sys.argv[2]
    if mode == 'verify':
        have = present(root)
        bad = 0
        for d, _, names in os.walk(root):
            for n in names:
                if not n.lower().endswith('.inf'):
                    continue
                inf = os.path.join(d, n)
                rel_dir = os.path.relpath(d, root).replace(os.sep, '/').lower()
                for p in sorted(x for x in referenced(inf) if not x.endswith('_')):
                    key = p if rel_dir == '.' else f'{rel_dir}/{p}'
                    if key not in have and key[:-1] + '_' not in have:
                        print(f'MANQUANT : {os.path.relpath(inf, root)} -> {p}')
                        bad += 1
        sys.exit(1 if bad else 0)
    if mode == 'prune':
        keep = referenced(os.path.join(root, sys.argv[3]))
        for rel, full in present(root).items():
            if rel not in keep:
                os.remove(full)
        for d, dirs, names in os.walk(root, topdown=False):
            if d != root and not os.listdir(d):
                os.rmdir(d)
        return
    sys.exit(__doc__)


if __name__ == '__main__':
    main()
