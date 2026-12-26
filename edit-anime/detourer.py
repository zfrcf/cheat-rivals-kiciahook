#!/usr/bin/env python3
"""Détoure le personnage de chaque image d'un dossier -> hd/<nom>_alpha.png (modèle anime-seg, processeur).

  pip install onnxruntime
  curl -L -o modele/isnetis.onnx https://huggingface.co/skytnt/anime-seg/resolve/main/isnetis.onnx
  python3 detourer.py modele/isnetis.onnx medias/gojo
"""
import sys
from pathlib import Path
import cv2
import numpy as np
import onnxruntime as ort


def filtre_guide(g, p, r, eps):
    """Recale le masque p sur les contours de l'image g (filtre guidé)."""
    b = lambda a: cv2.blur(a, (2 * r + 1, 2 * r + 1))
    mg, mp = b(g), b(p); a = (b(g * p) - mg * mp) / (b(g * g) - mg * mg + eps)
    return b(a) * g + b(mp - a * mg)


if __name__ == '__main__':
    o = ort.SessionOptions(); o.intra_op_num_threads = 4
    s = ort.InferenceSession(sys.argv[1], o, providers=['CPUExecutionProvider']); N = 1024
    for f in sorted(p for p in Path(sys.argv[2]).iterdir() if p.suffix.lower() in ('.jpg', '.jpeg', '.png', '.webp')):
        hd = f.parent / 'hd' / f'{f.stem}.png'
        im = cv2.imread(str(hd if hd.exists() else f)); h, w = im.shape[:2]; e = N / max(h, w); nh, nw = round(h * e), round(w * e)
        c = np.zeros((N, N, 3), np.float32); y, x = (N - nh) // 2, (N - nw) // 2
        c[y:y+nh, x:x+nw] = cv2.resize(im, (nw, nh), interpolation=cv2.INTER_AREA)[..., ::-1] / 255.
        m = s.run(None, {s.get_inputs()[0].name: c.transpose(2, 0, 1)[None]})[0][0, 0][y:y+nh, x:x+nw]
        # contours affinés à mi-définition HD, puis bords resserrés pour éviter un liseré de décor
        q = min(1., 2000 / max(h, w)); g = cv2.resize(im, None, fx=q, fy=q, interpolation=cv2.INTER_AREA)
        g = cv2.cvtColor(g, cv2.COLOR_BGR2GRAY).astype(np.float32) / 255; m = cv2.resize(m, g.shape[::-1], interpolation=cv2.INTER_CUBIC)
        m = .5 * m + .5 * filtre_guide(g, m, max(2, max(g.shape) // 250), 1e-4)
        m = np.clip((m - .30) / .55, 0, 1)
        cv2.imwrite(str(f.parent / 'hd' / f'{f.stem}_alpha.png'), (m * 255).round().astype(np.uint8)); print(f.name, m.shape, 'sujet %d %%' % (100 * m.mean()), flush=True)
