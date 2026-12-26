#!/usr/bin/env python3
"""Moteur d'édit animé : monte tes images ou tes clips sur le rythme de la vidéo de référence.

  python3 edit.py gojo --format 9:16 --audio musique.mp4    -> rendus/gojo-9x16.mp4
  python3 edit.py tous --format 9:16 --brouillon            -> aperçus rapides
"""
import argparse, subprocess, sys
from functools import lru_cache
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

ICI = Path(__file__).resolve().parent
VIDEOS, IMAGES = {'.mp4', '.mov', '.mkv', '.webm', '.avi', '.m4v'}, {'.jpg', '.jpeg', '.png', '.webp'}
SONS = {'.mp3', '.wav', '.m4a', '.aac', '.ogg', '.flac'}
MIROIR = cv2.BORDER_REFLECT_101

# ---------- rythme : mesuré sur la musique de référence (131,2 BPM) ----------
T0, TEMPS, DUREE = 1.208, .4574, 12.48
FIN = T0 + 24 * TEMPS
# (temps musical de la coupe, transition d'entrée, avance, traîne) ; la coupe tombe pile sur le temps
MONTAGE = [
    (None, 'coupe', 0, 0), (-2, 'zoom', .13, .20), (0, 'fenetre', .30, .07), (1, 'zoom', .13, .18), (2, 'zoom', .13, .18),
    (3, 'dezoom', .13, .18), (4, 'monte', .28, .07), (5, 'zoom', .12, .17), (6, 'irruption', .20, 0), (7, 'dezoom', .12, .17),
    (8, 'bandes', .32, .06), (9, 'zoom', .12, .17), (10, 'glisse', .28, .07), (11, 'zoom', .12, .17), (12, 'file', .12, .17),
    (13, 'file', .12, .17), (14, 'silhouette', .21, 0), (15, 'zoom', .12, .17), (16, 'fenetre', .27, .07), (17, 'chute', .12, .17),
    (18, 'fenetre', .28, .07), (18.5, 'coupe', 0, 0), (19, 'coupe', 0, 0), (19.5, 'coupe', 0, 0), (20, 'fondu', .08, .12),
    (21, 'zoom', .12, .17), (22, 'coupe', 0, 0), (22.5, 'coupe', 0, 0), (23, 'coupe', 0, 0), (23.5, 'coupe', 0, 0)]
# force des attaques, demi-temps par demi-temps à partir du temps -2 ; les plus fortes déclenchent une image d'impact
FORCE = [.35, .7, .37, .68, .8, .29, .56, .5, .85, .35, .78, .52, 1.18, .53, .74, .49, .72, .44, 1.01, .49, 1.35, .54, .81, .61, 1.05, .6,
         1., .48, .74, .59, .74, .65, .72, .68, 1.13, .39, 1.32, .6, 1.02, 1.1, 1.69, 1.21, 1., 1.15, .83, .98, .61, .9, .65, .73, 1.02, .94, 1.2]
COUPS = [(T0 + (k / 2 - 2) * TEMPS, min(f, 1.5) / 1.5) for k, f in enumerate(FORCE)]
IMPACTS = [T0 + k * TEMPS for k in (4, 8, 16, 18)]


def bgr(h): return tuple(int(h[k:k+2], 16) for k in (4, 2, 0))


THEMES = {n: dict({k: bgr(v) for k, v in zip(('noir', 'sombre', 'vif', 'clair', 'accent'), c.split())}, genre=g) for n, c, g in (
    ('gojo', '060A20 1A2A96 38A0FF DDF3FF 8E5BFF', 'poussiere'), ('sukuna', '0D0204 7A0A12 FF2A1A FFE0C4 FF8A1E', 'braises'),
    ('jinwoo', '070314 321A92 7C4DFF E9E2FF 35B4FF', 'etincelles'), ('neutre', '08080A 33343C B8BCC8 FFFFFF 9AA0B0', 'poussiere'))}


def impulsion(t, tau=.11):
    """Énergie de la dernière attaque musicale, de 0 à 1, qui retombe en un dixième de seconde."""
    return max((f * np.exp(-(t - c) / tau) for c, f in COUPS if c - .009 <= t), default=0.)


def borne(x, a=0., b=1.): return min(max(x, a), b)


def degrade(*cols):
    x, g = np.linspace(0, 1, len(cols)), np.linspace(0, 1, 256)
    return np.stack([np.interp(g, x, [c[k] for c in cols]) for k in range(3)], 1).round().astype(np.uint8)[:, None]


# ---------- géométrie et flou de mouvement ----------
def mat(taille, z=1., dx=0., dy=0., r=0., piv=(.5, .5)):
    """Zoom z et rotation r (degrés) autour du pivot, puis décalage en fraction du cadre."""
    W, H = taille; a = np.deg2rad(r); c, s = z * np.cos(a), z * np.sin(a); px, py = piv[0] * W, piv[1] * H
    return np.float64([[c, -s, px - c*px + s*py + dx*W], [s, c, py - s*px - c*py + dy*H]])


def chaine(a, b):
    """Matrice qui applique b puis a."""
    return np.c_[a[:, :2] @ b[:, :2], a[:, :2] @ b[:, 2] + a[:, 2]]


def poser(im, M, taille=None, interp=cv2.INTER_LINEAR, bord=MIROIR):
    return cv2.warpAffine(im, M, taille or im.shape[1::-1], flags=interp, borderMode=bord)


def flou(im, pos, t, dt, piv, bord=MIROIR):
    """Place im selon pos(t) avec un vrai flou d'obturation : 3 passes de 3 poses valent 27 échantillons."""
    H, W = im.shape[:2]; a, m, b = pos(t - dt / 2), pos(t), pos(t + dt / 2)
    q, r, dx, dy = b[0] / a[0], b[3] - a[3], b[1] - a[1], b[2] - a[2]
    D = max(W, H); d = abs(q - 1) * D * .5 + abs(np.deg2rad(r)) * D * .5 + np.hypot(dx * W, dy * H)     # course en pixels
    M = mat((W, H), *m, piv); demi = d > .022 * D; t2 = (W // 2, H // 2) if demi else (W, H)
    if d < 3: return poser(im, M, bord=bord), M
    if demi: im = poser(cv2.resize(im, t2, interpolation=cv2.INTER_AREA), mat(t2, *m, piv), bord=bord)
    else: im = poser(im, M, bord=bord)
    pas = 1 / 3.
    while pas * d > (3 if demi else 1.2) and pas > .01:
        x, y = (poser(im, mat(t2, q ** (s * pas), dx * s * pas, dy * s * pas, r * s * pas, piv), bord=bord) for s in (-1, 1))
        im = cv2.addWeighted(cv2.addWeighted(x, .5, y, .5, 0), 2 / 3., im, 1 / 3., 0); pas /= 3
    return (cv2.resize(im, (W, H), interpolation=cv2.INTER_LINEAR) if demi else im), M


def fondre(dessus, dessous, a):
    """dessus par-dessus dessous selon le masque a (8 bits)."""
    f = a.astype(np.float32) * (1 / 255.); return cv2.blendLinear(dessus, dessous, f, 1 - f)


# ---------- lecture des plans ----------
def lire_reglages(dossier):
    r = dict(titre='', yeux={}, plat=set(), ajoute={}, retire={}, ton={}); f = dossier / 'reglages.txt'
    for l in f.read_text(encoding='utf-8').splitlines() if f.exists() else []:
        c = [v.strip() for v in l.split('#')[0].split('|')]
        if len(c) < 2: continue
        if c[0] == 'titre': r['titre'] = c[1]
        elif c[0] == 'plat': r['plat'] |= {v.strip() for v in c[1].split(',')}
        elif c[0] == 'yeux': r['yeux'][c[1]] = [tuple(map(float, v.split())) for v in c[2:]]
        elif c[0] == 'ton': r['ton'][c[1]] = tuple(map(float, c[2].split()))          # lumière, saturation, teinte du thème
        elif c[0] in ('ajoute', 'retire'): r[c[0]].setdefault(c[1], []).append(np.float32(c[2].split()).reshape(-1, 2))
        else: sys.exit(f'reglages.txt : ligne inconnue « {l} »')
    return r


def lire_plan(f):
    """Une ligne par plan : vidéo « fichier début_s » ; image « fichier | x y largeur | x y largeur | étendre »."""
    plans = []
    for l in f.read_text(encoding='utf-8').splitlines():
        l = l.split('#')[0].strip()
        if not l: continue
        nom, *c = [v.strip() for v in l.split('|')]
        if not c:
            nom, _, d = l.rpartition(' ')
            try: c = float(d)
            except ValueError: nom, c = l, 0.
        elif c[-1] in ('étendre', 'etendre'): c = [tuple(map(float, v.split())) for v in c[:-1]] + [True]
        else: c = [tuple(map(float, v.split())) for v in c] + [False]
        if not (f.parent / nom).exists(): sys.exit(f'{f.name} : fichier introuvable « {nom} »')
        if isinstance(c, list) and any(len(v) != 3 for v in c[:-1]): sys.exit(f'{f.name} : cadre invalide « {l} »')
        plans.append((f.parent / nom, c))
    return plans


def decouper(f):
    """Repère les plans d'une vidéo : [(fichier, début en s, intérêt)]."""
    c = cv2.VideoCapture(str(f)); fps = c.get(cv2.CAP_PROP_FPS) or 24; saut = max(1, round(fps / 12)); pas = saut / fps
    prec, d, n, i = None, [], [], 0
    while c.grab():
        if i % saut == 0:
            ok, im = c.retrieve()
            if not ok: break
            g = cv2.cvtColor(cv2.resize(im, (96, 54), interpolation=cv2.INTER_AREA), cv2.COLOR_BGR2GRAY)
            d.append(0. if prec is None else float(cv2.absdiff(g, prec).mean())); prec = g
            n.append(float(cv2.Laplacian(g, cv2.CV_32F).std()) * (12 < g.mean() < 243))        # noir, blanc ou flou : note basse
        i += 1
    c.release(); d, n, plans = np.array(d), np.array(n), []
    b = [0] + [k for k in range(1, len(d)) if d[k] > 22 and d[k] > 2.5 * (np.median(d[max(0, k-8):k+9]) + 1)] + [len(d)]
    for x, y in zip(b, b[1:]):
        for s in range(x, y, max(1, round(2 / pas))):
            e = min(y, s + round(2 / pas))
            if (e - s) * pas >= .35: plans.append((f, s * pas + .04, n[s:e].mean() + 1.5 * min(12, d[s+1:e].mean() if e > s+1 else 0)))
    return plans


def choisir(dossier, vertical):
    """Les 30 plans du montage : plan-9x16.txt ou plan.txt s'ils existent, sinon sélection automatique."""
    n = len(MONTAGE); f = dossier / 'plan-9x16.txt'
    if not (vertical and f.exists()): f = dossier / 'plan.txt'
    if f.exists(): plans = lire_plan(f)
    else:
        v = []
        for g in sorted(dossier.iterdir()):
            if g.suffix.lower() in VIDEOS: v += decouper(g)
            elif g.suffix.lower() in IMAGES: v.append((g, None, 30))
        if len(v) > n: t = np.linspace(0, len(v), n + 1).astype(int); v = [max(v[a:b], key=lambda p: p[2]) for a, b in zip(t, t[1:])]
        plans = [p[:2] for p in v]
    if not plans: sys.exit(f'Aucun clip ni image utilisable dans {dossier}')
    print(f'  {len(plans)} plan(s) pour {n} emplacements', flush=True)
    return [plans[i % len(plans)] for i in range(n)]


@lru_cache(maxsize=5)
def lire(f):
    im = cv2.imdecode(np.fromfile(str(f), np.uint8), cv2.IMREAD_COLOR if '_alpha' not in Path(f).stem else cv2.IMREAD_GRAYSCALE)
    if im is None: sys.exit(f'Image illisible : {f}')
    return im


# ---------- un plan : sujet détouré, décor en profondeur, caméra animée ----------
class Couche:
    """Image repérée dans l'image d'origine : coin (ox, oy) et k pixels par pixel d'origine."""
    def __init__(self, im, ox=0., oy=0., k=1.): self.im, self.ox, self.oy, self.k = im, ox, oy, k

    def recadrer(self, x0, y0, x1, y1, kmax):
        h, w = self.im.shape[:2]; k = self.k
        a, b = int(borne((x0 - self.ox) * k, 0, w - 8)), int(borne((y0 - self.oy) * k, 0, h - 8))
        c, d = int(borne((x1 - self.ox) * k, a + 8, w)), int(borne((y1 - self.oy) * k, b + 8, h))
        im = self.im[b:d, a:c]; q = min(1., kmax / k)
        if q < 1: im = cv2.resize(im, None, fx=q, fy=q, interpolation=cv2.INTER_AREA)
        return Couche(im.copy(), self.ox + a / k, self.oy + b / k, k * im.shape[1] / (c - a))

    def poser(self, M, taille, interp=cv2.INTER_LINEAR):
        return poser(self.im, np.c_[M[:, :2] / self.k, M[:, :2] @ (self.ox, self.oy) + M[:, 2]], taille, interp)


def decor(im, alpha, th, tete):
    """Décor seul : trou du sujet rebouché, léger flou de profondeur, teinte du thème et lumière derrière la tête."""
    h, w = alpha.shape; e = 720 / max(h, w); t = (round(w * e), round(h * e))
    p = cv2.resize(im, t, interpolation=cv2.INTER_AREA).astype(np.float32)
    v = 1 - cv2.dilate((cv2.resize(alpha, t, interpolation=cv2.INTER_AREA) > 8).astype(np.float32), np.ones((15, 15)))
    R = np.full_like(p, p[v > 0].mean(0) if v.any() else 40.)
    for s in (200, 100, 50, 25, 12, 6):                                        # du plus grossier au plus fin
        d = cv2.GaussianBlur(v, (0, 0), s); n = cv2.GaussianBlur(p * v[..., None], (0, 0), s) / (d[..., None] + 1e-4)
        c = np.clip(d * 9, 0, 1)[..., None]; R = R * (1 - c) + n * c
    p = cv2.GaussianBlur(np.where(v[..., None] > 0, p, R), (0, 0), 2.4)
    L = cv2.cvtColor(p.clip(0, 255).astype(np.uint8), cv2.COLOR_BGR2GRAY).astype(np.float32) / 255; m = L[v > 0].mean() if v.any() else L.mean()
    e2 = min(1.35, .30 / max(m, .02)); yy, xx = np.mgrid[0:t[1], 0:t[0]]
    halo = .50 + .95 * np.exp(-(((xx - tete[0] * e) / (.42 * t[0]))**2 + ((yy - tete[1] * e) / (.30 * t[1]))**2))
    L = np.clip(L * e2 * halo, 0, 1); teinte = cv2.applyColorMap((L * 255).astype(np.uint8), degrade(th['noir'], th['sombre'], th['vif'], th['clair']))
    return np.clip(teinte * .80 + p * (e2 * halo)[..., None] * .20, 0, 255).astype(np.uint8), e


class PlanImage:
    def __init__(self, f, cadres, regl, th, taille, s, e, sens):
        self.taille, self.s, self.e, self.sens, self.th, etendre = taille, s, e, sens, th, cadres[-1]; W, H = taille; rap = H / W
        brut = lire(f); h, w = brut.shape[:2]
        def caler(x, y, c):
            c = min(c, w) if etendre else min(c, w, h / rap); hc = c * rap
            return borne(x, c / 2, w - c / 2), (y if etendre else borne(y, hc / 2, h - hc / 2)), c
        self.a, self.b = caler(*cadres[0]), caler(*cadres[-2])
        zone = [f(g(c) for c in (self.a, self.b)) for f, g in ((min, lambda c: c[0] - c[2]/2), (min, lambda c: c[1] - c[2]*rap/2),
                                                              (max, lambda c: c[0] + c[2]/2), (max, lambda c: c[1] + c[2]*rap/2))]
        marge = .16 * max(self.a[2], self.b[2]); large = (zone[0] - marge, zone[1] - marge, zone[2] + marge, zone[3] + marge)
        hd = f.parent / 'hd'; kmax = 1.4 * W / min(self.a[2], self.b[2]); sujet = Couche(brut)
        if (hd / f'{f.stem}.png').exists(): im = lire(hd / f'{f.stem}.png'); sujet = Couche(im, 0, 0, im.shape[1] / w)
        for g in hd.glob(f'{f.stem}@*.png'):                                   # agrandissement supplémentaire des gros plans
            x0, y0, x1, y1 = map(int, g.stem.split('@')[1].split('_'))
            if x0 <= max(0, zone[0]) + 1 and y0 <= max(0, zone[1]) + 1 and x1 >= min(w, zone[2]) - 1 and y1 >= min(h, zone[3]) - 1:
                im = lire(g); k = im.shape[1] / (x1 - x0)
                if k > sujet.k: sujet = Couche(im, x0, y0, k)
        self.yeux = regl['yeux'].get(f.name, []); tete = np.mean(self.yeux, 0) if self.yeux else (self.a[0], self.a[1] - .1 * h)
        self.alpha = None; fa = hd / f'{f.stem}_alpha.png'; im = sujet.im
        if fa.exists() and f.name not in regl['plat']:
            al = lire(fa).copy(); k = al.shape[1] / w
            for cle, v in (('ajoute', 255), ('retire', 0)):
                for q in regl[cle].get(f.name, []): cv2.fillPoly(al, [np.int32(q * k)], v, cv2.LINE_AA)
            d, kd = decor(brut, al, th, tete); haut, bas = (int(max(0, v) * 1.1 + 4) if etendre else 0 for v in (-zone[1], zone[3] - h))
            if haut or bas:                                                    # cadre plus grand que l'image : décor prolongé
                r = 1 - np.linspace(0, 1, int(bas * sujet.k) + 1)[1:]**.8 if bas else np.zeros(0)
                im = cv2.copyMakeBorder(sujet.im, int(haut * sujet.k), len(r), 0, 0, cv2.BORDER_REPLICATE)
                if len(r): im[-len(r):] = (im[-len(r):] * r[:, None, None] + np.float32(th['noir']) * (1 - r[:, None, None])).astype(np.uint8)
                sujet = Couche(im, 0, -int(haut * sujet.k) / sujet.k, sujet.k)
                al = cv2.copyMakeBorder(cv2.copyMakeBorder(al, 0, int(bas * k) + 1, 0, 0, cv2.BORDER_REPLICATE), int(haut * k), 0, 0, 0, cv2.BORDER_CONSTANT)
                d = cv2.copyMakeBorder(d, int(haut * kd), int(bas * kd) + 1, 0, 0, cv2.BORDER_REFLECT_101)
            self.alpha = Couche(al, 0, -int(haut * k) / k, k).recadrer(*large, kmax); self.fond = Couche(d, 0, -int(haut * kd) / kd, kd)
        self.sujet = sujet.recadrer(*large, kmax)
        if f.name in regl['ton']:
            l, s, t = regl['ton'][f.name]; g = np.float64([.114, .587, .299]); v = np.float64(th['vif']); v = v / (v @ g) * t + (1 - t)
            self.sujet.im = cv2.transform(self.sujet.im, np.diag(v * l) @ (np.eye(3) * s + (1 - s) * g))
        self.interp = cv2.INTER_CUBIC if self.sujet.k * self.b[2] < 1.15 * W else cv2.INTER_LINEAR

    def camera(self, t):
        """Matrice image d'origine -> cadre, pour le sujet puis pour le décor (parallaxe)."""
        (x0, y0, c0), (x1, y1, c1) = self.a, self.b; W, H = self.taille; u = (t - self.s) / (self.e - self.s); b = borne(u)
        v = b + .11 * np.sin(2 * np.pi * b) + (u - b) * .5; c = c0 * (c1 / c0)**v
        m = borne((c - c0) / (c1 - c0) if abs(c1 - c0) > 1e-6 else v, -.2, 1.2); x, y = x0 + (x1 - x0) * m, y0 + (y1 - y0) * m
        p, q = impulsion(t), impulsion(t, .16)**1.6; o = 2 * np.pi * t; f = self.s * 7
        choc = .07 * np.exp(-(t - self.s) / .09) if t >= self.s else 0.        # la coupe arrive un peu serrée puis se détend
        c2 = c / (1 + .030 * p + choc); r = .55 * np.sin(o * .31 + f) + .9 * q * np.sin(o * 9 + f)
        dx, dy = c * (.004 * np.sin(o * .43 + f) + .016 * q * np.sin(o * 12.5 + f)), c * (.005 * np.sin(o * .37 + 2 * f) + .013 * q * np.cos(o * 11 + f))
        def m_(cx, cy, larg, rot): a = np.deg2rad(rot); A = W / larg * np.float64([[np.cos(a), -np.sin(a)], [np.sin(a), np.cos(a)]]); return np.c_[A, np.float64([W/2, H/2]) - A @ (cx, cy)]
        g = self.sens * .055 * c * (2 * b - 1)
        return m_(x + dx, y + dy, c2, r), m_(x + dx * .4 + g, y + dy * .4, c0 * 1.02 * (c / c0)**.35 / (1 + .012 * p), r * .5)

    def rendre(self, t, atelier, titre=None):
        W, H = self.taille; M, Mf = self.camera(t); im = self.sujet.poser(M, self.taille, self.interp)
        if self.alpha is None: return im, None, M
        a = self.alpha.poser(M, self.taille); t2 = (W // 2, H // 2); t4 = (W // 4, H // 4)
        d = self.fond.poser(Mf * .5, t2); a4 = cv2.resize(a, t4, interpolation=cv2.INTER_AREA); p = impulsion(t, .16)
        aura = cv2.addWeighted(cv2.GaussianBlur(a4, (0, 0), W * .016), .44 + .16 * p, cv2.GaussianBlur(a4, (0, 0), W * .0035), .20 + .16 * p, 0)
        d = cv2.add(d, cv2.resize(cv2.add(cv2.applyColorMap(aura, atelier.carte_aura), atelier.brume(t)), t2))
        d = cv2.resize(d, self.taille, interpolation=cv2.INTER_LINEAR)
        if titre: d = titre(d, t)
        return fondre(im, d, a), a, M


class PlanClip:
    """Extrait vidéo, recadré au centre ; aucune couche détourée."""
    yeux, alpha = (), None

    def __init__(self, f, debut, taille, s, e):
        c = cv2.VideoCapture(str(f)); self.fps = c.get(cv2.CAP_PROP_FPS) or 24; c.set(cv2.CAP_PROP_POS_MSEC, debut * 1000); self.v = []
        W, H = taille; self.taille, self.s, self.e = taille, s, e
        for _ in range(max(2, int((e - s + .7) * self.fps))):
            ok, im = c.read()
            if not ok: break
            h, w = im.shape[:2]; k = max(W / w, H / h); self.v.append(poser(im, np.float64([[k, 0, (W - w*k) / 2], [0, k, (H - h*k) / 2]]), taille, cv2.INTER_CUBIC))
        if not self.v: sys.exit(f'Lecture impossible : {f} à {debut:.2f} s')

    def rendre(self, t, atelier, titre=None):
        u = (t - self.s) / (self.e - self.s); b = borne(u); k = int(borne((t - self.s + .3 + .06 * np.sin(2 * np.pi * b)) * self.fps, 0, len(self.v) - 1))
        q = impulsion(t, .16)**1.6; o = 2 * np.pi * t
        return poser(self.v[k], mat(self.taille, 1.04 + .05 * u + .03 * q, .012 * q * np.sin(o * 12.5), .010 * q * np.cos(o * 11), .8 * q * np.sin(o * 9))), None, None


# ---------- lumière, étalonnage, texte ----------
def texte(mot, police, larg, inter=0.):
    """Masque 8 bits d'un mot calé sur une largeur, et position de chaque lettre."""
    f = ImageFont.truetype(str(ICI / 'polices' / police), 400)
    x, pos = 0., []
    for c in mot: pos.append(x); x += f.getlength(c) + inter * 400
    k = larg / (x - inter * 400); f = ImageFont.truetype(str(ICI / 'polices' / police), max(8, round(400 * k))); m = round(f.size * .12)
    h, d = f.getbbox(mot)[3] - f.getbbox(mot)[1] + 2 * m, f.getbbox(mot)[1]; lettres = []
    for c, p in zip(mot, pos):
        im = Image.new('L', (round(f.getlength(c)) + 2 * m, h)); ImageDraw.Draw(im).text((m, m - d), c, 255, font=f); lettres.append((round(p * k), np.array(im)))
    return lettres, (round(larg) + 2 * m, h)


class Atelier:
    """Tout ce qui habille l'image : brume, particules, éclats, titre, étalonnage, filigrane."""
    def __init__(self, theme, taille, titre, filigrane):
        th = self.th = THEMES.get(theme, THEMES['neutre']); W, H = self.taille = taille; self.piv = (.5, .44 if H > W else .5); r = np.random.default_rng(11)
        zero = (0, 0, 0); self.carte = degrade(zero, tuple(v * .45 for v in th['vif']), th['vif'], th['clair'], (255, 255, 255)); self.carte_aura = degrade(zero, th['vif'], th['clair'])
        self.carte_brume = degrade(zero, tuple(v * .8 for v in th['sombre']), th['accent'])
        n = 512; f = np.zeros((n, n), np.float32)                              # brume : bruit fractal qui se raccorde
        for o in (3, 6, 12, 24, 48):
            g = r.random((o, o)).astype(np.float32); g = np.pad(g, 2, mode='wrap'); k = n // o + 1
            f += cv2.resize(g, None, fx=k, fy=k, interpolation=cv2.INTER_CUBIC)[2*k:2*k+n, 2*k:2*k+n] / o**.9
        self.bruit = (f - f.min()) / (f.max() - f.min()); yy, xx = np.mgrid[0:H//4, 0:W//4]; self.iy, self.ix = np.arange(H // 4), np.arange(W // 4)
        self.pied = (.35 + .65 * (yy / (H // 4))**1.5).astype(np.float32)
        # étalonnage : ombres teintées, contraste doux, hautes lumières préservées
        x = np.arange(256) / 255.; s = x - .042 * np.sin(2 * np.pi * x); a, l = (np.float64(th[c]) / 255 for c in ('noir', 'clair'))
        self.lut = np.stack([np.clip((a[c] * .75 * (1 - s)**2.4 + s * (1 - (1 - l[c]) * .30 * s)) * 253, 0, 255) for c in range(3)], 1).round().astype(np.uint8)[None]
        g, k = np.float64([.114, .587, .299]), 1.14; self.sat = np.eye(3) * k + (1 - k) * g
        yy, xx = np.mgrid[0:H, 0:W].astype(np.float32); d = np.hypot((xx / W - .5) * 1.05, (yy / H - self.piv[1]) * .92)
        self.vig = cv2.merge([(255 * np.clip(1.03 - 1.25 * np.clip(d - .30, 0, 1)**1.35, .25, 1)).astype(np.uint8)] * 3)
        self.grain = [cv2.merge([np.clip(r.normal(128, 34, (H, W)), 0, 255).astype(np.uint8)] * 3) for _ in range(3)]
        # particules : poussière lumineuse, braises ou étincelles selon le thème
        b, e = th['genre'] == 'braises', th['genre'] == 'etincelles'; n = 95 if b else 80
        self.z = .2 + .8 * r.random(n)**2.2; self.x0, self.y0 = r.random(n), r.random(n) * 1.2; self.vy = (.42 if b else .30 if e else .07) * (.35 + self.z)
        self.amp, self.w, self.ph = (.030 if b else .022) * r.uniform(.4, 1.3, n), r.uniform(1.2, 4., n), r.random(n) * 6.28; self.tr = .035 if b else .055 if e else .012
        self.bk = r.random((9, 4)); self.rayons = [self._lignes(r) for _ in range(3)]
        self.titre_l = texte(titre, 'Anton.ttf', W * .90, .015) if titre else None
        self.fili = self._logo(filigrane, W * (.215 if H > W else .17)) if filigrane else None; self.logo = self._logo(filigrane, W * .56) if filigrane else None

    def _lignes(self, r):
        """Lignes de vitesse : triangles fins du bord vers le centre."""
        W, H = self.taille[0] // 2, self.taille[1] // 2; m = np.zeros((H, W), np.uint8)
        for a in np.sort(r.random(120)) * 2 * np.pi:
            c, s = np.cos(a), np.sin(a); i, l = r.uniform(.62, 1.0), r.uniform(.004, .016)
            p = lambda q, d: ((.5 * W + (c * q * .62 - s * d) * W) * 16, (self.piv[1] * H + (s * q * .60 + c * d) * H) * 16)
            cv2.fillConvexPoly(m, np.int32([p(i, 0), p(1.9, l * 2), p(1.9, -l * 2)]), 255, cv2.LINE_AA, 4)
        return cv2.resize(m, self.taille, interpolation=cv2.INTER_LINEAR)

    def _logo(self, mot, larg):
        l, (w, h) = texte(mot, 'Exo2-ExtraBoldItalic.ttf', larg, .03); m = np.zeros((h, w + 8), np.uint8)
        for x, g in l: v = m[:, x:x+g.shape[1]]; np.maximum(v, g[:, :v.shape[1]], out=v)
        b = max(4, int(h * .5)); m = cv2.copyMakeBorder(m, b, b, b, b, cv2.BORDER_CONSTANT); return m, cv2.GaussianBlur(m, (0, 0), h * .10), cv2.GaussianBlur(m, (0, 0), h * .28)

    def brume(self, t):
        W, H = self.taille; q = 512 * 4 / W * .22; n = lambda a, b: self.bruit[np.ix_(((self.iy + b) * q % 512).astype(int), ((self.ix + a) * q % 512).astype(int))]
        b = cv2.GaussianBlur(n(t * W * .035, t * W * .05) * n(-t * W * .025 + 90, t * W * .08 + 200), (0, 0), 2)
        return cv2.applyColorMap(np.clip((b - .16) * self.pied * (620 + 90 * impulsion(t, .2)), 0, 255).astype(np.uint8), self.carte_brume)

    def titre(self, d, t, s):
        """Titre géant posé sur le décor, donc derrière le personnage ; les lettres montent une à une."""
        W, H = self.taille; l, (w, h) = self.titre_l; m = np.zeros((H, W), np.uint8); x0, y0 = (W - w) // 2, int(H * .083)
        for i, (x, g) in enumerate(l):
            p = borne((t - s - .05 - .045 * i) / .24)
            if p <= 0: continue
            q = 1 + 2.7 * (p - 1)**3 + 1.7 * (p - 1)**2; y = y0 + int((1 - q) * h * .55); a, b = max(0, y), max(0, x0 + x)
            g = g[a-y:, b-x0-x:]; v = m[a:a+g.shape[0], b:b+g.shape[1]]; np.maximum(v, (g[:v.shape[0], :v.shape[1]] * min(1, p * 2.5)).astype(np.uint8), out=v)
        m = poser(m, mat((W, H), 1 + .05 * impulsion(t) + .03 * (t - s), piv=(.5, .16)), bord=cv2.BORDER_CONSTANT); q = cv2.resize(m, (W // 4, H // 4), interpolation=cv2.INTER_AREA)
        lueur = cv2.addWeighted(cv2.GaussianBlur(q, (0, 0), W * .010), .75, cv2.GaussianBlur(q, (0, 0), W * .003), .5, 0)
        return fondre(np.full_like(d, self.th['clair']), cv2.add(d, cv2.resize(cv2.applyColorMap(lueur, self.carte_aura), (W, H))), m)

    def lumiere(self, t, points, dose):
        """Particules et éclats des yeux, dessinés à mi-définition puis colorés."""
        W, H = self.taille[0] // 2, self.taille[1] // 2; m = np.zeros((H, W), np.uint8); p = impulsion(t); q = impulsion(t, .22)
        def pos(t): return (self.x0 + self.amp * np.sin(self.w * t + self.ph) + .02 * t) % 1, (self.y0 - self.vy * t) % 1.2 - .1
        (x, y), (x2, y2) = pos(t), pos(t - self.tr); z = 1 + .07 * q; ok = (np.abs(x - x2) < .3) & (np.abs(y - y2) < .3)
        lum = (70 + 185 * self.z) * (.55 + .45 * np.sin(self.w * 4 * t + self.ph)) * (.55 + .45 * q)
        for i in np.flatnonzero(ok):
            a = [(int((.5 + (u - .5) * z) * W * 16), int((self.piv[1] + (v - self.piv[1]) * z) * H * 16)) for u, v in ((x[i], y[i]), (x2[i], y2[i]))]
            for j in (2, 1, 0):                                                # traînée effilée : tête vive, queue fine
                b = [tuple(int(a[0][d] + (a[1][d] - a[0][d]) * v) for d in (0, 1)) for v in (j / 3, (j + 1) / 3)]
                cv2.line(m, *b, int(lum[i] * (1, .55, .25)[j]), max(1, round(self.z[i]**2 * W * (.0052, .0036, .0020)[j])), cv2.LINE_AA, 4)
        m = cv2.addWeighted(m, .9, cv2.GaussianBlur(m, (0, 0), W * .009), 1.5, 0).astype(np.float32); g = np.zeros((H // 2, W // 2), np.uint8)
        for a, b, c, d in self.bk:                                             # grandes taches floues au premier plan
            cv2.circle(g, (int((a + .03 * np.sin(t + 6 * c)) % 1 * W * 8), int(((b * 1.3 - .10 * (.5 + c) * t) % 1.3 - .15) * H * 8)), int((.014 + .040 * c) * W * 8), int(14 + 24 * d), -1, cv2.LINE_AA, 4)
        m += cv2.resize(cv2.GaussianBlur(g, (0, 0), W * .006), (W, H)).astype(np.float32) * (.7 + .6 * q)
        for x, y, e in points:                                                 # éclat : halo rond et trait horizontal, au rythme
            x, y, e = x / 2, y / 2, min(e / 2, W * .30); f = dose * (.16 + 1.0 * p)
            for sx, sy, v in ((e * .30, e * .26, 105), (W * (.16 + .22 * p), max(1.1, W * .0032), 235), (W * .05, max(1.3, W * .007), 120)):
                a, b, c, d = int(max(0, x - 3 * sx)), int(min(W, x + 3 * sx)), int(max(0, y - 3 * sy)), int(min(H, y + 3 * sy + 1))
                if a < b and c < d: m[c:d, a:b] += np.outer(np.exp(-.5 * ((np.arange(c, d) - y) / sy)**2), np.exp(-np.abs(np.arange(a, b) - x) / sx)) * v * f
        return cv2.resize(cv2.applyColorMap(np.clip(m, 0, 255).astype(np.uint8), self.carte), self.taille, interpolation=cv2.INTER_LINEAR)

    def finir(self, im, t, points=(), dose=1., depuis=9., coupe=.5):
        """Étalonnage, halo, lumière, éclairs et filigrane, dans cet ordre."""
        W, H = self.taille; p = impulsion(t); th = self.th; d = W * (.0006 + .0060 * p**1.4)
        if d > .9:                                                             # aberration chromatique sur les attaques
            b, g, r = cv2.split(im); z = d / W
            im = cv2.merge((poser(b, mat((W, H), 1 + z, -z)), g, poser(r, mat((W, H), 1 + z * .3, z))))
        t4 = (W // 4, H // 4); f = cv2.cvtColor(cv2.resize(im, t4, interpolation=cv2.INTER_AREA), cv2.COLOR_BGR2GRAY)
        f = cv2.multiply(cv2.subtract(f, cv2.max(cv2.add(cv2.blur(f, (W // 20 | 1,) * 2), 26), 150)), 3.2)    # seuls les points plus clairs que leur entourage rayonnent
        halo = cv2.GaussianBlur(f, (0, 0), W * .011); y = cv2.GaussianBlur(f, (0, 0), 1.5)
        for z in (1.03, 1.06, 1.12, 1.24): y = cv2.addWeighted(y, .5, poser(y, mat(t4, z, piv=self.piv), bord=cv2.BORDER_CONSTANT), .5, 0)     # rayons
        im = cv2.LUT(cv2.transform(im, self.sat), self.lut)
        im = cv2.add(im, cv2.resize(cv2.applyColorMap(cv2.addWeighted(halo, .12 + .08 * p, y, .10 + .22 * p, 0), self.carte_aura), (W, H)))
        l = self.lumiere(t, points, dose); im = cv2.subtract(cv2.add(im, l, dtype=cv2.CV_16U), cv2.multiply(im, l, scale=1 / 255., dtype=cv2.CV_16U), dtype=cv2.CV_8U)      # mode « écran »
        im = cv2.multiply(im, self.vig, scale=1 / 255.)
        fort = any(0 <= t - c < .15 for c in IMPACTS); n = int(t * 60); sombre = borne(1.35 - float(cv2.mean(cv2.resize(im, (9, 16), interpolation=cv2.INTER_AREA))[1]) / 88)
        if fort:                                                               # image d'impact : trois images en deux tons, façon planche encrée
            e = min(t - c for c in IMPACTS if t >= c - 1e-6); l = self.rayons[n // 2 % 3]
            if e < .050:
                g = cv2.GaussianBlur(cv2.cvtColor(im, cv2.COLOR_BGR2GRAY), (0, 0), W * .0012); s = borne(float(g.mean()) * 1.1, 40, 170); g = cv2.convertScaleAbs(cv2.subtract(g, s - 12), alpha=10.6)
                im = cv2.applyColorMap(cv2.subtract(g, l), degrade(th['noir'], th['vif'], th['clair']))
            else: im = cv2.addWeighted(im, 1, cv2.merge([l] * 3), (.16 + .34 * sombre) * (1 - (e - .05) / .10), 0)
        e = 0. if fort else coupe * np.exp(-depuis / .05) * .14 * sombre
        if e > .02: im = cv2.convertScaleAbs(im, alpha=1 + 1.5 * e)           # légère surexposition à la coupe, réservée aux images sombres
        im = cv2.addWeighted(im, 1, self.grain[n % 3], .045, -.045 * 128)
        return self.signer(im, self.fili, .50 * W, (.745 if H > W else .93) * H, .72)

    def signer(self, im, logo, cx, cy, op, z=1.):
        """Filigrane : ombre douce, lueur du thème, lettres claires."""
        if not logo: return im
        m, ombre, lueur = (poser(v, mat(v.shape[1::-1], z), bord=cv2.BORDER_CONSTANT) if z != 1 else v for v in logo); h, w = m.shape; y, x = int(cy - h / 2), int(cx - w / 2)
        v = im[y:y+h, x:x+w].astype(np.float32); c = lambda a, k: (a.astype(np.float32) * (k * op / 255))[..., None]
        v *= 1 - np.minimum(1, c(ombre, 1.1)) * .75; v += np.float32(self.th['vif']) * c(lueur, .55); a = c(m, 1.)
        im[y:y+h, x:x+w] = np.clip(v * (1 - a) + 255 * a, 0, 255).astype(np.uint8); return im

    def generique(self, t):
        """Dernier temps : éclair, puis signature sur fond noir."""
        W, H = self.taille; e = t - FIN; k = borne(1 - (e - .22) / .07); im = np.full((H, W, 3), self.th['noir'], np.uint8)
        im = cv2.multiply(cv2.add(im, self.lumiere(t, (), 0)), (k,) * 4); im = self.signer(im, self.logo, .5 * W, self.piv[1] * H, k, 1.10 - .10 * borne(e / .12)**.5)
        f = .8 * np.exp(-e / .035); return cv2.addWeighted(im, 1 - f, np.full_like(im, self.th['clair']), f, 0)


# ---------- transitions ----------
def encadrer(A, B, a, rect, M, at, k):
    """Fenêtre lumineuse posée sur A et montrant B ; si la tête est dégagée, elle dépasse du cadre."""
    H, W = A.shape[:2]; x0, y0, x1, y1 = (int(round(v)) for v in rect); x0, y0, x1, y1 = max(0, x0), max(0, y0), min(W, x1), min(H, y1)
    r = cv2.addWeighted(A, 1 - .55 * k, cv2.resize(cv2.GaussianBlur(cv2.resize(A, (W // 6, H // 6), interpolation=cv2.INTER_AREA), (0, 0), 1 + 2.5 * k), (W, H)), .40 * k, 0)
    if x1 - x0 < 4 or y1 - y0 < 4: return r
    b = poser(B, M, bord=cv2.BORDER_REPLICATE); m = np.zeros((H // 4, W // 4), np.uint8); e = max(2, round(W * .0045))
    cv2.rectangle(m, (x0 // 4, y0 // 4), (x1 // 4, y1 // 4), 255, 2); r = cv2.add(r, cv2.resize(cv2.applyColorMap(cv2.multiply(cv2.GaussianBlur(m, (0, 0), W * .006), 2.2), at.carte_aura), (W, H)))
    r[y0:y1, x0:x1] = b[y0:y1, x0:x1]
    for p, q in (((x0, y0), (x1, y0)), ((x0, y1), (x1, y1)), ((x0, y0), (x0, y1)), ((x1, y0), (x1, y1))):
        if not (p[1] == q[1] and p[1] in (0, H)) and not (p[0] == q[0] and p[0] in (0, W)): cv2.line(r, p, q, at.th['clair'], e, cv2.LINE_AA)
    if a is not None and a[:4].mean() < 8:
        c = poser(a, M, bord=cv2.BORDER_CONSTANT); c[y1:] = 0; c[:, :x0] = 0; c[:, x1:] = 0; y2 = min(H, y0 + int(.10 * H)); r[:y2] = fondre(b[:y2], r[:y2], c[:y2])
    return r


def transition(nom, A, B, tau, av, tr, sens, dt, at, B0):
    """A et B : fonctions rendant (image, masque, matrice). tau : temps par rapport à la coupe. Rend (image, matrice des yeux)."""
    W, H = at.taille; piv = at.piv; p = borne(1 + tau / av) if av else 1.; q = borne(tau / tr) if tr else 1.
    if nom in ('zoom', 'dezoom'):                                              # même élan de part et d'autre de la coupe
        g = {'zoom': (lambda v: (1 + 1.2 * v**3, 0, 0, sens * 9 * v**3), lambda v: (1 - .32 * v**3, 0, 0, -sens * 9 * v**3)),
             'dezoom': (lambda v: (1 / (1 + 1.2 * v**3), 0, 0, -sens * 6 * v**3), lambda v: (1 + 1.0 * v**3, 0, 0, sens * 6 * v**3))}[nom]
        if tau < 0: im, _, M = A(); im, T = flou(im, lambda s: g[0](borne(1 + min(s, 0) / av)), tau, dt, piv)
        else: im, _, M = B(); im, T = flou(im, lambda s: g[1](1 - borne(max(s, 0) / tr)), tau, dt, piv)
        return im, None if M is None else chaine(T, M)
    if nom in ('file', 'chute'):                                               # défilement : le plan suivant pousse le précédent
        P = lambda s: .5 * borne(1 + s / av)**3 if s < 0 else 1 - .5 * (1 - borne(s / tr))**3
        (a, _, _), (b, _, _) = A(), B(); o = P(tau); r = np.empty_like(a)
        if nom == 'chute': n = int(round(o * H)); r[:H-n] = a[n:]; r[H-n:] = b[:n]; d = lambda s: (1, 0, P(tau) - P(s), 0)
        elif sens > 0: n = int(round(o * W)); r[:, :W-n] = a[:, n:]; r[:, W-n:] = b[:, :n]; d = lambda s: (1, P(tau) - P(s), 0, 0)
        else: n = int(round(o * W)); r[:, n:] = a[:, :W-n]; r[:, :n] = b[:, W-n:]; d = lambda s: (1, P(s) - P(tau), 0, 0)
        return flou(r, d, tau, dt * 2.4, piv)[0], None                         # long filé, qui lisse aussi les écarts de luminosité
    if nom == 'irruption' and tau < 0:                                         # le personnage déboule avant son décor
        b, a, _ = B0()
        if a is not None:
            im = A()[0]; im = cv2.addWeighted(poser(im, mat((W, H), 1 + .22 * p * p, piv=piv)), 1 - .62 * p, np.full_like(im, at.th['noir']), .62 * p, 0)
            s = cv2.merge((cv2.multiply(b, cv2.merge([a] * 3), scale=1 / 255.), a)); s, _ = flou(s, lambda v: (lambda x: (1 + 1.25 * x**2.4, 0, .42 * x**2.4, sens * 8 * x**2.4))(1 - borne(1 + min(v, 0) / av)), tau, dt, piv, cv2.BORDER_REPLICATE)
            c = cv2.split(s); l = cv2.resize(cv2.GaussianBlur(cv2.resize(c[3], (W // 4, H // 4), interpolation=cv2.INTER_AREA), (0, 0), W * .008), (W, H)); im = cv2.add(im, cv2.applyColorMap(cv2.multiply(l, .8), at.carte_aura))
            return cv2.add(cv2.multiply(im, 255 - cv2.merge([c[3]] * 3), scale=1 / 255.), cv2.merge(c[:3])), None
        return flou(A()[0], lambda s: (1 + 1.5 * borne(1 + min(s, 0) / av)**3, 0, 0, 0), tau, dt, piv)[0], None
    u = borne((tau + av) / (av + tr)) if av + tr else 1.; doux = lambda x: 1 - (1 - borne(x))**3
    if nom == 'fenetre':
        (a, _, _), (b, m, _) = A(), B(); o = doux(u / .55); v = borne((u - .60) / .40)**2.4; z = (.40 + .05 * u) * o**.5 + (1 - (.40 + .05 * u)) * v
        cx, cy = .5 + sens * .06 * (1 - v), .5 + .22 * (1 - o) - .02 * (1 - v); ins = .17 * (1 - v); M = np.float64([[z, 0, (cx - z/2) * W], [0, z, (cy - z/2) * H]])
        return encadrer(a, b, m, ((cx - z/2) * W, (cy - z/2 + ins * z) * H, (cx + z/2) * W, (cy + z/2) * H), M, at, u), None
    if nom in ('monte', 'glisse'):
        (a, _, _), (b, m, _) = A(), B(); f = lambda x: .56 * doux(x / .32) + .44 * borne((x - .58) / .42)**2.6; y = f(u)
        if nom == 'monte': ins = .15 * (1 - borne((u - .58) / .42)); d = 1 - y; M = mat((W, H), dy=(d - ins)); return encadrer(poser(a, mat((W, H), dy=-.16 * y)), b, m, (-9, d * H, W + 9, H + 9), M, at, u), None
        d = 1 - y; return encadrer(poser(a, mat((W, H), dx=-.16 * y)), b, None, (d * W, -9, W + 9, H + 9), mat((W, H), dx=d * .5), at, u), None
    if nom == 'bandes':                                                        # B entre par les deux bords, A finit en bandeau sur les yeux
        a, b = A()[0], B()[0]; py = at.regard; o = .74 * doux(u / .32) + .26 * borne((u - .56) / .44)**2.2; r = poser(b, mat((W, H), 1.28 - .28 * u, piv=piv)); e = max(2, round(W * .0045))
        if o >= .995: return r, None
        if H > W: y0, y1 = int(py * o * H), int((1 - (1 - py) * o) * H); r[y0:y1] = poser(a, mat((W, H), 1.03 + .06 * u, piv=(.5, py)))[y0:y1]; l = (((0, y0), (W, y0)), ((0, y1), (W, y1)))
        else: x0, x1 = int(.5 * o * W), int((1 - .5 * o) * W); r[:, x0:x1] = poser(a, mat((W, H), 1.03 + .06 * u, piv=piv))[:, x0:x1]; l = (((x0, 0), (x0, H)), ((x1, 0), (x1, H)))
        m = np.zeros((H // 4, W // 4), np.uint8)
        for c, d in l: cv2.line(m, (c[0] // 4, c[1] // 4), (d[0] // 4, d[1] // 4), 255, 2)
        r = cv2.add(r, cv2.resize(cv2.applyColorMap(cv2.multiply(cv2.GaussianBlur(m, (0, 0), W * .006), 2.2), at.carte_aura), (W, H)))
        for c, d in l: cv2.line(r, c, d, at.th['clair'], e, cv2.LINE_AA)
        return r, None
    if nom == 'silhouette' and tau < 0:
        a, (b, m, _) = A()[0], B0(); th = at.th; plein = lambda c: np.full_like(a, c); l = cv2.merge([at.rayons[int(p * 6) % 3]] * 3)
        if m is None: return cv2.addWeighted(a, 1 - .5 * p, b, .5 * p, 0), None
        if p < .5: return fondre(plein(th['vif']), cv2.addWeighted(a, 1 - .75 * p, a, 0, 0), m), None                        # couleur, puis blanc sur noir
        return fondre(plein((255, 255, 255)), cv2.addWeighted(plein(th['noir']), 1, l, .30, 0), m), None
    if nom == 'fondu':                                                         # les zones claires du plan suivant percent d'abord
        (a, _, _), (b, _, _) = A(), B(); l = cv2.GaussianBlur(cv2.cvtColor(b, cv2.COLOR_BGR2GRAY), (0, 0), W * .004).astype(np.float32) / 255
        w = np.clip((u * 1.7 - (1 - l)) / .55, 0, 1); return cv2.blendLinear(b, poser(a, mat((W, H), 1 + .25 * u * u, piv=piv)), w, 1 - w), None
    im, _, M = (A if tau < 0 else B)(); return im, M


# ---------- montage ----------
class Edit:
    def __init__(self, dossier, theme, taille, filigrane='ykSolo', ips=60):
        self.taille, self.ips = taille, ips; self.regl = lire_reglages(dossier); self.src = choisir(dossier, taille[1] > taille[0])
        self.s = [0. if m[0] is None else T0 + m[0] * TEMPS for m in MONTAGE]; self.e = self.s[1:] + [FIN]; self.at = Atelier(theme, taille, self.regl['titre'] if taille[1] > taille[0] else '', filigrane); self.cache = {}

    def plan(self, i):
        if i not in self.cache:
            for k in [k for k in self.cache if k < i - 1]: del self.cache[k]
            f, c = self.src[i]; a = (self.taille, self.s[i], self.e[i])
            if f.suffix.lower() in VIDEOS: self.cache[i] = PlanClip(f, c or 0., *a)
            else:
                if not isinstance(c, list): h, w = lire(f).shape[:2]; c = [(w / 2, h * .45, min(w, h * a[0][0] / a[0][1]) * z) for z in (1, .86)] + [False]
                self.cache[i] = PlanImage(f, c, self.regl, self.at.th, *a, 1 if i % 2 else -1)
        return self.cache[i]

    def rendre(self, i, t):
        ti = (lambda d, t: self.at.titre(d, t, self.s[1])) if i == 1 and self.at.titre_l else None; return self.plan(i).rendre(t, self.at, ti)

    def image(self, t):
        if t >= FIN: return self.at.generique(t)
        i = max(k for k, s in enumerate(self.s) if s <= t + 1e-6); n = i + 1; c = None
        if n < len(MONTAGE) and MONTAGE[n][2] and t >= self.s[n] - MONTAGE[n][2]: c = n
        elif i and MONTAGE[i][3] and t < self.s[i] + MONTAGE[i][3]: c = i
        if c:
            _, nom, av, tr = MONTAGE[c]; y = self.plan(c - 1).yeux; self.at.regard = self.at.piv[1]
            if y and nom == 'bandes': M = self.plan(c - 1).camera(t)[0]; self.at.regard = borne((M[1, :2] @ np.mean(y, 0) + M[1, 2]) / self.taille[1], .22, .60)
            im, M = transition(nom, lambda: self.rendre(c - 1, t), lambda: self.rendre(c, t), t - self.s[c], av, tr, 1 if c % 2 else -1, 1 / self.ips, self.at, lambda: self.rendre(c, max(t, self.s[c])))
            i = c if t >= self.s[c] else c - 1
        else: im, _, M = self.rendre(i, t)
        y = self.plan(i).yeux; pts = []
        if M is not None and y:
            e = np.hypot(*(np.subtract(y[0], y[1]))) * .55 if len(y) > 1 else .16 * self.plan(i).b[2]; k = np.hypot(M[0, 0], M[1, 0])
            pts = [(*(M[:, :2] @ q + M[:, 2]), e * k) for q in y]
        d = t - self.s[i] if i else 9.; f = next((v for h, v in COUPS if abs(h - self.s[i]) < .01), .4)
        return self.at.finir(im, t, pts, borne((t - self.s[i]) / .05) if c and t >= self.s[i] else 1., d, .25 + .75 * f)


def rendre(dossier, sortie, theme, audio, taille, filigrane, ips):
    print(f'Édit « {dossier.name} »'); ed = Edit(dossier, theme, taille, filigrane, ips); W, H = taille; sortie.parent.mkdir(parents=True, exist_ok=True)
    cmd = ['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'bgr24', '-s', f'{W}x{H}', '-r', str(ips), '-i', '-']
    if audio: cmd += ['-i', str(audio), '-map', '0:v', '-map', '1:a:0', '-c:a', 'aac', '-b:a', '256k', '-af', f'apad,afade=t=out:st={DUREE - .2:.2f}:d=0.2']
    c709 = ['-colorspace', 'bt709', '-color_primaries', 'bt709', '-color_trc', 'bt709', '-color_range', 'tv']        # sans quoi les téléphones décalent les couleurs
    cmd += ['-t', str(DUREE), '-vf', 'scale=out_color_matrix=bt709:out_range=tv,format=yuv420p', *c709, '-c:v', 'libx264', '-crf', '17', '-preset', 'fast', '-profile:v', 'high',
            '-maxrate', '28M', '-bufsize', '40M', '-movflags', '+faststart', str(sortie)]
    p = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    for n in range(int(DUREE * ips)): p.stdin.write(ed.image(n / ips).tobytes())
    p.stdin.close()
    if p.wait(): sys.exit('Échec de ffmpeg')
    print(f'  -> {sortie}', flush=True)


if __name__ == '__main__':
    a = argparse.ArgumentParser(description="Monte tes images ou tes clips sur le rythme de la vidéo de référence.")
    a.add_argument('edit', help="gojo, sukuna, jinwoo, « tous », ou un chemin de dossier")
    a.add_argument('--audio', type=Path, help='musique (ou vidéo dont on garde le son)')
    a.add_argument('--ambiance', choices=THEMES, help="par défaut : celle du nom de l'édit")
    a.add_argument('--format', choices=['1:1', '9:16'], default='9:16')
    a.add_argument('--filigrane', default='ykSolo', help='texte du filigrane ("" pour aucun)')
    a.add_argument('--brouillon', action='store_true', help='aperçu rapide : demi-définition, 30 images/s')
    a.add_argument('--sortie', type=Path, default=ICI / 'rendus')
    o = a.parse_args(); m = ICI / 'medias'
    audio = o.audio or next((f for f in sorted(m.glob('audio.*')) if f.suffix.lower() in SONS | VIDEOS), None)
    if audio and not audio.exists(): sys.exit(f'Audio introuvable : {audio}')
    taille = tuple(v // (2 if o.brouillon else 1) for v in ((1080, 1080) if o.format == '1:1' else (1080, 1920)))
    for nom in ['gojo', 'sukuna', 'jinwoo'] if o.edit == 'tous' else [o.edit]:
        d = m / nom if (m / nom).is_dir() else Path(nom)
        if not d.is_dir(): sys.exit(f'Dossier introuvable : {nom}')
        rendre(d, o.sortie / f"{d.name}-{o.format.replace(':', 'x')}.mp4", o.ambiance or d.name, audio, taille, o.filigrane, 30 if o.brouillon else 60)
