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
        verifier_escaliers(s, nom)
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
        verifier_acces(s, nom)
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
    b.barils(2, 1, L - 1, 13, 4, 'north'); b.barils(19, 1, L - 1, 14, 4, 'north'); b.boite(8, 1, 1, 12, 1, 1, 'crafting_table'); b.shulkers(8, 2, 1, 5); b.shulkers(22, 1, 1, 5)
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
        for y in range(1, 15): b.disque(cx, y, cz, 3, 'air')
        b.disque(cx, 0, cz, 4, 'stone_bricks'); b.disque(cx, 8, cz, 3, 'spruce_planks')
        for i in range(6): b.disque(cx, 15 + i, cz, 5 - i, 'dark_oak_planks')
        for a, c in ((4, 0), (-4, 0), (0, 4), (0, -4)): b.boite(cx + a, 11, cz + c, cx + a, 12, cz + c, 'iron_bars')
        for y in (1, 9): b.p(cx, y, cz, 'lantern'); b.double(cx - 1, y, cz + 2, 'north'); b.barils(cx - 1, y, cz - 2, 3, 2, 'south')
        sx, sz = (1 if cx < N / 2 else -1), (1 if cz < N / 2 else -1)
        for y in range(1, 9): b.p(cx - 3 * sx, y, cz, f"ladder[facing={'east' if sx > 0 else 'west'}]")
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
    tour = [(C + round(5 * math.cos(math.radians(a))), C + round(5 * math.sin(math.radians(a)))) for a in range(0, 360, 4)]
    u = []
    for q in tour:
        if u and u[-1] == q: continue
        if u and u[-1][0] != q[0] and u[-1][1] != q[1]: u.append((u[-1][0], q[1]) if math.hypot(u[-1][0] - C, q[1] - C) > math.hypot(q[0] - C, u[-1][1] - C) else (q[0], u[-1][1]))
        u.append(q)
    if u[0][0] != u[-1][0] and u[0][1] != u[-1][1]: u.append((u[-1][0], u[0][1]))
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

def base_gilded():
    """Grande nef en blackstone dorée : allée d'or, arches, bas-côtés de coffres, mezzanines et trésor."""
    b = B(17); W, L, C = 48, 60, 24
    M = b.melange(*['polished_blackstone_bricks'] * 4, 'cracked_polished_blackstone_bricks', *['gilded_blackstone'] * 3)
    for x in range(W + 1):
        for z in range(L + 1):
            u = abs(x - C)
            b.p(x, 0, z, 'shroomlight' if (u == 3 and z % 4 == 2) or (u == 9 and z % 8 == 0) else 'gold_block' if u == 3 or (u < 3 and z % 8 == 0) else 'polished_blackstone' if u < 3 else 'gilded_blackstone' if (u + z) % 8 == 0 or (u - z) % 8 == 0 else 'polished_blackstone_bricks')
    b.murs(0, 1, 0, W, 14, L, M); b.murs(0, 14, 0, W, 14, L, 'chiseled_polished_blackstone')
    # Voûte de la nef et toits des bas-côtés
    for z in range(L + 1):
        cote = 'gilded_blackstone' if z % 8 == 4 else None
        for x in range(0, 13): b.p(x, 14 + x // 4, z, cote or 'polished_blackstone_bricks'); b.p(W - x, 14 + x // 4, z, cote or 'polished_blackstone_bricks')
        for u in range(0, 13):
            h = 18 + round(math.sqrt(max(0, 1 - (u / 12.6) ** 2)) * 10)
            suivant = 18 + round(math.sqrt(max(0, 1 - (min(u + 1, 12.6) / 12.6) ** 2)) * 10)
            for y in range(16 if u == 12 else min(h, suivant + 1), h + 1):
                for x in (C - u, C + u): b.p(x, y, z, cote or ('shroomlight' if u in (0, 7) and z % 8 == 0 else 'orange_stained_glass' if u in (4, 5) and z % 8 in (0, 1, 7) else M))
        if z in (0, L):
            for u in range(0, 13):
                for y in range(15, 18 + round(math.sqrt(max(0, 1 - (u / 12.6) ** 2)) * 10)):
                    for x in (C - u, C + u): b.p(x, y, z, 'orange_stained_glass' if u * u + (y - 20) ** 2 <= 17 else 'gold_block' if u * u + (y - 20) ** 2 <= 27 else M)
            for x in list(range(0, 12)) + list(range(W - 11, W + 1)):
                for y in range(14, 14 + min(x, W - x) // 4 + 1): b.p(x, y, z, M)
    # Piliers, arches et mezzanines
    for z in range(4, L, 8):
        for x in (12, W - 12):
            b.boite(x - 1, 1, z - 1, x + 1, 1, z + 1, 'chiseled_polished_blackstone'); b.boite(x, 2, z, x, 18, z, 'gilded_blackstone')
            for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)): b.boite(x + i, 2, z + k, x + i, 17, z + k, 'gilded_blackstone'); b.p(x + i, 6, z + k, 'shroomlight'); b.p(x + i, 13, z + k, 'shroomlight'); b.p(x + i, 5, z + k, 'gold_block'); b.p(x + i, 7, z + k, 'gold_block')
    for g in (0, 1):
        X = lambda x: x if g == 0 else W - x
        for z in range(1, L):
            for x in range(1, 12): b.p(X(x), 8, z, 'gilded_blackstone' if x == 11 else 'polished_blackstone')
            if z % 8 != 4: b.p(X(11), 9, z, 'polished_blackstone_wall' if z % 8 == 0 else 'polished_blackstone_brick_wall')
        for z in range(4, L, 8): b.p(X(6), 8, z, 'shroomlight'); b.p(X(6), 0, z, 'shroomlight'); b.p(X(8), 0, z + 4 if z < L - 4 else z, 'shroomlight'); b.p(X(8), 8, z + 4 if z < L - 4 else z, 'shroomlight'); b.p(X(3), 15 - 1, z, 'shroomlight')
        f = 'east' if g == 0 else 'west'
        for z in range(6, 48, 8):
            b.mur_coffres(X(1), 1, z, f, 3, 4); b.mur_coffres(X(1), 9, z, f, 3, 3)
            b.boite(X(1), 1, z - 1, X(1), 6, z - 1, 'gold_block'); b.boite(X(1), 5, z, X(1), 5, z + 5, 'polished_blackstone_slab[type=bottom]')
    # Escaliers vers les mezzanines, au fond
    for x0 in (4, W - 5):
        b.escalier(x0, 1, 49, 'south', 8, 2, 'polished_blackstone_brick', 'polished_blackstone_bricks'); b.boite(x0, 8, 49, x0 + 1, 8, 55, 'air')
        b.escalier(x0, 1, 49, 'south', 8, 2, 'polished_blackstone_brick', 'polished_blackstone_bricks')
    # Trésor
    b.boite(C - 8, 1, 48, C + 8, 1, 58, 'polished_blackstone_bricks'); b.boite(C - 6, 2, 50, C + 6, 2, 58, 'gilded_blackstone'); b.boite(C - 4, 3, 52, C + 4, 3, 58, 'gold_block')
    for z, y in ((47, 1), (49, 2), (51, 3)):
        for x in range(C - 3, C + 4): b.p(x, y, z, 'polished_blackstone_brick_stairs[facing=south]')
    b.boite(C - 1, 4, 55, C + 1, 4, 57, 'netherite_block'); b.p(C, 5, 56, 'beacon')
    for x in (C - 4, C + 4): b.boite(x, 4, 53, x, 7, 53, 'gilded_blackstone'); b.p(x, 8, 53, 'shroomlight')
    b.mur_coffres(C - 6, 2, 59, 'north', 6, 4); b.boite(C - 8, 2, 48, C - 8, 3, 58, 'raw_gold_block'); b.boite(C + 8, 2, 48, C + 8, 3, 58, 'raw_gold_block')
    # Spawners et shulkers le long de l'allée
    for z in range(8, 46, 8):
        for u in (7, -7):
            b.boite(C + u - 1, 1, z - 1, C + u + 1, 1, z + 1, 'gold_block'); b.p(C + u, 2, z, 'spawner'); b.p(C + u, 3, z, 'spawner'); b.shulkers(C + u - 1, 1, z + 3, 3, couleurs=('yellow', 'black', 'orange'))
    # Lustres
    for z in range(8, L - 4, 16):
        b.boite(C, 21, z, C, 27, z, 'iron_chain[axis=y]'); b.boite(C - 2, 20, z, C + 2, 20, z, 'gold_block'); b.boite(C, 20, z - 2, C, 20, z + 2, 'gold_block'); b.p(C, 20, z, 'shroomlight')
        for i, k in ((2, 0), (-2, 0), (0, 2), (0, -2)): b.p(C + i, 19, z + k, 'lantern[hanging=true]')
    # Portail
    b.boite(C - 5, 1, 0, C + 5, 10, 0, 'gilded_blackstone'); b.boite(C - 4, 1, 0, C + 4, 9, 0, 'gold_block')
    for u in range(4):
        for x in (C - u, C + u): b.boite(x, 1, 0, x, 8 - u, 0, 'air')
    b.boite(C - 5, 0, -4, C + 5, 0, -1, 'polished_blackstone'); b.boite(C - 3, 0, -4, C + 3, 0, -1, 'gilded_blackstone')
    for x in (C - 5, C + 5): b.boite(x, 1, -4, x, 4, -4, 'polished_blackstone_brick_wall'); b.p(x, 5, -4, 'shroomlight')
    b.ecrire('base_gilded')

def base_copper():
    """Rotonde de cuivre : dôme qui s'oxyde vers le haut, réacteur central, deux étages de coffres et deux ailes."""
    b = B(18); C, R0 = 32, 22
    AGES = ['', 'exposed_', 'weathered_', 'oxidized_']
    def cu(n, piece): return 'waxed_' + AGES[max(0, min(3, n))] + piece
    def age(y): return lambda: cu(int(y / 9 + b.r.random() * .9), 'cut_copper')
    def cercle(r, y, bloc, creux=True): b.disque(C, y, C, r, bloc, creux)
    for x in range(C - R0, C + R0 + 1):
        for z in range(C - R0, C + R0 + 1):
            d = math.hypot(x - C, z - C)
            if d <= R0 + .3: b.p(x, 0, z, 'waxed_copper_block' if round(d) in (7, 14, 20) else 'waxed_chiseled_copper' if x == C or z == C else 'polished_tuff' if round(d) % 2 else 'tuff_bricks')
    for y in range(1, 15): cercle(R0, y, 'tuff_bricks' if y < 3 else age(y))
    # Dôme
    for y in range(0, R0 + 2):
        for x in range(C - R0 - 1, C + R0 + 2):
            for z in range(C - R0 - 1, C + R0 + 2):
                d = math.sqrt((x - C) ** 2 + (y * 1.25) ** 2 + (z - C) ** 2)
                if R0 - .75 < d <= R0 + .35:
                    a = math.degrees(math.atan2(z - C, x - C)) % 45
                    b.p(x, 14 + y, z, cu(3, 'copper') if a < 4 or a > 41 or y % 6 == 0 else 'light_blue_stained_glass' if y < 11 else age(14 + y))
    for a in range(0, 360, 45):
        if a == 270: continue
        x, z = C + round(R0 * math.cos(math.radians(a + 22.5))), C + round(R0 * math.sin(math.radians(a + 22.5)))
        b.boite(x, 4, z, x, 6, z, 'orange_stained_glass'); b.boite(x, 10, z, x, 12, z, 'orange_stained_glass')
    # Galerie du premier étage
    for x in range(C - R0, C + R0 + 1):
        for z in range(C - R0, C + R0 + 1):
            d = math.hypot(x - C, z - C)
            if 15 <= d < R0 - .6: b.p(x, 7, z, 'waxed_copper_grate' if int(d) == 17 else 'waxed_cut_copper')
            if 14.4 <= d < 15.4: b.p(x, 7, z, 'waxed_copper_block'); b.p(x, 8, z, 'tuff_brick_wall')
    for a in range(0, 360, 30):
        x, z = C + round(15 * math.cos(math.radians(a))), C + round(15 * math.sin(math.radians(a)))
        if a != 270: b.boite(x, 1, z, x, 6, z, 'waxed_chiseled_copper' if a % 60 else 'waxed_copper_block'); b.p(x, 4, z, 'waxed_copper_bulb[lit=true]')
        b.p(x, 8, z, 'waxed_copper_bulb[lit=true]')
    # Réacteur central
    cercle(6, 1, 'waxed_cut_copper', False); cercle(4, 2, 'waxed_exposed_cut_copper', False)
    for y in range(3, 24): cercle(2, y, 'waxed_copper_grate' if y % 5 else 'waxed_copper_block'); b.p(C, y, C, 'pearlescent_froglight' if y % 2 else 'verdant_froglight')
    for y in (8, 13, 18): cercle(4, y, cu(y // 6, 'cut_copper'))
    for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for y in (8, 13, 18): b.p(C + 3 * i, y, C + 3 * k, 'waxed_copper_block')
    b.boite(C, 24, C, C, 31, C, cu(3, 'copper')); b.p(C, max(y for x, y, z in b.m if x == C and z == C) + 1, C, 'waxed_oxidized_lightning_rod[facing=up]')
    # Coffres contre le mur, sur les deux niveaux
    for y0, h in ((1, 4), (8, 3)):
        for k in (-9, -6, 5, 8):
            for y in range(y0, y0 + h):
                b.double(C - 19, y, C + k, 'east', 'waxed_copper_chest'); b.double(C + 19, y, C + k, 'west', 'waxed_exposed_copper_chest')
                b.double(C + k, y, C + 19, 'north', 'waxed_weathered_copper_chest')
                if y0 == 8 or abs(k) > 5: b.double(C + k, y, C - 19, 'south', 'waxed_oxidized_copper_chest')
    for a in (45, 135, 225, 315):
        x, z = C + round(10.5 * math.cos(math.radians(a))), C + round(10.5 * math.sin(math.radians(a)))
        b.boite(x - 1, 1, z - 1, x + 1, 1, z + 1, 'waxed_chiseled_copper'); b.p(x, 2, z, 'spawner'); b.p(x, 3, z, 'spawner')
        for i in (-1, 1): b.p(x + i, 2, z, 'orange_shulker_box[facing=up]'); b.p(x, 2, z + i, 'cyan_shulker_box[facing=up]')
    # Escaliers de part et d'autre de l'entrée du fond
    for x0 in (C - 12, C + 11):
        b.escalier(x0, 1, C + 2, 'south', 7, 2, 'waxed_cut_copper', 'waxed_cut_copper'); b.boite(x0, 7, C + 2, x0 + 1, 7, C + 7, 'air')
        b.escalier(x0, 1, C + 2, 'south', 7, 2, 'waxed_cut_copper', 'waxed_cut_copper')
        for z in range(C + 8, C + 14): b.p(x0, 7, z, 'waxed_cut_copper'); b.p(x0 + 1, 7, z, 'waxed_cut_copper')
        for z in range(C + 8, C + 14):
            for x in (x0, x0 + 1): b.boite(x, 8, z, x, 10, z, 'air')
    # Ailes de stockage à gauche et à droite
    for g in (0, 1):
        x0, x1 = (0, C - R0 + 1) if g == 0 else (C + R0 - 1, 2 * C)
        if g == 0: x0 = -4
        else: x1 = 2 * C + 4
        b.boite(x0, 0, C - 5, x1, 0, C + 5, 'polished_tuff'); b.boite(x0, 0, C, x1, 0, C, 'waxed_chiseled_copper')
        for x in range(x0, x1 + 1):
            for y in range(1, 9):
                for z in (C - 5, C + 5): b.p(x, y, z, 'waxed_copper_block' if (x - x0) % 5 == 0 else age(y * 2))
            for z in range(C - 5, C + 6): b.p(x, 9, z, cu(3 if abs(z - C) > 3 else 2, 'cut_copper'))
            if (x - x0) % 5 == 2: b.p(x, 9, C, 'waxed_copper_bulb[lit=true]')
        m = x0 if g == 0 else x1
        b.boite(m, 1, C - 4, m, 8, C + 4, 'waxed_oxidized_cut_copper'); b.boite(m, 3, C - 2, m, 6, C + 2, 'orange_stained_glass')
        o = C - R0 if g == 0 else C + R0
        for x in range(o - 2, o + 3): b.boite(x, 1, C - 2, x, 4, C + 2, 'air')
        a0 = x0 + 1 if g == 0 else x1 - 10
        b.mur_coffres(a0, 1, C - 4, 'south', 5, 5, 'waxed_copper_chest'); b.mur_coffres(a0, 1, C + 4, 'north', 5, 5, 'waxed_oxidized_copper_chest')
        b.barils(m + (1 if g == 0 else -1), 1, C - 2, 5, 2, 'east' if g == 0 else 'west', 'z')
    # Entrée
    e = C - R0
    b.boite(C - 4, 1, e - 3, C + 4, 8, e + 2, 'waxed_cut_copper'); b.boite(C - 4, 9, e - 3, C + 4, 9, e + 2, 'waxed_oxidized_cut_copper'); b.boite(C - 2, 1, e - 3, C + 2, 6, e + 2, 'air')
    b.boite(C - 4, 0, e - 6, C + 4, 0, e, 'polished_tuff'); b.boite(C - 1, 0, e - 6, C + 1, 0, e, 'waxed_chiseled_copper')
    for x in (C - 3, C + 3): b.p(x, 5, e - 3, 'waxed_copper_bulb[lit=true]'); b.p(x, 10, e - 3, 'waxed_oxidized_lightning_rod[facing=up]')
    b.ecrire('base_copper')

BASES = [base_gilded, base_copper, palais_amethyste, coffre_fort, salle_de_stockage, ferme_a_spawners, villa_moderne, chateau, temple_cerisier, forteresse_nether, citadelle_end, bunker, dome_ocean, tour_de_mage, chalet, pyramide, usine_cuivre]
def verifier_escaliers(b, nom):
    """Chaque marche doit laisser la place de passer et mener à la suivante ou à un palier."""
    PAS = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
    libre = lambda q: q not in b.m or any(k in b.m[q] for k in ('carpet', 'lantern'))
    for (x, y, z), v in b.m.items():
        if 'stairs[facing=' not in v or 'dark_oak' in v or 'quartz_stairs[facing=west]' in v: continue
        dx, dz = PAS[v.split('facing=')[1].rstrip(']')]
        if not (libre((x, y + 1, z)) and libre((x, y + 2, z))): print('  passage bouché', nom, (x, y, z), v)
        elif libre((x + dx, y + 1, z + dz)) and libre((x + dx, y, z + dz)): print('  marche dans le vide', nom, (x, y, z), v)

RANGE = ('chest[', 'barrel[', 'shulker_box', 'hopper', 'dropper', 'dispenser')
def verifier_acces(b, nom):
    """Parcourt la base à pied depuis l'entrée (saut d'un bloc) et compte les rangements à portée."""
    import collections
    dur = lambda x, y, z: (x, y, z) in b.m and not any(k in b.m[(x, y, z)].split('[')[0].split(':')[1] for k in ('carpet', '_door', 'ladder'))
    haut = lambda x, y, z: any(k in b.m.get((x, y, z), '') for k in ('wall', 'fence'))
    xs, ys, zs = zip(*b.m); z0, z1 = min(zs), max(zs)
    debout = lambda x, y, z: not dur(x, y, z) and not dur(x, y + 1, z) and (dur(x, y - 1, z) or y == 1 or 'ladder' in b.m.get((x, y, z), '')) and not haut(x, y - 1, z)
    vus, file = set(), collections.deque()
    for x in range((min(xs) + max(xs)) // 2 - 1, (min(xs) + max(xs)) // 2 + 2): file.append((x, 1, z0 - 1)); vus.add((x, 1, z0 - 1))
    while file:
        x, y, z = file.popleft()
        if 'ladder' in b.m.get((x, y, z), '') and not dur(x, y + 1, z) and not dur(x, y + 2, z) and 'ladder' in b.m.get((x, y + 1, z), '') and (x, y + 1, z) not in vus: vus.add((x, y + 1, z)); file.append((x, y + 1, z))
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, c = x + dx, z + dz
            if not (min(xs) <= a <= max(xs) and z0 <= c <= z1): continue
            for dy in (0, 1, -1, -2, -3):
                q = (a, y + dy, c)
                if y + dy < 1 or q in vus or not debout(*q): continue
                if dy == 1 and dur(x, y + 2, z): continue
                if dy < 0 and (dur(a, y, c) or dur(a, y + 1, c)): continue
                vus.add(q); file.append(q)
                break
    tous = [k for k, v in b.m.items() if any(t in v for t in RANGE)]
    portee = [k for k in tous if any((k[0] + i, k[1] + j, k[2] + n) in vus for i in range(-3, 4) for j in range(-4, 3) for n in range(-3, 4))]
    print(f'  accès : {len(vus)} cases, {len(portee)}/{len(tous)} rangements à portée' + ('' if len(portee) == len(tous) else '  <-- inaccessibles, ex. ' + str(sorted(set(tous) - set(portee))[:3])))

if __name__ == '__main__':
    os.makedirs(R, exist_ok=True)
    for f in BASES: f()
    with open(os.path.join(R, 'liste.txt'), 'w') as f: f.write('\n'.join(x.__name__ for x in BASES) + '\n')
