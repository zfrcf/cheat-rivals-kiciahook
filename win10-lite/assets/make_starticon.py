#!/usr/bin/env python3
"""Icône « Démarrer » originale (4 carrés arrondis, dégradé bleu) au format .ico multi-tailles.
Usage : make_starticon.py <sortie.ico>"""
import sys
from PIL import Image, ImageDraw

def frame(n: int) -> Image.Image:
    s = 4  # sur-échantillonnage pour des bords lisses
    N = n * s
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    grad = Image.new("RGBA", (N, N))
    px = grad.load()
    for y in range(N):
        for x in range(N):
            t = (x + y) / (2 * (N - 1))
            px[x, y] = (int(0x3C + (0x00 - 0x3C) * t), int(0xC8 + (0x5F - 0xC8) * t),
                        int(0xFF + (0xC8 - 0xFF) * t), 255)
    mask = Image.new("L", (N, N), 0)
    d = ImageDraw.Draw(mask)
    m = round(N * 0.08); gap = max(s, round(N * 0.06)); c = (N - 2 * m - gap) / 2
    r = max(s, round(c * 0.18))
    for i in range(2):
        for j in range(2):
            x0 = m + i * (c + gap); y0 = m + j * (c + gap)
            d.rounded_rectangle([x0, y0, x0 + c, y0 + c], radius=r, fill=255)
    img.paste(grad, (0, 0), mask)
    return img.resize((n, n), Image.LANCZOS)

sizes = [16, 20, 24, 32, 40, 48, 64, 128, 256]
big = frame(256)
big.save(sys.argv[1], format="ICO", sizes=[(n, n) for n in sizes],
         append_images=[frame(n) for n in sizes[:-1]])
