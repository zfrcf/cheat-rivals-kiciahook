#!/usr/bin/env python3
"""Génère le skin Open-Shell « Win10 Lite 11 » (style de menu Windows 7) à partir du skin officiel
Immersive7 d'Open-Shell (licence MIT, voir immersive7-src/LICENSE.txt) : panneau sombre, coins
arrondis, fine bordure, sélection arrondie translucide, sous-menus arrondis, texte blanc.

Usage : make_skin.py <dossier_de_sortie>
Produit <sortie>/skin.rc + images + SkinDescription.txt, à compiler en DLL de ressources (.skin7)."""
import re
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw

SRC = Path(__file__).resolve().parent / "immersive7-src"
OUT = Path(sys.argv[1])
SS = 8  # sur-échantillonnage pour calculer la couverture des arrondis

BG = "#242424"        # colonne de gauche (programmes) : gris Windows 11 sombre
BG2 = "#2B2B2B"       # colonne de droite / sous-menus
BORDER = "#3F3F3F"    # liseré d'un pixel
SEL_ALPHA = 34        # surbrillance blanche ~13 %


def coverage(w, h, boxes, radius):
    """Couverture (0..1) d'une union de rectangles arrondis ; boxes en pixels (x0, y0, x1, y1, coins)."""
    big = Image.new("L", (w * SS, h * SS), 0)
    d = ImageDraw.Draw(big)
    for x0, y0, x1, y1, corners in boxes:
        d.rounded_rectangle([x0 * SS, y0 * SS, x1 * SS - 1, y1 * SS - 1], radius=radius * SS,
                            fill=255, corners=corners)
    return big.resize((w, h), Image.BOX)


def panel_mask(w, h, split, radius, path):
    """Masque du panneau principal. split = largeur de la partie gauche (None = une seule partie).
    R=0 ; G=255 dans la partie droite (teinte 2) ; B=255 sur le liseré (teinte 3) ;
    alpha binaire (opacité « region » d'Open-Shell)."""
    if split is None:
        outer = coverage(w, h, [(0, 0, w, h, (True, True, True, True))], radius)
        inner = coverage(w, h, [(1, 1, w - 1, h - 1, (True, True, True, True))], radius - 1)
    else:
        outer = coverage(w, h, [(0, 0, split, h, (True, False, False, True)),
                                (split, 0, w, h, (False, True, True, False))], radius)
        inner = coverage(w, h, [(1, 1, split, h - 1, (True, False, False, True)),
                                (split, 1, w - 1, h - 1, (False, True, True, False))], radius - 1)
    img = Image.new("RGBA", (w, h))
    po, pi, px = outer.load(), inner.load(), img.load()
    for y in range(h):
        for x in range(w):
            a = 255 if po[x, y] >= 128 else 0
            border = 255 if a and pi[x, y] < 128 else 0
            right = 255 if (split is not None and x >= split and not border) else 0
            px[x, y] = (0, right, border, a)
    img.save(path)


def selector_mask(size, radius, path):
    cov = coverage(size, size, [(0, 0, size, size, (True, True, True, True))], radius)
    img = Image.new("RGBA", (size, size))
    pc, px = cov.load(), img.load()
    for y in range(size):
        for x in range(size):
            px[x, y] = (0, 0, 0, round(pc[x, y] * SEL_ALPHA / 255))
    img.save(path)


DROP_SECTIONS = re.compile(r"OPAQUE|DISABLE_MASK|BLACK_TEXT|BLACK_FRAMES|TRANSPARENT|LIGHT|DARK|SEARCHBOX")
DROP_OPTIONS = re.compile(r"^OPTION (RADIOGROUP|LIGHT|DARK|AUTO|OPAQUE|DISABLE_MASK|BLACK_TEXT|"
                          r"BLACK_FRAMES|TRANSPARENT_LESS|TRANSPARENT_MORE)\b")

SET = {
    "About": "Win10 Lite 11 - skin sombre arrondi derive du skin Immersive d'Open-Shell (licence MIT)",
    "Main_opacity": "region", "Main2_opacity": "region",
    "Main_bitmap": BG, "Main_bitmap_tint2": BG2, "Main_bitmap_tint3": BORDER,
    "Main_bitmap_slices_X": "12,1,6,3,1,10", "Main_bitmap_slices_Y": "12,10,12",
    "Main_bitmap_search": BG, "Main_bitmap_search_tint2": BG2, "Main_bitmap_search_tint3": BORDER,
    "Main_bitmap_search_slices_X": "12,1,12", "Main_bitmap_search_slices_Y": "12,10,12",
    "Main_bitmap_jump": BG, "Main_bitmap_jump_tint2": BG2, "Main_bitmap_jump_tint3": BORDER,
    "Main_bitmap_jump_slices_X": "12,1,6,3,1,10", "Main_bitmap_jump_slices_Y": "12,10,12",
    "Main_text_color": "#FFFFFF,#FFFFFF,#FFFFFF,#FFFFFF",
    "Main2_text_color": "#FFFFFF,#FFFFFF,#FFFFFF,#FFFFFF",
    "Main_selection": "#FFFFFF", "Main_selection_slices_X": "4,4,4", "Main_selection_slices_Y": "4,4,4",
    "Main2_selection": "#FFFFFF", "Main2_selection_slices_X": "4,4,4", "Main2_selection_slices_Y": "4,4,4",
    "Programs_background": BG,
    "Submenu_bitmap": BG2, "Submenu_bitmap_tint3": BORDER,
    "Submenu_bitmap_slices_X": "8,8,8", "Submenu_bitmap_slices_Y": "8,8,8",
    "Submenu_text_color": "#FFFFFF,#FFFFFF,#7F7F7F,#7F7F7F",
    "Submenu_selection": "#FFFFFF", "Submenu_selection_slices_X": "4,4,4", "Submenu_selection_slices_Y": "4,4,4",
    "Search_text_color": "#FFFFFF,#9E9E9E",
}
# Clés retirées : teintes devenues inutiles (les masques n'utilisent plus le canal concerné)
REMOVE = {"Main_selection_tint1", "Main2_selection_tint1", "Programs_background_tint3",
          "Programs_background_mask", "Submenu_bitmap_tint1", "Submenu_bitmap_tint2",
          "Submenu_selection_tint1", "Submenu_selection_tint2", "Main_bitmap_tint1",
          "Main_bitmap_search_tint1", "Main_bitmap_jump_tint1"}
# Images de masque remplacées (id de ressource -> générateur)
MASKS = {1: lambda p: panel_mask(33, 34, 19, 8, p), 2: lambda p: panel_mask(25, 34, None, 8, p),
         28: lambda p: selector_mask(12, 4, p), 13: lambda p: selector_mask(12, 4, p),
         23: lambda p: panel_mask(24, 24, None, 8, p)}


def main():
    if OUT.exists():
        shutil.rmtree(OUT)
    (OUT / "img").mkdir(parents=True)
    images = [l.split() for l in (SRC / "images.txt").read_text().splitlines() if l.strip()]
    rc = ["1 ICON \"demarrer.ico\"", "1 SKIN \"SkinDescription.txt\""]
    for rid, name in images:
        dst = OUT / "img" / name
        if int(rid) in MASKS:
            MASKS[int(rid)](dst)
        else:
            shutil.copy(SRC / "img" / name, dst)
        rc.append(f"{rid} IMAGE \"img/{name}\"")
    (OUT / "skin.rc").write_text("\n".join(rc) + "\n")

    lines, out, keep, seen = (SRC / "SkinDescription.txt").read_text().splitlines(), [], True, set()
    for line in lines:
        s = line.strip()
        if s.startswith("["):
            keep = not DROP_SECTIONS.search(s)
            if keep:
                out.append(line)
            continue
        if not keep or DROP_OPTIONS.match(s):
            continue
        m = re.match(r"^([A-Za-z0-9_]+)=", s)
        if m and "[" not in "".join(out):          # partie inconditionnelle
            key = m.group(1)
            if key in REMOVE:
                continue
            if key in SET:
                out.append(f"{key}={SET[key]}"); seen.add(key); continue
        elif m and m.group(1) in ("Main_bitmap_mask", "Main_bitmap_jump_mask", "Main_bitmap_search_mask"):
            continue                               # masques haute résolution d'origine : non compatibles
        out.append(line)
    missing = [k for k in SET if k not in seen]
    if missing:   # clés absentes du skin d'origine : ajoutées avant la première section
        idx = next(i for i, l in enumerate(out) if l.strip().startswith("["))
        out[idx:idx] = [f"{k}={SET[k]}" for k in missing]
    (OUT / "SkinDescription.txt").write_text("\r\n".join(out) + "\r\n", encoding="ascii")


main()
