#!/usr/bin/env python3
"""Fond d'écran : le « Bloom » sombre officiel de Windows 11 (img19.jpg, tiré du support Windows 11 de
Microsoft par build.sh) si --source est donné, sinon un bloom original dessiné ici (aucun asset Microsoft).
Usage : make_wallpaper.py [--source image.jpg] <dossier_sortie> nom=LxH ...
Produit les variantes demandées par build.sh (recadrage centré, aucun étirement)."""
import sys, math, os
import numpy as np
from PIL import Image, ImageFilter

args = sys.argv[1:]
source = None
if args[:1] == ['--source']:
    source, args = args[1], args[2:]
out = args[0]
os.makedirs(out, exist_ok=True)

if source:
    im = Image.open(source).convert('RGB')
    SW, SH = im.size
    for spec in args[1:]:
        name, size = spec.split('=')
        w, h = map(int, size.split('x'))
        scale = max(w / SW, h / SH)                     # couvre tout l'écran, recadrage centré
        cw, ch = round(w / scale), round(h / scale)
        left, top = (SW - cw) // 2, (SH - ch) // 2
        im.crop((left, top, left + cw, top + ch)).resize((w, h), Image.LANCZOS).save(os.path.join(out, name), quality=92)
    sys.exit(0)

S = 3840

y, x = np.mgrid[0:S, 0:S].astype(np.float32)
cx, cy = S * 0.5, S * 0.53
# fond : dégradé radial bleu nuit
r = np.sqrt((x - cx) ** 2 + (y - cy) ** 2) / (S * 0.75)
bg_in = np.array([28, 62, 140], np.float32)
bg_out = np.array([6, 12, 30], np.float32)
t = np.clip(r, 0, 1)[..., None] ** 0.9
img = bg_in * (1 - t) + bg_out * t

def petal(angle, length, width, color, alpha):
    """Pétale = ellipse allongée partant du centre, dégradée vers l'extérieur."""
    ca, sa = math.cos(angle), math.sin(angle)
    dx, dy = x - cx, y - cy
    u = dx * ca + dy * sa            # axe du pétale
    v = -dx * sa + dy * ca           # axe transverse
    uc = u - length * 0.5
    d = (uc / (length * 0.5)) ** 2 + (v / width) ** 2
    m = np.clip(1.0 - d, 0, 1) ** 0.6
    grad = np.clip(u / length, 0, 1)  # plus lumineux vers la pointe
    a = (m * (0.35 + 0.65 * grad) * alpha)[..., None]
    return a * np.array(color, np.float32), a

acc = np.zeros_like(img)
cov = np.zeros((S, S, 1), np.float32)
n = 6
for layer, (L, W, col, al, off) in enumerate([
        (S * 0.30, S * 0.068, (40, 110, 230), 0.55, 0.0),
        (S * 0.27, S * 0.060, (70, 150, 255), 0.55, math.pi / n),
        (S * 0.22, S * 0.048, (120, 190, 255), 0.50, math.pi / (2 * n)),
        (S * 0.16, S * 0.036, (190, 225, 255), 0.45, 3 * math.pi / (2 * n))]):
    for k in range(n):
        c, a = petal(off + k * 2 * math.pi / n - math.pi / 2, L, W, col, al)
        acc = acc * (1 - a) + c
        cov = 1 - (1 - cov) * (1 - a)
img = img * (1 - cov) + acc
# halo central
halo = np.exp(-((x - cx) ** 2 + (y - cy) ** 2) / (2 * (S * 0.05) ** 2))[..., None]
img = img + halo * np.array([120, 170, 255], np.float32) * 0.5
im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), 'RGB')
im = im.filter(ImageFilter.GaussianBlur(radius=6))
im.save(os.path.join(out, 'wallpaper_master.png'))

def variant(w, h, name):
    # recadrage centré au bon ratio puis redimensionnement
    ar = w / h
    if ar >= 1:
        cw, ch = S, int(S / ar)
    else:
        cw, ch = int(S * ar), S
    left, top = (S - cw) // 2, int(min(max(cy - ch / 2, 0), S - ch))
    v = im.crop((left, top, left + cw, top + ch)).resize((w, h), Image.LANCZOS)
    v.save(os.path.join(out, name), quality=92)

for spec in args[1:]:
    name, size = spec.split('=')
    w, h = map(int, size.split('x'))
    variant(w, h, name)
