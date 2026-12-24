"""Génère toutes les ressources originales de Mirage : textures, sons, musiques, schematic d'exemple."""
import math, random, json, os, subprocess, struct, gzip, io, wave, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
R = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
A = os.path.join(R, 'assets', 'mirage')
def d(*p):
    q = os.path.join(A, *p); os.makedirs(os.path.dirname(q), exist_ok=True); return q

# ───────── Sprites arrondis (blancs, teintés en jeu) ─────────
def arrondi(nom, taille, rayon, bord=None, affiche=None):
    s = 8; n = taille * s
    im = Image.new('L', (n, n), 0); g = ImageDraw.Draw(im)
    g.rounded_rectangle((0, 0, n - 1, n - 1), rayon * s, fill=255)
    if bord: g.rounded_rectangle((bord * s, bord * s, n - 1 - bord * s, n - 1 - bord * s), (rayon - bord) * s, fill=0)
    a = im.resize((taille, taille), Image.LANCZOS)
    out = Image.new('RGBA', (taille, taille), (255, 255, 255, 0)); out.putalpha(a)
    p = d('textures', 'gui', 'sprites', nom + '.png'); out.save(p)
    f = affiche or taille
    json.dump({"gui": {"scaling": {"type": "nine_slice", "width": f, "height": f, "border": max(1, round(rayon * f / taille))}}}, open(p + '.mcmeta', 'w'))
arrondi('panneau', 64, 20, affiche=32)
arrondi('panneau_bord', 64, 20, 2, affiche=32)
arrondi('carte', 48, 10, affiche=24)
arrondi('carte_bord', 48, 10, 2, affiche=24)
def disque(nom, n):
    im = Image.new('L', (n * 8, n * 8), 0); ImageDraw.Draw(im).ellipse((0, 0, n * 8 - 1, n * 8 - 1), fill=255)
    o = Image.new('RGBA', (n, n), (255, 255, 255, 0)); o.putalpha(im.resize((n, n), Image.LANCZOS)); o.save(d('textures', 'gui', 'sprites', nom + '.png'))
disque('disque', 32)
def pilule():
    w, h = 80, 40; im = Image.new('L', (w * 8, h * 8), 0); ImageDraw.Draw(im).rounded_rectangle((0, 0, w * 8 - 1, h * 8 - 1), h * 4, fill=255)
    o = Image.new('RGBA', (w, h), (255, 255, 255, 0)); o.putalpha(im.resize((w, h), Image.LANCZOS)); o.save(d('textures', 'gui', 'sprites', 'pilule.png'))
pilule()
# ───────── Icônes du tableau de statistiques (pixel art 8×8, original) ─────────
ICONES = {
    'argent': ({'#': '#3BFF5E', 'o': '#17A834'}, ['...##...', '.######.', '##.##...', '.#####..', '...##.##', '.######.', '...oo...', '........']),
    'eclats': ({'#': '#A92BFF', 'o': '#6D10B8', '+': '#E2A6FF'}, ['...++...', '..+##o..', '.+####o.', '+######o', '+######o', '.#####o.', '..###o..', '...oo...']),
    'eliminations': ({'#': '#FF3B3B', 'o': '#A81616', '+': '#FFA0A0'}, ['......++', '.....+##', '....+##.', '#..+##..', '##+##...', '.###....', 'oo##....', 'oo.##...']),
    'morts': ({'#': '#FF9A2E', 'o': '#7A3A00'}, ['.######.', '########', '#oo##oo#', '#oo##oo#', '########', '.##oo##.', '.######.', '.#.##.#.']),
    'temps': ({'#': '#FFE23B', 'o': '#FFF6B0'}, ['.######.', '##....##', '#..o...#', '#..o...#', '#..ooo.#', '#......#', '##....##', '.######.']),
    'equipe': ({'#': '#4FE3FF', 'o': '#C9D3DA'}, ['o###....', 'o######.', 'o#######', 'o######.', 'o###....', 'o.......', 'o.......', 'o.......']),
    'region': ({'#': '#4F8BFF', 'o': '#3BD46A'}, ['..####..', '.#oo###.', '#ooo##o#', '##oo#oo#', '###o#oo#', '####o###', '.##oo##.', '..####..']),
}
for nom, (couleurs, lignes) in ICONES.items():
    im = Image.new('RGBA', (8, 8), (0, 0, 0, 0))
    for y, l in enumerate(lignes):
        for x, k in enumerate(l):
            if k != '.': im.putpixel((x, y), tuple(int(couleurs[k][i:i + 2], 16) for i in (1, 3, 5)) + (255,))
    im.save(d('textures', 'gui', 'sprites', 'stat', nom + '.png'))

def logo():
    n = 512; o = Image.new('RGBA', (n, n), (0, 0, 0, 0)); g = ImageDraw.Draw(o)
    # Une « oasis renversée » : soleil et son reflet déformé
    g.ellipse((8, 8, n - 8, n - 8), fill=(24, 18, 32, 255), outline=(255, 201, 107, 255), width=18)
    g.pieslice((136, 110, 376, 350), 180, 360, fill=(255, 201, 107, 255))
    for i, (w, a) in enumerate([(300, 255), (236, 210), (180, 165), (120, 120), (64, 80)]):
        y = 250 + i * 34; g.rounded_rectangle((256 - w / 2, y, 256 + w / 2, y + 16), 8, fill=(255, 201, 107, a))
    o = o.resize((128, 128), Image.LANCZOS); o.save(d('textures', 'gui', 'sprites', 'logo.png')); o.save(d('icon.png'))
logo()

# ───────── Fonds illustrés (blancs + alpha) ─────────
N = 1024
def enregistre(nom, a):
    a = a.resize((512, 512), Image.LANCZOS); o = Image.new('RGBA', (512, 512), (255, 255, 255, 0)); o.putalpha(a); o.save(d('textures', 'gui', nom + '.png'))
def arbre(nom, feuille, graine):
    random.seed(graine); im = Image.new('L', (N, N), 0); g = ImageDraw.Draw(im); bouts = []
    def br(x, y, ang, l, ep):
        for _ in range(int(l / 8)):
            ang += random.uniform(-.13, .13); x2, y2 = x + 8 * math.cos(ang), y + 8 * math.sin(ang)
            g.line((x, y, x2, y2), fill=170, width=max(1, int(ep))); g.ellipse((x2 - ep / 2, y2 - ep / 2, x2 + ep / 2, y2 + ep / 2), fill=170); x, y = x2, y2; ep *= .985
            if ep < 7: bouts.append((x, y))
        if ep > 2.2:
            for s in ((-.5, .45) if random.random() < .7 else (-.75, -.1, .6)): br(x, y, ang + s + random.uniform(-.15, .15), l * .76, ep * .66)
    br(N * .93, N + 10, -math.pi / 2 - .28, 260, 40)
    for x, y in bouts:
        for _ in range(2 if feuille == 'erable' else 1):
            if random.random() < .5: continue
            cx, cy = x + random.gauss(0, 20), y + random.gauss(0, 20); r = random.uniform(9, 22); t = random.uniform(0, 6.3); v = random.randint(120, 255)
            if feuille == 'erable':
                p = [(cx + r * k * math.cos(t + i * math.pi / 5), cy + r * k * math.sin(t + i * math.pi / 5)) for i in range(10) for k in [(1.15 if i % 2 == 0 else .42)]]; g.polygon(p, fill=v)
            else:
                for i in range(5):
                    b = t + i * 2 * math.pi / 5; px, py = cx + r * .55 * math.cos(b), cy + r * .55 * math.sin(b); g.ellipse((px - r * .42, py - r * .42, px + r * .42, py + r * .42), fill=v)
    enregistre(nom, im)
arbre('fond_erable', 'erable', 4); arbre('fond_cerisier', 'fleur', 11)
def cristaux():
    random.seed(3); im = Image.new('L', (N, N), 0); g = ImageDraw.Draw(im)
    for _ in range(46):
        cx = random.choice([random.uniform(0, N), random.uniform(N * .6, N)]); b = -math.pi / 2 + random.gauss(0, .42); l = random.uniform(130, 460); w = random.uniform(22, 60); y0 = N + 20
        ux, uy = math.cos(b), math.sin(b); nx, ny = -uy, ux; q = lambda t, s: (cx + ux * l * t + nx * w * s, y0 + uy * l * t + ny * w * s)
        v = random.randint(60, 130); g.polygon([q(0, -.5), q(.82, -.5), q(1, 0), q(.0, 0)], fill=v); g.polygon([q(0, 0), q(1, 0), q(.82, .5), q(0, .5)], fill=min(255, v + 80))
    enregistre('fond_cristaux', im)
cristaux()
def vagues():
    yy, xx = np.mgrid[0:N, 0:N].astype(float); a = np.zeros((N, N))
    for i in range(7):
        y = N * (.35 + i * .1) + 38 * np.sin(xx / 120 + i * 1.3) + 18 * np.sin(xx / 47 + i * 2.1); a = np.maximum(a, np.exp(-((yy - y) / 5) ** 2) * (110 + i * 20)); a = np.maximum(a, np.where(yy > y, 10 + i * 9, 0))
    enregistre('fond_vagues', Image.fromarray(np.clip(a, 0, 255).astype('uint8')))
vagues()
def aurore():
    yy, xx = np.mgrid[0:N, 0:N].astype(float); a = np.zeros((N, N))
    for i in range(4):
        c = N * (.28 + .14 * i) + 90 * np.sin(xx / 170 + i * 1.7) + 40 * np.sin(xx / 61 + i); t = (c - yy); a += np.where(t > 0, np.exp(-t / 210), np.exp(t / 12)) * (70 + 30 * np.sin(xx / 13 + i))
    enregistre('fond_aurore', Image.fromarray(np.clip(a, 0, 255).astype('uint8')))
aurore()

# ───────── Voiture de sport (dessin original) : carrosserie teintable + détails ─────────
def voiture():
    W, H = 1600, 640; c = Image.new('RGBA', (W, H), (0, 0, 0, 0)); g = ImageDraw.Draw(c)
    corps = [(60, 430), (70, 350), (150, 300), (420, 262), (640, 150), (860, 120), (1080, 150), (1330, 262), (1500, 300), (1545, 360), (1540, 440), (1480, 470), (120, 470)]
    g.polygon(corps, fill=(225, 225, 225, 255)); g.polygon([(70, 350), (150, 300), (420, 262), (1330, 262), (1500, 300), (1520, 330), (420, 320)], fill=(255, 255, 255, 255))
    g.polygon([(500, 400), (1080, 380), (1140, 440), (520, 450)], fill=(165, 165, 165, 255)); g.polygon([(1370, 200), (1540, 190), (1550, 212), (1390, 226)], fill=(210, 210, 210, 255)); g.polygon([(1430, 212), (1460, 212), (1450, 290), (1425, 285)], fill=(150, 150, 150, 255))
    k = Image.new('RGBA', (W, H), (0, 0, 0, 0)); h = ImageDraw.Draw(k)
    h.polygon([(470, 262), (655, 168), (820, 146), (820, 262)], fill=(22, 26, 36, 255)); h.polygon([(842, 262), (842, 145), (1060, 168), (1210, 262)], fill=(22, 26, 36, 255)); h.polygon([(520, 256), (660, 180), (700, 174), (590, 256)], fill=(90, 110, 140, 160))
    h.polygon([(95, 330), (260, 300), (230, 335), (100, 350)], fill=(255, 250, 220, 255)); h.polygon([(1490, 318), (1535, 345), (1535, 362), (1470, 340)], fill=(255, 50, 50, 255)); h.polygon([(60, 440), (1540, 440), (1480, 482), (110, 482)], fill=(18, 18, 22, 255)); h.polygon([(1090, 330), (1200, 310), (1180, 380), (1110, 390)], fill=(18, 18, 22, 255))
    for cx in (345, 1290):
        h.ellipse((cx - 112, 460 - 112, cx + 112, 460 + 112), fill=(14, 14, 17, 255)); h.ellipse((cx - 78, 382, cx + 78, 538), fill=(70, 72, 80, 255)); h.ellipse((cx - 66, 394, cx + 66, 526), fill=(26, 27, 32, 255))
        for i in range(5):
            b = i * 2 * math.pi / 5 + .3; h.line((cx, 460, cx + 70 * math.cos(b), 460 + 70 * math.sin(b)), fill=(200, 204, 214, 255), width=16)
        h.ellipse((cx - 14, 446, cx + 14, 474), fill=(230, 180, 60, 255))
    for im, n in ((c, 'voiture_corps'), (k, 'voiture_details')): im.resize((400, 160), Image.LANCZOS).save(d('textures', 'gui', n + '.png'))
voiture()

# ───────── Sons ─────────
SR = 44100
def ogg(nom, x, q=3):
    x = np.clip(x, -1, 1); w = '/tmp/_mirage.wav' if os.name != 'nt' else '_mirage.wav'
    with wave.open(w, 'wb') as f: f.setnchannels(1); f.setsampwidth(2); f.setframerate(SR); f.writeframes((x * 32000).astype('<i2').tobytes())
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', w, '-c:a', 'libvorbis', '-q:a', str(q), d('sounds', nom + '.ogg')], check=True); os.remove(w)
t = np.arange(int(SR * .22)) / SR; ogg('goutte', .6 * np.sin(2 * np.pi * (620 * t + 2600 * t * t)) * np.exp(-t * 26))
t = np.arange(int(SR * .16)) / SR; ogg('bulle', .6 * np.sin(2 * np.pi * (300 * t + 3800 * t * t)) * np.sin(np.pi * t / .16) ** 2)
t = np.arange(int(SR * .6)) / SR; ogg('cristal', sum(.22 * np.sin(2 * np.pi * f * t) * np.exp(-t * k) for f, k in ((1760, 9), (2637, 12), (3520, 15), (5274, 22))))
def musique(nom, bpm, accords, arp, seed):
    random.seed(seed); rng = np.random.default_rng(seed); T = 60 / bpm; L = int(SR * T * 4 * len(accords)) ; x = np.zeros(L + SR * 3)
    def pose(i, s): x[i:i + len(s)] += s[:len(x) - i]
    hz = lambda m: 440 * 2 ** ((m - 69) / 12)
    for b, ac in enumerate(accords):
        i0 = int(b * 4 * T * SR); t = np.arange(int(4.3 * T * SR)) / SR; env = np.minimum(t / .5, 1) * np.minimum((t[-1] - t) / .5, 1)
        for m in ac: pose(i0, .045 * env * (np.sin(2 * np.pi * hz(m) * t) + .5 * np.sin(2 * np.pi * hz(m) * 1.004 * t) + .22 * np.sin(4 * np.pi * hz(m) * t)))
        for k in (0, 1.5, 2.5):
            t2 = np.arange(int(.9 * T * SR)) / SR; f = hz(ac[0] - 12); pose(i0 + int(k * T * SR), .2 * np.sin(2 * np.pi * f * t2) * np.exp(-t2 * 3))
        for k in range(8):
            if random.random() < arp:
                t3 = np.arange(int(.8 * SR)) / SR; f = hz(random.choice(ac) + 12 * random.choice((1, 2))); pose(i0 + int(k * T / 2 * SR), .07 * np.sin(2 * np.pi * f * t3 + 1.5 * np.sin(4 * np.pi * f * t3) * np.exp(-t3 * 8)) * np.exp(-t3 * 5))
            t4 = np.arange(int(.05 * SR)) / SR; pose(i0 + int((k + (.12 if k % 2 else 0)) * T / 2 * SR), .03 * rng.standard_normal(len(t4)) * np.exp(-t4 * 90))
        for k in (0, 2):
            t5 = np.arange(int(.25 * SR)) / SR; pose(i0 + int(k * T * SR), .4 * np.sin(2 * np.pi * (45 * t5 + 9 * (1 - np.exp(-t5 * 30)) / 3)) * np.exp(-t5 * 14))
        for k in (1, 3):
            t6 = np.arange(int(.16 * SR)) / SR; pose(i0 + int(k * T * SR), .09 * rng.standard_normal(len(t6)) * np.exp(-t6 * 28))
    x[:SR * 3] += x[L:L + SR * 3]; x = x[:L]; ogg(nom, .8 * x / np.max(np.abs(x)), 2)
Am, F, C, G, Dm, Em = (57, 60, 64, 67), (53, 57, 60, 64), (48, 55, 60, 64), (55, 59, 62, 66), (50, 57, 60, 65), (52, 59, 62, 67)
musique('oasis', 78, [Am, F, C, G] * 3, .55, 1); musique('dunes', 92, [Dm, Am, F, C] * 3, .75, 2); musique('minuit', 68, [Em, C, Am, Em] * 3, .4, 3)
S = {n: {"sounds": ["mirage:" + n]} for n in ('goutte', 'bulle', 'cristal')}
S.update({n: {"sounds": [{"name": "mirage:" + n, "stream": True}]} for n in ('oasis', 'dunes', 'minuit')}); json.dump(S, open(d('sounds.json'), 'w'), indent=1)

# ───────── Schematic d'exemple (Sponge v2) : palais d'améthyste ─────────
def nbt(tag, v):
    if tag == 1: return struct.pack('>b', v)
    if tag == 2: return struct.pack('>h', v)
    if tag == 3: return struct.pack('>i', v)
    if tag == 7: return struct.pack('>i', len(v)) + bytes(v)
    if tag == 10: return b''.join(struct.pack('>bH', k, len(n)) + n.encode() + nbt(k, x) for n, (k, x) in v.items()) + b'\0'
def palais():
    W, H, L = 41, 26, 41; m = {}; P = lambda x, y, z, b: m.__setitem__((x, y, z), 'minecraft:' + b) if 0 <= x < W and 0 <= y < H and 0 <= z < L else None; r = random.Random(7)
    pierre = lambda: r.choice(['stone_bricks'] * 6 + ['andesite', 'polished_andesite', 'cracked_stone_bricks'])
    for x in range(W):
        for z in range(L):
            u = abs(x - 20); v = abs(z - 20); P(x, 0, z, 'polished_andesite' if (u % 6 == 0 or v % 6 == 0) else ('polished_diorite' if (u + v) % 6 == 3 else 'smooth_stone'))
            if max(u, v) == 20:
                for y in range(1, 24): P(x, y, z, pierre())
                k = v if u == 20 else u
                if 4 <= k <= 7 or k <= 1:
                    for y in range(3, 19 if k <= 1 else 14): P(x, y, z, 'purple_stained_glass')
                if k in (2, 3, 8, 12, 16):
                    for y in range(1, 24): P(x, y, z, 'polished_deepslate')
            elif max(u, v) == 19 and (min(u, v) in (3, 9, 15)):
                for y in range(1, 24): P(x, y, z, 'polished_diorite' if y % 8 else 'chiseled_stone_bricks')
            if max(u, v) <= 20:
                h = 24 - max(0, max(u, v) - 17); P(x, 25 if max(u, v) < 17 else h, z, 'polished_deepslate' if (u % 5 and v % 5) else 'purple_stained_glass')
    for s in range(26):
        x, z = r.choice([(r.randint(3, 37), r.choice([2, 38])), (r.choice([2, 38]), r.randint(3, 37))]); y = r.randint(7, 20)
        for dx in (-1, 0, 1):
            for dy in (-2, -1, 0, 1, 2):
                for dz in (-1, 0, 1):
                    if abs(dx) + abs(dy) + abs(dz) <= 2 and (x + dx, y + dy, z + dz) not in m: P(x + dx, y + dy, z + dz, 'amethyst_block' if r.random() < .8 else 'purple_stained_glass')
    for x in range(17, 24):
        for z in range(17, 24):
            if abs(x - 20) + abs(z - 20) <= 4: P(x, 1, z, 'polished_blackstone_bricks')
    P(20, 1, 20, 'sea_lantern'); P(20, 2, 20, 'purple_stained_glass')
    for x, z in ((8, 8), (32, 8), (8, 32), (32, 32)):
        for y in range(1, 5): P(x, y, z, 'amethyst_block' if y == 4 else 'polished_deepslate')
        for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)): P(x + a, 1, z + b, 'sea_lantern')
    for x in range(18, 23):
        for y in range(1, 7): P(x, y, 0, 'air')
    pal = {'minecraft:air': 0}; data = bytearray()
    for y in range(H):
        for z in range(L):
            for x in range(W): data.append(pal.setdefault(m.get((x, y, z), 'minecraft:air'), len(pal)))
    root = {'Version': (3, 2), 'DataVersion': (3, 4671), 'Width': (2, W), 'Height': (2, H), 'Length': (2, L), 'PaletteMax': (3, len(pal)), 'Palette': (10, {k: (3, v) for k, v in pal.items()}), 'BlockData': (7, data)}
    os.makedirs(os.path.join(R, 'schematics'), exist_ok=True)
    with gzip.open(os.path.join(R, 'schematics', 'palais_amethyste.schem'), 'wb') as f: f.write(struct.pack('>bH', 10, 9) + b'Schematic' + nbt(10, root))
palais()
