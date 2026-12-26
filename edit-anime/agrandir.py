#!/usr/bin/env python3
"""Agrandit x4 les images d'un dossier (modèle anime Real-ESRGAN, processeur) dans hd/.

  pip install ncnn
  pip download --no-deps --only-binary=:all: --python-version 3.12 --platform manylinux1_x86_64 realesrgan-ncnn-py
  unzip -j realesrgan_ncnn_py-*.whl '*/realesr-animevideov3-x4*' -d modele
  python3 agrandir.py modele/realesr-animevideov3-x4 medias/gojo                          (-f pour tout refaire)
  python3 agrandir.py modele/realesr-animevideov3-x4 medias/gojo --plan plan-9x16.txt     (seconde passe sur les gros plans)
"""
import argparse, time
from pathlib import Path
import cv2, ncnn
import numpy as np


class Agrandisseur:
    def __init__(self, modele, fils):
        self.n = n = ncnn.Net(); n.opt.num_threads = fils
        n.opt.use_fp16_packed = n.opt.use_fp16_storage = n.opt.use_fp16_arithmetic = n.opt.use_bf16_storage = False      # la demi-précision donne des carrés noirs
        n.load_param(modele + '.param'); n.load_model(modele + '.bin'); self.e, self.s = n.input_names()[0], n.output_names()[-1]

    def __call__(self, im, T=240, P=10):
        h, w = im.shape[:2]; o = np.zeros((h * 4, w * 4, 3), np.uint8); g = cv2.copyMakeBorder(im, P, P, P, P, cv2.BORDER_REFLECT)
        for y in range(0, h, T):
            for x in range(0, w, T):
                b = g[y:min(y + T, h) + 2*P, x:min(x + T, w) + 2*P]
                a = np.ascontiguousarray(b[..., ::-1].transpose(2, 0, 1).astype(np.float32) / 255); m = ncnn.Mat(a).clone()
                x_ = self.n.create_extractor(); x_.input(self.e, m); _, r = x_.extract(self.s)
                r = np.array(r, copy=True).transpose(1, 2, 0)[4*P:-4*P, 4*P:-4*P, ::-1]
                if not np.isfinite(r).all(): raise SystemExit('Calcul invalide pendant l\'agrandissement')
                o[4*y:4*y+r.shape[0], 4*x:4*x+r.shape[1]] = (r.clip(0, 1) * 255).round()
        return o


if __name__ == '__main__':
    p = argparse.ArgumentParser(); p.add_argument('modele'); p.add_argument('dossier', type=Path); p.add_argument('--plan')
    p.add_argument('-f', action='store_true'); p.add_argument('--fils', type=int, default=4); p.add_argument('--seulement', type=int, nargs='*')
    o = p.parse_args(); hd = o.dossier / 'hd'; hd.mkdir(exist_ok=True); x4 = Agrandisseur(o.modele, o.fils)
    if not o.plan:
        for f in sorted(v for v in o.dossier.iterdir() if v.suffix.lower() in ('.jpg', '.jpeg', '.png', '.webp')):
            if (hd / f'{f.stem}.png').exists() and not o.f: continue
            t = time.time(); r = x4(cv2.imread(str(f))); cv2.imwrite(str(hd / f'{f.stem}.png'), r); print(f.name, r.shape, f'{time.time() - t:.1f} s', flush=True)
    else:
        lignes = [l.split('#')[0].split('|') for l in (o.dossier / o.plan).read_text(encoding='utf-8').splitlines() if '|' in l.split('#')[0]]
        for i, l in enumerate(lignes):
            nom = l[0].strip(); c = [tuple(map(float, v.split())) for v in l[1:] if v.strip()[:1].isdigit()]; r = 16 / 9 if '9x16' in o.plan else 1.
            if (o.seulement and i not in o.seulement) or min(v[2] for v in c) >= 200: continue      # déjà assez de matière en x4
            h, w = cv2.imread(str(o.dossier / nom)).shape[:2]; c = [(x, min(max(y, v*r/2), h - v*r/2), v) for x, y, v in c]; m = .09 * max(v[2] for v in c)
            z = [int(max(0, min(x - v/2 for x, y, v in c) - m)), int(max(0, min(y - v*r/2 for x, y, v in c) - m)),
                 int(min(w, max(x + v/2 for x, y, v in c) + m)), int(min(h, max(y + v*r/2 for x, y, v in c) + m))]
            s = hd / f"{Path(nom).stem}@{'_'.join(map(str, z))}.png"
            if s.exists() and not o.f: continue
            t = time.time(); g = cv2.imread(str(hd / f'{Path(nom).stem}.png')); k = g.shape[1] / w; g = x4(g[int(z[1]*k):int(z[3]*k), int(z[0]*k):int(z[2]*k)])
            q = min(1, 1500 / min(v[2] for v in c) * (z[2] - z[0]) / g.shape[1]); g = cv2.resize(g, None, fx=q, fy=q, interpolation=cv2.INTER_AREA)
            cv2.imwrite(str(s), g); print(f'plan {i} : {s.name} {g.shape[1]}x{g.shape[0]}, {time.time() - t:.1f} s', flush=True)
