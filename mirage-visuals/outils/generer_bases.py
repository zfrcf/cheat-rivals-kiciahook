"""Génère la collection de fausses bases (.schem). Entrée toujours côté z = 0, sol en y = 0."""
import gzip, math, os, random, struct, sys

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'schematics')

def nbt(t, v):
    if t == 1: return struct.pack('>b', v)
    if t == 2: return struct.pack('>h', v)
    if t == 3: return struct.pack('>i', v)
    if t == 7: return struct.pack('>i', len(v)) + bytes(v)
    return b''.join(struct.pack('>bH', k, len(n)) + n.encode() + nbt(k, x) for n, (k, x) in v.items()) + b'\0'

OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}

class B:
    def __init__(s, graine=1): s.m = {}; s.r = random.Random(graine)
    def p(s, x, y, z, b):
        if callable(b): b = b()
        if b is None: return
        if b == 'air': s.m.pop((x, y, z), None)
        else: s.m[(x, y, z)] = 'minecraft:' + b
    def v(s, x, y, z): return (x, y, z) not in s.m
    def boite(s, x0, y0, z0, x1, y1, z1, b):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1): s.p(x, y, z, b)
    def murs(s, x0, y0, z0, x1, y1, z1, b):
        s.boite(x0, y0, z0, x1, y1, z0, b); s.boite(x0, y0, z1, x1, y1, z1, b); s.boite(x0, y0, z0, x0, y1, z1, b); s.boite(x1, y0, z0, x1, y1, z1, b)
    def disque(s, cx, y, cz, r, b, creux=False):
        for x in range(cx - r, cx + r + 1):
            for z in range(cz - r, cz + r + 1):
                d = math.hypot(x - cx, z - cz)
                if d <= r + .3 and (not creux or d > r - .75): s.p(x, y, z, b)
    def melange(s, *l):
        return lambda: s.r.choice(l)
    # ── mobilier ──
    def double(s, x, y, z, f, bloc='chest'):
        """Coffre double occupant x (ou z) et la case suivante, ouvert vers f."""
        dx, dz = (1, 0) if f in ('north', 'south') else (0, 1)
        premier = {'north': 'left', 'south': 'right', 'east': 'left', 'west': 'right'}[f]
        s.p(x, y, z, f'{bloc}[facing={f},type={premier}]')
        s.p(x + dx, y, z + dz, f"{bloc}[facing={f},type={'right' if premier == 'left' else 'left'}]")
    def mur_coffres(s, x, y, z, f, n, h, bloc='chest'):
        """n coffres doubles côte à côte sur h étages ; les rangées sont séparées par une dalle pour que tout s'ouvre."""
        dx, dz = (2, 0) if f in ('north', 'south') else (0, 2)
        for j in range(h):
            for i in range(n): s.double(x + dx * i, y + j, z + dz * i, f, bloc)
    def shulkers(s, x, y, z, n, axe='x', couleurs=('purple', 'magenta', 'black', 'white', 'cyan', 'red', 'lime', 'orange')):
        for i in range(n): s.p(x + (i if axe == 'x' else 0), y, z + (i if axe == 'z' else 0), couleurs[i % len(couleurs)] + '_shulker_box[facing=up]')
    def barils(s, x, y, z, n, h, f, axe='x'):
        for i in range(n):
            for j in range(h): s.p(x + (i if axe == 'x' else 0), y + j, z + (i if axe == 'z' else 0), f'barrel[facing={f}]')
    def porte(s, x, y, z, f, bois='oak', gond='left'):
        for h, q in ((0, 'lower'), (1, 'upper')): s.p(x, y + h, z, f'{bois}_door[facing={f},half={q},hinge={gond}]')
    def escalier(s, x, y, z, f, n, larg, bloc, plein):
        """Monte de n marches vers f."""
        dx, dz = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}[f]
        for i in range(n):
            for k in range(larg):
                a, c = x + dx * i + (k if dx == 0 else 0), z + dz * i + (k if dz == 0 else 0)
                s.p(a, y + i, c, f'{bloc}_stairs[facing={f}]')
                for j in range(i): s.p(a, y + j, c, plein)
                for j in range(1, 4): s.p(a, y + i + j, c, 'air')
    def arbre(s, x, y, z, tronc, feuilles, h=5, r=2):
        for i in range(h): s.p(x, y + i, z, tronc)
        for a in range(-r, r + 1):
            for b in range(-r, r + 1):
                for c in range(-r, r + 1):
                    if a * a + b * b * 1.6 + c * c <= r * r + .8 and s.v(x + a, y + h + b, z + c): s.p(x + a, y + h + b, z + c, feuilles + '[persistent=true]')
    def lit(s, x, y, z, f, c='red'):
        dx, dz = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}[f]
        s.p(x, y, z, f'{c}_bed[facing={f},part=foot]'); s.p(x + dx, y, z + dz, f'{c}_bed[facing={f},part=head]')
    def toit(s, x0, y, z0, x1, z1, bloc, plein, pignon):
        """Toit à deux pans, faîtage selon z."""
        n = 0
        while x0 + n <= x1 - n:
            for z in range(z0 - 1, z1 + 2):
                if x0 + n == x1 - n: s.p(x0 + n, y + n, z, plein)
                else: s.p(x0 + n, y + n, z, f'{bloc}_stairs[facing=east]'); s.p(x1 - n, y + n, z, f'{bloc}_stairs[facing=west]')
            for x in range(x0 + n + 1, x1 - n):
                for z in (z0, z1): s.p(x, y + n, z, pignon)
            n += 1
    def lampes(s, x0, z0, x1, z1, pas, bloc='sea_lantern'):
        """Éclairage encastré dans le sol, là où rien n'est posé dessus."""
        for x in range(x0, x1 + 1, pas):
            for z in range(z0, z1 + 1, pas):
                if s.v(x, 1, z) and (x, 0, z) in s.m: s.p(x, 0, z, bloc)
    def ecrire(s, nom):
        xs, ys, zs = zip(*s.m); x0, y0, z0 = min(xs), min(ys), min(zs)
        W, H, L = max(xs) - x0 + 1, max(ys) - y0 + 1, max(zs) - z0 + 1
        pal = {'minecraft:air': 0}; d = bytearray()
        for y in range(H):
            for z in range(L):
                for x in range(W):
                    v = pal.setdefault(s.m.get((x + x0, y + y0, z + z0), 'minecraft:air'), len(pal))
                    while v > 127: d.append(v & 127 | 128); v >>= 7
                    d.append(v)
        rac = {'Version': (3, 2), 'DataVersion': (3, 4671), 'Width': (2, W), 'Height': (2, H), 'Length': (2, L), 'PaletteMax': (3, len(pal)),
               'Palette': (10, {k: (3, v) for k, v in pal.items()}), 'BlockData': (7, d)}
        with open(os.path.join(R, nom + '.schem'), 'wb') as f: f.write(gzip.compress(struct.pack('>bH', 10, 9) + b'Schematic' + nbt(10, rac), 9, mtime=0))
        cof = sum(any(k in b for k in ('chest[', 'barrel[', 'shulker_box', 'hopper')) for b in s.m.values())
        print(f'{nom:22} {W}×{H}×{L}  {len(s.m):6} blocs  {cof} rangements')

def palais_amethyste():
    b = B(7); M = b.melange(*['stone_bricks'] * 6, 'andesite', 'polished_andesite', 'cracked_stone_bricks')
    for x in range(41):
        for z in range(41):
            u, v = abs(x - 20), abs(z - 20); e = max(u, v)
            b.p(x, 0, z, 'polished_andesite' if u % 6 == 0 or v % 6 == 0 else 'polished_diorite' if (u + v) % 6 == 3 else 'smooth_stone')
            if e == 20:
                k = v if u == 20 else u
                for y in range(1, 24): b.p(x, y, z, 'polished_deepslate' if k in (2, 3, 8, 12, 16) else 'purple_stained_glass' if 3 <= y < (19 if k <= 1 else 14) and (4 <= k <= 7 or k <= 1) else M)
            elif e == 19 and min(u, v) in (3, 9, 15): b.boite(x, 1, z, x, 23, z, 'polished_diorite')
            b.p(x, 25 if e < 17 else 24 - (e - 17), z, 'polished_deepslate' if u % 5 and v % 5 else 'purple_stained_glass')
    for _ in range(26):
        x, z = b.r.choice([(b.r.randint(3, 37), b.r.choice([2, 38])), (b.r.choice([2, 38]), b.r.randint(3, 37))]); y = b.r.randint(7, 20)
        for i in range(-1, 2):
            for j in range(-2, 3):
                for k in range(-1, 2):
                    if abs(i) + abs(j) + abs(k) <= 2 and b.v(x + i, y + j, z + k): b.p(x + i, y + j, z + k, b.melange(*['amethyst_block'] * 4, 'purple_stained_glass'))
    for x in range(16, 25):
        for z in range(16, 25):
            if abs(x - 20) + abs(z - 20) <= 5: b.p(x, 1, z, 'polished_blackstone_bricks')
    b.p(20, 1, 20, 'sea_lantern'); b.p(20, 2, 20, 'beacon')
    for x, z in ((8, 8), (32, 8), (8, 32), (32, 32)):
        b.boite(x, 1, z, x, 3, z, 'polished_deepslate'); b.p(x, 4, z, 'amethyst_block')
        for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)): b.p(x + i, 1, z + k, 'sea_lantern')
    b.mur_coffres(12, 1, 37, 'north', 3, 3); b.mur_coffres(23, 1, 37, 'north', 3, 3)
    b.mur_coffres(3, 1, 13, 'east', 3, 3); b.mur_coffres(37, 1, 13, 'west', 3, 3)
    b.shulkers(18, 1, 26, 5); b.boite(18, 1, 0, 22, 6, 0, 'air')
    b.ecrire('palais_amethyste')

def coffre_fort():
    b = B(2); O = b.melange(*['obsidian'] * 5, 'crying_obsidian')
    b.boite(0, 0, 0, 22, 0, 30, lambda: b.r.choice(['polished_blackstone', 'polished_blackstone_bricks'])); b.murs(0, 1, 0, 22, 8, 30, O); b.boite(0, 9, 0, 22, 9, 30, O)
    b.murs(1, 1, 1, 21, 8, 29, lambda: b.r.choice(['iron_block'] * 3 + ['netherite_block']))
    for z in range(4, 28, 6):
        for x in (6, 16): b.boite(x, 1, z, x, 8, z, 'gilded_blackstone'); b.p(x, 9, z, 'shroomlight')
    b.boite(9, 0, 1, 13, 0, 29, 'gold_block')
    for z in (3, 9, 15, 21): b.mur_coffres(2, 1, z, 'east', 2, 4); b.mur_coffres(20, 1, z, 'west', 2, 4)
    b.boite(7, 1, 25, 15, 1, 28, 'netherite_block'); b.boite(8, 2, 26, 14, 2, 28, 'diamond_block'); b.boite(9, 3, 27, 13, 3, 28, 'emerald_block'); b.p(11, 4, 28, 'beacon')
    for x in (7, 15): b.p(x, 2, 25, 'lantern')
    b.shulkers(8, 1, 8, 7); b.shulkers(8, 1, 14, 7); b.shulkers(8, 1, 20, 7)
    b.boite(8, 1, 0, 14, 6, 1, 'polished_blackstone'); b.boite(10, 1, 0, 12, 4, 1, 'air')
    for x in (9, 13): b.p(x, 3, 0, 'gold_block')
    b.lampes(4, 3, 19, 28, 4, 'ochre_froglight'); b.ecrire('coffre_fort')

def salle_de_stockage():
    b = B(3); W, L = 34, 40
    b.boite(0, 0, 0, W, 0, L, lambda: b.r.choice(['polished_andesite'] * 3 + ['andesite', 'stone_bricks'])); b.murs(0, 1, 0, W, 9, L, 'deepslate_tiles'); b.boite(0, 10, 0, W, 10, L, 'dark_oak_planks')
    for x in range(0, W + 1, 5):
        for z in range(0, L + 1, 5):
            if x in (0, W - 4) or z in (0, L): b.boite(x, 1, z, x, 9, z, 'stripped_dark_oak_log')
    for z in range(5, L, 5): b.boite(1, 9, z, W - 1, 9, z, 'dark_oak_log[axis=x]')
    for x in range(5, W, 6):
        for z in range(5, L, 5): b.p(x, 8, z, 'lantern[hanging=true]')
    for x in (4, 12, 20, 28):  # rayonnages dos à dos
        for z in range(5, 35, 2):
            if z in (19, 21): continue
            for y in range(1, 6): b.double(x, y, z, 'west'); b.double(x + 2, y, z, 'east')
        for z in list(range(5, 19)) + list(range(23, 35)):
            b.boite(x + 1, 1, z, x + 1, 5, z, 'dark_oak_planks'); b.boite(x, 6, z, x + 2, 6, z, 'dark_oak_slab[type=bottom]')
    b.barils(2, 1, L - 1, 13, 4, 'north'); b.barils(19, 1, L - 1, 14, 4, 'north'); b.boite(15, 1, 2, 19, 1, 2, 'crafting_table'); b.shulkers(15, 2, 2, 5)
    b.boite(16, 0, 1, 18, 0, L - 1, 'red_concrete'); b.boite(16, 1, 0, 18, 4, 0, 'air'); b.boite(15, 1, 0, 15, 5, 0, 'stripped_dark_oak_log'); b.boite(19, 1, 0, 19, 5, 0, 'stripped_dark_oak_log')
    b.ecrire('salle_de_stockage')

def ferme_a_spawners():
    b = B(4); W, L = 30, 36
    b.boite(0, 0, 0, W, 0, L, lambda: b.r.choice(['deepslate_tiles', 'polished_deepslate'])); b.murs(0, 1, 0, W, 10, L, lambda: b.r.choice(['deepslate_bricks'] * 5 + ['cracked_deepslate_bricks'])); b.boite(0, 11, 0, W, 11, L, 'deepslate_tiles')
    for x in range(3, W, 6):
        for z in range(4, L, 6): b.p(x, 11, z, 'sea_lantern')
    for x in (4, 10, 18, 24):
        for z in range(6, 32, 4):
            b.boite(x - 1, 1, z - 1, x + 1, 1, z + 1, 'polished_blackstone_slab[type=bottom]'); b.p(x, 1, z, 'gold_block'); b.p(x, 2, z, 'spawner'); b.p(x, 3, z, 'spawner')
    for x in (4, 10, 18, 24):
        for z in range(8, 30, 4): b.p(x, 1, z, 'hopper[facing=down]')
    b.boite(13, 0, 1, 15, 0, L - 1, 'soul_soil')
    for z in range(4, 34, 6):
        for x in (12, 16): b.boite(x, 1, z, x, 2, z, 'polished_blackstone_wall'); b.p(x, 3, z, 'soul_lantern')
    b.mur_coffres(2, 1, L - 1, 'north', 5, 4); b.mur_coffres(17, 1, L - 1, 'north', 5, 4); b.mur_coffres(1, 1, 8, 'east', 10, 2); b.mur_coffres(W - 1, 1, 8, 'west', 10, 2)
    b.boite(12, 1, 0, 16, 5, 0, 'polished_blackstone_bricks'); b.boite(13, 1, 0, 15, 4, 0, 'air')
    b.lampes(3, 3, 28, 34, 4, 'pearlescent_froglight'); b.ecrire('ferme_a_spawners')

def villa_moderne():
    b = B(5)
    b.boite(0, 0, 0, 40, 0, 32, 'grass_block'); b.boite(16, 0, 0, 20, 0, 8, 'smooth_stone')
    b.boite(4, 0, 8, 28, 0, 28, 'light_gray_concrete'); b.murs(4, 1, 8, 28, 5, 28, 'white_concrete'); b.boite(4, 6, 8, 28, 6, 28, 'smooth_quartz')
    for a, c in ((6, 14), (22, 27)): b.boite(a, 2, 8, c, 4, 8, 'light_blue_stained_glass'); b.boite(a, 2, 28, c, 4, 28, 'light_blue_stained_glass')
    b.boite(28, 2, 11, 28, 4, 25, 'light_blue_stained_glass'); b.boite(17, 1, 8, 19, 3, 8, 'air')
    b.boite(10, 6, 12, 28, 6, 28, 'smooth_quartz'); b.murs(10, 7, 14, 28, 11, 28, 'white_concrete'); b.boite(9, 12, 13, 29, 12, 29, 'gray_concrete')
    b.boite(12, 8, 14, 26, 10, 14, 'light_blue_stained_glass'); b.boite(28, 8, 16, 28, 10, 26, 'light_blue_stained_glass'); b.boite(13, 7, 14, 14, 8, 14, 'air')
    b.murs(4, 7, 8, 28, 7, 28, lambda: None)
    for x in range(4, 29): b.p(x, 7, 8, 'white_stained_glass_pane[east=true,west=true]')
    b.boite(16, 0, 9, 20, 0, 27, 'oak_planks'); b.boite(11, 6, 15, 27, 6, 27, 'spruce_planks')
    b.escalier(6, 1, 20, 'south', 6, 2, 'quartz', 'smooth_quartz'); b.boite(6, 6, 20, 7, 6, 25, 'air'); b.boite(6, 6, 26, 9, 6, 27, 'smooth_quartz'); b.boite(10, 7, 26, 10, 9, 27, 'air')
    b.mur_coffres(10, 1, 27, 'north', 8, 3); b.mur_coffres(27, 1, 11, 'west', 3, 2); b.shulkers(12, 7, 27, 14); b.mur_coffres(27, 7, 17, 'west', 4, 2)
    for x, z in ((8, 12), (24, 12), (8, 18), (24, 20), (16, 24)): b.p(x, 6, z, 'sea_lantern'); b.p(x + 4 if x < 24 else x, 12, z + 5 if z < 20 else z, 'sea_lantern')
    b.boite(7, 1, 12, 7, 1, 15, 'quartz_stairs[facing=west]'); b.lit(24, 7, 19, 'north', 'black'); b.lit(25, 7, 19, 'north', 'black'); b.p(12, 1, 12, 'jukebox')
    b.boite(31, 0, 8, 39, 0, 26, 'smooth_quartz'); b.boite(32, 0, 9, 38, 0, 25, 'light_blue_stained_glass')  # piscine : verre, pour ne pas nager à sec
    for z in (9, 17, 25): b.p(35, 0, z, 'sea_lantern')
    for x, z in ((2, 3), (10, 3), (26, 3), (36, 3), (2, 30), (36, 30)): b.arbre(x, 1, z, 'birch_log', 'birch_leaves', 4)
    b.ecrire('villa_moderne')

def chateau():
    b = B(6); M = b.melange(*['stone_bricks'] * 6, 'cracked_stone_bricks', 'mossy_stone_bricks', 'cobblestone'); N = 46
    b.boite(0, 0, 0, N, 0, N, lambda: b.r.choice(['grass_block'] * 4 + ['coarse_dirt'])); b.boite(20, 0, 0, 26, 0, 24, 'gravel')
    for k in range(3): b.murs(4 + k, 1, 4 + k, N - 4 - k, 8, N - 4 - k, M)
    b.boite(7, 9, 7, 7, 9, 7, 'air')
    for x in range(4, N - 3, 2):
        for z in (4, N - 4): b.p(x, 9, z, M); b.p(z, 9, x, M)
    for cx, cz in ((5, 5), (N - 5, 5), (5, N - 5), (N - 5, N - 5)):
        for y in range(1, 15): b.disque(cx, y, cz, 4, M, True)
        b.disque(cx, 0, cz, 4, 'stone_bricks'); b.disque(cx, 8, cz, 3, 'spruce_planks')
        for i in range(6): b.disque(cx, 15 + i, cz, 5 - i, 'dark_oak_planks')
        for a, c in ((4, 0), (-4, 0), (0, 4), (0, -4)): b.boite(cx + a, 11, cz + c, cx + a, 12, cz + c, 'iron_bars')
        for y in (1, 9): b.p(cx, y, cz, 'lantern'); b.double(cx - 1, y, cz + 2, 'north'); b.barils(cx - 1, y, cz - 2, 3, 2, 'south')
        sx, sz = (1 if cx < N / 2 else -1), (1 if cz < N / 2 else -1)
        for y in (1, 2):
            for t in range(1, 5): b.p(cx + sx * t, y, cz + sz * t, 'air'); b.p(cx + sx * t, y, cz + sz * (t - 1), 'air')
    b.boite(12, 0, 24, 34, 0, 39, 'polished_andesite'); b.murs(12, 1, 24, 34, 14, 39, M); b.boite(12, 7, 24, 34, 7, 39, 'spruce_planks'); b.toit(11, 15, 24, 35, 39, 'dark_oak', 'dark_oak_planks', M)
    for x in range(15, 33, 4):
        for y in (3, 10): b.boite(x, y, 24, x, y + 1, 24, 'orange_stained_glass'); b.boite(x, y, 39, x, y + 1, 39, 'orange_stained_glass')
    b.boite(22, 1, 24, 24, 4, 24, 'air'); b.boite(23, 1, 25, 23, 1, 36, 'red_carpet'); b.p(23, 1, 37, 'gold_block'); b.p(23, 2, 37, 'dark_oak_stairs[facing=south]')
    b.escalier(14, 1, 27, 'south', 7, 2, 'spruce', 'spruce_planks'); b.boite(14, 7, 27, 15, 7, 33, 'air'); b.escalier(14, 1, 27, 'south', 7, 2, 'spruce', 'spruce_planks')
    b.mur_coffres(27, 1, 38, 'north', 3, 3); b.mur_coffres(33, 1, 27, 'west', 4, 3); b.mur_coffres(18, 8, 38, 'north', 7, 3); b.mur_coffres(33, 8, 27, 'west', 4, 2); b.shulkers(18, 8, 26, 9)
    for x, z in ((17, 28), (29, 28), (23, 32), (17, 36)): b.p(x, 6, z, 'lantern[hanging=true]'); b.p(x + 2, 8, z, 'lantern')
    b.boite(20, 1, 4, 26, 11, 6, M); b.boite(21, 1, 4, 25, 5, 6, 'air')
    b.disque(23, 1, 16, 3, 'stone_bricks', True); b.disque(23, 1, 16, 2, 'blue_stained_glass'); b.boite(23, 1, 16, 23, 3, 16, 'stone_brick_wall'); b.p(23, 4, 16, 'sea_lantern')
    b.ecrire('chateau')

def temple_cerisier():
    b = B(8)
    b.boite(0, 0, 0, 36, 0, 36, lambda: b.r.choice(['grass_block'] * 5 + ['moss_block'])); b.boite(16, 0, 0, 20, 0, 10, 'polished_andesite')
    b.boite(6, 1, 10, 30, 1, 32, 'stone_bricks'); b.boite(7, 2, 11, 29, 2, 31, 'cherry_planks')
    for x in range(16, 21): b.p(x, 1, 9, 'stone_brick_stairs[facing=south]'); b.p(x, 2, 10, 'stone_brick_stairs[facing=south]')
    b.murs(10, 3, 14, 26, 7, 28, 'white_concrete')
    for x in (10, 14, 18, 22, 26):
        for z in (14, 28): b.boite(x, 3, z, x, 7, z, 'stripped_cherry_log')
    for x in range(11, 26):
        if x % 4 in (0, 1): b.boite(x, 4, 14, x, 6, 14, 'pink_stained_glass'); b.boite(x, 4, 28, x, 6, 28, 'pink_stained_glass')
    b.boite(17, 3, 14, 19, 5, 14, 'air')
    for x in (7, 29):
        for z in range(11, 32, 5): b.boite(x, 3, z, x, 7, z, 'cherry_log')
    for x in range(12, 30, 5): b.boite(x, 3, 31, x, 7, 31, 'cherry_log')
    for k in range(7):
        x0, x1, z0, z1 = 4 + k * 2, 32 - k * 2, 8 + k * 2, 34 - k * 2
        if x0 > x1 or z0 > z1: break
        for i in range(2): b.murs(x0 + i, 8 + k, z0 + i, x1 - i, 8 + k, z1 - i, 'dark_prismarine')
    b.boite(16, 14, 20, 20, 14, 22, 'dark_prismarine'); b.p(18, 15, 21, 'gold_block')
    b.boite(12, 2, 16, 24, 2, 26, 'pink_concrete'); b.boite(17, 3, 25, 19, 3, 26, 'gold_block'); b.p(18, 4, 26, 'amethyst_block')
    b.mur_coffres(11, 3, 16, 'east', 5, 2); b.mur_coffres(25, 3, 16, 'west', 5, 2); b.barils(12, 3, 27, 4, 2, 'north'); b.barils(21, 3, 27, 4, 2, 'north'); b.shulkers(16, 3, 21, 5, couleurs=('pink', 'white', 'magenta'))
    for x, z in ((13, 18), (23, 18), (13, 24), (23, 24)): b.p(x, 7, z, 'lantern[hanging=true]')
    for x, z in ((3, 4), (10, 5), (27, 4), (33, 8), (2, 20), (34, 24), (3, 33), (33, 34)): b.arbre(x, 1, z, 'cherry_log', 'cherry_leaves', 5, 3)
    for x in (14, 22): b.boite(x, 1, 3, x, 6, 3, 'red_concrete')
    b.boite(12, 7, 3, 24, 7, 3, 'red_concrete'); b.boite(13, 5, 3, 23, 5, 3, 'red_concrete')
    b.ecrire('temple_cerisier')

def forteresse_nether():
    b = B(9); M = b.melange(*['polished_blackstone_bricks'] * 6, 'cracked_polished_blackstone_bricks', 'gilded_blackstone')
    b.boite(0, 0, 0, 36, 0, 40, lambda: b.r.choice(['blackstone', 'polished_blackstone', 'nether_bricks', 'magma_block']))
    b.murs(2, 1, 4, 34, 12, 38, M); b.boite(2, 13, 4, 34, 13, 38, 'nether_bricks')
    for x in range(2, 35, 2): b.p(x, 14, 4, M); b.p(x, 14, 38, M)
    for z in range(4, 39, 2): b.p(2, 14, z, M); b.p(34, 14, z, M)
    for x in (2, 34):
        for z in (4, 38):
            b.boite(x - 2, 1, z - 2, x + 2, 17, z + 2, 'red_nether_bricks'); b.boite(x - 1, 1, z - 1, x + 1, 17, z + 1, 'air'); b.boite(x - 2, 18, z - 2, x + 2, 18, z + 2, 'nether_bricks'); b.p(x, 19, z, 'shroomlight')
    b.boite(16, 0, 4, 20, 0, 36, 'crimson_planks'); b.boite(15, 1, 2, 21, 7, 4, M); b.boite(16, 1, 2, 20, 5, 4, 'air')
    for z in range(9, 36, 6):
        for x in (11, 25): b.boite(x, 1, z, x, 12, z, 'basalt[axis=y]'); b.p(x, 4, z, 'shroomlight'); b.p(x, 9, z, 'shroomlight')
    b.boite(5, 0, 8, 7, 0, 34, 'orange_stained_glass'); b.boite(29, 0, 8, 31, 0, 34, 'orange_stained_glass')
    b.mur_coffres(3, 1, 8, 'east', 13, 2); b.mur_coffres(33, 1, 8, 'west', 13, 2); b.mur_coffres(7, 1, 37, 'north', 4, 4); b.mur_coffres(22, 1, 37, 'north', 4, 4)
    b.boite(15, 1, 32, 21, 1, 36, 'netherite_block'); b.boite(17, 2, 34, 19, 2, 36, 'gold_block'); b.boite(16, 2, 36, 20, 7, 36, 'obsidian'); b.boite(17, 3, 36, 19, 6, 36, 'purple_stained_glass')
    b.shulkers(13, 1, 14, 3, couleurs=('red', 'black', 'orange')); b.shulkers(21, 1, 14, 3, couleurs=('red', 'black', 'orange')); b.shulkers(13, 1, 24, 3, couleurs=('red', 'black', 'orange')); b.shulkers(21, 1, 24, 3, couleurs=('red', 'black', 'orange'))
    b.ecrire('forteresse_nether')

def citadelle_end():
    b = B(10)
    b.disque(20, 0, 20, 20, lambda: b.r.choice(['end_stone'] * 3 + ['end_stone_bricks']))
    for y in range(1, 13): b.disque(20, y, 20, 14, 'end_stone_bricks' if y % 4 else 'purpur_block', True)
    b.disque(20, 0, 20, 13, 'purpur_block'); b.disque(20, 13, 20, 15, 'purpur_block')
    for a in range(0, 360, 30):
        x, z = 20 + round(14 * math.cos(math.radians(a))), 20 + round(14 * math.sin(math.radians(a))); b.boite(x, 1, z, x, 15, z, 'purpur_pillar'); b.p(x, 16, z, 'end_rod')
    for a in range(15, 360, 30):
        x, z = 20 + round(14 * math.cos(math.radians(a))), 20 + round(14 * math.sin(math.radians(a))); b.boite(x, 4, z, x, 9, z, 'magenta_stained_glass')
    b.disque(20, 0, 20, 5, 'obsidian'); b.boite(20, 1, 20, 20, 10, 20, 'purpur_pillar'); b.p(20, 11, 20, 'sea_lantern')
    for y in range(14, 30): b.disque(20, y, 20, 5, 'purpur_block' if y % 5 == 0 else 'end_stone_bricks', True)
    b.disque(20, 30, 20, 6, 'purpur_block'); b.p(20, 31, 20, 'dragon_egg')
    for a, f in ((0, 'west'), (180, 'east'), (90, 'north')):
        for k in range(-3, 4, 2):
            x = 20 + round(12 * math.cos(math.radians(a))); z = 20 + round(12 * math.sin(math.radians(a)))
            for y in (1, 2, 3): b.double(x + (k if a == 90 else 0), y, z + (0 if a == 90 else k), f)
    for a in (45, 135, 225, 315):
        x, z = 20 + round(9 * math.cos(math.radians(a))), 20 + round(9 * math.sin(math.radians(a))); b.p(x, 1, z, 'ender_chest[facing=north]'); b.shulkers(x - 1, 1, z + 1, 3); b.p(x, 1, z - 1, 'end_rod')
    b.boite(18, 1, 4, 22, 5, 8, 'air')
    for x in (17, 23): b.boite(x, 1, 5, x, 6, 7, 'purpur_pillar')
    b.boite(18, 6, 5, 22, 6, 7, 'purpur_block'); b.lampes(8, 8, 32, 32, 4, 'pearlescent_froglight'); b.ecrire('citadelle_end')

def bunker():
    b = B(11); M = b.melange(*['deepslate_bricks'] * 4, 'deepslate_tiles', 'cracked_deepslate_bricks')
    def salle(x0, z0, x1, z1, h=5):
        b.boite(x0, 0, z0, x1, 0, z1, 'polished_deepslate'); b.murs(x0, 1, z0, x1, h, z1, M); b.boite(x0, h + 1, z0, x1, h + 1, z1, 'deepslate_tiles')
        for x in range(x0 + 3, x1 - 1, 5):
            for z in range(z0 + 3, z1 - 1, 5): b.p(x, h + 1, z, 'ochre_froglight')
    salle(14, 0, 22, 12); salle(8, 12, 28, 30, 6); salle(0, 14, 8, 28); salle(28, 14, 38, 28); salle(10, 30, 26, 42)
    for x0, z0, x1, z1 in ((17, 0, 19, 0), (17, 12, 19, 12), (8, 20, 8, 22), (28, 20, 28, 22), (17, 30, 19, 30)): b.boite(x0, 1, z0, x1, 3, z1, 'air')
    b.boite(17, 0, 1, 19, 0, 41, 'yellow_concrete'); b.boite(18, 0, 1, 18, 0, 41, 'black_concrete')
    b.mur_coffres(9, 1, 14, 'east', 3, 3); b.mur_coffres(27, 1, 14, 'west', 3, 3); b.mur_coffres(9, 1, 24, 'east', 3, 3); b.mur_coffres(27, 1, 24, 'west', 3, 3)
    b.mur_coffres(1, 1, 15, 'east', 6, 4); b.mur_coffres(2, 1, 27, 'north', 3, 4); b.mur_coffres(37, 1, 15, 'west', 6, 4); b.mur_coffres(29, 1, 27, 'north', 4, 4)
    b.barils(11, 1, 41, 15, 4, 'north'); b.shulkers(11, 1, 32, 8, 'z'); b.shulkers(25, 1, 32, 8, 'z')
    b.boite(14, 1, 20, 22, 1, 20, 'smooth_stone_slab[type=top]'); b.p(15, 2, 20, 'lantern'); b.p(21, 2, 20, 'lantern')
    for z in (3, 7): b.lit(15, 1, z, 'south', 'gray'); b.lit(21, 1, z, 'south', 'gray')
    b.boite(32, 1, 20, 34, 1, 22, 'netherite_block'); b.p(33, 2, 21, 'beacon')
    b.lampes(2, 2, 36, 40, 4, 'ochre_froglight'); b.ecrire('bunker')

def dome_ocean():
    b = B(12); C, Q = 20, 19
    for x in range(2 * C + 1):
        for z in range(2 * C + 1):
            for y in range(0, Q + 2):
                d = math.sqrt((x - C) ** 2 + y * y + (z - C) ** 2)
                if y == 0 and d <= Q + .4: b.p(x, 0, z, lambda: b.r.choice(['prismarine_bricks'] * 3 + ['prismarine']))
                elif y and Q - .6 < d <= Q + .4: b.p(x, y, z, 'dark_prismarine' if abs(x - C) in (0, 9) or abs(z - C) in (0, 9) or y % 8 == 0 else 'light_blue_stained_glass')
    b.disque(C, 0, C, 6, 'dark_prismarine'); b.disque(C, 1, C, 3, 'prismarine_bricks'); b.boite(C, 2, C, C, 6, C, 'sea_lantern'); b.p(C, 7, C, 'conduit')
    for a in range(0, 360, 45):
        x, z = C + round(12 * math.cos(math.radians(a))), C + round(12 * math.sin(math.radians(a)))
        if a == 270: continue
        b.boite(x - 1, 1, z - 1, x + 2, 1, z + 1, 'prismarine_brick_slab[type=bottom]'); b.double(x, 2, z, 'north' if z > C else 'south'); b.double(x, 3, z, 'north' if z > C else 'south'); b.p(x - 1, 2, z, 'sea_lantern')
        for i, k in enumerate(('tube', 'brain', 'bubble', 'fire', 'horn')): b.p(x + b.r.randint(-3, 3), 1, z + b.r.randint(-3, 3), k + '_coral_block') if a % 90 else None
    b.shulkers(C - 3, 1, C + 6, 7, couleurs=('cyan', 'light_blue', 'blue', 'white'))
    b.boite(C - 1, 1, 0, C + 1, 3, 4, 'air')
    for x in (C - 2, C + 2): b.boite(x, 1, 0, x, 4, 4, 'dark_prismarine')
    b.boite(C - 2, 4, 0, C + 2, 4, 4, 'dark_prismarine'); b.boite(C - 1, 0, 0, C + 1, 0, 4, 'prismarine_bricks')
    b.ecrire('dome_ocean')

def tour_de_mage():
    b = B(13); M = b.melange(*['stone_bricks'] * 3, 'cobbled_deepslate', 'mossy_stone_bricks', 'andesite'); C = 12
    b.disque(C, 0, C, 12, lambda: b.r.choice(['grass_block'] * 3 + ['podzol'])); b.boite(C - 1, 0, 0, C + 1, 0, 6, 'gravel')
    for y in range(0, 35): b.disque(C, y, C, 7, M, y > 0)
    for e in (0, 7, 14, 21, 28): b.disque(C, e, C, 6, 'spruce_planks')
    b.disque(C, 34, C, 9, 'dark_oak_planks')
    for i in range(11): b.disque(C, 35 + i, C, max(0, 9 - i), 'purple_concrete' if i % 3 else 'magenta_concrete')
    b.p(C, 46, C, 'amethyst_block')
    marches = [(5, 0, 'south'), (4, 3, 'west'), (3, 4, 'west'), (0, 5, 'west'), (-3, 4, 'west'), (-4, 3, 'north'), (-5, 0, 'north')]
    tour = [(C + round(5 * math.cos(math.radians(a))), C + round(5 * math.sin(math.radians(a)))) for a in range(0, 360, 12)]
    u = [];
    for q in tour:
        if not u or u[-1] != q: u.append(q)
    for i in range(56):  # escalier en colimaçon en dalles : deux dalles par bloc de hauteur
        x, z = u[i % len(u)]; y, h = 1 + i // 2, i % 2
        for t in range(1, 5): b.p(x, y + t, z, 'air')
        b.p(x, y, z, f"spruce_slab[type={'top' if h else 'bottom'}]")
    for e in (0, 7, 14, 21, 28):
        b.boite(C - 1, e + 1, C - 2, C + 1, e + 2, C - 2, 'bookshelf'); b.p(C, e + 5, C, 'lantern[hanging=true]'); b.p(C, e + 6, C, 'spruce_planks') if e < 28 else None
        b.double(C - 1, e + 1, C, 'south'); b.double(C - 1, e + 2, C, 'south'); b.barils(C + 2, e + 1, C - 1, 2, 2, 'east', 'z'); b.p(C - 2, e + 1, C, 'purple_shulker_box[facing=up]')
        for a in (45, 135, 225, 315):
            x, z = C + round(7 * math.cos(math.radians(a))), C + round(7 * math.sin(math.radians(a))); b.boite(x, e + 3, z, x, e + 4, z, 'purple_stained_glass')
    b.p(C, 29, C + 2, 'enchanting_table'); b.boite(C - 1, 1, C - 8, C + 1, 3, C - 6, 'air'); b.boite(C - 1, 4, C - 7, C + 1, 4, C - 7, 'stripped_dark_oak_log[axis=x]')
    b.ecrire('tour_de_mage')

def chalet():
    b = B(14)
    b.boite(0, 0, 0, 30, 0, 34, lambda: b.r.choice(['snow_block'] * 4 + ['grass_block'])); b.boite(13, 0, 0, 17, 0, 8, 'spruce_planks')
    b.boite(5, 0, 8, 25, 0, 28, 'cobblestone'); b.boite(6, 0, 9, 24, 0, 27, 'spruce_planks'); b.murs(5, 1, 8, 25, 2, 28, 'cobblestone'); b.murs(5, 3, 8, 25, 6, 28, 'spruce_planks')
    for x in (5, 12, 18, 25):
        for z in (8, 28): b.boite(x, 1, z, x, 6, z, 'stripped_spruce_log')
    for z in range(8, 29, 5):
        for x in (5, 25): b.boite(x, 1, z, x, 6, z, 'stripped_spruce_log')
    b.toit(4, 7, 8, 26, 28, 'dark_oak', 'dark_oak_planks', 'spruce_planks')
    b.boite(6, 7, 9, 24, 7, 27, lambda: 'spruce_planks'); b.boite(13, 7, 13, 17, 7, 22, 'air')
    for x in range(12, 19): b.p(x, 8, 12, 'spruce_fence[east=true,west=true]')
    for a, c in ((7, 10), (20, 23)): b.boite(a, 3, 8, c, 5, 8, 'glass'); b.boite(a, 3, 28, c, 5, 28, 'glass')
    b.boite(12, 9, 8, 18, 12, 8, 'glass'); b.boite(12, 9, 28, 18, 12, 28, 'glass')
    b.porte(14, 1, 8, 'south', 'spruce', 'right'); b.porte(15, 1, 8, 'south', 'spruce', 'left')
    b.boite(22, 1, 17, 24, 3, 19, 'bricks'); b.boite(22, 1, 18, 23, 2, 18, 'air'); b.p(23, 1, 18, 'campfire[lit=true]'); b.boite(24, 4, 17, 24, 6, 19, 'bricks')
    b.escalier(6, 1, 13, 'south', 7, 1, 'spruce', 'spruce_planks'); b.boite(6, 7, 13, 6, 7, 19, 'air'); b.escalier(6, 1, 13, 'south', 7, 1, 'spruce', 'spruce_planks')
    b.mur_coffres(9, 1, 27, 'north', 5, 3); b.barils(19, 1, 27, 5, 3, 'north'); b.mur_coffres(24, 1, 10, 'west', 3, 2); b.double(20, 8, 26, 'north'); b.double(9, 8, 26, 'north'); b.shulkers(11, 8, 26, 9)
    b.lit(9, 8, 11, 'north'); b.lit(21, 8, 11, 'north')
    for x, z in ((9, 13), (21, 13), (9, 23), (21, 23)): b.p(x, 6, z, 'lantern[hanging=true]')
    for x, z, h in ((2, 4, 7), (8, 3, 6), (23, 3, 8), (28, 6, 6), (28, 31, 8), (2, 31, 7)):
        b.boite(x, 1, z, x, h, z, 'spruce_log')
        for k in range(h - 1): b.disque(x, 3 + k, z, max(0, 2 - k // 2 if k % 2 == 0 else 1 if k < 5 else 0), lambda: 'spruce_leaves[persistent=true]')
        b.boite(x, 1, z, x, h - 1, z, 'spruce_log'); b.p(x, h + 1, z, 'spruce_leaves[persistent=true]')
    b.ecrire('chalet')

def pyramide():
    b = B(15); N = 44
    for k in range(23):
        b.murs(k, k, k, N - k, k, N - k, lambda: b.r.choice(['sandstone'] * 3 + ['smooth_sandstone', 'cut_sandstone']))
        if k and k < 22: b.murs(k + 1, k, k + 1, N - k - 1, k, N - k - 1, 'sandstone')
    b.boite(0, 0, 0, N, 0, N, lambda: b.r.choice(['smooth_sandstone', 'cut_sandstone'])); b.p(22, 22, 22, 'gold_block')
    b.boite(21, 0, 0, 23, 0, 40, 'orange_terracotta'); b.boite(20, 1, 0, 24, 5, 7, 'cut_sandstone'); b.boite(21, 1, 0, 23, 4, 8, 'air')
    for z in range(12, 36, 6):
        for x in (14, 30): b.boite(x, 1, z, x, 9, z, 'chiseled_sandstone'); b.p(x, 5, z, 'ochre_froglight'); b.p(x, 9, z, 'gold_block')
    b.boite(17, 1, 32, 27, 1, 37, 'cut_sandstone'); b.boite(18, 2, 33, 26, 2, 36, 'gold_block'); b.boite(20, 3, 34, 24, 3, 36, 'lapis_block'); b.p(22, 4, 35, 'beacon')
    for x in range(20, 25): b.p(x, 1, 31, 'sandstone_stairs[facing=south]')
    b.mur_coffres(6, 1, 12, 'east', 8, 3); b.mur_coffres(38, 1, 12, 'west', 8, 3); b.mur_coffres(8, 1, 37, 'north', 4, 3); b.mur_coffres(29, 1, 37, 'north', 4, 3)
    b.barils(16, 1, 13, 1, 3, 'south'); b.barils(28, 1, 13, 1, 3, 'south'); b.shulkers(18, 1, 28, 3, couleurs=('yellow', 'orange', 'white')); b.shulkers(24, 1, 28, 3, couleurs=('yellow', 'orange', 'white'))
    b.ecrire('pyramide')

def usine_cuivre():
    b = B(16); W, L = 38, 34
    b.boite(0, 0, 0, W, 0, L, lambda: b.r.choice(['tuff_bricks'] * 3 + ['polished_tuff'])); b.murs(0, 1, 0, W, 3, L, 'tuff_bricks'); b.murs(0, 4, 0, W, 11, L, lambda: b.r.choice(['waxed_cut_copper'] * 2 + ['waxed_exposed_cut_copper']))
    for x in range(3, W - 2, 5): b.boite(x, 5, 0, x + 2, 9, 0, 'tinted_glass'); b.boite(x, 5, L, x + 2, 9, L, 'orange_stained_glass')
    b.boite(0, 12, 0, W, 12, L, 'waxed_oxidized_cut_copper'); b.boite(3, 12, 3, W - 3, 12, L - 3, 'waxed_weathered_cut_copper')
    for x in range(4, W, 6):
        for z in range(4, L, 6): b.p(x, 12, z, 'waxed_copper_bulb[lit=true]')
    for x, z in ((6, 26), (32, 26)):
        for y in range(1, 20): b.disque(x, y, z, 3, 'waxed_copper_block' if y % 4 else 'waxed_oxidized_copper', y < 19)
    for z in (6, 12, 18):
        b.boite(11, 1, z, 27, 1, z, 'waxed_chiseled_copper'); b.shulkers(12, 2, z, 15, couleurs=('orange', 'cyan', 'brown'))
    b.mur_coffres(1, 1, 3, 'east', 8, 3, 'waxed_copper_chest'); b.mur_coffres(W - 1, 1, 3, 'west', 8, 3, 'waxed_exposed_copper_chest'); b.mur_coffres(11, 1, L - 1, 'north', 8, 4)
    for x in range(12, 27, 3): b.p(x, 1, 24, 'hopper[facing=down]'); b.p(x, 2, 24, 'dropper[facing=down]'); b.p(x + 1, 1, 24, 'dispenser[facing=north]')
    b.boite(16, 1, 0, 22, 7, 0, 'tuff_bricks'); b.boite(17, 1, 0, 21, 5, 0, 'air'); b.boite(18, 0, 1, 20, 0, L - 2, 'polished_tuff')
    b.lampes(3, 3, 35, 31, 4, 'ochre_froglight'); b.ecrire('usine_cuivre')

BASES = [palais_amethyste, coffre_fort, salle_de_stockage, ferme_a_spawners, villa_moderne, chateau, temple_cerisier, forteresse_nether, citadelle_end, bunker, dome_ocean, tour_de_mage, chalet, pyramide, usine_cuivre]
if __name__ == '__main__':
    os.makedirs(R, exist_ok=True)
    for f in BASES: f()
    with open(os.path.join(R, 'liste.txt'), 'w') as f: f.write('\n'.join(x.__name__ for x in BASES) + '\n')
