"""Statues monumentales sculptées d'après les modèles du jeu : chaque boîte du modèle est découpée en blocs, coloriée avec le bloc le plus proche.

Le résultat est gardé dans statues.json ; il ne faut les textures du jeu (MIRAGE_TEXTURES = dossier assets/minecraft/textures) que pour le refaire :
    MIRAGE_TEXTURES=… python3 outils/statues.py
"""
import json, math, os, sys

ICI = os.path.dirname(os.path.abspath(__file__)); FICHIER = os.path.join(ICI, 'statues.json')

def boite(u, v, x, y, z, w, h, d, miroir=False): return (u, v, x, y, z, w, h, d, miroir)
def partie(pivot, boites, rot=(0, 0, 0), enfants=()): return dict(p=pivot, r=rot, b=boites, e=list(enfants))

_X = [1.75, .25, 0, 0, .5, .5, .5, .5, 1.25, .75, 0, 0]; _Y = [0, 0, 0, 0, .25, 1.75, 1.25, .75, 0, 0, 0, 0]; _Z = [0, 0, .25, 1.75, 0, 0, 0, 0, 0, 0, .75, 1.25]
_PX = [0, 0, 8, -8, -8, 8, 8, -8, 0, 0, 8, -8]; _PY = [-8, -8, -8, -8, 0, 0, 0, 0, 8, 8, 8, 8]; _PZ = [8, -8, 0, 0, -8, -8, 8, 8, 8, -8, 0, 0]

MODELES = {
    # nom : (texture, taille de la texture, échelle en blocs par pixel, palette, calque lumineux, bloc lumineux, parties)
    'warden': ('entity/warden/warden', (128, 128), .5, 'abysses:1.7', ('entity/warden/warden_bioluminescent_layer', 'verdant_froglight[axis=y]'), [
        partie((0, 3, 0), [boite(0, 0, -9, -13, -4, 18, 21, 11)]),
        partie((-7, 1, -4), [boite(90, 11, -2, -11, -1.4, 9, 21, 0)]), partie((7, 1, -4), [boite(90, 11, -7, -11, -1.4, 9, 21, 0, True)]),
        partie((0, -10, 0), [boite(0, 32, -8, -16, -5, 16, 16, 10)]), partie((-8, -22, 0), [boite(52, 32, -16, -13, 0, 16, 16, 0)]), partie((8, -22, 0), [boite(58, 0, 0, -13, 0, 16, 16, 0)]),
        partie((-13, -10, 1), [boite(44, 50, -4, 0, -4, 8, 28, 8)]), partie((13, -10, 1), [boite(0, 58, -4, 0, -4, 8, 28, 8)]),
        partie((-5.9, 11, 0), [boite(76, 48, -3.1, 0, -3, 6, 13, 6)]), partie((5.9, 11, 0), [boite(76, 76, -2.9, 0, -3, 6, 13, 6)])]),
    'wither': ('entity/wither/wither', (64, 64), .72, 'nether:1.25', None, [
        partie((0, 0, 0), [boite(0, 16, -10, 3.9, -.5, 20, 3, 3)]),
        partie((-2, 6.9, -.5), [boite(0, 22, 0, 0, 0, 3, 10, 3), boite(24, 22, -4, 1.5, .5, 11, 2, 2), boite(24, 22, -4, 4, .5, 11, 2, 2), boite(24, 22, -4, 6.5, .5, 11, 2, 2)], (.2, 0, 0)),
        partie((-2, 16.7, 1.5), [boite(12, 22, 0, 0, 0, 3, 6, 3)], (.83, 0, 0)),
        partie((0, 0, 0), [boite(0, 0, -4, -4, -4, 8, 8, 8)]), partie((-8, 4, 0), [boite(32, 0, -4, -4, -4, 6, 6, 6)]), partie((10, 4, 0), [boite(32, 0, -4, -4, -4, 6, 6, 6)])]),
    'gardien': ('entity/guardian_elder', (64, 64), .8, 'ocean', None, [
        partie((0, 0, 0), [boite(0, 0, -6, 10, -8, 12, 12, 16), boite(0, 28, -8, 10, -6, 2, 12, 12), boite(0, 28, 6, 10, -6, 2, 12, 12, True), boite(16, 40, -6, 8, -6, 12, 2, 12), boite(16, 40, -6, 22, -6, 12, 2, 12)]),
        *[partie((_PX[i] * 1.12, 16 + _PY[i] * 1.12, _PZ[i] * 1.12), [boite(0, 0, -1, -4.5, -1, 2, 9, 2)], (math.pi * _X[i], math.pi * _Y[i], math.pi * _Z[i])) for i in range(12)],
        partie((0, 0, -8.25), [boite(8, 0, -1, 15, 0, 2, 2, 1)]), partie((0, 0, 0), [boite(40, 0, -2, 14, 7, 4, 4, 8)])]),
    'creeper': ('entity/creeper/creeper', (64, 32), .92, 'foret', None, [
        partie((0, 6, 0), [boite(0, 0, -4, -8, -4, 8, 8, 8)]), partie((0, 6, 0), [boite(16, 16, -4, 0, -2, 8, 12, 4)]),
        *[partie((x, 18, z), [boite(0, 16, -2, 0, -2, 4, 6, 4)]) for x in (-2, 2) for z in (-4, 4)]]),
    'creaking': ('entity/creaking/creaking', (64, 64), .68, 'pale:.8', ('entity/creaking/creaking_eyes', 'ochre_froglight[axis=y]'), [
        partie((-4, -6, 0), [boite(0, 0, -3, -10, -3, 6, 10, 6), boite(28, 31, -3, -13, -3, 6, 3, 6), boite(12, 40, 3, -13, 0, 9, 14, 0), boite(34, 12, -12, -14, 0, 9, 14, 0)]),
        partie((-1, -2, 1), [boite(0, 16, 0, -3, -3, 6, 13, 5), boite(24, 0, -6, -4, -3, 6, 7, 5)]),
        partie((-8, -4.5, 1.5), [boite(22, 13, -2, -1.5, -1.5, 3, 21, 3), boite(46, 0, -2, 19.5, -1.5, 3, 4, 3)]),
        partie((5, -4, .5), [boite(30, 40, 0, -1, -1.5, 3, 16, 3), boite(52, 12, 0, -5, -1.5, 3, 4, 3), boite(52, 19, 0, 15, -1.5, 3, 4, 3)]),
        partie((1.5, 8, .5), [boite(42, 40, -1.5, 0, -1.5, 3, 16, 3)]), partie((-1, 6.5, .5), [boite(0, 34, -3, -1.5, -1.5, 3, 19, 3), boite(12, 34, -3, -4.5, -1.5, 3, 3, 3)])]),
    'dragon': ('entity/enderdragon/dragon', (256, 256), .8, 'end:2.4', ('entity/enderdragon/dragon_eyes', 'pearlescent_froglight[axis=y]'), [partie((0, 0, 0), [], (.5, 0, 0), [
        partie((0, 0, 0), [*[boite('bone_block[axis=y]', 0, x, 4, z, 1.3, 2.6, 1.3) for x, z in ((-6, -24), (-3.4, -24), (2.1, -24), (4.7, -24), (-6, -20), (4.7, -20), (-6, -16), (4.7, -16), (-6, -12), (4.7, -12))], boite('magenta_concrete', 0, -4, 3.2, -22, 8, 1.3, 12), boite(176, 44, -6, -1, -24, 12, 5, 16), boite(112, 30, -8, -8, -10, 16, 16, 16), boite(0, 0, -5, -12, -4, 2, 4, 6, True), boite(112, 0, -5, -3, -22, 2, 2, 4, True), boite(0, 0, 3, -12, -4, 2, 4, 6), boite(112, 0, 3, -3, -22, 2, 2, 4)]),
        partie((0, 4, -8), [*[boite('bone_block[axis=y]', 0, x, -2, z, 1.3, 2.4, 1.3) for x, z in ((-4.7, -16), (3.4, -16), (-6, -11), (4.7, -11), (-6, -7), (4.7, -7))], boite(176, 65, -6, 0, -16, 12, 4, 16)], (.42, 0, 0))])]),
    'renard': ('entity/fox/snow_fox', (48, 32), 1.35, 'cerisier', None, [
        partie((-1, 16.5, -3), [boite(1, 5, -3, -2, -5, 8, 6, 6), boite(8, 1, -3, -4, -4, 2, 2, 1), boite(15, 1, 3, -4, -4, 2, 2, 1), boite(6, 18, -1, 2.01, -8, 4, 2, 3)]),
        partie((0, 16, -6), [boite(24, 15, -3, 3.999, -3.5, 6, 11, 6)], (math.pi / 2, 0, 0), [partie((-4, 15, -1), [boite(30, 0, 2, 0, -1, 4, 9, 5)], (-.9, 0, 0))]),
        partie((-5, 17.5, 7), [boite(13, 24, 2, .5, -1, 2, 6, 2)]), partie((-1, 17.5, 7), [boite(4, 24, 2, .5, -1, 2, 6, 2)]), partie((-5, 17.5, 0), [boite(13, 24, 2, .5, -1, 2, 6, 2)]), partie((-1, 17.5, 0), [boite(4, 24, 2, .5, -1, 2, 6, 2)])]),
}
ITEMS = {'totem': ('item/totem_of_undying', 1.25, 'or', 3)}

PALETTES = {
    'abysses': ['sculk', 'warped_wart_block', 'cyan_terracotta', 'dark_prismarine', 'cyan_concrete', 'warped_planks', 'polished_deepslate', 'deepslate_tiles', 'black_concrete', 'gray_concrete', 'blue_terracotta', 'cyan_wool', 'bone_block[axis=y]', 'prismarine_bricks', 'mud', 'gray_terracotta'],
    'nether': ['black_concrete', 'blackstone', 'coal_block', 'gray_concrete', 'light_gray_concrete', 'white_concrete', 'bone_block[axis=y]'],
    'ocean': ['prismarine', 'prismarine_bricks', 'white_terracotta', 'bone_block[axis=y]', 'end_stone_bricks', 'light_gray_concrete', 'light_gray_terracotta', 'purple_concrete', 'magenta_terracotta', 'orange_concrete', 'red_concrete', 'polished_andesite', 'sandstone', 'black_concrete', 'packed_mud', 'cut_sandstone', 'purpur_block', 'terracotta'],
    'foret': ['lime_concrete', 'lime_terracotta', 'green_concrete', 'moss_block', 'green_terracotta', 'lime_wool', 'green_wool', 'black_concrete', 'gray_concrete', 'emerald_block'],
    'pale': ['pale_oak_log[axis=y]', 'stripped_pale_oak_log[axis=y]', 'pale_oak_planks', 'gray_terracotta', 'light_gray_concrete', 'gray_concrete', 'polished_andesite', 'smooth_basalt', 'light_gray_terracotta', 'pale_moss_block', 'basalt[axis=y]', 'cyan_terracotta'],
    'end': ['black_concrete', 'obsidian', 'coal_block', 'gray_concrete', 'polished_blackstone', 'light_gray_concrete', 'polished_deepslate', 'deepslate_tiles', 'smooth_basalt'],
    'cerisier': ['white_concrete', 'calcite', 'smooth_quartz', 'light_gray_concrete', 'light_gray_wool', 'pink_terracotta', 'cherry_planks', 'white_terracotta', 'black_concrete', 'gray_concrete', 'pink_concrete', 'polished_andesite', 'polished_deepslate'],
    'or': ['gold_block', 'raw_gold_block', 'emerald_block', 'ochre_froglight[axis=y]'],
}

def sculpter():
    import numpy as np
    from PIL import Image
    T = os.environ['MIRAGE_TEXTURES']
    def image(n): return np.array(Image.open(os.path.join(T, n + '.png')).convert('RGBA'), float)
    def lab(c):
        c = np.asarray(c, float) / 255; c = np.where(c > .04045, ((c + .055) / 1.055) ** 2.4, c / 12.92); M = np.array([[.4124, .3576, .1805], [.2126, .7152, .0722], [.0193, .1192, .9505]]); x = M @ c / np.array([.9505, 1, 1.089])
        f = np.where(x > .008856, np.cbrt(x), 7.787 * x + 16 / 116); return np.array([116 * f[1] - 16, 500 * (f[0] - f[1]), 200 * (f[1] - f[2])])
    def plat(A, b, p, k, f):
        """Une partie sans épaisseur n'existe que là où sa texture est peinte."""
        r = .6 / k; n = 0
        for aa in (-r, 0, r):
            for bb in (-r, 0, r):
                P, Q = int((b[0] + min(b[5] - .01, max(0, p[0] + aa))) * f), int((b[1] + min(b[6] - .01, max(0, p[1] + bb))) * f)
                n += 0 <= P < A.shape[1] and 0 <= Q < A.shape[0] and A[Q, P, 3] > 40
        return n >= 3
    cache = {}
    def couleur(b):
        if b not in cache:
            n = {'smooth_quartz': 'quartz_block_bottom'}.get(b.split('[')[0], b.split('[')[0])
            for s in ('', '_side', '_top', '_front'):
                p = os.path.join(T, 'block', n + s + '.png')
                if os.path.exists(p): break
            a = np.array(Image.open(p).convert('RGB'), float)[:16, :16]; cache[b] = lab(a.reshape(-1, 3).mean(0))
        return cache[b]
    def proche(c, pal): l = lab(c); return min(pal, key=lambda b: ((l - couleur(b)) ** 2 * (1, 1.3, 1.3)).sum())
    sortie = {}
    for nom, (tex, (tw, th), k, pal, lueur, parties) in ((n, (*v[:3], v[3].split(':'), *v[4:])) for n, v in MODELES.items()):
        gain = float(pal[1]) if len(pal) > 1 else 1; pal = PALETTES[pal[0]]
        A = image(tex); f = A.shape[1] / tw; E = image(lueur[0]) if lueur else None; B = []
        def visiter(q, M):
            x, y, z = q['r']; cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
            Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]); Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]); Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
            m = np.eye(4); m[:3, :3] = Rz @ Ry @ Rx; m[:3, 3] = q['p']; N = M @ m
            for b in q['b']: B.append((np.linalg.inv(N), N, b))
            for e in q['e']: visiter(e, N)
        for q in parties: visiter(q, np.eye(4))
        coins = np.array([(N @ np.array([b[2] + i * b[5], b[3] + j * b[6], b[4] + l * b[7], 1]))[:3] for _, N, b in B for i in (0, 1) for j in (0, 1) for l in (0, 1)])
        lo, hi = coins.min(0), coins.max(0); dedans = {}
        X0, X1 = math.floor(lo[0] * k - .6), math.ceil(hi[0] * k + .6); Y0, Y1 = math.floor(lo[1] * k - .6), math.ceil(hi[1] * k + .6); Z0, Z1 = math.floor(lo[2] * k - .6), math.ceil(hi[2] * k + .6)
        for i in range(X0, X1):
            for j in range(Y0, Y1):
                for l in range(Z0, Z1):
                    c = np.array([(i + .5) / k, (j + .5) / k, (l + .5) / k, 1])
                    for n, (I, _, b) in enumerate(B):
                        p = (I @ c)[:3] - np.array(b[2:5]); d = np.array(b[5:8], float); m = np.maximum(0, (1 / k - d) / 2)
                        if (p >= -m - 1e-6).all() and (p < d + m - 1e-6).all() and (b[7] or plat(A, b, p, k, f)): dedans[(i, j, l)] = (n, p)
        cases = {}
        for (i, j, l), (n, p) in dedans.items():
            I, _, b = B[n]
            if isinstance(b[0], str): cases[(-i - 1, -j - 1, l)] = b[0]; continue
            u, v, _, _, _, w, h, d, mir = b; ouverts = [g for g in ((0, 0, -1), (-1, 0, 0), (1, 0, 0), (0, -1, 0), (0, 0, 1), (0, 1, 0)) if (i + g[0], j + g[1], l + g[2]) not in dedans]
            if not ouverts: continue
            for g in ouverts:
                q = I[:3, :3] @ np.array(g, float); a = int(np.abs(q).argmax()); s = 1 if q[a] > 0 else -1; x, y, z = np.clip(p, [0, 0, 0], [max(w, .01) - .01, max(h, .01) - .01, max(d, .01) - .01])
                if (w, h, d)[a] == 0 and False: continue
                if mir: x = w - x
                if a == 2: s_, t_ = (u + d + (x if s < 0 else 0), v + d + y) if s < 0 else (u + 2 * d + w + (w - x), v + d + y)
                elif a == 0: s_, t_ = (u + d - z - .01 if False else u + (d - z), v + d + y) if s < 0 else (u + d + w + z, v + d + y)
                else: s_, t_ = (u + d + x, v + (d - z)) if s < 0 else (u + d + w + x, v + (d - z))
                if d == 0: s_, t_ = u + x, v + y
                r = .6 / k if d == 0 else max(.02, .5 / k - .5); som = np.zeros(4); np_ = 0; lum = 0
                for aa in (-r, 0, r):
                    for bb in (-r, 0, r):
                        P, Q = int((s_ + aa) * f), int((t_ + bb) * f)
                        if 0 <= P < A.shape[1] and 0 <= Q < A.shape[0] and A[Q, P, 3] > 40: som += A[Q, P]; np_ += 1
                        if E is not None and 0 <= P < E.shape[1] and 0 <= Q < E.shape[0] and E[Q, P, 3] > 40 and E[Q, P, :3].max() > 60: lum += 1
                if np_ < (3 if d == 0 else 1): continue
                cases[(-i - 1, -j - 1, l)] = lueur[1] if lum >= 5 else proche(np.minimum(255, som[:3] / np_ * gain), pal); break
        sortie[nom] = cases
    for nom, (tex, k, pal, ep) in ITEMS.items():
        A = image(tex); cases = {}; pal = PALETTES[pal]; n = round(16 * k)
        for i in range(n):
            for j in range(n):
                c = A[int((j + .5) / k), int((i + .5) / k)]
                if c[3] < 40: continue
                b = 'emerald_block' if c[1] > c[0] else ('raw_gold_block', 'gold_block', 'ochre_froglight[axis=y]')[int(lab(c[:3])[0] > 48) + int(lab(c[:3])[0] > 80)]
                for l in range(ep): cases[(i - n // 2, n - 1 - j, l)] = b
        sortie[nom] = cases
    J = {}
    for nom, c in sortie.items():
        x0, y0, z0 = (min(q[a] for q in c) for a in range(3)); X, Y, Z = (max(q[a] for q in c) - (x0, y0, z0)[a] + 1 for a in range(3)); pal = sorted(set(c.values())); cx = (x0 + x0 + X - 1) / 2
        J[nom] = {'taille': [X, Y, Z], 'x0': -((X - 1) // 2), 'blocs': pal, 'couches': [[''.join(chr(48 + pal.index(c[(x + x0, y + y0, z + z0)])) if (x + x0, y + y0, z + z0) in c else ' ' for x in range(X)) for z in range(Z)] for y in range(Y)]}
        print(f'{nom:10} {X}×{Y}×{Z}  {len(c)} blocs, {len(pal)} sortes')
    json.dump(J, open(FICHIER, 'w'), separators=(',', ':'), ensure_ascii=False)

def statue(b, nom, x, y, z, change=None, fond=99):
    """Pose la statue tournée vers l'entrée : x = axe, y = pieds, z = face avant ; rien au-delà de {fond} blocs de profondeur."""
    s = json.load(open(FICHIER))[nom]
    for j, couche in enumerate(s['couches']):
        for l, ligne in enumerate(couche[:fond]):
            for i, c in enumerate(ligne):
                if c != ' ': v = s['blocs'][ord(c) - 48]; b.p(x + s['x0'] + i, y + j, z + l, (change or {}).get(v, v))
    return s['taille']

if __name__ == '__main__': sculpter()
