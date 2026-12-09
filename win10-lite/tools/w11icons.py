#!/usr/bin/env python3
"""Extrait uniquement les icônes (RT_GROUP_ICON + RT_ICON) d'un fichier de ressources Windows (.dll/.mun)
et écrit un .rc qui les recompile dans une DLL « icônes seules », avec les mêmes numéros de groupe.
Sert au thème d'icônes Windows 11 (mod Windhawk Resource Redirect) : seules les icônes sont redirigées,
jamais les dialogues, menus ou interfaces DirectUI de Windows 11, incompatibles avec le code de Windows 10.
Usage : w11icons.py <fichier.mun> <dossier_sortie> [--list]"""
import os, struct, sys

def rsrc(data):
    pe = struct.unpack_from('<I', data, 0x3c)[0]
    nsec = struct.unpack_from('<H', data, pe + 6)[0]
    opt = struct.unpack_from('<H', data, pe + 20)[0]
    magic = struct.unpack_from('<H', data, pe + 24)[0]
    dd = pe + 24 + (112 if magic == 0x20b else 96)
    rva = struct.unpack_from('<I', data, dd + 8 * 2)[0]
    secs = []
    for i in range(nsec):
        _, vs, va, rs, ra = struct.unpack_from('<8sIIII', data, pe + 24 + opt + 40 * i)
        secs.append((va, max(vs, rs), ra))
    def off(r):
        for va, sz, ra in secs:
            if va <= r < va + sz: return r - va + ra
        raise ValueError(hex(r))
    base = off(rva)
    def name(v):
        if v & 0x80000000:
            o = base + (v & 0x7fffffff); n = struct.unpack_from('<H', data, o)[0]
            return data[o + 2:o + 2 + 2 * n].decode('utf-16-le')
        return v
    def entries(o):
        nn, ni = struct.unpack_from('<HH', data, o + 12)
        for i in range(nn + ni):
            v, t = struct.unpack_from('<II', data, o + 16 + 8 * i)
            yield name(v), t
    out = {}
    for tname, t in entries(base):
        if not t & 0x80000000: continue
        for rname, r in entries(base + (t & 0x7fffffff)):
            if not r & 0x80000000: continue
            for _, l in entries(base + (r & 0x7fffffff)):
                drva, dsz = struct.unpack_from('<II', data, base + l)[:2]
                out.setdefault(tname, {}).setdefault(rname, data[off(drva):off(drva) + dsz])
    return out

def main():
    src, dst = sys.argv[1], sys.argv[2]
    res = rsrc(open(src, 'rb').read())
    if '--list' in sys.argv:
        for t, v in sorted(res.items(), key=lambda x: str(x[0])):
            print(t, len(v), sum(map(len, v.values())))
        return
    icons, groups = res.get(3, {}), res.get(14, {})
    os.makedirs(dst, exist_ok=True)
    rc = []
    for gid, g in groups.items():
        _, typ, n = struct.unpack_from('<HHH', g, 0)
        ents, imgs = [], []
        for i in range(n):
            w, h, cc, rv, planes, bpp, size, iid = struct.unpack_from('<BBBBHHIH', g, 6 + 14 * i)
            img = icons.get(iid)
            if img is None: continue
            ents.append((w, h, cc, rv, planes, bpp, len(img))); imgs.append(img)
        if not imgs or (not isinstance(gid, int) and not gid.replace('_', '').isalnum()): continue
        offset = 6 + 16 * len(imgs); blob = struct.pack('<HHH', 0, 1, len(imgs))
        for e in ents:
            blob += struct.pack('<BBBBHHII', *e, offset); offset += e[6]
        blob += b''.join(imgs)
        fn = f'g_{gid}.ico' if isinstance(gid, int) else 'g_' + ''.join(c if c.isalnum() else '_' for c in gid) + '.ico'
        open(os.path.join(dst, fn), 'wb').write(blob)
        key = str(gid) if isinstance(gid, int) else gid.upper()
        rc.append(f'{key} ICON "{fn}"')
    open(os.path.join(dst, 'icons.rc'), 'w', encoding='utf-8').write('\n'.join(rc) + '\n')
    print(f'{os.path.basename(src)} : {len(rc)} groupes d\'icônes')

main()
