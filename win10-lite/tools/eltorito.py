#!/usr/bin/env python3
"""Contrôle (et au besoin répare) l'amorçage BIOS El Torito d'une ISO Windows.

  eltorito.py check <iso> <etfsboot.com>   code 0 si le secteur d'amorçage BIOS de l'ISO est
                                            identique au fichier etfsboot.com d'origine
  eltorito.py fix   <iso> <etfsboot.com>   réécrit ce secteur à l'identique (ISO modifiée sur place)

Pourquoi : l'option -boot-info-table de genisoimage écrit 56 octets dans l'image d'amorçage
(octets 8 à 63). C'est prévu pour isolinux, pas pour etfsboot.com de Windows : son code est
écrasé et un PC en BIOS hérité reste bloqué sur un écran noir après « Booting from DVD/CD ».
"""
import struct
import sys

SECTOR = 2048


def bios_entry(f):
    """Renvoie (rba, taille en octets) de l'entrée d'amorçage BIOS (x86) de l'ISO."""
    f.seek(17 * SECTOR)
    brvd = f.read(SECTOR)
    if brvd[0] != 0 or brvd[1:6] != b'CD001' or not brvd[7:30].startswith(b'EL TORITO SPECIFICATION'):
        sys.exit("pas d'enregistrement d'amorçage El Torito au secteur 17")
    catalog = struct.unpack_from('<I', brvd, 0x47)[0]
    f.seek(catalog * SECTOR)
    cat = f.read(SECTOR)
    if cat[0] != 1 or cat[30:32] != b'\x55\xaa':
        sys.exit('catalogue El Torito invalide')
    if cat[1] != 0:
        sys.exit("l'entrée initiale n'est pas pour PC x86 (plate-forme %d)" % cat[1])
    entry = cat[32:64]
    if entry[0] != 0x88:
        sys.exit("l'entrée d'amorçage BIOS n'est pas amorçable")
    count = struct.unpack_from('<H', entry, 6)[0]
    rba = struct.unpack_from('<I', entry, 8)[0]
    return rba, count * 512


def main():
    if len(sys.argv) != 4 or sys.argv[1] not in ('check', 'fix'):
        sys.exit(__doc__)
    mode, iso, ref_path = sys.argv[1:]
    ref = open(ref_path, 'rb').read()
    with open(iso, 'r+b' if mode == 'fix' else 'rb') as f:
        rba, size = bios_entry(f)
        if size > len(ref):
            sys.exit("l'ISO charge %d octets, etfsboot.com n'en fait que %d" % (size, len(ref)))
        f.seek(rba * SECTOR)
        cur = f.read(size)
        diff = [i for i in range(size) if cur[i] != ref[i]]
        if not diff:
            print('amorçage BIOS OK : %d octets au secteur %d identiques à etfsboot.com' % (size, rba))
            return
        print('amorçage BIOS ABÎMÉ : %d octets différents (octets %d à %d)' % (len(diff), diff[0], diff[-1]))
        if mode == 'check':
            sys.exit(1)
        f.seek(rba * SECTOR)
        f.write(ref[:size])
        f.flush()
        f.seek(rba * SECTOR)
        if f.read(size) != ref[:size]:
            sys.exit('réparation impossible')
        print('réparé : secteur %d réécrit avec etfsboot.com' % rba)


if __name__ == '__main__':
    main()
