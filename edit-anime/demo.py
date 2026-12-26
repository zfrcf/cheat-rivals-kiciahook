#!/usr/bin/env python3
"""Fabrique des images d'essai 100 % originales et un rythme maison, pour tester edit.py sans extrait."""
import subprocess, sys, wave
from pathlib import Path
import cv2
import numpy as np

W, H, FPS = 1280, 720, 24
PALETTES = {'azur': ((60, 22, 8), (235, 170, 60), (255, 245, 225)), 'braise': ((18, 8, 30), (40, 45, 225), (190, 225, 255)),
            'nuit': ((48, 12, 26), (235, 70, 120), (255, 215, 235))}
yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)


def degrade(a, b, p=1.):
    k = ((yy / H)**p)[..., None]; return np.array(a, np.float32) * (1-k) + np.array(b, np.float32) * k


def lueur(im, x, y, r, c, f=1.):
    im += np.exp(-((xx-x)**2 + (yy-y)**2) / (2*r*r))[..., None] * np.array(c, np.float32) * f


def scene(k, t, P, g):
    s, m, c = P; r = np.random.default_rng(g); u8 = lambda a: np.clip(a, 0, 255).astype(np.uint8).copy()
    if k == 0:      # astre et crêtes en parallaxe
        im = degrade(s, m, 1.6); lueur(im, 640, 300, 190, c, .8); im = u8(im); cv2.circle(im, (640, 300), 120, c, -1, cv2.LINE_AA)
        for j in range(4):
            x = np.arange(0, W + 20, 20); y = 430 + j*70 + 45*np.sin(x/(150-j*20) + j*2 + t*(j+1)*.5) + 18*np.sin(x/41 + j + g)
            cv2.fillPoly(im, [np.int32(np.r_[np.c_[x, y], [[W, H], [0, H]]])], [v*(.75-.18*j) for v in m])
    elif k == 1:    # tunnel d'éclats
        im = degrade(s, s); lueur(im, 640, 360, 130, c); im = u8(im)
        for j in range(90):
            a = r.uniform(0, 6.28) + t*.4; z = (r.uniform() + t*.7) % 1; d = 60 + 800*z*z; l = 20 + 170*z
            p = np.array([640 + d*np.cos(a), 360 + d*np.sin(a)]); q = np.array([np.cos(a), np.sin(a)]); n = np.array([-q[1], q[0]])*l*.13
            cv2.fillConvexPoly(im, np.int32([p, p+q*l*.5+n, p+q*l, p+q*l*.5-n]), c if j % 3 else m, cv2.LINE_AA)
    elif k == 2:    # ville
        im = u8(degrade(s, m, 2.5))
        for j in range(3):
            x = -((t*60*(j+1)) % 200) - 100
            while x < W:
                l = int(r.integers(60, 130)); h = int(r.integers(150, 420) - j*50); f = [v*(.6-.22*j) for v in m]
                cv2.rectangle(im, (int(x), H-h), (int(x)+l, H), f, -1)
                for wy in range(H-h+15, H, 28):
                    for wx in range(10, l-12, 22):
                        if r.uniform() < .35: cv2.rectangle(im, (int(x)+wx, wy), (int(x)+wx+8, wy+12), c, -1)
                x += l + 14
    elif k == 3:    # sphère et anneaux
        im = degrade(s, [v*.4 for v in m]); lueur(im, 640, 360, 170, m, 1.1); im = u8(im); cv2.circle(im, (640, 360), 105, c, -1, cv2.LINE_AA)
        for j in range(6): cv2.ellipse(im, (640, 360), (170+j*48, 50+j*24), t*50 + j*30, 0, 290, c if j % 2 else m, 5, cv2.LINE_AA)
    elif k == 4:    # éclairs
        im = degrade([v*.5 for v in s], s); im = u8(im); q = np.random.default_rng(g + int(t*8))
        for j in range(5):
            p = np.c_[q.uniform(150, W-150) + np.cumsum(q.normal(0, 34, 16)), np.linspace(0, H, 16)]
            for e, f in ((26, [v*.35 for v in m]), (10, m), (4, c)): cv2.polylines(im, [np.int32(p)], False, f, e, cv2.LINE_AA)
    elif k == 5:    # monolithe
        im = degrade(c, m, .8); im = u8(im); z = 1 + .1*t
        for j in range(12):
            a = j*np.pi/6 + t*.15; b = a + .16; cv2.fillConvexPoly(im, np.int32([[640, 330], [640+1000*np.cos(a), 330+1000*np.sin(a)], [640+1000*np.cos(b), 330+1000*np.sin(b)]]), [min(255, v*1.2+15) for v in m])
        cv2.fillConvexPoly(im, np.int32([[640, 330-260*z], [640+110*z, 330], [640, 720], [640-110*z, 330]]), s, cv2.LINE_AA)
        cv2.fillConvexPoly(im, np.int32([[640, 330-260*z], [640+110*z, 330], [640, 720]]), [v*.4 for v in s], cv2.LINE_AA)
    elif k == 6:    # ondes
        d = np.hypot(xx-640, (yy-360)*1.3); v = (.5+.5*np.sin(d/20 - t*9))**3 * np.exp(-d/480)
        im = u8(np.array(s, np.float32) + v[..., None]*np.array(c, np.float32) + np.exp(-d/200)[..., None]*np.array(m, np.float32)*.6)
    else:           # bandes et losange
        im = np.zeros((H, W, 3), np.uint8); im[:] = c; o = (xx + yy*.35 + t*90) % 150 < 70; im[o] = m
        R = cv2.boxPoints(((640, 360), (300, 300), 45 + t*40)); cv2.fillConvexPoly(im, np.int32(R), s, cv2.LINE_AA)
        cv2.circle(im, (640, 360), 70, c, -1, cv2.LINE_AA)
    return im


def rythme(f, sr=44100):
    n = int(sr*12.5); x = np.zeros(n); b = 60/131.6; q = np.random.default_rng(1)
    def poser(t, s):
        i = int(t*sr)
        if 0 <= i < n: s = s[:n-i]; x[i:i+len(s)] += s
    t = np.arange(int(sr*.4))/sr; kick = np.sin(2*np.pi*(48*t + 9*(1-np.exp(-t*28))))*np.exp(-t*9)
    clap = q.normal(0, 1, len(t))*np.exp(-t*26)*.28; hat = np.diff(q.normal(0, 1, len(t)), prepend=0)*np.exp(-t*85)*.10
    for k in range(29):
        d = .32 + (k-1)*b
        if d < 12.2:
            poser(d, kick)
            if k % 2: poser(d, clap)
            for h in (0, .5): poser(d + h*b, hat)
            note = 55*2**([0, 0, 3, 5, 0, 0, 7, 3][k//2 % 8]/12); l = np.arange(int(sr*b*.9))/sr
            poser(d, sum(np.sin(2*np.pi*note*m*l)/m for m in range(1, 9))*.16*np.exp(-l*3))
            poser(d + b/2, np.sin(2*np.pi*note*8*l)*.09*np.exp(-l*9))
    x = np.tanh(x*1.2)*.8
    with wave.open(str(f), 'wb') as w: w.setparams((1, 2, sr, 0, 'NONE', '')); w.writeframes((x*32767).astype('<i2').tobytes())


if __name__ == '__main__':
    base = Path(__file__).resolve().parent / 'demo'
    for nom, P in PALETTES.items():
        d = base / nom; d.mkdir(parents=True, exist_ok=True)
        # une seule vidéo de 32 plans enchaînés : vérifie aussi le découpage automatique
        p = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'bgr24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-', '-crf', '16', '-pix_fmt', 'yuv420p', str(d / 'essai.mp4')], stdin=subprocess.PIPE)
        for j in range(32):
            for n in range(FPS): p.stdin.write(scene(j % 8, n/FPS + j//8, P if j//8 % 2 == 0 else (P[0], P[1], P[2]), j*7+1).tobytes())
        p.stdin.close()
        if p.wait(): sys.exit('ffmpeg a échoué')
    rythme(base / 'rythme.wav'); print(base)
