#!/usr/bin/env python3
"""Moteur d'édit : applique le montage de référence (30 plans, ~132 BPM) à tes propres clips.

  python3 edit.py gojo                      -> rendus/gojo.mp4
  python3 edit.py tous --audio musique.mp4  -> les 3 édits avec le son de ce fichier
"""
import argparse, subprocess, sys
from pathlib import Path
import cv2
import numpy as np

ICI = Path(__file__).resolve().parent
FPS, DUREE, FIN = 60, 12.48, 12.23
VIDEOS = {'.mp4', '.mov', '.mkv', '.webm', '.avi', '.m4v'}
IMAGES = {'.jpg', '.jpeg', '.png', '.webp'}
SONS = {'.mp3', '.wav', '.m4a', '.aac', '.ogg', '.flac'}

# (instant où le plan prend tout l'écran, transition d'entrée, durée de la transition)
MONTAGE = [
    (0.00, 'coupe', 0), (0.32, 'zoom', .34), (1.25, 'fenetre', .30), (1.68, 'zoom', .24),
    (2.20, 'zoom', .26), (2.68, 'dezoom', .24), (3.08, 'monte', .26), (3.57, 'zoom', .16),
    (4.03, 'zoom', .14), (4.47, 'zoom', .14), (4.95, 'panneaux', .32), (5.37, 'zoom', .24),
    (5.85, 'glisse', .27), (6.30, 'zoom', .20), (6.75, 'filé', .22), (7.22, 'filé', .16),
    (7.65, 'strobe', .22), (8.12, 'zoom', .22), (8.60, 'fenetre', .24), (9.10, 'filé', .32),
    (9.53, 'fenetre_bas', .30), (9.73, 'coupe', 0), (9.93, 'coupe', 0), (10.18, 'coupe', 0),
    (10.43, 'fondu', .10), (10.88, 'zoom', .22), (11.33, 'coupe', 0), (11.40, 'coupe', 0),
    (11.60, 'coupe', 0), (11.80, 'coupe', 0),
]
# Ambiance : teinte des ombres / des lumières (BVR, multiplicateurs), saturation
AMBIANCES = {
    'gojo':   dict(ombres=(1.22, 1.00, .92), lumieres=(1.05, 1.01, .98), sat=1.08),
    'sukuna': dict(ombres=(.90, .88, 1.25), lumieres=(.95, .98, 1.05), sat=1.12),
    'jinwoo': dict(ombres=(1.28, .92, 1.06), lumieres=(1.06, .98, 1.00), sat=1.05),
    'neutre': dict(ombres=(1, 1, 1), lumieres=(1, 1, 1), sat=1.0),
}


def doux(x):
    x = min(1., max(0., x)); return x * x * (3 - 2 * x)


# ---------- sélection des plans ----------
def infos(f):
    c = cv2.VideoCapture(str(f))
    fps, n = c.get(cv2.CAP_PROP_FPS) or 24, int(c.get(cv2.CAP_PROP_FRAME_COUNT))
    c.release(); return fps, n


def decouper(f):
    """Repère les plans d'une vidéo : [(fichier, début_s, durée_s, intérêt)]."""
    fps, _ = infos(f); saut = max(1, round(fps / 12))
    c = cv2.VideoCapture(str(f)); prec = None; diffs = []; nettete = []; i = 0
    while c.grab():
        if i % saut == 0:
            ok, im = c.retrieve()
            if not ok: break
            g = cv2.cvtColor(cv2.resize(im, (96, 54), interpolation=cv2.INTER_AREA), cv2.COLOR_BGR2GRAY)
            diffs.append(0. if prec is None else float(cv2.absdiff(g, prec).mean()))
            # un plan noir, blanc ou très flou obtient une note basse
            nettete.append(float(cv2.Laplacian(g, cv2.CV_32F).std()) * (12 < g.mean() < 243)); prec = g
        i += 1
    c.release()
    d, n, pas = np.array(diffs), np.array(nettete), saut / fps
    if not len(d): return []
    bornes = [0] + [k for k in range(1, len(d)) if d[k] > 22 and d[k] > 2.5 * (np.median(d[max(0, k-8):k+9]) + 1)] + [len(d)]
    plans = []
    for a, b in zip(bornes, bornes[1:]):
        if (b - a) * pas < .35: continue
        for s in range(a, b, max(1, round(2.0 / pas))):      # plan long -> plusieurs moments
            e = min(b, s + round(2.0 / pas))
            if (e - s) * pas >= .35:
                plans.append((f, s * pas + .04, (e - s) * pas - .08, n[s:e].mean() + 1.5 * min(12, d[s+1:e].mean() if e > s+1 else 0)))
    return plans


def lire_plan(dossier):
    """plan.txt facultatif, une ligne par plan :
       vidéo « fichier début_en_secondes » ; image « fichier | x y côté | x y côté »
       (centre et côté du cadre en pixels de l'image, au début puis à la fin du plan)."""
    plans = []
    for l in (dossier / 'plan.txt').read_text(encoding='utf-8').splitlines():
        l = l.split('#')[0].strip()
        if not l: continue
        if '|' in l:
            nom, *cadres = [v.strip() for v in l.split('|')]
            cadres = [tuple(float(v) for v in c.split()) for c in cadres]
            if not (dossier / nom).exists(): sys.exit(f'plan.txt : fichier introuvable « {nom} »')
            if any(len(c) != 3 for c in cadres): sys.exit(f'plan.txt : cadre invalide « {l} »')
            plans.append((dossier / nom, 0., 1.6, (cadres[0], cadres[-1]))); continue
        nom, _, t = l.rpartition(' ')
        try: t = float(t)
        except ValueError: nom, t = l, 0.
        f = dossier / nom
        if not f.exists(): sys.exit(f'plan.txt : fichier introuvable « {nom} »')
        plans.append((f, t, 1.6, 0))
    return plans


def choisir(dossier):
    n = len(MONTAGE)
    if (dossier / 'plan.txt').exists():
        plans = lire_plan(dossier)
    else:
        plans = []
        for f in sorted(dossier.iterdir()):
            if f.suffix.lower() in VIDEOS: plans += decouper(f)
            elif f.suffix.lower() in IMAGES: plans.append((f, 0., 1.6, 30))
        if len(plans) > n:                                   # le meilleur de chaque tranche, ordre conservé
            t = np.linspace(0, len(plans), n + 1).astype(int)
            plans = [max(plans[a:b], key=lambda p: p[3]) for a, b in zip(t, t[1:])]
    if not plans: sys.exit(f'Aucun clip ni image utilisable dans {dossier}')
    print(f'  {len(plans)} plan(s) distinct(s) pour {n} emplacements')
    return [plans[i % len(plans)] + (i // len(plans),) for i in range(n)]


def charger(plan, duree, taille):
    """Lit un plan, le recadre sur la zone la plus détaillée ; plan réutilisé = miroir + gros plan."""
    f, debut, dispo, _, reprise = plan
    if f.suffix.lower() in IMAGES:
        im = cv2.imdecode(np.fromfile(str(f), np.uint8), cv2.IMREAD_COLOR)
        if im is None: sys.exit(f'Image illisible : {f}')
        brut, fps = [im], 1.
    else:
        fps, _ = infos(f); c = cv2.VideoCapture(str(f)); brut = []
        c.set(cv2.CAP_PROP_POS_MSEC, debut * 1000)
        for _ in range(max(2, int(min(duree, dispo) * fps))):
            ok, im = c.read()
            if not ok: break
            brut.append(im)
        c.release()
        if not brut: sys.exit(f'Lecture impossible : {f} à {debut:.2f}s')
    W, H = taille; h, w = brut[0].shape[:2]
    e = max(W / w, H / h) * (1 + .3 * min(reprise, 2)); cw, ch = W / e, H / e
    g = cv2.cvtColor(brut[len(brut) // 2], cv2.COLOR_BGR2GRAY)
    d = np.abs(cv2.Laplacian(cv2.GaussianBlur(g, (0, 0), 2), cv2.CV_32F))
    cx = .65 * float((d.sum(0) * np.arange(w)).sum() / (d.sum() + 1e-6)) + .35 * w / 2
    x = float(np.clip(cx - cw / 2, 0, w - cw)); y = (h - ch) * .35
    M = np.float32([[e, 0, -x * e], [0, e, -y * e]])
    if reprise % 2: M = np.float32([[-e, 0, W - 1 + x * e], [0, e, -y * e]])
    return [cv2.warpAffine(b, M, (W, H), flags=cv2.INTER_CUBIC, borderMode=cv2.BORDER_REFLECT) for b in brut], fps


class Cadrage:
    """Mouvement de caméra dans une image fixe, pris directement dans la version HD (dossier hd/) si elle existe."""
    def __init__(self, plan, taille):
        f, *_, (self.a, self.b) = plan[:4]; self.taille = taille; hd = f.parent / 'hd' / f'{f.stem}.png'
        lire = lambda g: cv2.imdecode(np.fromfile(str(g), np.uint8), cv2.IMREAD_COLOR)
        im = lire(f); w = im.shape[1]
        if hd.exists(): im = lire(hd)
        k = im.shape[1] / w; W, H = taille
        # réduction préalable pour éviter le crénelage quand le cadre est plus grand que la sortie
        q = min(1., 1.5 * W / (min(self.a[2], self.b[2]) * k))
        if q < 1: im = cv2.resize(im, None, fx=q, fy=q, interpolation=cv2.INTER_AREA)
        self.im, self.k = im, k * q

    def __call__(self, u):
        W, H = self.taille; h, w = self.im.shape[:2]; v = u + .12 * np.sin(2 * np.pi * u)
        v = min(max(v, 0), 1); (x, y, s), (x2, y2, s2) = self.a, self.b
        c = s * (s2 / s)**v; m = (c - s) / (s2 - s) if abs(s2 - s) > 1e-6 else v           # zoom à vitesse perçue constante
        x, y, c = (x + (x2-x) * m) * self.k, (y + (y2-y) * m) * self.k, c * self.k
        c = min(c, w, h * W / H); hc = c * H / W
        x, y = np.clip(x, c/2, w - c/2), np.clip(y, hc/2, h - hc/2); e = W / c
        return cv2.warpAffine(self.im, np.float32([[e, 0, W/2 - x*e], [0, e, H/2 - y*e]]), (W, H),
                              flags=cv2.INTER_CUBIC, borderMode=cv2.BORDER_REFLECT_101)


def silhouette(im):
    """Masque du sujet : fond uni rempli depuis les bords ; sinon GrabCut ; sinon zone minoritaire."""
    H, W = im.shape[:2]; p = cv2.resize(im, (400, 400 * H // W), interpolation=cv2.INTER_AREA); h, w = p.shape[:2]
    q, z = cv2.bilateralFilter(p, 7, 18, 5), np.zeros((h + 2, w + 2), np.uint8)
    for x, y in [(x, 1) for x in range(1, w - 1, w // 12)] + [(x, y) for y in range(1, h // 2, h // 12) for x in (1, w - 2)]:
        # un sujet qui touche le bord n'a pas la couleur des coins : on ne part pas de lui
        loin = min(np.abs(q[y, x].astype(int) - q[1, k]).max() for k in (1, w - 2)) > 60
        if not z[y + 1, x + 1] and not loin: cv2.floodFill(q, z, (x, y), 0, (3,) * 3, (3,) * 3, 4 | (255 << 8) | cv2.FLOODFILL_MASK_ONLY)
    f = 255 - z[1:-1, 1:-1]                                  # non rempli = sujet ; on garde le plus gros bloc, trous bouchés
    c, _ = cv2.findContours(cv2.morphologyEx(f, cv2.MORPH_OPEN, np.ones((3, 3), np.uint8)), cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
    if c:
        f = cv2.drawContours(np.zeros((h, w), np.uint8), [max(c, key=cv2.contourArea)], -1, 255, -1)
        if .15 < f.mean() / 255 < .8: return cv2.GaussianBlur(cv2.resize(f, (W, H), interpolation=cv2.INTER_CUBIC), (0, 0), 1.5)
    m = np.full((h, w), cv2.GC_PR_FGD, np.uint8); b = w // 16
    m[:b] = m[:, :b//2] = m[:, -b//2:] = cv2.GC_PR_BGD; m[:b, :] = cv2.GC_BGD
    m[h//3:, w*2//5:w*3//5] = cv2.GC_FGD
    cv2.setRNGSeed(1); cv2.grabCut(p, m, None, np.zeros((1, 65)), np.zeros((1, 65)), 5, cv2.GC_INIT_WITH_MASK)
    m = np.where((m == 1) | (m == 3), 255, 0).astype(np.uint8)
    m = cv2.medianBlur(m, 7)
    if not .12 < m.mean() / 255 < .85:
        _, m = cv2.threshold(cv2.GaussianBlur(cv2.cvtColor(p, cv2.COLOR_BGR2GRAY), (0, 0), 1), 0, 255, cv2.THRESH_BINARY_INV | cv2.THRESH_OTSU)
        if m.mean() > 140: m = 255 - m
    return cv2.GaussianBlur(cv2.resize(m, (W, H), interpolation=cv2.INTER_CUBIC), (0, 0), 2)


# ---------- effets ----------
def bouger(im, z=1., dx=0., dy=0.):
    H, W = im.shape[:2]
    return cv2.warpAffine(im, np.float32([[z, 0, W/2*(1-z) + dx*W], [0, z, H/2*(1-z) + dy*H]]), (W, H),
                          flags=cv2.INTER_LINEAR, borderMode=cv2.BORDER_REFLECT_101)


def flou(im, pos, u, du, n=13):
    """Flou de mouvement réel : moyenne de la trajectoire pos(u) pendant l'obturation."""
    s = np.zeros(im.shape, np.float32)
    for k in range(n): cv2.accumulate(bouger(im, *pos(u + du * (k / (n - 1) - .5))), s)
    return (s / n).astype(np.uint8)


def coller(fond, im, cx, cy, ew, opac=1., voile=0):
    """Incruste im réduite (échelle ew) centrée en (cx, cy), avec flou facultatif des bords."""
    H, W = fond.shape[:2]; M = np.float32([[ew, 0, cx*W - ew*W/2], [0, ew, cy*H - ew*H/2]])
    p = cv2.warpAffine(im, M, (W, H), flags=cv2.INTER_AREA if ew < .5 else cv2.INTER_LINEAR)
    m = cv2.warpAffine(np.full((H, W), 255, np.uint8), M, (W, H))
    if voile: p, m = cv2.blur(p, (voile, voile)), cv2.blur(m, (voile, voile))
    a = (m.astype(np.float32) / 255)[..., None]
    p = p.astype(np.float32) if voile else p * a             # déjà prémultiplié après flou
    return np.clip(fond * (1 - a * opac) + p * opac, 0, 255).astype(np.uint8)


def transition(nom, A, B, u, du, sens):
    """A = plan sortant, B = plan entrant, u = progression 0..1."""
    H, W = A.shape[:2]
    if nom in ('zoom', 'dezoom', 'filé'):
        # accélération sur A puis décélération sur B : la coupe est cachée au pic de vitesse
        if nom == 'filé':
            pa, pb = (lambda v: (1.12, -sens * .9 * max(v, 0)**3, 0)), (lambda v: (1.12, sens * .9 * max(1-v, 0)**3, 0))
        elif nom == 'zoom':
            pa, pb = (lambda v: (1 + 3.2 * max(v, 0)**2.6,)), (lambda v: (1 + 1.6 * max(1-v, 0)**2.6,))
        else:
            pa, pb = (lambda v: (1 / (1 + 1.5 * max(v, 0)**2.4),)), (lambda v: (1 + 3.4 * max(1-v, 0)**2.6,))
        a = flou(A, pa, u, du) if u < .58 else None
        b = flou(B, pb, u, du) if u > .42 else None
        if a is None: return b
        return a if b is None else cv2.addWeighted(a, (.58-u) / .16, b, 1 - (.58-u) / .16, 0)
    if nom.startswith('fenetre'):
        bas = nom.endswith('bas'); cx, cy = (.36, .5) if bas else (.52, .5)
        if u < .66:
            v = u / .66; k = 1 - (1-v)**3
            return coller(A, B, cx, cy + (.5 * (1-k) if bas else 0), .34 + .06 * k, min(1, v * 1.8), 0)
        v = ((u - .66) / .34)**2
        return coller(A, B, cx + (.5-cx) * v, cy, .40 + .60 * v, 1, 1 + int(W * .035 * v) | 1)
    if nom == 'monte':
        # B monte à mi-hauteur, marque un temps, puis avale l'écran
        f = lambda v: .55 * (1 - (1 - min(v / .3, 1))**3) + .45 * max(0, (v - .62) / .38)**2.2
        y, vit = f(u), abs(f(u) - f(max(0, u - du))); d = int(H * (1-y)); r = bouger(A, 1, 0, -.12 * y).copy()
        k = max(1, int(H * vit)); b = cv2.blur(B, (1, k)); r[d:] = b[:H-d]; return r
    if nom == 'panneaux':
        # B arrive par les deux côtés derrière une bande centrale de A qui se referme
        f = lambda v: .36 * (1 - (1 - min(v / .3, 1))**3) + .14 * max(0, (v - .55) / .45)**2
        o, vit = f(u), abs(f(u) - f(max(0, u - du))); x = int(W * o)
        r = cv2.blur(bouger(B, 1.25 - .25 * u), (max(1, int(W * vit * 2)), 1))
        r[:, x:W-x] = bouger(A, 1.02)[:, x:W-x]; return r
    if nom == 'glisse':
        f = lambda v: .48 * (1 - (1 - min(v / .35, 1))**3) + .52 * max(0, (v - .55) / .45)**2.2
        y, vit = f(u), abs(f(u) - f(max(0, u - du))); d = int(W * (1-y)); r = A.copy()
        b = cv2.blur(B, (max(1, int(W * vit)), 1)); op = min(1, .35 + u)
        r[:, d:] = cv2.addWeighted(A[:, d:], 1-op, b[:, :W-d] if y < .5 else b[:, d:], op, 0) if d < W else r[:, d:]
        return r
    if nom == 'strobe':
        # silhouette claire du plan entrant qui clignote
        m = silhouette(B)
        a = (m.astype(np.float32) / 255 * (.35, 1., .45, .8)[int(u * 3.99)])[..., None]
        return (A * (1-a) + 250 * a).astype(np.uint8)
    if nom == 'fondu':
        return cv2.addWeighted(bouger(A, 1 + .5 * u * u), 1-u, bouger(B, 1.15 - .15 * u), u, 0)
    return B


class Etalonnage:
    def __init__(self, nom, taille):
        a = AMBIANCES.get(nom, AMBIANCES['neutre']); W, H = taille; x = np.arange(256) / 255.
        s = (x - .035 * np.sin(2 * np.pi * x)) * (1 - .06 * x**3)                                  # courbe en S
        self.lut = np.stack([np.clip(s * ((1-x) * o + x * l) * 255, 0, 255) for o, l in zip(a['ombres'], a['lumieres'])], 1).astype(np.uint8)[None]
        self.sat = a['sat']; yy, xx = np.mgrid[0:H, 0:W]
        r = np.hypot((xx - W/2) / W, (yy - H/2) / H)
        self.vig = cv2.merge([np.clip(1.04 - 1.15 * np.clip(r - .32, 0, 1)**1.3, 0, 1).astype(np.float32)] * 3)

    def __call__(self, im):
        im = cv2.LUT(im, self.lut)
        g = cv2.cvtColor(cv2.cvtColor(im, cv2.COLOR_BGR2GRAY), cv2.COLOR_GRAY2BGR)
        im = cv2.addWeighted(im, self.sat, g, 1 - self.sat, 0)
        h, w = im.shape[:2]; p = cv2.resize(im, (w // 4, h // 4), interpolation=cv2.INTER_AREA)
        halo = cv2.resize(cv2.GaussianBlur(cv2.subtract(p, (150,) * 4), (0, 0), 9), (w, h))
        im = cv2.addWeighted(im, 1, halo, .10, 0)
        im = cv2.addWeighted(im, 1.35, cv2.GaussianBlur(im, (0, 0), 1.4), -.35, 0)         # netteté
        return cv2.multiply(im, self.vig, dtype=cv2.CV_8U)


# ---------- rendu ----------
def rendre(dossier, sortie, ambiance, audio, taille):
    print(f'Édit « {dossier.name} »'); plans = choisir(dossier); W, H = taille
    debuts = [m[0] - m[2] for m in MONTAGE]; fins = [m[0] for m in MONTAGE[1:]] + [FIN]
    cache, etal = {}, Etalonnage(ambiance, taille)

    def image(i, t):
        cadre = isinstance(plans[i][3], tuple)
        if i not in cache: cache[i] = Cadrage(plans[i], taille) if cadre else charger(plans[i], fins[i] - debuts[i] + .1, taille)
        u = (t - debuts[i]) / (fins[i] - debuts[i])
        if cadre: return cache[i](u)
        ims, fps = cache[i]
        v = u + .10 * np.sin(2 * np.pi * u)                                               # rampe vite-lent-vite
        k = min(max(v, 0) * (fins[i] - debuts[i]) * fps, len(ims) - 1)
        return bouger(ims[int(k)], 1.03 + .05 * u)                                        # poussée lente continue

    sortie.parent.mkdir(parents=True, exist_ok=True)
    cmd = ['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'bgr24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-']
    if audio: cmd += ['-i', str(audio), '-map', '0:v', '-map', '1:a:0', '-c:a', 'aac', '-b:a', '256k', '-af', f'apad,afade=t=out:st={FIN}:d=0.25']
    cmd += ['-t', str(DUREE), '-c:v', 'libx264', '-crf', '17', '-preset', 'medium', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(sortie)]
    p = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    for n in range(int(DUREE * FPS)):
        t = n / FPS
        if t >= FIN:
            im = np.full((H, W, 3), int(80 * max(0, 1 - (t - FIN) / .12)), np.uint8)        # éclair gris puis noir
        else:
            i = max(k for k, m in enumerate(MONTAGE) if m[0] <= t + 1e-6)
            for k in [k for k in cache if k < i]: del cache[k]
            im = image(i, t)
            if i + 1 < len(MONTAGE) and MONTAGE[i+1][2] and t >= debuts[i+1]:
                d = MONTAGE[i+1][2]
                im = transition(MONTAGE[i+1][1], im, image(i+1, t), (t - debuts[i+1]) / d, 1 / FPS / d, 1 if i % 2 else -1)
            im = etal(im)
        p.stdin.write(im.tobytes())
    p.stdin.close()
    if p.wait(): sys.exit('Échec de ffmpeg')
    print(f'  -> {sortie}')


if __name__ == '__main__':
    a = argparse.ArgumentParser(description="Applique le montage de référence à tes clips.")
    a.add_argument('edit', help="gojo, sukuna, jinwoo, « tous », ou un chemin de dossier")
    a.add_argument('--audio', type=Path, help='musique (ou vidéo dont on garde le son)')
    a.add_argument('--ambiance', choices=AMBIANCES, help="par défaut : celle du nom de l'édit")
    a.add_argument('--format', choices=['1:1', '9:16'], default='1:1')
    a.add_argument('--brouillon', action='store_true', help='aperçu rapide en demi-résolution')
    a.add_argument('--sortie', type=Path, default=ICI / 'rendus')
    o = a.parse_args()
    audio = o.audio or next((f for f in sorted((ICI / 'medias').glob('audio.*')) if f.suffix.lower() in SONS | VIDEOS), None)
    if audio and not audio.exists(): sys.exit(f'Audio introuvable : {audio}')
    for nom in ['gojo', 'sukuna', 'jinwoo'] if o.edit == 'tous' else [o.edit]:
        d = ICI / 'medias' / nom if (ICI / 'medias' / nom).is_dir() else Path(nom)
        if not d.is_dir(): sys.exit(f'Dossier introuvable : {nom}')
        rendre(d, o.sortie / f'{d.name}.mp4', o.ambiance or d.name, audio, tuple(v // (2 if o.brouillon else 1) for v in ((1080, 1080) if o.format == '1:1' else (1080, 1920))))
