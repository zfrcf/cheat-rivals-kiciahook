"""Les 17 grandes bases : un extérieur soigné, une salle de stockage façon DonutSMP et un auto regear dans chacune."""
from schem import *
from stashs import pal, nef, rosace, niches_garnies, entree, fond, chapelle

NOMS = ('base_gilded', 'base_copper', 'palais_amethyste', 'coffre_fort', 'salle_de_stockage', 'ferme_a_spawners', 'villa_moderne', 'chateau', 'temple_cerisier', 'forteresse_nether', 'citadelle_end', 'bunker', 'dome_ocean', 'tour_de_mage', 'chalet', 'pyramide', 'usine_cuivre')

def mur_double(b, x0, z0, x1, z1, y0, y1, ext, inte):
    """Murs de deux blocs : parement extérieur et parement intérieur."""
    b.murs(x0, y0, z0, x1, y1, z1, ext); b.murs(x0 + 1, y0, z0 + 1, x1 - 1, y1, z1 - 1, inte)

def crypte(b, P, L, ox, oy, oz, q=0, **k):
    """Salle de stockage souterraine, entrée en (ox, oz), orientée par q quarts de tour."""
    v = b.vue(ox, oy, oz, q); gr = k.pop('gradins', ((1, None),)); bois = k.pop('bois', P['bois']); poste = k.pop('station', True)
    D, qq = nef(v, P, L, gradins=gr, **k)
    v.D, v.q_ = D, qq
    for a, c in gr: niches_garnies(v, P, a - 1, L - 7 if c is None else c, D, k.get('etages', 3) + 1, bois=bois)
    if poste:
        v.station(0, L - 3, P)
        for x in range(-D + 1, D):
            if v.v(x, 1, L - 1): v.boite(x, 1, L - 1, x, 4, L - 1, P['mur'])
    # fond extérieur : la roche, pour que rien ne soit visible derrière les vitraux
    return v

def descente(b, x, y, z, f, n, larg, bloc, plein, voute, lampe='lantern[hanging=true]'):
    """Escalier couvert qui descend de n marches vers f, depuis le sol y (case de la première marche : y)."""
    dx, dz = PAS[f]; px, pz = abs(dz), abs(dx)
    for i in range(n + 1):
        cx, cz, cy = x + dx * i, z + dz * i, y - i
        for k in range(-1, larg + 1):
            a, c = cx + px * k, cz + pz * k; bord = k in (-1, larg)
            for h in range(-1, 5):
                if bord: b.p(a, cy + h, c, plein) if cy + h <= y else None
                elif h == -1: b.p(a, cy + h, c, plein)
                elif h == 0 and i < n: b.p(a, cy, c, f'{bloc}_stairs[facing={OPP[f]}]')
                elif h == 4: b.p(a, cy + h, c, voute) if cy + h <= y else None
                else: b.p(a, cy + h, c, 'air')
        if i % 4 == 3 and cy + 3 < y: b.p(cx + px * (larg // 2), cy + 3, cz + pz * (larg // 2), lampe)

def canape(b, x, z, f, n, bloc='smooth_quartz'):
    """Banquette de n places tournée vers f."""
    dx, dz = (1, 0) if f in ('north', 'south') else (0, 1)
    for i in range(n): b.p(x + dx * i, 1, z + dz * i, f'{bloc}_stairs[facing={OPP[f]}]')
    b.decoratifs = getattr(b, 'decoratifs', set()) | {(x + dx * i, 1, z + dz * i) for i in range(n)}

def table(b, x, z, larg=1, long=2, bois='dark_oak'):
    for i in range(larg):
        for k in range(long): b.p(x + i, 1, z + k, f'{bois}_fence' if (i, k) in ((0, 0), (larg - 1, long - 1)) else 'air'); b.p(x + i, 2, z + k, f'{bois}_pressure_plate' if (i, k) in ((0, 0), (larg - 1, long - 1)) else f'{bois}_trapdoor[half=bottom,facing=north,open=false]')

def terrain(b, x0, z0, x1, z1, sol, herbe):
    b.boite(x0, 0, z0, x1, 0, z1, sol)
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1): b.p(x, 1, z, b.r.choice(herbe))

# ───────── Villa ─────────
def villa_moderne():
    b = B(5); W, Z = 23, 64
    terrain(b, -W, 0, W, Z, 'grass_block', ['short_grass'] + [None] * 9)
    for z in range(0, 12):
        for x in range(-2, 3): b.p(x, 0, z, 'smooth_quartz' if abs(x) == 2 else 'light_gray_concrete' if z % 3 else 'sea_lantern' if x == 0 else 'light_gray_concrete'); b.p(x, 1, z, 'air')
    for sx in (-1, 1):   # haies et bacs le long de l'allée
        for z in range(1, 11): b.p(sx * 3, 1, z, 'azalea_leaves[persistent=true]' if z % 4 else 'flowering_azalea_leaves[persistent=true]')
    for x in range(-W, W + 1):
        for z in (0, Z): b.p(x, 1, z, 'oak_leaves[persistent=true]') if abs(x) > 3 or z else None
    for z in range(0, Z + 1):
        for x in (-W, W): b.p(x, 1, z, 'oak_leaves[persistent=true]')
    x0, x1, z0, z1 = -16, 11, 12, 30
    b.boite(x0 - 1, 0, z0 - 1, x1 + 1, 0, z1 + 5, 'smooth_quartz'); b.boite(x0 - 1, 1, z0 - 1, x1 + 1, 1, z1 + 5, 'air'); b.boite(x0, 0, z0, x1, 0, z1, 'light_gray_concrete'); b.boite(-7, 0, z0 + 1, 7, 0, z1 - 1, 'oak_planks')
    b.murs(x0, 1, z0, x1, 5, z1, 'white_concrete'); b.boite(x0 - 1, 6, z0 - 1, x1 + 1, 6, z1 + 1, 'smooth_quartz'); b.boite(x0 + 1, 6, z0 + 1, x1 - 1, 6, z1 - 1, 'stripped_birch_log[axis=x]')
    for a, c in ((-14, -6), (5, 10)): b.boite(a, 1, z0, c, 5, z0, 'glass')
    b.boite(-4, 1, z0, 3, 5, z0, 'stripped_dark_oak_log[axis=y]'); b.boite(-1, 1, z0, 1, 3, z0, 'air')
    b.boite(-9, 1, z1, 9, 5, z1, 'glass'); b.boite(3, 1, z1, 5, 3, z1, 'air')
    for z in range(z0 + 3, z1 - 2): b.boite(x1, 2, z, x1, 4, z, 'glass') if z % 5 else None
    # Étage en porte-à-faux, terrasse, bandeau lumineux
    X0, X1, Z0, Z1 = -5, 19, 14, 28
    b.boite(X0 - 1, 6, Z0 - 2, X1 + 1, 6, Z1 + 1, 'smooth_quartz'); b.murs(X0, 7, Z0, X1, 11, Z1, 'white_concrete'); b.boite(X0 - 1, 12, Z0 - 2, X1 + 1, 12, Z1 + 1, 'gray_concrete'); b.boite(X0 + 1, 12, Z0 + 1, X1 - 1, 12, Z1 - 1, 'white_concrete')
    b.boite(X0 + 2, 8, Z0, X1 - 2, 10, Z0, 'glass'); b.boite(X1, 7, Z0 + 2, X1, 11, Z1 - 2, 'glass'); b.boite(X0, 7, Z0 + 3, X0, 11, Z0 + 9, 'stripped_dark_oak_log[axis=y]'); b.boite(X0, 7, Z0 + 5, X0, 9, Z0 + 6, 'air'); b.boite(2, 8, Z1, 14, 10, Z1, 'glass')
    for x in range(X0, X1 + 1, 4): b.p(x, 12, Z0 - 1, 'sea_lantern'); b.p(x, 6, Z0 - 1, 'sea_lantern')
    b.boite(X1 - 1, 1, 15, X1 - 1, 5, 15, 'gray_concrete'); b.boite(X1 - 1, 1, 27, X1 - 1, 5, 27, 'gray_concrete')
    for x in range(x0 - 1, X0 - 1):
        for z in range(z0 - 1, z1 + 2):
            b.p(x, 6, z, 'spruce_planks' if x0 <= x and z0 <= z <= z1 else 'smooth_quartz')
            if x == x0 - 1 or z in (z0 - 1, z1 + 1): b.p(x, 7, z, f"glass_pane[{'north=true,south=true' if x == x0 - 1 else 'east=true,west=true'}]")
    for x, z in ((-14, 14), (-14, 27), (-9, 27)): b.p(x, 7, z, 'smooth_quartz'); b.p(x, 8, z, 'flowering_azalea')
    canape(b.vue(0, 6, 0), -13, 19, 'east', 4); b.p(-10, 7, 20, 'campfire[lit=true]')
    b.escalier(9, 1, 15, 'south', 6, 2, 'smooth_quartz', 'smooth_quartz'); b.boite(9, 6, 15, 10, 6, 20, 'air'); b.escalier(9, 1, 15, 'south', 6, 2, 'smooth_quartz', 'smooth_quartz'); b.boite(8, 7, 15, 8, 7, 20, 'glass_pane[north=true,south=true]')
    # Salon, cuisine, bureau, chambre
    b.boite(-3, 1, 27, 3, 5, 27, 'black_concrete'); b.boite(-2, 2, 27, 2, 4, 27, 'sea_lantern'); b.boite(-2, 2, 26, 2, 4, 26, 'light_blue_stained_glass'); b.boite(-3, 1, 26, 3, 1, 26, 'smooth_quartz_slab[type=bottom]'); b.boite(-3, 1, 28, 3, 5, 28, 'white_concrete')
    canape(b, -3, 20, 'south', 7, 'smooth_quartz'); canape(b, -5, 21, 'east', 3, 'smooth_quartz'); b.boite(-3, 1, 21, 3, 1, 24, 'light_gray_carpet'); table(b, -1, 23, 3, 1)
    for i, k in enumerate(('smoker[facing=west]', 'barrel[facing=west]', 'water_cauldron[level=3]', 'barrel[facing=west]', 'smoker[facing=west]')): b.p(10, 1, 23 + i, k)
    for z in range(23, 28): b.p(10, 4, z, 'barrel[facing=west]'); b.p(7, 1, z, 'smooth_quartz_slab[type=top]' if z % 2 else 'smooth_quartz')
    for x in (-6, 6):
        for z in (15, 18): b.p(x, 1, z, 'smooth_quartz'); b.p(x, 2, z, 'potted_flowering_azalea_bush')
    for x, z in ((-12, 16), (-12, 24), (0, 15), (0, 24), (6, 19), (6, 27)): b.p(x, 6, z, 'ochre_froglight[axis=y]')
    for x in range(-2, 17, 6):
        for z in (18, 24): b.p(x, 12, z, 'sea_lantern')
    v = b.vue(0, 6, 0)
    v.lit(14, 1, 25, 'south', 'gray'); v.lit(15, 1, 25, 'south', 'gray'); v.p(13, 1, 26, 'barrel[facing=up]'); v.p(16, 1, 26, 'barrel[facing=up]'); v.p(13, 2, 26, 'lantern'); v.p(16, 2, 26, 'lantern'); v.boite(12, 1, 22, 17, 1, 24, 'white_carpet')
    v.boite(1, 1, 27, 6, 1, 27, 'dark_oak_slab[type=top]'); v.p(3, 1, 26, 'dark_oak_stairs[facing=north]'); v.boite(-1, 0, 16, 7, 0, 26, 'oak_planks')
    for x in (12, 14, 16): v.armure(x, 1, 16, 'south', ('diamond', 'silence'), ailes=x == 14)
    for i in range(6): v.cadre(1 + i, 3, 27, 'north')
    for z in range(16, 27, 2): v.cadre(-4, 3, z, 'east') if z > 23 else None
    # Jardin : piscine éclairée, transats, arbres
    b.boite(-9, 0, 37, 9, 0, 55, 'smooth_quartz'); b.boite(-9, 1, 37, 9, 1, 55, 'air'); b.boite(-7, -2, 39, 7, -2, 53, 'light_blue_concrete'); b.boite(-8, -2, 38, 8, 0, 54, lambda: None)
    for x in range(-8, 9):
        for z in range(38, 55):
            e = max(abs(x), abs(z - 46)) == 8
            for y in (-1, 0): b.p(x, y, z, 'smooth_quartz' if e else 'water[level=0]')
            if not e: b.p(x, -2, z, 'sea_lantern' if x % 5 == 0 and z % 5 == 1 else 'light_blue_concrete')
    for sx in (-1, 1):
        for z in (40, 44, 48, 52): b.p(sx * 11, 1, z, f"smooth_quartz_stairs[facing={'east' if sx > 0 else 'west'}]"); b.p(sx * 10, 1, z, 'smooth_quartz_slab[type=bottom]')
        for z in (6, 34, 58): b.arbre(sx * 16, 1, z, 'birch_log[axis=y]', 'birch_leaves', 5, 3)
        for z in range(37, 56, 6): b.p(sx * 14, 1, z, 'smooth_quartz'); b.p(sx * 14, 2, z, 'sea_lantern')
    b.decoratifs = getattr(b, 'decoratifs', set()) | {(sx * 11, 1, z) for sx in (-1, 1) for z in (40, 44, 48, 52)}
    # Le secret : derrière la bibliothèque, l'escalier du stash
    P = pal(sol=lambda u, z: 'black_concrete' if u == 1 or z % 5 == 0 and u == 3 else 'white_concrete' if u == 3 else 'light_gray_concrete', vitre='light_blue_stained_glass', lampe='sea_lantern', marche='smooth_quartz', marche_esc='smooth_quartz', rebord='black_concrete', mur='white_concrete', pilier='black_concrete', fond='gray_concrete',
            vitrail='light_blue_stained_glass', voute='white_concrete', nervure='black_concrete', lanterne='sea_lantern', chaine=0, accent='black_concrete', machine='white_concrete', dalle='sea_lantern', dalle_bord='black_concrete', dalle_slab='smooth_quartz_slab[type=bottom]', bois='birch', encre='black', niche='sea_lantern', boites=('light_blue', 'white', 'black'),
            armure=lambda: dict(garniture=('diamond', b.r.choice(['silence', 'flow', 'bolt'])), ailes=b.r.random() < .4))
    b.boite(-15, 1, 13, -8, 5, 13, 'bookshelf') if False else None
    b.boite(-15, 1, 13, -15, 5, 29, 'white_concrete'); b.boite(-9, 1, 16, -9, 5, 29, 'bookshelf'); b.boite(-14, 1, 16, -10, 5, 16, 'bookshelf'); b.boite(-13, 1, 16, -11, 3, 16, 'air')
    v = crypte(b, P, 33, -12, -16, 32, verriere='light_blue_stained_glass', mur=6, h=3, forme='gradins')
    descente(b, -13, 0, 17, 'south', 15, 3, 'smooth_quartz', 'white_concrete', 'white_concrete', 'sea_lantern')
    b.arrivee = (0, 1, 3, 'south'); b.ecrire('villa_moderne')

# ───────── Chalet ─────────
def chalet():
    b = B(14); W, Z = 20, 60
    terrain(b, -W, 0, W, Z, 'snow_block', ['snow[layers=1]'] * 4 + ['snow[layers=2]', None])
    b.boite(-1, 0, 0, 1, 0, 9, 'spruce_planks'); b.boite(-1, 1, 0, 1, 1, 9, 'air')
    x0, x1, z0, z1 = -11, 11, 10, 32
    b.boite(x0 - 1, 0, z0 - 4, x1 + 1, 0, z1 + 1, 'spruce_planks'); b.boite(x0 - 1, 1, z0 - 4, x1 + 1, 1, z1 + 1, 'air')
    b.murs(x0, 1, z0, x1, 2, z1, b.melange('cobblestone', 'cobblestone', 'stone', 'mossy_cobblestone', 'andesite')); b.murs(x0, 3, z0, x1, 6, z1, 'spruce_planks')
    for x in (x0, -5, 5, x1):
        for z in (z0, z1): b.boite(x, 1, z, x, 6, z, 'stripped_spruce_log[axis=y]')
    for z in range(z0, z1 + 1, 11):
        for x in (x0, x1): b.boite(x, 1, z, x, 6, z, 'stripped_spruce_log[axis=y]')
    b.murs(x0, 7, z0, x1, 7, z1, 'spruce_log[axis=x]')
    # Toit raide et enneigé, larges avancées
    for n in range(13):
        for z in range(z0 - 3, z1 + 4):
            for sx in (-1, 1):
                x = sx * (12 - n)
                if n == 12: b.p(0, 7 + n, z, 'dark_oak_planks'); b.p(0, 8 + n, z, 'snow[layers=3]')
                else: b.p(x, 7 + n, z, f"dark_oak_stairs[facing={'east' if sx < 0 else 'west'}]"); b.p(x, 6 + n, z, 'dark_oak_planks') if n else None; b.p(x, 8 + n, z, 'snow[layers=2]')
        for x in range(-(11 - n), 12 - n):
            for z in (z0, z1): b.p(x, 7 + n, z, 'spruce_planks')
    b.boite(-4, 9, z0, 4, 14, z0, 'glass'); b.boite(-4, 9, z1, 4, 14, z1, 'glass')
    for x in (-4, 0, 4):
        for z in (z0, z1): b.boite(x, 8, z, x, 18 - abs(x), z, 'stripped_spruce_log[axis=y]')
    b.boite(-4, 12, z0, 4, 12, z0, 'stripped_spruce_log[axis=x]'); b.boite(-4, 12, z1, 4, 12, z1, 'stripped_spruce_log[axis=x]')
    # Balcon, porche, fenêtres
    b.boite(-10, 7, z0 - 3, 10, 7, z0 - 1, 'spruce_planks')
    for x in range(-10, 11): b.p(x, 8, z0 - 3, 'spruce_fence[east=true,west=true]')
    for x in (-10, 10): b.boite(x, 1, z0 - 3, x, 6, z0 - 3, 'stripped_spruce_log[axis=y]')
    for a, c in ((-9, -7), (7, 9)): b.boite(a, 3, z0, c, 5, z0, 'glass'); b.boite(a, 3, z1, c, 5, z1, 'glass')
    for z in (14, 18, 24, 28):
        for x in (x0, x1): b.boite(x, 3, z, x, 4, z + 1, 'glass')
    b.boite(-1, 1, z0, 1, 3, z0, 'air'); b.boite(-2, 1, z0, -2, 3, z0, 'spruce_log[axis=y]'); b.boite(2, 1, z0, 2, 3, z0, 'spruce_log[axis=y]'); b.boite(-2, 4, z0, 2, 4, z0, 'spruce_log[axis=x]')
    for x in (-3, 3): b.p(x, 6, z0 - 2, 'lantern[hanging=true]')
    b.boite(-1, 8, z0, 1, 10, z0, 'air')
    # Étage : mezzanine sur la moitié arrière
    b.boite(x0 + 1, 7, 21, x1 - 1, 7, z1 - 1, 'spruce_planks'); b.boite(x0 + 1, 7, z0 + 1, x1 - 1, 7, z0 + 2, 'spruce_planks')
    for x in range(x0 + 1, x1): b.p(x, 8, 21, 'spruce_fence[east=true,west=true]')
    for z in range(z0 + 3, 21, 4): b.boite(x0 + 1, 7, z, x1 - 1, 7, z, 'stripped_spruce_log[axis=x]')
    b.boite(x0 + 1, 7, z0 + 1, x0 + 1, 7, z1 - 1, 'spruce_planks')
    b.escalier(8, 1, 15, 'south', 7, 2, 'spruce', 'spruce_planks'); b.boite(8, 7, 15, 9, 7, 21, 'air'); b.escalier(8, 1, 15, 'south', 7, 2, 'spruce', 'spruce_planks'); b.p(8, 8, 21, 'air'); b.p(9, 8, 21, 'air')
    # Cheminée, salon, cuisine
    b.boite(-10, 1, 18, -8, 7, 22, 'stone_bricks'); b.boite(-9, 1, 19, -8, 3, 21, 'air'); b.boite(-9, 0, 19, -9, 0, 21, 'netherrack')
    for z in (19, 20, 21): b.p(-9, 1, z, 'campfire[lit=true]')
    b.boite(-10, 8, 19, -9, 23, 21, 'bricks'); b.p(-10, 24, 20, 'campfire[lit=true,signal_fire=true]'); b.p(-9, 24, 20, 'campfire[lit=true,signal_fire=true]'); b.cadre(-7, 5, 20, 'east', 'clock'); b.boite(-7, 4, 18, -7, 4, 22, 'spruce_slab[type=top]')
    b.boite(-6, 1, 17, -1, 1, 23, 'red_carpet'); canape(b, -1, 18, 'west', 5, 'spruce'); canape(b, -6, 16, 'south', 4, 'spruce'); canape(b, -6, 24, 'north', 4, 'spruce'); table(b, -4, 19, 1, 3, 'spruce')
    for i, k in enumerate(('barrel[facing=north]', 'smoker[facing=north]', 'furnace[facing=north]', 'water_cauldron[level=3]', 'barrel[facing=north]', 'crafting_table')): b.p(3 + i, 1, z1 - 1, k); b.p(3 + i, 4, z1 - 1, 'barrel[facing=north]' if i % 2 else 'spruce_shelf[facing=north]')
    table(b, 4, 27, 3, 1, 'spruce'); b.mur_coffres(-10, 1, z1 - 1, 'north', 3, 3, cadres=True)
    for x, z in ((-5, 13), (5, 13), (-5, 26), (4, 24)): b.chaine(x, 6 if z > 20 else 14, z, 0 if z > 20 else 5)
    b.lustre(0, 17, 16, 'spruce', r=2, chaine=5)
    v = b.vue(0, 7, 0)
    for x in (-6, -2, 3): v.lit(x, 1, 29, 'south', 'red'); v.p(x + 1, 1, 30, 'barrel[facing=up]'); v.p(x + 1, 2, 30, 'lantern')
    v.shulkers(-8, 1, 23, 4, 'x', ('red', 'white', 'green')); v.armure(-7, 1, 25, 'east', ('emerald', 'host')); v.armure(6, 1, 25, 'west', ('redstone', 'raiser'), ailes=True); v.mur_coffres(5, 1, 30, 'north', 1, 2)
    # Lac gelé, sapins et bonhomme de neige
    for x in range(-13, 14):
        for z in range(38, 57):
            d = math.hypot(x / 1.25, z - 47) + math.sin(x * .7) * .6
            if d < 9: b.p(x, 0, z, 'packed_ice' if b.r.random() < .25 else 'blue_ice' if b.r.random() < .12 else 'ice'); b.p(x, 1, z, 'air'); b.p(x, -1, z, 'packed_ice')
    b.boite(11, 1, 36, 11, 2, 36, 'snow_block'); b.p(11, 3, 36, 'carved_pumpkin[facing=north]')
    for x, z, h in ((-16, 5, 9), (-9, 3, 7), (10, 3, 8), (17, 7, 10), (-17, 20, 9), (17, 24, 8), (-16, 36, 10), (17, 40, 9), (-17, 52, 8), (14, 57, 10), (-10, 58, 8), (3, 59, 7)):
        for y in range(2, h + 3):
            r = max(0, (h + 2 - y) * .42 - (0 if y % 2 else .7))
            for i in range(-4, 5):
                for k in range(-4, 5):
                    if abs(i) + abs(k) <= r + .6 and abs(x + i) <= W and 0 <= z + k <= Z and (b.v(x + i, y, z + k) or b.est(x + i, y, z + k, 'snow[')): b.p(x + i, y, z + k, 'spruce_leaves[persistent=true]')
        b.boite(x, 1, z, x, h, z, 'spruce_log[axis=y]'); b.p(x, h + 3, z, 'snow[layers=1]')
    # Cave : le stash
    P = pal(sol=lambda u, z: 'spruce_planks' if u in (1, 3) else 'stripped_spruce_log[axis=z]', vitre='orange_stained_glass', lampe='shroomlight', marche='spruce_planks', marche_esc='spruce', rebord='stripped_spruce_log[axis=z]', mur=b.melange(*['stone_bricks'] * 4, 'mossy_stone_bricks', 'cracked_stone_bricks', 'cobblestone'), pilier='spruce_log[axis=y]',
            fond='barrel[facing=up]', vitrail='orange_stained_glass', arc='spruce', voute=b.melange('stone_bricks', 'stone_bricks', 'cobblestone', 'mossy_stone_bricks'), nervure='stripped_spruce_wood[axis=x]', lanterne='lantern[hanging=true]', accent='stripped_spruce_log[axis=y]', machine='stone_bricks', dalle='shroomlight', dalle_bord='spruce_planks',
            dalle_slab='spruce_slab[type=bottom]', bois='spruce', encre='white', niche='candle[candles=3,lit=true]', boites=('red', 'brown', 'white'), armure=lambda: dict(garniture=(b.r.choice(['iron', 'copper', 'emerald']), b.r.choice(['host', 'raiser', 'coast'])), tete=b.r.choice([None, None, 'dragon_head']), ailes=b.r.random() < .3))
    crypte(b, P, 32, 0, -15, 29, mur=6, h=5, forme='tonneau')
    b.boite(-3, 1, 13, 3, 1, 13, 'air')
    descente(b, -1, 0, 15, 'south', 14, 3, 'spruce', 'stone_bricks', 'spruce_planks')
    for z in range(15, 20):
        for x in (-2, 2): b.p(x, 1, z, 'spruce_fence[north=true,south=true]')
    b.arrivee = (0, 1, 2, 'south'); b.ecrire('chalet')

def cone(b, cx, y, cz, r, bloc, pas=1.0, pointe=None):
    i = 0
    while r - i * pas > .4: b.disque(cx, y + i, cz, r - i * pas, bloc, r - i * pas > 2.2); i += 1
    b.p(cx, y + i, cz, bloc)
    if pointe: b.p(cx, y + i + 1, cz, pointe)

def tourelle(b, cx, cz, r, h, mur, toit, sol, ht=1.0):
    """Tour ronde creneléee à toit conique."""
    for y in range(0, h + 1): b.disque(cx, y, cz, r, mur, y > 0)
    b.disque(cx, 0, cz, r - 1, sol)
    b.disque(cx, h + 1, cz, r + 1, mur, True); b.disque(cx, h + 1, cz, r - 1, sol)
    for a in range(0, 360, 360 // (4 * max(2, round(r / 1.4)))):
        x, z = cx + round((r + 1) * math.cos(math.radians(a))), cz + round((r + 1) * math.sin(math.radians(a))); b.p(x, h + 2, z, mur)
    for a in (45, 135, 225, 315):
        x, z = cx + round((r - 1) * math.cos(math.radians(a))), cz + round((r - 1) * math.sin(math.radians(a))); b.boite(x, h + 2, z, x, h + 4, z, 'dark_oak_log[axis=y]')
    cone(b, cx, h + 5, cz, r + 1, toit, 1 / ht, 'lantern')

# ───────── Château ─────────
def chateau():
    b = B(6); W, Z = 28, 60; M = b.melange(*['stone_bricks'] * 6, 'cracked_stone_bricks', 'mossy_stone_bricks', 'andesite', 'stone'); T = b.melange('deepslate_tiles', 'deepslate_tiles', 'deepslate_bricks')
    terrain(b, -W, 0, W, Z, 'grass_block', ['short_grass', 'fern', None, None, None, None, None, None])
    # Douves et pont
    for x in range(-W, W + 1):
        for z in range(0, Z + 1):
            if not (abs(x) <= 23 and 5 <= z <= 55) and not (abs(x) == W or z in (0, Z)):
                b.p(x, 1, z, 'air'); b.p(x, 0, z, 'water[level=0]'); b.p(x, -1, z, 'water[level=0]'); b.p(x, -2, z, b.r.choice(['gravel', 'gravel', 'clay', 'mossy_cobblestone']))
    b.boite(-3, 0, 0, 3, 0, 8, 'dark_oak_planks'); b.boite(-3, 1, 0, 3, 1, 8, 'air')
    for x in (-3, 3):
        for z in range(0, 5): b.p(x, 1, z, 'dark_oak_fence[north=true,south=true]')
    # Remparts à chemin de ronde
    for k in range(3): b.murs(-22 + k, 1, 6 + k, 22 - k, 9 if k == 0 else 7, 54 - k, M)
    b.boite(-20, 8, 8, 20, 8, 52, lambda: None)
    for x in range(-22, 23, 2):
        for z in (6, 54): b.p(x, 10, z, M)
    for z in range(6, 55, 2):
        for x in (-22, 22): b.p(x, 10, z, M)
    for z in range(12, 50, 7):
        for x in (-22, 22): b.boite(x, 4, z, x, 6, z, 'iron_bars[north=true,south=true]')
    for cx, cz in ((-21, 7), (21, 7), (-21, 53), (21, 53)): tourelle(b, cx, cz, 4.4, 14, M, T, 'spruce_planks', 1.5)
    # Châtelet
    for sx in (-1, 1):
        b.boite(sx * 4, 1, 3, sx * 8, 14, 9, M); b.boite(sx * 5, 1, 4, sx * 7, 13, 8, 'air'); b.boite(sx * 3, 15, 2, sx * 9, 15, 10, M)
        for x in range(3, 10, 2):
            for z in (2, 10): b.p(sx * x, 16, z, M)
        for z in range(2, 11, 2): b.p(sx * 9, 16, z, M); b.p(sx * 3, 16, z, M)
        b.boite(sx * 6, 8, 3, sx * 6, 10, 3, 'iron_bars[east=true,west=true]'); b.banniere(sx * 6, 7, 2, 'north', 'red', ('stripe_center', 'yellow'), ('border', 'black')); b.p(sx * 4, 4, 2, 'wall_torch[facing=north]')
    b.boite(-3, 8, 4, 3, 13, 8, M); b.boite(-3, 1, 4, 3, 7, 8, 'air')
    for z in (4, 8): b.p(-3, 7, z, 'stone_brick_stairs[facing=west,half=top]'); b.p(3, 7, z, 'stone_brick_stairs[facing=east,half=top]')
    b.boite(-3, 5, 6, 3, 7, 6, 'iron_bars[east=true,west=true]')
    for x in range(-3, 4, 2): b.p(x, 14, 4, M); b.p(x, 14, 8, M)
    # Cour : allée, puits, échoppes, mannequins d'entraînement
    b.boite(-2, 0, 9, 2, 0, 27, lambda: b.r.choice(['gravel', 'dirt_path', 'cobblestone'])); b.boite(-2, 1, 9, 2, 1, 27, 'air')
    b.disque(-11, 0, 18, 3, 'cobblestone'); b.disque(-11, 1, 18, 2, 'stone_bricks', True); b.disque(-11, 0, 18, 1, 'water[level=0]')
    for x, z in ((-13, 18), (-9, 18)): b.boite(x, 2, z, x, 4, z, 'dark_oak_fence')
    b.boite(-13, 5, 17, -9, 5, 19, 'dark_oak_slab[type=bottom]'); b.p(-11, 4, 18, 'iron_chain[axis=y]'); b.p(-11, 5, 18, 'dark_oak_planks')
    for z0, c in ((12, 'red'), (18, 'blue')):
        b.boite(9, 1, z0, 13, 1, z0, 'barrel[facing=up]')
        for x in (9, 13):
            for z in (z0, z0 + 3): b.boite(x, 1, z, x, 3, z, 'dark_oak_fence') if z != z0 else b.boite(x, 2, z, x, 3, z, 'dark_oak_fence')
        for x in range(9, 14): b.boite(x, 4, z0, x, 4, z0 + 3, f"{c if x % 2 else 'white'}_wool")
    for x in (14, 16, 18): b.armure(x, 1, 25, 'north', matiere='iron'); b.p(x, 0, 25, 'hay_block[axis=y]')
    for x, z in ((-17, 12), (-17, 25), (17, 12)): b.arbre(x, 1, z, 'oak_log[axis=y]', 'oak_leaves', 5, 3)
    # Donjon
    x1, z0, z1 = 13, 28, 49
    b.boite(-x1, 0, z0, x1, 0, z1, 'polished_andesite'); b.murs(-x1, 1, z0, x1, 17, z1, M); b.murs(-x1 + 1, 1, z0 + 1, x1 - 1, 17, z1 - 1, lambda: b.r.choice(['stone_bricks'] * 5 + ['chiseled_stone_bricks']))
    b.boite(-x1 + 2, 9, z0 + 2, x1 - 2, 9, z1 - 2, 'spruce_planks'); b.boite(-x1, 18, z0, x1, 18, z1, 'stone_bricks')
    for x in range(-x1, x1 + 1, 2):
        for z in (z0, z1): b.p(x, 19, z, M)
    for z in range(z0, z1 + 1, 2):
        for x in (-x1, x1): b.p(x, 19, z, M)
    for cx in (-x1, x1):
        for cz in (z0, z1): tourelle(b, cx, cz, 2.6, 22, M, T, 'spruce_planks', 1.7)
    for x in (-8, -4, 4, 8):
        for z, y0 in ((z0, 3), (z0, 12), (z1, 3), (z1, 12)): b.boite(x, y0, z, x, y0 + 3, z, 'orange_stained_glass'); b.boite(x, y0, z + (1 if z == z0 else -1), x, y0 + 3, z + (1 if z == z0 else -1), 'air')
    b.boite(-1, 1, z0, 1, 4, z0 + 1, 'air'); b.boite(-2, 1, z0 - 1, -2, 5, z0 - 1, 'chiseled_stone_bricks'); b.boite(2, 1, z0 - 1, 2, 5, z0 - 1, 'chiseled_stone_bricks'); b.boite(-2, 6, z0 - 1, 2, 6, z0 - 1, 'chiseled_stone_bricks')
    for x in (-6, 6): b.banniere(x, 8, z0 - 1, 'north', 'red', ('stripe_center', 'yellow'), ('border', 'black')); b.p(x, 9, z0 - 1, 'lantern') if False else None
    # Grande salle : piliers, trône, armures, lustres
    for z in range(z0 + 5, z1 - 3, 5):
        for sx in (-1, 1):
            b.boite(sx * 6, 1, z, sx * 6, 8, z, 'polished_andesite'); b.p(sx * 6, 1, z, 'chiseled_stone_bricks'); b.p(sx * 6, 8, z, 'chiseled_stone_bricks'); b.p(sx * 5, 5, z, f"wall_torch[facing={'west' if sx > 0 else 'east'}]")
            b.banniere(sx * 11 - sx, 6, z, 'west' if sx > 0 else 'east', 'red', ('stripe_center', 'yellow')) if False else None
        b.boite(-11, 8, z, 11, 8, z, 'stripped_spruce_log[axis=x]'); b.lustre(0, 7, z, 'spruce', r=2, chaine=1)
    for sx in (-1, 1):
        f = 'west' if sx > 0 else 'east'
        for i, z in enumerate(range(z0 + 3, z1 - 3, 3)): b.p(sx * 10, 1, z, 'polished_andesite'); b.armure(sx * 10, 2, z, f, (b.r.choice(['gold', 'iron', 'redstone']), b.r.choice(['sentry', 'ward', 'vex'])), main=epee(), tete=[None, 'dragon_head'][i % 4 == 3]); b.banniere(sx * 11, 7, z, f, 'red', ('stripe_center', 'yellow'), ('border', 'black'))
    b.boite(-4, 1, z1 - 4, 4, 1, z1 - 2, 'polished_andesite'); b.boite(-3, 1, z1 - 5, 3, 1, z1 - 5, 'polished_andesite_stairs[facing=south]'); b.boite(-1, 2, z1 - 2, 1, 5, z1 - 2, 'gold_block'); b.p(0, 2, z1 - 3, 'dark_oak_stairs[facing=south]'); b.p(0, 5, z1 - 2, 'redstone_block'); b.boite(-1, 2, z1 - 4, 1, 2, z1 - 4, 'red_carpet')
    for x in (-3, 3): b.boite(x, 2, z1 - 2, x, 3, z1 - 2, 'stone_brick_wall'); b.p(x, 4, z1 - 2, 'lantern')
    b.boite(-2, 1, z0 + 2, 2, 1, z1 - 6, 'red_carpet')
    # Étage : armurerie et chambre
    b.escalier(-11, 1, z0 + 4, 'south', 9, 2, 'spruce', 'spruce_planks') if False else None
    for y in range(1, 10): b.p(10, y, z1 - 2, 'ladder[facing=north]')
    v = b.vue(0, 9, 0)
    v.mur_coffres(-9, 1, z1 - 2, 'north', 4, 3, cadres=True); v.mur_coffres(2, 1, z1 - 2, 'north', 4, 3, cadres=True); v.lit(-10, 1, z0 + 3, 'south', 'red'); v.lit(-9, 1, z0 + 3, 'south', 'red'); v.boite(-4, 1, z0 + 6, 4, 1, z0 + 12, 'red_carpet'); table(v, -1, z0 + 8, 3, 2, 'dark_oak')
    for x in (-6, 0, 6): v.lustre(x, 8, z0 + 9, 'dark_oak', r=1, chaine=2)
    for z in range(z0 + 5, z1 - 4, 4): v.armure(10, 1, z, 'west', ('gold', 'sentry')); v.etagere(-11, 2, z, 'east', 'spruce') if False else None
    # Crypte : sous la grande salle, vers la cour
    P = pal(sol=lambda u, z: 'red_wool' if u == 1 else 'polished_deepslate' if u == 3 or z % 5 == 0 else 'stone_bricks', vitre='red_stained_glass', lampe='shroomlight', marche='stone_bricks', marche_esc='stone_brick', rebord='polished_deepslate', mur=M, pilier='deepslate_bricks', fond='mossy_stone_bricks', vitrail='red_stained_glass', arc='stone_brick',
            voute=b.melange(*['stone_bricks'] * 4, 'cracked_stone_bricks', 'mossy_stone_bricks'), nervure='deepslate_bricks', lanterne='lantern[hanging=true]', accent='chiseled_stone_bricks', machine='deepslate_bricks', dalle='shroomlight', dalle_bord='polished_deepslate', dalle_slab='stone_brick_slab[type=bottom]', bois='dark_oak', encre='white',
            niche='red_candle[candles=3,lit=true]', boites=('red', 'black'), armure=lambda: dict(garniture=(b.r.choice(['gold', 'redstone', 'iron']), b.r.choice(['sentry', 'ward', 'vex'])), tete=b.r.choice([None, None, 'dragon_head', 'skeleton_skull']), ailes=b.r.random() < .25))
    crypte(b, P, 27, 0, -16, 26, 2, mur=6, h=4, forme='ogive')
    b.boite(-1, 1, 36, 1, 1, 41, 'air')
    descente(b, -1, 0, 41, 'north', 14, 3, 'stone_brick', 'stone_bricks', 'stone_bricks')
    for z in range(37, 42):
        for x in (-2, 2): b.p(x, 1, z, 'stone_brick_wall')
    b.arrivee = (0, 1, 1, 'south'); b.ecrire('chateau')

# ───────── Pyramide ─────────
def pyramide():
    b = B(15); W, Z0, N = 27, 9, 24; G = b.melange(*['sandstone'] * 4, 'smooth_sandstone', 'cut_sandstone')
    terrain(b, -W, 0, W, 60, 'sand', ['dead_bush'] + [None] * 60 + ['short_dry_grass'] * 2)
    c = Z0 + N
    for k in range(N + 1):
        b.murs(-N + k, k, Z0 + k, N - k, k, Z0 + 2 * N - k, 'smooth_sandstone' if k % 6 == 5 else 'gold_block' if k > N - 3 else G)
        if 0 < k < N - 1: b.murs(-N + k + 1, k, Z0 + k + 1, N - k - 1, k, Z0 + 2 * N - k - 1, 'sandstone')
    b.p(0, N + 1, c, 'lightning_rod[facing=up]')
    b.boite(-N, 0, Z0, N, 0, Z0 + 2 * N, 'smooth_sandstone')
    # Parvis : allée, obélisques, sphinx, brasiers
    b.boite(-2, 0, 0, 2, 0, Z0 + 12, lambda: b.r.choice(['cut_sandstone', 'smooth_sandstone'])); b.boite(-2, 1, 0, 2, 1, Z0, 'air')
    for sx in (-1, 1):
        x = sx * 6
        b.boite(x - 1, 1, 3, x + 1, 1, 5, 'cut_sandstone'); b.boite(x, 2, 4, x, 11, 4, 'chiseled_sandstone'); b.p(x, 12, 4, 'gold_block'); b.p(x, 13, 4, 'lightning_rod[facing=up]')
        for y in (4, 7, 10): b.p(x, y, 4, 'lapis_block')
        # Sphinx couché
        x = sx * 12
        b.boite(x - 1, 1, 3, x + 1, 2, 8, 'smooth_sandstone'); b.boite(x - 1, 1, 1, x - 1, 1, 2, 'smooth_sandstone'); b.boite(x + 1, 1, 1, x + 1, 1, 2, 'smooth_sandstone'); b.boite(x - 1, 3, 3, x + 1, 5, 4, 'sandstone'); b.boite(x - 1, 5, 3, x + 1, 5, 4, 'lapis_block'); b.p(x, 4, 2, 'gold_block'); b.p(x, 5, 2, 'gold_block')
        for h in (3, 4): b.p(x - 2, h, 4, 'lapis_block'); b.p(x + 2, h, 4, 'lapis_block')
        x = sx * 20
        b.boite(x, 1, 5, x, 6, 5, 'jungle_log[axis=y]')
        for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for t in (1, 2, 3): b.p(x + i * t, 7 if t < 3 else 6, 5 + k * t, 'jungle_leaves[persistent=true]')
        b.p(x, 7, 5, 'jungle_leaves[persistent=true]')
    # Pylône d'entrée et couloir
    b.boite(-6, 1, Z0 - 1, 6, 8, Z0 + 5, 'cut_sandstone'); b.boite(-7, 9, Z0 - 2, 7, 9, Z0 + 5, 'smooth_sandstone'); b.boite(-6, 7, Z0 - 2, 6, 7, Z0 - 2, 'lapis_block'); b.boite(-1, 7, Z0 - 2, 1, 7, Z0 - 2, 'gold_block')
    for sx in (-1, 1): b.boite(sx * 3, 1, Z0 - 2, sx * 3, 6, Z0 - 2, 'chiseled_sandstone'); b.boite(sx * 5, 1, Z0 - 2, sx * 5, 6, Z0 - 2, 'chiseled_sandstone'); b.p(sx * 4, 1, Z0 - 2, 'cut_sandstone'); b.armure(sx * 4, 2, Z0 - 2, 'north', ('gold', 'dune'), 'golden', main='golden_axe') if False else b.p(sx * 4, 2, Z0 - 2, 'soul_campfire[lit=true]')
    b.boite(-3, 1, Z0, 3, 6, Z0 + 13, 'cut_sandstone'); b.boite(-1, 1, Z0 - 2, 1, 4, Z0 + 13, 'air'); b.boite(0, 0, 0, 0, 0, Z0 + 13, 'orange_terracotta')
    for z in range(Z0 + 2, Z0 + 13, 3):
        for sx in (-1, 1): b.p(sx * 2, 3, z, 'chiseled_sandstone'); b.p(sx * 2, 2, z, 'lapis_block'); b.p(sx, 4, z, f"wall_torch[facing={'west' if sx > 0 else 'east'}]")
    # Salle hypostyle : plafond étoilé, colonnes peintes, statues d'Anubis
    H, z0, z1 = 11, Z0 + 13, Z0 + 38
    b.boite(-12, 1, z0, 12, H, z1, 'air'); b.murs(-13, 0, z0 - 1, 13, H + 1, z1 + 1, 'cut_sandstone')
    for x in range(-12, 13):
        for z in range(z0, z1 + 1):
            b.p(x, H, z, 'gold_block' if (x * 7 + z * 5) % 13 == 0 else 'blue_concrete' if b.r.random() < .8 else 'lapis_block'); b.p(x, 0, z, 'smooth_sandstone' if (x + z) % 2 else 'cut_sandstone')
    b.boite(-1, 1, z0 - 1, 1, 4, z0 - 1, 'air')
    for x in range(-12, 13):
        for z in (z0 - 1, z1 + 1):
            if abs(x) > 2 and x % 3 == 0: b.p(x, 6, z, 'lapis_block'); b.p(x, 3, z, 'chiseled_sandstone')
    for z in range(z0, z1 + 1):
        for x in (-13, 13): b.p(x, 7, z, 'lapis_block' if z % 2 else 'gold_block'); b.p(x, 4, z, 'chiseled_red_sandstone' if z % 3 == 0 else 'cut_sandstone')
    for z in range(z0 + 3, z1 - 1, 5):
        for sx in (-1, 1):
            x = sx * 5
            b.boite(x - 1, 1, z - 1, x + 1, 1, z + 1, 'smooth_sandstone'); b.boite(x, 2, z, x, H - 1, z, 'cut_sandstone'); b.boite(x - 1, H - 1, z - 1, x + 1, H - 1, z + 1, 'chiseled_sandstone')
            for y, k in ((3, 'red_terracotta'), (5, 'lapis_block'), (7, 'gold_block')): b.p(x, y, z, k)
            b.p(x, 4, z - 1, 'wall_torch[facing=north]'); b.p(x, 4, z + 1, 'wall_torch[facing=south]')
    for sx in (-1, 1):
        for z in (z0 + 6, z0 + 16):   # Anubis debout contre le mur
            x = sx * 11; d = -sx
            b.boite(x - 1, 1, z - 1, x + 1, 1, z + 1, 'gold_block'); b.boite(x, 2, z - 1, x, 3, z - 1, 'polished_blackstone'); b.boite(x, 2, z + 1, x, 3, z + 1, 'polished_blackstone'); b.boite(x, 4, z - 1, x, 6, z + 1, 'polished_blackstone'); b.boite(x, 6, z - 1, x, 6, z + 1, 'gold_block')
            b.p(x, 7, z, 'polished_blackstone'); b.p(x + d, 7, z, 'gold_block'); b.p(x, 8, z - 1, 'polished_blackstone_wall'); b.p(x, 8, z + 1, 'polished_blackstone_wall'); b.p(x, 7, z - 1, 'polished_blackstone'); b.p(x, 7, z + 1, 'polished_blackstone')
        for z in (z0 + 11, z0 + 21): b.mur_coffres(sx * 12, 1, z - 2, 'west' if sx > 0 else 'east', 2, 3, cadres=True)
        for i in range(26):   # tas d'or
            x, z = sx * b.r.randint(8, 12), z1 - b.r.randint(0, 5)
            if x == sx * 11 and z < z1 - 1: continue
            if b.v(x, 1, z): b.p(x, 1, z, b.r.choice(['gold_block', 'raw_gold_block', 'gold_block', 'emerald_block']))
            elif b.v(x, 2, z) and b.est(x, 1, z, 'gold'): b.p(x, 2, z, b.r.choice(['gold_block', 'heavy_core', 'light_weighted_pressure_plate']))
    # Sarcophage sur son estrade
    s0 = z0 + 12
    b.boite(-3, 1, s0, 3, 1, s0 + 8, 'smooth_sandstone'); b.boite(-3, 1, s0 - 1, 3, 1, s0 - 1, 'smooth_sandstone_stairs[facing=south]'); b.boite(-1, 2, s0 + 1, 1, 2, s0 + 6, 'gold_block'); b.boite(-1, 3, s0 + 1, 1, 3, s0 + 6, 'lapis_block'); b.boite(0, 3, s0 + 1, 0, 3, s0 + 6, 'gold_block'); b.boite(-1, 3, s0 + 5, 1, 3, s0 + 6, 'gold_block'); b.p(0, 4, s0 + 6, 'gold_block'); b.p(-1, 4, s0 + 6, 'lapis_block'); b.p(1, 4, s0 + 6, 'lapis_block')
    for x in (-3, 3):
        for z in (s0, s0 + 8): b.p(x, 2, z, 'gold_block'); b.p(x, 3, z, 'soul_lantern')
    # Escalier derrière le sarcophage : la chambre secrète
    P = pal(sol=lambda u, z: 'orange_terracotta' if u == 1 else 'blue_concrete' if u == 3 and z % 2 else 'gold_block' if u == 3 else 'smooth_sandstone', vitre='yellow_stained_glass', lampe='ochre_froglight[axis=y]', marche='smooth_sandstone', marche_esc='smooth_sandstone', rebord='lapis_block', mur='cut_sandstone', pilier='chiseled_sandstone', fond='blue_concrete',
            vitrail='yellow_stained_glass', arc='smooth_sandstone', voute=lambda: 'gold_block' if b.r.random() < .08 else 'blue_concrete', nervure='smooth_sandstone', lanterne='lantern[hanging=true]', accent='gold_block', machine='cut_sandstone', dalle='gold_block', dalle_bord='lapis_block', dalle_slab='smooth_sandstone_slab[type=bottom]', bois='acacia', encre='white',
            niche='yellow_candle[candles=3,lit=true]', boites=('yellow', 'blue', 'orange'), armure=lambda: dict(garniture=(b.r.choice(['lapis', 'gold', 'redstone']), b.r.choice(['dune', 'dune', 'sentry'])), matiere=b.r.choice(['netherite', 'golden']), tete=b.r.choice([None, None, 'dragon_head']), ailes=b.r.random() < .25))
    zb = z1 - 1
    crypte(b, P, 29, 0, -16, zb - 15, 2, mur=6, h=4, forme='gradins'); b.boite(-1, 1, s0 + 9, 1, 3, zb, 'air')
    descente(b, -1, 0, zb, 'north', 14, 3, 'smooth_sandstone', 'cut_sandstone', 'smooth_sandstone')
    b.boite(-3, 1, s0, 3, 1, s0 + 8, lambda: None); b.arrivee = (0, 1, 1, 'south'); b.ecrire('pyramide')

# ───────── Temple du cerisier ─────────
def toit_pagode(b, cx, cz, r, y, bloc, plein, avancee=3):
    """Toit à quatre pans aux coins relevés."""
    n = 0
    for k in range(avancee + 3):
        e = r + avancee - k * 1
        h = y + (0 if k < 2 else k - 1)
        for i in range(-e, e + 1):
            for x, z, f in ((cx + i, cz - e, 'south'), (cx + i, cz + e, 'north'), (cx - e, cz + i, 'east'), (cx + e, cz + i, 'west')):
                coin = abs(x - cx) == e and abs(z - cz) == e
                b.p(x, h, z, plein if coin else f'{bloc}_stairs[facing={f}]' if k != 1 else plein)
        n = h
    for sx in (-1, 1):
        for sz in (-1, 1):
            e = r + avancee; b.p(cx + sx * e, y + 1, cz + sz * e, f'{bloc}_slab[type=bottom]'); b.p(cx + sx * (e + 1), y + 1, cz + sz * (e + 1), plein); b.p(cx + sx * (e + 1), y, cz + sz * (e + 1), 'lantern[hanging=true]')
    return n

def temple_cerisier():
    b = B(8); W, Z, c = 25, 60, 42
    petales = lambda: f"pink_petals[facing={b.r.choice(['north', 'south', 'east', 'west'])},flower_amount={b.r.randint(1, 4)}]"
    terrain(b, -W, 0, W, Z, b.melange(*['grass_block'] * 5, 'moss_block'), [petales, petales, 'short_grass', None, None, None, None])
    for (x, y, z), v in list(b.m.items()):
        if y == 1 and callable(v): b.p(x, y, z, v())
    b.boite(-2, 0, 0, 2, 0, 30, b.melange('polished_andesite', 'andesite', 'stone_bricks')); b.boite(-2, 1, 0, 2, 1, 30, 'air')
    # Allée de torii et lanternes de pierre
    for z in (3, 11, 19):
        for x in (-4, 4): b.boite(x, 1, z, x, 7, z, 'red_concrete'); b.p(x, 1, z, 'polished_blackstone')
        b.boite(-6, 8, z, 6, 8, z, 'red_concrete'); b.boite(-7, 9, z, 7, 9, z, 'polished_blackstone_slab[type=bottom]'); b.boite(-5, 6, z, 5, 6, z, 'red_concrete'); b.p(0, 7, z, 'gold_block'); b.p(-2, 5, z, 'lantern[hanging=true]'); b.p(2, 5, z, 'lantern[hanging=true]')
    for z in (7, 15, 23):
        for x in (-4, 4): b.p(x, 1, z, 'stone_brick_wall'); b.p(x, 2, z, 'chiseled_stone_bricks'); b.p(x, 3, z, 'lantern')
    # Bassins à carpes, pont, bambous
    for sx in (-1, 1):
        for x in range(7, 19):
            for z in range(7, 24):
                d = math.hypot((x - 13) / 1.0, (z - 15) / 1.35) + .5 * math.sin(x * 1.3 + z)
                if d < 5.2: b.p(sx * x, 1, z, 'lily_pad' if b.r.random() < .12 else 'air'); b.p(sx * x, 0, z, 'water[level=0]'); b.p(sx * x, -1, z, 'sea_lantern' if (x + z) % 9 == 0 else 'sand')
                elif d < 6.1: b.p(sx * x, 0, z, 'mossy_cobblestone'); b.p(sx * x, 1, z, b.r.choice(['air', 'mossy_cobblestone_slab[type=bottom]', petales]))
        for z in (1, 6, 25): b.arbre(sx * 19, 1, z + 1, 'cherry_log[axis=y]', 'cherry_leaves', 6, 4)
        for z in range(28, 58, 2):
            for h in range(1, b.r.randint(4, 8)): b.p(sx * 24, h, z, f"bamboo[age=1,leaves={'large' if h > 4 else 'none'},stage=0]")
    for x in range(-W, W + 1):
        b.p(x, 1, Z, 'bamboo_fence[east=true,west=true]')
    # Pagode à trois toits
    b.boite(-15, 1, c - 15, 15, 1, c + 15, 'stone_bricks'); b.boite(-14, 2, c - 14, 14, 2, c + 14, 'polished_andesite')
    for x in range(-2, 3): b.p(x, 1, c - 16, 'stone_brick_stairs[facing=south]'); b.p(x, 2, c - 15, 'stone_brick_stairs[facing=south]'); b.p(x, 1, c - 15, 'stone_bricks')
    y = 3
    for r, h in ((11, 7), (7, 5), (4, 4)):
        b.murs(-r, y, c - r, r, y + h - 1, c + r, 'white_concrete')
        for i in range(-r, r + 1):
            for x, z in ((i, c - r), (i, c + r), (-r, c + i), (r, c + i)):
                if abs(i) in (0 if r != 11 else 99, r, 4 if r > 4 else 2, 8): b.boite(x, y, z, x, y + h - 1, z, 'stripped_cherry_log[axis=y]')
                elif r < 11 or abs(i) in (5, 6, 7, 9, 10): b.boite(x, y + 1, z, x, y + h - 2, z, 'pink_stained_glass')
                b.p(x, y + h - 1, z, 'red_concrete')
        toit_pagode(b, 0, c, r, y + h, 'dark_prismarine', 'dark_prismarine', 3 if r > 4 else 2)
        y += h + (4 if r > 4 else 3)
        if r == 11: b.boite(-10, y - 1, c - 10, 10, y - 1, c + 10, 'cherry_planks')
    for k in range(4): b.boite(-3 + k, y + k, c - 3 + k, 3 - k, y + k, c + 3 - k, 'dark_prismarine')
    b.boite(0, y + 4, c, 0, y + 6, c, 'gold_block'); b.p(0, y + 7, c, 'lightning_rod[facing=up]')
    b.boite(-1, 3, c - 11, 1, 6, c - 11, 'air'); b.boite(-2, 7, c - 11, 2, 7, c - 11, 'gold_block')
    # Salle : tatamis, piliers rouges, autel, samouraïs, râteliers
    for x in range(-10, 11):
        for z in range(c - 10, c + 11): b.p(x, 2, z, 'stripped_cherry_log[axis=z]' if x % 5 == 0 or (z - c) % 5 == 0 else 'bamboo_mosaic' if (x // 5 + (z - c) // 5) % 2 else 'cherry_planks')
    for x in (-5, 5):
        for z in (c - 5, c, c + 5): b.boite(x, 3, z, x, 11, z, 'red_concrete'); b.p(x, 9, z, 'gold_block'); b.p(x, 7, z - 1, 'lantern[hanging=false]') if False else None
    b.boite(-10, 10, c - 5, 10, 10, c - 5, 'stripped_cherry_log[axis=x]'); b.boite(-10, 10, c + 5, 10, 10, c + 5, 'stripped_cherry_log[axis=x]')
    for x in (-8, 0, 8):
        for z in (c - 5, c + 5): b.chaine(x, 9, z, 1)
    b.boite(-3, 3, c + 8, 3, 3, c + 10, 'red_concrete'); b.boite(-2, 4, c + 10, 2, 8, c + 10, 'gold_block'); b.boite(-1, 5, c + 10, 1, 7, c + 10, 'pearlescent_froglight[axis=y]'); b.p(0, 4, c + 9, 'enchanting_table')
    for x in (-3, -2, 2, 3): b.p(x, 4, c + 8, 'pink_candle[candles=4,lit=true]')
    for sx in (-1, 1):
        f = 'west' if sx > 0 else 'east'
        for i, z in enumerate((c - 7, c - 3, c + 3, c + 7)): b.p(sx * 9, 3, z, 'polished_blackstone_slab[type=bottom]'); b.armure(sx * 9, 3.5, z, f, (b.r.choice(['redstone', 'gold', 'quartz']), b.r.choice(['raiser', 'shaper', 'ward'])), main=epee())
        for z in (c - 1, c, c + 1): b.etagere(sx * 10, 5, z, f, 'cherry')
        b.mur_coffres(sx * 10, 3, c - 1 if sx < 0 else c - 1, f, 1, 2); b.arbre(sx * 21, 1, c - 8, 'cherry_log[axis=y]', 'cherry_leaves', 5, 3); b.arbre(sx * 20, 1, c + 12, 'cherry_log[axis=y]', 'cherry_leaves', 6, 3)
    # Dojo secret sous le jardin
    P = pal(sol=lambda u, z: 'red_concrete' if u == 1 else 'bamboo_mosaic' if u == 2 else 'stripped_cherry_log[axis=z]', vitre='pink_stained_glass', lampe='pearlescent_froglight[axis=y]', marche='polished_blackstone', marche_esc='polished_blackstone', rebord='red_concrete', mur='white_concrete', pilier='stripped_dark_oak_log[axis=y]', fond='cherry_planks',
            vitrail='pink_stained_glass', arc='dark_oak', voute='dark_oak_planks', nervure='red_concrete', lanterne='lantern[hanging=true]', accent='red_concrete', machine='polished_blackstone', dalle='gold_block', dalle_bord='polished_blackstone', dalle_slab='polished_blackstone_slab[type=bottom]', bois='cherry', encre='black',
            niche='potted_cherry_sapling', boites=('pink', 'red', 'white'), armure=lambda: dict(garniture=(b.r.choice(['redstone', 'quartz', 'gold']), b.r.choice(['raiser', 'shaper', 'host'])), tete=b.r.choice([None, None, 'dragon_head']), ailes=b.r.random() < .3))
    b.boite(-1, 3, c - 1, 1, 3, c + 5, 'air')
    descente(b, -1, 2, c + 5, 'north', 18, 3, 'polished_blackstone', 'polished_blackstone', 'dark_oak_planks')
    crypte(b, P, 27, 0, -17, c - 14, 2, mur=6, h=5, forme='toit')
    for z in range(c + 1, c + 6):
        for x in (-2, 2): b.p(x, 3, z, 'cherry_fence[north=true,south=true]')
    b.arrivee = (0, 1, 1, 'south'); b.ecrire('temple_cerisier')

# ───────── Citadelle de l'End ─────────
def citadelle_end():
    b = B(10); c = 30; RL = 17
    # Île flottante
    for x in range(-29, 30):
        for z in range(c - 29, c + 30):
            d = math.hypot(x, z - c) + math.sin(x * .5) * .9 + math.sin(z * .43) * .9
            if d < 27.5:
                e = round((27.5 - d) * .42 + b.r.random())
                for y in range(-e, 1): b.p(x, y, z, 'end_stone')
    b.boite(-2, 0, 1, 2, 0, c, 'end_stone_bricks'); b.boite(-1, 0, 1, 1, 0, c, 'purpur_block')
    # Rotonde
    for y in range(1, 13): b.disque(0, y, c, RL, lambda: 'purpur_block' if y % 4 == 0 else 'end_stone_bricks', True)
    b.disque(0, 0, c, RL - 1, 'end_stone_bricks')
    for x in range(-RL, RL + 1):
        for z in range(c - RL, c + RL + 1):
            d = math.hypot(x, z - c)
            if d < RL - .6:
                b.p(x, 0, z, 'magenta_stained_glass' if 6.5 < d < 7.5 or x == 0 and d > 7 else 'purpur_block' if int(d) % 5 == 2 or abs(x) == 1 and d > 7 else 'purpur_pillar[axis=y]' if int(d) % 5 == 4 else 'end_stone_bricks')
                if 6.5 < d < 7.5 or x == 0 and d > 7: b.p(x, -1, z, 'pearlescent_froglight[axis=y]')
    for a in range(0, 360, 20):
        x, z = round(RL * math.cos(math.radians(a))), c + round(RL * math.sin(math.radians(a))); b.boite(x, 1, z, x, 14, z, 'purpur_pillar[axis=y]'); b.p(x, 15, z, 'end_rod[facing=up]')
        x, z = round((RL - .2) * math.cos(math.radians(a + 10))), c + round((RL - .2) * math.sin(math.radians(a + 10)))
        if b.est(x, 7, z, 'end_stone_bricks'): b.boite(x, 6, z, x, 10, z, 'magenta_stained_glass')
    # Coupole de verre et d'étoiles
    for y in range(0, 13):
        for x in range(-RL - 1, RL + 2):
            for z in range(c - RL - 1, c + RL + 2):
                d = math.sqrt(x * x + (y * 1.45) ** 2 + (z - c) ** 2)
                if RL - .8 < d <= RL + .35:
                    a = (math.degrees(math.atan2(z - c, x)) + 360) % 40
                    b.p(x, 13 + y, z, 'purpur_block' if a < 3.5 or a > 36.5 or y == 0 else 'pearlescent_froglight[axis=y]' if b.r.random() < .035 else 'black_stained_glass' if y < 10 else 'purpur_block')
    # Œuf du dragon sur sa colonne d'obsidienne
    b.disque(0, 1, c, 3, 'obsidian'); b.disque(0, 1, c, 1, 'crying_obsidian'); b.boite(0, 2, c, 0, 4, c, 'obsidian'); b.p(0, 5, c, 'dragon_egg')
    for i, k in ((3, 0), (-3, 0), (0, 3), (0, -3)): b.p(i, 2, c + k, 'end_rod[facing=up]')
    for i in (-1, 1):
        for k in (-1, 1): b.p(2 * i, 2, c + 2 * k, 'purple_candle[candles=4,lit=true]')
    P = pal(marche='end_stone_bricks', marche_esc='end_stone_brick', rebord='purpur_block', accent='purpur_block', machine='obsidian', dalle='crying_obsidian', dalle_bord='purpur_block', dalle_slab='purpur_slab[type=bottom]', lampe='pearlescent_froglight[axis=y]', bois='crimson', encre='white', sur_rebord='purple_candle[candles=3,lit=true]',
            armure=lambda: dict(garniture=('amethyst', b.r.choice(['spire', 'eye'])), tete=b.r.choice([None, 'dragon_head']), ailes=b.r.random() < .5))
    for sx in (-1, 1):
        b.gradins(sx * 10, c - 8, c + 7, sx, P, 3)
        for z in (c - 11, c + 10): b.cage(sx * 8, z, {**P, 'accent': 'purpur_block'}, h=2)
        for k, z in enumerate((c - 6, c - 1, c + 4)): b.p(sx * 14, 5, z, 'purpur_block') if False else None
    b.station(0, c + 12, P)
    for x in range(-8, 9):
        for y in range(1, 6): b.si(x, y, c + 14, 'end_stone_bricks')
    for i in range(-2, 3): b.cadre(i * 2, 8, c + RL - 2, 'north', elytres() if i % 2 == 0 else 'dragon_head') if b.lire(i * 2, 8, c + RL - 1) else None
    # Porte
    b.boite(-3, 1, c - RL - 1, 3, 7, c - RL + 1, 'purpur_block'); b.boite(-1, 1, c - RL - 1, 1, 4, c - RL + 2, 'air'); b.boite(-2, 1, c - RL - 2, -2, 5, c - RL - 2, 'purpur_pillar[axis=y]'); b.boite(2, 1, c - RL - 2, 2, 5, c - RL - 2, 'purpur_pillar[axis=y]')
    for x in (-2, 2): b.p(x, 6, c - RL - 2, 'end_rod[facing=up]'); b.p(x, 4, c - RL - 3, 'dragon_wall_head[facing=north]')
    # Tours élancées et vaisseau
    for a, h in ((35, 24), (145, 30), (215, 22), (325, 34)):
        x, z = round(23 * math.cos(math.radians(a))), c + round(23 * math.sin(math.radians(a)))
        for y in range(1, h): b.boite(x - 2, y, z - 2, x + 2, y, z + 2, 'end_stone_bricks' if y % 6 else 'purpur_block'); b.boite(x - 1, y, z - 1, x + 1, y, z + 1, 'air')
        for i in (-2, 2):
            for k in (-2, 2): b.boite(x + i, 1, z + k, x + i, h, z + k, 'purpur_pillar[axis=y]'); b.p(x + i, h + 1, z + k, 'end_rod[facing=up]')
        for y in range(5, h - 2, 6): b.boite(x, y, z - 2, x, y + 2, z - 2, 'magenta_stained_glass'); b.boite(x, y, z + 2, x, y + 2, z + 2, 'magenta_stained_glass')
        b.boite(x - 3, h, z - 3, x + 3, h, z + 3, 'purpur_block'); b.boite(x - 1, h + 1, z - 1, x + 1, h + 1, z + 1, 'purpur_slab[type=bottom]'); b.boite(x, h + 1, z, x, h + 4, z, 'purpur_pillar[axis=y]'); b.p(x, h + 5, z, 'end_rod[facing=up]')
    sx0, sy, sz0 = 18, 26, 6
    for t in range(0, 19):   # coque
        larg = [0, 1, 1, 2, 2, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 2, 2, 2, 1][t]
        for x in range(-larg, larg + 1):
            for y in range(0, 4):
                bord = abs(x) == larg or y == 0
                if abs(x) <= larg - (1 if y == 0 else 0) or larg < 2: b.p(sx0 + x, sy + y, sz0 + t, 'purpur_block' if y == 3 and bord else 'end_stone_bricks' if bord or t in (0, 18) else 'air')
        if larg > 1: b.boite(sx0 - larg + 1, sy + 2, sz0 + t, sx0 + larg - 1, sy + 2, sz0 + t, 'purpur_block')
    b.boite(sx0, sy + 3, sz0 + 9, sx0, sy + 14, sz0 + 9, 'purpur_pillar[axis=y]'); b.p(sx0, sy + 4, sz0 - 1, 'dragon_wall_head[facing=north]'); b.p(sx0, sy + 4, sz0, 'purpur_block'); b.p(sx0, sy + 15, sz0 + 9, 'end_rod[facing=up]')
    for y in range(6, 13):
        for x in range(-4, 5):
            if abs(x) <= 4 - abs(y - 9) // 2: b.si(sx0 + x, sy + y, sz0 + 8, 'magenta_wool' if (x + y) % 5 == 0 else 'purple_wool')
    b.arrivee = (0, 1, c - RL + 3, 'south'); b.ecrire('citadelle_end')

# ───────── Dôme sous-marin ─────────
CORAUX = ('tube', 'brain', 'bubble', 'fire', 'horn')
def dome_ocean():
    b = B(12); c = 30; Q = 22; C = lambda: b.r.choice(CORAUX)
    for x in range(-29, 30):
        for z in range(1, 60):
            d = math.hypot(x, z - c)
            if d < 28.6: b.p(x, 0, z, b.r.choice(['sand', 'sand', 'sand', 'gravel', 'sandstone']))
            if 26.5 < d < 28 and b.r.random() < .22 and abs(x) > 3: b.boite(x, 1, z, x, b.r.randint(1, 3), z, b.r.choice([C() + '_coral_block', 'mossy_cobblestone', 'prismarine']))
    # Dôme de verre, deux blocs d'eau, seconde peau
    for y in range(0, Q + 5):
        for x in range(-Q - 4, Q + 5):
            for z in range(c - Q - 4, c + Q + 5):
                d = math.sqrt(x * x + (y * 1.18) ** 2 + (z - c) ** 2); a = (math.degrees(math.atan2(z - c, x)) + 360) % 30
                if y == 0:
                    if d <= Q + 3.4: b.p(x, 0, z, 'prismarine_bricks')
                elif Q - .6 < d <= Q + .4: b.p(x, y, z, 'dark_prismarine' if a < 2 or a > 28 or y in (9, 10) else 'glass')
                elif Q + .4 < d <= Q + 2.4: b.p(x, y, z, 'water[level=0]' if b.r.random() > .012 else 'sea_lantern')
                elif Q + 2.4 < d <= Q + 3.4: b.p(x, y, z, 'dark_prismarine' if a < 2 or a > 28 or y in (8, 9) else 'light_blue_stained_glass')
    b.boite(-1, 19, c - 1, 1, 19, c + 1, 'sea_lantern')
    for x in range(-Q, Q + 1):
        for z in range(c - Q, c + Q + 1):
            d = math.hypot(x, z - c)
            if d < Q - .6:
                canal = 6.5 < d < 8.5 or x == 0 and d > 8
                b.p(x, 0, z, 'light_blue_stained_glass' if canal else 'dark_prismarine' if int(d) % 6 == 3 or abs(x) == 1 and d > 8 else 'prismarine_bricks' if (x + z) % 3 else 'prismarine')
                if canal: b.p(x, -1, z, 'sea_lantern' if (x + z) % 2 == 0 or x == 0 else 'water[level=0]')
    # Monument central et conduit
    for k in range(3): b.boite(-3 + k, 1 + k, c - 3 + k, 3 - k, 1 + k, c + 3 - k, ['dark_prismarine', 'prismarine_bricks', 'sea_lantern'][k])
    for i in (-1, 1):
        for k in (-1, 1): b.boite(3 * i, 2, c + 3 * k, 3 * i, 6, c + 3 * k, 'prismarine_wall'); b.p(3 * i, 7, c + 3 * k, 'sea_lantern')
    b.p(0, 6, c, 'conduit[waterlogged=false]'); b.p(0, 4, c, 'prismarine_wall')
    # Bassins de corail
    for a in (45, 135, 225, 315):
        x0, z0 = round(14.5 * math.cos(math.radians(a))), c + round(14.5 * math.sin(math.radians(a)))
        for x in range(-3, 4):
            for z in range(-3, 4):
                d = math.hypot(x, z)
                if d <= 3.3:
                    b.p(x0 + x, 1, z0 + z, 'prismarine_brick_wall' if False else 'prismarine_bricks' if d > 2.4 else 'water[level=0]')
                    if d <= 2.4: b.p(x0 + x, 0, z0 + z, b.r.choice([C() + '_coral_block', 'sand', 'sea_lantern'])); b.p(x0 + x, 1, z0 + z, b.r.choice(['water[level=0]', C() + '_coral_fan[waterlogged=true]', C() + '_coral[waterlogged=true]', 'sea_pickle[pickles=4,waterlogged=true]'])); b.p(x0 + x, 2, z0 + z, 'lily_pad') if b.r.random() < .12 else None
        b.boite(x0, 1, z0, x0, 3, z0, C() + '_coral_block'); b.p(x0, 4, z0, C() + '_coral_block')
    P = pal(marche='prismarine_bricks', marche_esc='prismarine_brick', rebord='dark_prismarine', accent='dark_prismarine', machine='prismarine_bricks', dalle='sea_lantern', dalle_bord='dark_prismarine', dalle_slab='dark_prismarine_slab[type=bottom]', lampe='sea_lantern', bois='warped', encre='white', sur_rebord='sea_lantern',
            armure=lambda: dict(garniture=(b.r.choice(['diamond', 'lapis']), b.r.choice(['tide', 'coast'])), tete=b.r.choice([None, 'turtle_helmet', 'dragon_head']), ailes=b.r.random() < .3))
    for sx in (-1, 1): b.gradins(sx * 12, c - 8, c + 7, sx, P, 4); b.arbre(sx * 6, 1, c - 12, 'prismarine_wall', 'tube_coral_block', 3, 1) if False else None
    b.station(0, c + 14, P)
    for x in range(-8, 9):
        for y in range(1, 6): b.si(x, y, c + 16, 'prismarine_bricks')
    # Sas d'entrée en verre
    for z in range(1, c - Q + 3):
        for x in range(-3, 4):
            for y in range(0, 6):
                d = max(abs(x), 0) + max(0, y - 3)
                if y == 0: b.p(x, 0, z, 'dark_prismarine' if abs(x) == 2 else 'sea_lantern' if x == 0 and z % 3 == 0 else 'prismarine_bricks')
                elif abs(x) < 2 and y < 4: b.p(x, y, z, 'air')
                elif d <= 3 and (abs(x) <= 2 or y <= 3): b.p(x, y, z, 'dark_prismarine' if z % 4 == 1 or z == c - Q + 2 else 'light_blue_stained_glass' if abs(x) == 2 or y == 4 else None)
    b.arrivee = (0, 1, c - Q + 2, 'south'); b.ecrire('dome_ocean')

# ───────── Tour de mage ─────────
def tour_de_mage():
    b = B(13); W, Z, c = 17, 58, 16; M = b.melange(*['stone_bricks'] * 4, 'cobbled_deepslate', 'mossy_stone_bricks', 'andesite', 'cracked_stone_bricks')
    terrain(b, -W, 0, W, Z, b.melange('grass_block', 'grass_block', 'podzol', 'moss_block'), ['fern', 'short_grass', 'red_mushroom', 'brown_mushroom', None, None, None, None, None, None])
    b.boite(-1, 0, 0, 1, 0, c, b.melange('gravel', 'cobblestone', 'mossy_cobblestone')); b.boite(-1, 1, 0, 1, 1, 8, 'air')
    H = 36
    for y in range(0, H): b.disque(0, y, c, 8, M, y > 0)
    for y in range(0, 4): b.disque(0, y, c, 9, 'cobbled_deepslate', True)
    for a in range(0, 360, 45):
        x, z = round(9 * math.cos(math.radians(a))), c + round(9 * math.sin(math.radians(a)))
        if a != 270: b.boite(x, 1, z, x, H - 1, z, 'polished_deepslate')
        else: b.boite(x, 8, z, x, H - 1, z, 'polished_deepslate')
    for e in range(5): b.disque(0, 7 * e, c, 7, 'spruce_planks' if e % 2 else 'dark_oak_planks'); b.disque(0, 7 * e, c, 3, 'polished_andesite' if e != 3 else 'purple_concrete', True)
    for x in range(-7, 8):
        for z in range(c - 7, c + 8):
            if math.hypot(x, z - c) < 7.6: b.p(x, 1, z, 'air')
    for sx in (-1, 1):   # hall : tapis, gardes, bibliothèques, bannières et lanternes
        b.armure(sx * 3, 1, c - 6, 'south', ('amethyst', 'eye'), main=epee())
        for z in (c - 3, c + 3): b.p(sx * 4, 6, z, 'lantern[hanging=true]')
        b.boite(sx * 4, 1, c - 5, sx * 5, 3, c - 5, 'bookshelf'); b.p(sx * 5, 4, c - 5, 'purple_candle[candles=3,lit=true]'); b.p(sx * 4, 4, c - 5, 'potted_red_mushroom')
    b.boite(-1, 1, c - 7, 1, 1, c - 4, 'purple_carpet'); b.p(-2, 1, c + 5, 'enchanting_table'); b.p(2, 1, c + 5, 'cartography_table'); b.p(0, 1, c + 6, 'lectern[facing=north]')
    # Couronne, balcon et toit pointu
    b.disque(0, H, c, 11, 'polished_deepslate'); b.disque(0, H + 1, c, 11, 'stone_brick_wall', True); b.disque(0, H, c, 7, 'dark_oak_planks')
    for y in range(H + 1, H + 7): b.disque(0, y, c, 7, 'purple_stained_glass' if y in (H + 2, H + 3, H + 4) else M, True)
    for a in range(0, 360, 45): x, z = round(7 * math.cos(math.radians(a))), c + round(7 * math.sin(math.radians(a))); b.boite(x, H + 1, z, x, H + 6, z, 'polished_deepslate')
    b.boite(-1, H + 1, c - 7, 1, H + 3, c - 7, 'air')
    for i in range(20): b.disque(0, H + 7 + i, c, max(.3, 9.4 - i * .55 if i < 3 else 8.6 - i * .46), 'purple_concrete' if i % 5 else 'magenta_concrete', i < 17)
    b.p(0, H + 27, c, 'amethyst_block'); b.p(0, H + 28, c, 'amethyst_cluster[facing=up]')
    # Escalier en colimaçon, en dalles
    u = []
    for q in [(round(6 * math.cos(math.radians(a))), c + round(6 * math.sin(math.radians(a)))) for a in range(0, 360, 3)]:
        if u and u[-1] == q: continue
        if u and u[-1][0] != q[0] and u[-1][1] != q[1]: u.append((u[-1][0], q[1]) if math.hypot(u[-1][0], q[1] - c) > math.hypot(q[0], u[-1][1] - c) else (q[0], u[-1][1]))
        u.append(q)
    if u[0][0] != u[-1][0] and u[0][1] != u[-1][1]: u.append((u[-1][0], u[0][1]))
    for i in range(72):
        x, z = u[i % len(u)]; y, h = 1 + i // 2, i % 2
        for t in range(1, 5): b.p(x, y + t, z, 'air')
        b.p(x, y, z, f"spruce_slab[type={'top' if h else 'bottom'}]")
    marches = {(u[i % len(u)][0], 1 + i // 2, u[i % len(u)][1]) for i in range(72)}
    libre = lambda x, y, z: b.v(x, y, z) and not any((x, y - k, z) in marches for k in range(0, 5))
    # Étages : hall, bibliothèque, alchimie, enchantement, observatoire
    for e in range(5):
        y = 7 * e + 1
        for a in range(22, 360, 45):
            x, z = round(8 * math.cos(math.radians(a))), c + round(8 * math.sin(math.radians(a))); b.boite(x, y + 2, z, x, y + 3, z, 'purple_stained_glass' if e % 2 else 'orange_stained_glass')
        b.lustre(0, y + 5, c, 'dark_oak', 'soul_lantern' if e in (2, 3) else 'lantern', 1, 1) if e else None
    for x, z, f in ((-3, c - 1, 'east'), (3, c - 1, 'west')):
        for y in range(8, 11): b.boite(x, y, z, x, y, z + 2, 'bookshelf')
    for x in (-2, 2): b.p(x, 8, c + 3, 'lectern[facing=north,has_book=false,powered=false]')
    b.boite(-1, 8, c + 3, 1, 10, c + 3, 'bookshelf'); b.p(0, 8, c, 'dark_oak_fence'); b.p(0, 9, c, 'dark_oak_pressure_plate')
    for x, z in ((-3, c - 1), (-3, c + 1), (3, c - 1), (3, c + 1), (0, c + 3)): b.p(x, 15, z, 'polished_andesite'); b.p(x, 16, z, 'brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=true]')
    b.p(-3, 15, c, 'water_cauldron[level=3]'); b.p(3, 15, c, 'lava_cauldron'); b.shulkers(-1, 15, c - 3, 3, 'x', ('purple', 'magenta', 'cyan'))
    for dx in range(-3, 4):
        for dz in range(-3, 4):
            if max(abs(dx), abs(dz)) == 3 and abs(dx) != abs(dz) and libre(dx, 22, c + dz) and not (dz == -3 and abs(dx) < 2): b.boite(dx, 22, c + dz, dx, 23, c + dz, 'bookshelf')
    b.p(0, 22, c, 'enchanting_table'); b.lit(-1, 29, c + 1, 'south', 'purple'); b.p(1, 29, c + 2, 'barrel[facing=up]'); b.p(1, 30, c + 2, 'lantern'); b.armure(3, 29, c - 1, 'west', ('amethyst', 'eye'), ailes=True); b.armure(-3, 29, c - 1, 'east', ('amethyst', 'spire'))
    # Observatoire sous le toit : lunette et cristal
    v = b.vue(0, H, 0); v.boite(0, 1, c, 0, 2, c, 'polished_deepslate_wall'); v.p(0, 3, c, 'waxed_copper_block'); v.p(0, 4, c - 1, 'waxed_copper_block'); v.p(0, 5, c - 2, 'waxed_copper_block'); v.p(0, 5, c - 3, 'waxed_copper_bulb[lit=true]'); v.boite(0, 9, c, 0, 11, c, 'amethyst_block'); v.boite(0, 12, c, 0, 20, c, 'iron_chain[axis=y]')
    for a in range(30, 360, 60):
        x, z = round(5 * math.cos(math.radians(a))), c + round(5 * math.sin(math.radians(a))); v.p(x, 1, z, 'chiseled_bookshelf[facing=north]'); v.p(x, 2, z, 'purple_candle[candles=4,lit=true]')
    # Entrée et jardin aux champignons, cercle rituel
    b.boite(-1, 1, c - 9, 1, 4, c - 7, 'air'); b.boite(-2, 1, c - 9, -2, 5, c - 9, 'polished_deepslate'); b.boite(2, 1, c - 9, 2, 5, c - 9, 'polished_deepslate'); b.boite(-2, 5, c - 9, 2, 5, c - 9, 'chiseled_stone_bricks'); b.p(0, 4, c - 9, 'soul_lantern[hanging=true]')
    for x0, z0, h, k in ((-12, 6, 6, 'red'), (12, 5, 5, 'brown'), (13, 28, 7, 'red'), (-13, 27, 6, 'brown'), (-12, 52, 7, 'red'), (12, 53, 6, 'brown')):
        b.boite(x0, 1, z0, x0, h, z0, 'mushroom_stem')
        if k == 'brown': b.disque(x0, h + 1, z0, 3, 'brown_mushroom_block')
        else:
            for y in range(h - 2, h + 1): b.disque(x0, y, z0, 2, 'red_mushroom_block', True)
            b.disque(x0, h + 1, z0, 1.4, 'red_mushroom_block')
    r0 = 42
    b.disque(0, 0, r0, 8, 'polished_deepslate', True); b.disque(0, 0, r0, 5, 'amethyst_block', True)
    for x in range(-9, 10):
        for z in range(r0 - 9, r0 + 10):
            if math.hypot(x, z - r0) < 9: b.p(x, 1, z, 'air')
    for a in range(0, 360, 45):
        x, z = round(8 * math.cos(math.radians(a))), r0 + round(8 * math.sin(math.radians(a))); b.boite(x, 1, z, x, 4 + (a // 45) % 2, z, 'polished_deepslate' if a % 90 else 'chiseled_deepslate'); b.p(x, 5 + (a // 45) % 2, z, 'soul_lantern')
    b.boite(0, 1, r0, 0, 1, r0, 'crying_obsidian'); b.boite(0, 6, r0, 0, 9, r0, 'amethyst_block'); b.p(0, 5, r0, 'amethyst_cluster[facing=down]'); b.p(0, 10, r0, 'amethyst_cluster[facing=up]')
    for i, k, f in ((1, 0, 'east'), (-1, 0, 'west'), (0, 1, 'south'), (0, -1, 'north')): b.p(i, 7, r0 + k, 'purple_stained_glass'); b.p(i, 8, r0 + k, f'amethyst_cluster[facing={f}]')
    # Archives interdites
    P = pal(sol=lambda u, z: 'purple_concrete' if u == 1 else 'polished_deepslate' if u == 3 or z % 5 == 0 else 'dark_oak_planks', vitre='purple_stained_glass', lampe='pearlescent_froglight[axis=y]', marche='polished_deepslate', marche_esc='polished_deepslate', rebord='dark_oak_planks', mur=M, pilier='stripped_dark_oak_log[axis=y]', fond='bookshelf',
            vitrail='purple_stained_glass', arc='dark_oak', voute=b.melange('stone_bricks', 'stone_bricks', 'cobbled_deepslate', 'mossy_stone_bricks'), nervure='polished_deepslate', lanterne='soul_lantern[hanging=true]', accent='amethyst_block', machine='polished_deepslate', dalle='crying_obsidian', dalle_bord='amethyst_block', dalle_slab='polished_deepslate_slab[type=bottom]',
            bois='dark_oak', encre='white', niche='purple_candle[candles=4,lit=true]', boites=('purple', 'magenta', 'black'), armure=lambda: dict(garniture=('amethyst', b.r.choice(['eye', 'spire', 'vex'])), tete=b.r.choice([None, 'dragon_head', 'creeper_head']), ailes=b.r.random() < .4))
    b.disque(0, 0, c, 3, 'dark_oak_planks') ; b.boite(-1, 1, c - 2, 1, 4, c + 2, 'air')
    descente(b, -1, 0, c - 2, 'south', 14, 3, 'polished_deepslate', 'stone_bricks', 'dark_oak_planks')
    crypte(b, P, 28, 0, -15, c + 13, mur=6, h=5, forme='tonneau')
    b.arrivee = (0, 1, 2, 'south'); b.ecrire('tour_de_mage')

# ───────── Forteresse du Nether ─────────
def forteresse_nether():
    b = B(9); W, Z = 27, 68; N = b.melange(*['nether_bricks'] * 5, 'red_nether_bricks', 'cracked_nether_bricks'); BL = b.melange(*['polished_blackstone_bricks'] * 5, 'cracked_polished_blackstone_bricks', 'gilded_blackstone')
    for x in range(-W, W + 1):
        for z in range(0, Z + 1): b.p(x, 0, z, b.r.choice(['netherrack', 'netherrack', 'crimson_nylium', 'blackstone', 'magma_block'])); b.p(x, 1, z, b.r.choice(['crimson_roots', 'crimson_fungus', None, None, None, None, None, None]))
    # Douve de lave et pont
    for x in range(-W + 1, W):
        for z in range(2, Z - 1):
            if not (abs(x) <= 22 and 6 <= z <= 64) : b.p(x, 0, z, 'lava[level=0]'); b.p(x, 1, z, 'air'); b.p(x, -1, z, 'blackstone')
    b.boite(-3, 0, 0, 3, 0, 9, 'polished_blackstone_bricks'); b.boite(-3, 1, 0, 3, 1, 9, 'air')
    for z in range(0, 6):
        for x in (-3, 3): b.p(x, 1, z, 'nether_brick_wall' if z % 3 else 'polished_blackstone_bricks'); b.p(x, 2, z, 'soul_lantern') if z % 3 == 0 else None
    # Enceinte
    for k in range(2): b.murs(-21 + k, 1, 7 + k, 21 - k, 10, 63 - k, N)
    b.murs(-21, 11, 7, 21, 11, 63, 'nether_bricks')
    for x in range(-21, 22, 2):
        for z in (7, 63): b.boite(x, 12, z, x, 13, z, 'nether_brick_wall' if x % 4 else 'nether_bricks')
    for z in range(7, 64, 2):
        for x in (-21, 21): b.boite(x, 12, z, x, 13, z, 'nether_brick_wall' if z % 4 == 1 else 'nether_bricks')
    for z in range(14, 60, 8):
        for sx in (-1, 1): b.boite(sx * 21, 3, z, sx * 21, 8, z + 1, 'orange_stained_glass'); b.boite(sx * 20, 3, z, sx * 20, 8, z + 1, 'lava[level=0]'); b.boite(sx * 19, 2, z - 1, sx * 19, 9, z + 2, 'nether_bricks')
    for cx in (-20, 20):
        for cz in (8, 62):
            tourelle(b, cx, cz, 4.4, 19, BL, 'red_nether_bricks', 'polished_blackstone', 1.6)
            for a in (0, 90, 180, 270): x, z = cx + round(5 * math.cos(math.radians(a))), cz + round(5 * math.sin(math.radians(a))); b.boite(x, 8, z, x, 11, z, 'orange_stained_glass') if False else None
    b.boite(-5, 1, 6, 5, 13, 9, BL); b.boite(-6, 14, 5, 6, 14, 10, 'nether_bricks')
    for x in range(-6, 7, 2): b.p(x, 15, 5, 'nether_bricks'); b.p(x, 15, 10, 'nether_bricks')
    b.boite(-2, 1, 6, 2, 6, 9, 'air'); b.boite(-1, 7, 6, 1, 7, 9, 'air')
    for x in (-4, 4): b.p(x, 6, 5, 'wither_skeleton_wall_skull[facing=north]'); b.banniere(x, 5, 5, 'north', 'black', ('skull', 'orange'), ('border', 'red')); b.p(x, 9, 5, 'shroomlight')
    b.p(0, 10, 5, 'dragon_wall_head[facing=north]')
    # Grande nef
    P = pal(sol=lambda u, z: 'gold_block' if u == 1 and z % 5 == 0 else 'polished_blackstone' if u == 1 else 'crimson_planks' if u in (2, 3) else 'chiseled_polished_blackstone' if z % 5 == 0 else 'polished_blackstone_bricks', vitre='orange_stained_glass', lampe='lava[level=0]', marche='polished_blackstone_bricks', marche_esc='polished_blackstone_brick', rebord='gilded_blackstone',
            mur=N, pilier='polished_basalt[axis=y]', fond='crimson_hyphae[axis=y]', vitrail='orange_stained_glass', arc='nether_brick', voute=N, nervure='polished_blackstone_bricks', lanterne='soul_lantern[hanging=true]', chaine=3, accent='gilded_blackstone', machine='polished_blackstone_bricks', dalle='shroomlight', dalle_bord='gold_block',
            dalle_slab='polished_blackstone_brick_slab[type=bottom]', bois='crimson', encre='yellow', niche='orange_candle[candles=4,lit=true]', boites=('red', 'orange', 'black'), lampe_rosace='shroomlight', trophee='wither_skeleton',
            armure=lambda: dict(garniture=(b.r.choice(['gold', 'redstone', 'netherite']), b.r.choice(['snout', 'rib', 'ward'])), tete=b.r.choice([None, 'wither_skeleton_skull', 'dragon_head']), ailes=b.r.random() < .25))
    v = b.vue(0, 0, 10)
    D, q = nef(v, P, 50, allee=4, mur=9, h=10, forme='ogive', gradins=((1, None),))
    niches_garnies(v, P, 0, 43, D, 4, bois='crimson'); entree(v, P, D, 12, 2, (('gradient_up', 'orange'), ('skull', 'yellow'), ('border', 'black')), 'red')
    fond(v, P, 50, D); rosace(v, 50, 12, 3, P, 'shroomlight')
    for z in range(10, 45, 10): v.lustre(0, 8 + q[0], z, 'crimson', r=2, chaine=5)
    for z in range(3, 48):
        for x in range(-7, 8):
            y = 9 + q[abs(x)]
            if z % 5 and v.v(x, y, z) and b.r.random() < .1:
                n = b.r.randint(1, 4)
                for i in range(n): v.p(x, y - i, z, 'weeping_vines_plant' if i < n - 1 else 'weeping_vines[age=25]')
    b.arrivee = (0, 1, 13, 'south'); b.ecrire('forteresse_nether')

# ───────── Bunker ─────────
def bunker():
    b = B(11); L = 56
    P = pal(sol=lambda u, z: ('yellow_concrete' if (z // 2) % 2 else 'black_concrete') if u == 1 else 'gray_concrete' if u == 3 or z % 5 == 0 else 'light_gray_concrete', vitre='yellow_stained_glass', lampe='sea_lantern', marche='polished_andesite', marche_esc='polished_andesite', rebord='gray_concrete', mur=b.melange(*['light_gray_concrete'] * 5, 'smooth_stone'),
            pilier='gray_concrete', fond='iron_block', vitrail='yellow_stained_glass', arc='andesite', voute='light_gray_concrete', nervure='gray_concrete', lanterne='redstone_lamp[lit=true]', chaine=0, accent='yellow_concrete', machine='gray_concrete', dalle='sea_lantern', dalle_bord='black_concrete', dalle_slab='smooth_stone_slab[type=bottom]',
            bois='dark_oak', encre='yellow', niche='waxed_copper_bulb[lit=true]', boites=('gray', 'yellow', 'black'), armure=lambda: dict(garniture=(b.r.choice(['iron', 'gold', 'copper']), b.r.choice(['sentry', 'ward', 'bolt'])), tete=b.r.choice([None, None, 'creeper_head']), ailes=b.r.random() < .3), trophee='creeper')
    D, q = nef(b, P, L, mur=7, h=4, forme='gradins', verriere='yellow_stained_glass', gradins=((1, 14), (26, 33), (45, 48)))
    niches_garnies(b, P, 0, 14, D, 4); niches_garnies(b, P, 25, 33, D, 4)
    for z, g, d in ((20, 'commandement', 'dortoir'), (39, 'armurerie', 'generateur')):
        chapelle(b, P, -1, z, D, g); chapelle(b, P, 1, z, D, d)
        for sx in (-1, 1): b.panneau(sx * (D - 1), 4, z - 5, 'west' if sx > 0 else 'east', ['', {'commandement': 'COMMANDEMENT', 'dortoir': 'DORTOIR', 'armurerie': 'ARMURERIE', 'generateur': 'GÉNÉRATEUR'}[g if sx < 0 else d]], 'dark_oak', 'yellow') if b.lire(sx * D, 4, z - 5) else None
    # Table des cartes à la première croisée, tuyaux au plafond
    b.boite(-2, 1, 19, 2, 1, 21, 'dark_oak_slab[type=top]'); b.cadre(0, 2, 20, 'up', 'filled_map', invisible=False); b.cadre(-1, 2, 20, 'up', 'compass'); b.cadre(1, 2, 20, 'up', 'recovery_compass')
    for x in (-2, 2): b.p(x, 2, 19, 'lantern'); b.p(x, 2, 21, 'lantern')
    for sx in (-1, 1):
        for z in range(1, L - 3): b.si(sx * 5, 7 + q[5], z, 'waxed_copper_block' if z % 5 == 0 else 'waxed_exposed_cut_copper')
    fond(b, P, L, D); entree(b, P, D, 9, 0, (('stripe_bottom', 'black'), ('stripe_top', 'black'), ('creeper', 'black')), 'yellow')
    # Porte blindée : cadre rayé, battants entrouverts
    for x in range(-3, 4):
        for y in range(1, 7):
            if abs(x) > 1 or y > 3: b.p(x, y, 0, 'yellow_concrete' if (x + y) % 3 else 'black_concrete')
    b.colline(roche=('stone', 'stone', 'andesite', 'cobblestone'), porte='dark_oak', lanterne='lantern'); z0 = -3
    for z in range(z0, 0):
        for x in (-2, 2): b.boite(x, 1, z, x, 3, z, 'gray_concrete')
        b.boite(-2, 4, z, 2, 4, z, 'yellow_concrete' if z % 2 else 'black_concrete'); b.boite(-1, 0, z, 1, 0, z, 'polished_andesite')
    b.boite(-2, 1, -1, -2, 3, -1, 'iron_block'); b.boite(2, 1, -1, 2, 3, -1, 'iron_block'); b.ecrire('bunker')

# ───────── Coffre-fort ─────────
def coffre_fort():
    b = B(2); L = 56
    P = pal(sol=lambda u, z: 'gold_block' if u == 1 else 'polished_blackstone' if u == 2 else 'chiseled_polished_blackstone' if z % 5 == 0 else 'polished_blackstone_bricks', vitre='yellow_stained_glass', lampe='ochre_froglight[axis=y]', marche='polished_blackstone', marche_esc='polished_blackstone', rebord='gold_block', mur='iron_block', pilier='polished_blackstone_bricks',
            fond='netherite_block', vitrail='yellow_stained_glass', arc='polished_blackstone_brick', voute=b.melange('polished_blackstone_bricks', 'polished_blackstone_bricks', 'polished_blackstone'), nervure='iron_block', lanterne='lantern[hanging=true]', accent='gold_block', machine='polished_blackstone', dalle='ochre_froglight[axis=y]', dalle_bord='netherite_block',
            dalle_slab='polished_blackstone_slab[type=bottom]', bois='dark_oak', encre='yellow', niche='heavy_core', boites=('yellow', 'black', 'white'), armure=lambda: dict(garniture=('gold', b.r.choice(['silence', 'ward', 'eye'])), tete=b.r.choice([None, 'dragon_head', 'piglin_head']), ailes=b.r.random() < .4), trophee='dragon')
    D, q = nef(b, P, L, mur=7, h=6, forme='tonneau', gradins=((21, 28), (41, 49)))
    niches_garnies(b, P, 20, 28, D, 4); niches_garnies(b, P, 40, 49, D, 4)
    # Hall de la banque : guichets, coffres individuels, bancs
    for sx in (-1, 1):
        f = 'west' if sx > 0 else 'east'
        for z in range(2, 12):
            b.boite(sx * 6, 1, z, sx * 7, 3, z, 'polished_blackstone'); b.p(sx * 5, 1, z, 'dark_oak_slab[type=top]' if z % 5 else 'gold_block'); b.p(sx * 5, 2, z, 'iron_bars[north=true,south=true]' if z % 5 else 'lantern')
            for y in (1, 2, 3): b.p(sx * 6, y, z, f'barrel[facing={f}]')
            if z % 5 in (2, 3): b.boite(sx * 7, 4, z, sx * 7, 5, z, 'gold_block' if z % 5 == 2 else 'raw_gold_block')
    # La porte ronde, grande ouverte
    z0 = 15
    for x in range(-D, D + 1):
        for y in range(1, 7 + q[min(abs(x), D)] + 1):
            d = math.hypot(x, y - 5)
            if d > 4.4:
                for z in (z0, z0 + 1): b.p(x, y, z, 'gold_block' if d < 5.4 else 'iron_block' if d < 6.4 else 'netherite_block' if (x + y) % 5 == 0 else 'iron_block')
    b.boite(-3, 0, z0, 3, 0, z0 + 1, 'netherite_block'); b.boite(-3, 1, z0, -2, 1, z0 + 1, 'air'); b.boite(2, 1, z0, 3, 1, z0 + 1, 'air')
    for y in range(0, 10):
        for k in range(-5, 6):
            d = math.hypot(k, y - 5)
            if d <= 4.4 and y > 0:
                b.p(-6, y, z0 - 5 + k, 'gold_block' if 3.4 < d else 'iron_block' if d > 1.2 else 'netherite_block'); b.p(-7, y, z0 - 5 + k, 'iron_block') if d < 3.6 else None
                if d < .5: b.p(-5, y, z0 - 5 + k, 'gold_block')
                elif abs(d - 2) < .4 and (k == 0 or y == 5): b.p(-5, y, z0 - 5 + k, 'lightning_rod[facing=east]')
    for a in range(0, 360, 45): b.p(round(5 * math.cos(math.radians(a))), 5 + round(5 * math.sin(math.radians(a))), z0 - 1, 'waxed_lightning_rod[facing=north]') if a not in (225, 270, 315) else None
    c = 35
    for sx, k in ((-1, 'lingots'), (1, 'tresor')): chapelle(b, P, sx, c, D, k)
    b.disque(0, 0, c, 4, 'netherite_block', True); b.disque(0, 0, c, 2, 'ochre_froglight[axis=y]', True); b.tresor(0, 1, c, 3, ('gold_block', 'diamond_block', 'netherite_block'))
    for x in (-3, 3):
        for z in (c - 3, c + 3): b.p(x, 1, z, 'gold_block'); b.p(x, 2, z, 'lantern')
    fond(b, P, L, D); rosace(b, L, 10, 2, P); entree(b, P, D, 9, 2, (('gradient', 'yellow'), ('rhombus', 'orange'), ('border', 'yellow')), 'black')
    x0, x1 = -12, 12; b.colline(roche=('stone', 'stone', 'deepslate[axis=y]', 'andesite'))
    # Façade de banque
    b.boite(-9, 0, -5, 9, 0, -1, 'polished_blackstone'); b.boite(-9, 1, -3, 9, 9, -1, 'polished_blackstone_bricks'); b.boite(-1, 1, -5, 1, 3, -1, 'air')
    for x in (-8, -5, -2, 2, 5, 8): b.boite(x, 1, -4, x, 8, -4, 'quartz_pillar[axis=y]')
    b.boite(-9, 9, -5, 9, 9, -3, 'smooth_quartz')
    for i in range(5): b.boite(-9 + 2 * i, 10 + i, -4, 9 - 2 * i, 10 + i, -3, 'smooth_quartz')
    b.boite(-1, 11, -5, 1, 12, -5, 'gold_block'); b.boite(-2, 4, -4, 2, 4, -4, 'gold_block')
    for x in (-3, 3): b.p(x, 6, -4, 'lantern'); b.p(x, 5, -4, 'polished_blackstone_wall') if b.v(x, 5, -4) else None
    b.ecrire('coffre_fort')

# ───────── Entrepôt ─────────
def salle_de_stockage():
    b = B(3); L = 58; D = 14
    P = pal(sol=lambda u, z: 'stripped_dark_oak_log[axis=z]' if u == 1 else 'polished_deepslate' if u == 3 else 'dark_oak_planks', vitre='orange_stained_glass', lampe='shroomlight', marche='polished_andesite', marche_esc='polished_andesite', rebord='dark_oak_planks', mur='deepslate_tiles', pilier='stripped_dark_oak_log[axis=y]', fond='barrel[facing=up]', vitrail='orange_stained_glass',
            voute='dark_oak_planks', nervure='stripped_dark_oak_wood[axis=x]', lanterne='lantern[hanging=true]', accent='stripped_dark_oak_log[axis=y]', machine='polished_deepslate', dalle='shroomlight', dalle_bord='dark_oak_planks', dalle_slab='dark_oak_slab[type=bottom]', bois='dark_oak', encre='white', niche='lantern', boites=('orange', 'brown'),
            armure=lambda: dict(garniture=(b.r.choice(['copper', 'gold']), b.r.choice(['wayfinder', 'shaper'])), ailes=b.r.random() < .3))
    D_, q = nef(b, P, L, allee=9, mur=9, h=9, forme='toit', gradins=(), niches=False, lampes=False, pas=6)
    # Rayonnages perpendiculaires à l'allée, une famille d'objets par travée
    RAYONS = [('NETHERITE', 'netherite_ingot'), ('CRISTAUX', 'end_crystal'), ('TOTEMS', 'totem_of_undying'), ('OBSIDIENNE', 'obsidian'), ('ÉLYTRES', elytres()), ('POMMES', 'golden_apple'), ('ARMURES', piece('chest')), ('BOUTEILLES', 'experience_bottle'), ('PERLES', 'ender_pearl'), ('ÉPÉES', epee()), ('SPAWNERS', 'spawner'), ('OS', 'bone'), ('DIAMANTS', 'diamond_block'), ('MASSES', masse()), ('BALISES', 'beacon'), ('DÉBRIS', 'ancient_debris')]
    n = 0
    for z in range(6, 48, 6):
        for sx in (-1, 1):
            nom, item = RAYONS[n % len(RAYONS)]; n += 1
            b.boite(sx * 4, 1, z, sx * 13, 5, z, 'dark_oak_planks'); b.boite(sx * 4, 1, z, sx * 4, 6, z, 'stripped_dark_oak_log[axis=y]')
            for u in (5, 7, 9, 11):
                x = u if sx > 0 else -u - 1
                for y in range(1, 5): b.double(x, y, z - 1, 'north'); b.double(x, y, z + 1, 'south')
                if u in (5, 9): b.cadre(x + (sx < 0), 2, z - 2, 'north', item); b.cadre(x + (sx < 0), 2, z + 2, 'south', item)
            b.boite(sx * 5, 6, z - 1, sx * 12, 6, z + 1, 'dark_oak_slab[type=bottom]') if False else None
            b.boite(sx * 13, 1, z - 1, sx * 13, 5, z - 1, 'dark_oak_planks'); b.boite(sx * 13, 1, z + 1, sx * 13, 5, z + 1, 'dark_oak_planks')
            for u in range(5, 13): b.p(sx * u, 6, z, 'dark_oak_slab[type=bottom]')
            b.panneau(sx * 3, 4, z, 'west' if sx > 0 else 'east', ['', nom], 'dark_oak', 'white'); b.p(sx * 3, 6, z, 'lantern'); b.p(sx * 3, 5, z, 'dark_oak_fence') if b.v(sx * 3, 5, z) else None
            b.shulkers(sx * 6 if sx > 0 else -9, 7, z, 4, 'x', P['boites']) if n % 3 == 0 else None
            b.armure(sx * 11, 6.5, z, 'west' if sx > 0 else 'east', **P['armure']()) if n % 3 == 1 else None
        for x in range(-12, 13, 8): b.chaine(x, 8 + q[min(abs(x), 13)], z + 3, 2) if z + 3 < L - 4 else None
        b.boite(-13, 10, z, 13, 10, z, 'dark_oak_log[axis=x]'); b.boite(0, 11, z, 0, 9 + q[0], z, 'dark_oak_log[axis=y]')
    for z in range(9, 48, 6):
        for sx in (-1, 1): b.boite(sx * D_, 5, z - 1, sx * D_, 8, z + 1, 'orange_stained_glass'); b.boite(sx * (D_ + 1), 5, z - 1, sx * (D_ + 1), 8, z + 1, 'shroomlight')
    # Établis au centre de l'entrée et atelier de tri
    for sx in (-1, 1):
        for i, k in enumerate(('crafting_table', 'crafter', 'smithing_table', 'anvil[facing=west]', 'cartography_table')): b.p(sx * (6 + i), 1, 1, k); b.p(sx * (6 + i), 4, 1, 'barrel[facing=south]')
    fond(b, P, L, D_); rosace(b, L, 12, 3, P); entree(b, P, 9, 12, 3, (('stripe_center', 'orange'), ('border', 'brown')), 'black')
    for x in range(-D_ + 1, D_):
        if abs(x) > 8 and b.v(x, 1, L - 1) or b.est(x, 1, L - 1, 'deepslate_tiles'): b.boite(x, 1, L - 2, x, 4, L - 2, 'barrel[facing=north]') if abs(x) > 8 else None
    # Entrepôt de bois : avant-toit, contreforts, quai
    for z in range(-1, L + 2):
        for sx in (-1, 1): b.p(sx * (D_ + 2), 9, z, f"dark_oak_stairs[facing={'west' if sx > 0 else 'east'}]")
    for z in range(0, L + 1, 6):
        for sx in (-1, 1): b.boite(sx * (D_ + 2), 1, z, sx * (D_ + 2), 8, z, 'dark_oak_log[axis=y]')
    b.boite(-4, 0, -4, 4, 0, -1, 'dark_oak_planks')
    for x in (-3, 3): b.boite(x, 1, -3, x, 4, -3, 'dark_oak_log[axis=y]')
    b.boite(-4, 5, -4, 4, 5, -1, 'dark_oak_slab[type=bottom]')
    for x, z, h in ((-7, -2, 2), (-6, -2, 1), (7, -2, 2), (8, -2, 1), (7, -3, 1)): b.boite(x, 1, z, x, h, z, 'barrel[facing=up]')
    b.ecrire('salle_de_stockage')

# ───────── Ferme à spawners ─────────
def ferme_a_spawners():
    b = B(4); L = 60
    P = pal(sol=lambda u, z: 'gilded_blackstone' if u == 1 and z % 7 == 3 else 'polished_deepslate' if u in (1, 3) else 'deepslate_tiles', vitre='light_blue_stained_glass', lampe='sea_lantern', marche='deepslate_tiles', marche_esc='deepslate_tile', rebord='polished_deepslate', mur=b.melange(*['deepslate_bricks'] * 5, 'cracked_deepslate_bricks'), pilier='polished_basalt[axis=y]', fond='soul_soil',
            vitrail='light_blue_stained_glass', arc='deepslate_brick', voute=b.melange(*['deepslate_tiles'] * 4, 'cracked_deepslate_tiles'), nervure='polished_deepslate', lanterne='soul_lantern[hanging=true]', chaine=2, accent='bone_block[axis=y]', machine='polished_deepslate', dalle='sea_lantern', dalle_bord='bone_block[axis=y]', dalle_slab='polished_deepslate_slab[type=bottom]',
            bois='pale_oak', encre='white', niche='soul_lantern', boites=('white', 'light_gray'), armure=lambda: dict(garniture=('quartz', b.r.choice(['rib', 'bolt', 'sentry'])), tete=b.r.choice(['skeleton_skull', 'wither_skeleton_skull', None]), ailes=False), trophee='skeleton')
    D, q = nef(b, P, L, allee=9, etages=2, mur=8, h=7, forme='tonneau', gradins=((1, None),))
    niches_garnies(b, P, 0, L - 7, D, 3, bois='pale_oak')
    # Deux rangées de colonnes de spawners, une créature par colonne
    noms = [('SQUELETTE', 'bone'), ('ZOMBIE', 'rotten_flesh'), ('ARAIGNÉE', 'string'), ('BLAZE', 'blaze_rod'), ('CREEPER', 'gunpowder'), ('GOLEM', 'iron_ingot'), ('PIGLIN', 'gold_nugget'), ('SQUELETTE', 'arrow')]
    for i, z in enumerate(range(8, L - 9, 5)):
        for sx in (-1, 1):
            x = sx * 6; nom, item = noms[(i + (4 if sx > 0 else 0)) % 8]; f = 'west' if sx > 0 else 'east'
            b.boite(x - 1, 0, z - 1, x + 1, 0, z + 1, 'soul_sand'); b.boite(x - 1, 1, z - 1, x + 1, 1, z + 1, 'polished_deepslate_slab[type=bottom]'); b.p(x, 1, z, 'hopper[facing=down]'); b.boite(x, 2, z, x, 4, z, 'spawner')
            for i_, k_ in ((-1, -1), (-1, 1), (1, -1), (1, 1)): b.p(x + i_, 1, z + k_, 'bone_block[axis=y]'); b.boite(x + i_, 2, z + k_, x + i_, 5, z + k_, 'iron_bars'); b.p(x + i_, 6, z + k_, 'bone_block[axis=y]')
            for k_ in (-1, 0, 1): b.p(x - 1, 6, z + k_, 'bone_block[axis=z]') if k_ == 0 else None; b.p(x + 1, 6, z + k_, 'bone_block[axis=z]') if k_ == 0 else None
            b.p(x, 6, z - 1, 'bone_block[axis=x]'); b.p(x, 6, z + 1, 'bone_block[axis=x]'); b.p(x, 6, z, 'sea_lantern'); b.p(x, 5, z, 'iron_chain[axis=y]')
            b.panneau(x - 2 * sx, 6, z, f, ['', nom, 'pile de 64'], 'dark_oak', 'light_blue'); b.cadre(x - 2 * sx, 1, z + 1, f, item)
            for k_, t in ((-1, 'soul_lantern'),): b.p(x - 2 * sx, 1, z + k_, t)
    for z in range(10, L - 6, 10): b.lustre(0, 7 + q[0], z, 'pale_oak', 'soul_lantern', 2, 3)
    for x in range(-8, 9):
        for z in range(2, L - 6):
            if abs(x) in (4, 8) and b.r.random() < .1: b.si(x, 1, z, b.r.choice(['bone_block[axis=x]', 'skeleton_skull[rotation=3]', 'skeleton_skull[rotation=9]', 'soul_campfire[lit=true]']))
    fond(b, P, L, D); rosace(b, L, 11, 3, P); entree(b, P, D, 10, 2, (('skull', 'white'), ('border', 'light_blue')), 'black')
    b.colline(roche=('stone', 'stone', 'tuff', 'deepslate[axis=y]'), lanterne='soul_lantern'); b.ecrire('ferme_a_spawners')

# ───────── Usine de cuivre ─────────
def usine_cuivre():
    b = B(16); L = 58; AGES = ['', 'exposed_', 'weathered_', 'oxidized_']
    P = pal(sol=lambda u, z: 'waxed_chiseled_copper' if u == 1 and z % 5 == 0 else 'polished_tuff' if u in (1, 4) else 'waxed_copper_grate' if u == 3 and z % 5 == 0 else 'tuff_bricks', vitre='orange_stained_glass', lampe='shroomlight', marche='polished_tuff', marche_esc='polished_tuff', rebord='waxed_cut_copper', mur=b.melange(*['tuff_bricks'] * 4, 'chiseled_tuff_bricks', 'polished_tuff'), pilier='waxed_copper_block',
            fond='waxed_weathered_cut_copper', vitrail='orange_stained_glass', arc='waxed_cut_copper', voute=b.melange('waxed_cut_copper', 'waxed_cut_copper', 'waxed_exposed_cut_copper'), nervure='waxed_oxidized_copper', lanterne='waxed_copper_lantern[hanging=true]', chaine=2, accent='waxed_chiseled_copper', machine='polished_tuff', dalle='shroomlight', dalle_bord='waxed_copper_block',
            dalle_slab='waxed_cut_copper_slab[type=bottom]', bois='mangrove', encre='white', niche='waxed_copper_bulb[lit=true]', boites=('orange', 'cyan', 'brown'), coffre=lambda t: ['waxed_copper_chest', 'waxed_exposed_copper_chest', 'waxed_oxidized_copper_chest'][t % 3], armure=lambda: dict(garniture=('copper', b.r.choice(['bolt', 'flow', 'sentry'])), ailes=b.r.random() < .4))
    D, q = nef(b, P, L, allee=4, mur=8, h=6, forme='gradins', verriere='orange_stained_glass', gradins=((1, 19), (36, 51)))
    niches_garnies(b, P, 0, 19, D, 4, bois='mangrove'); niches_garnies(b, P, 35, 51, D, 4, bois='mangrove')
    # Atelier central : cuves de cuivre fondu, hauts-fourneaux, engrenages, tapis
    for sx in (-1, 1):
        for z in (25, 32):
            x = sx * 7
            for y in range(1, 9): b.disque(x, y, z, 2, 'waxed_copper_block' if y in (1, 5, 8) else 'orange_stained_glass', True); b.disque(x, y, z, 1, 'lava[level=0]' if y < 8 else 'waxed_copper_grate')
            b.boite(x, 9, z, x, 8 + q[7], z, 'waxed_copper_grate')
        for z in range(27, 31): b.p(sx * 8, 1, z, f"blast_furnace[facing={'west' if sx > 0 else 'east'},lit=true]"); b.p(sx * 8, 2, z, 'waxed_cut_copper'); b.p(sx * 8, 3, z, f"blast_furnace[facing={'west' if sx > 0 else 'east'},lit=true]"); b.p(sx * 8, 4, z, 'waxed_cut_copper_slab[type=bottom]')
    for z in range(23, 35): b.p(0, 0, z, 'polished_tuff'); b.p(0, 1, z, 'powered_rail[powered=true,shape=north_south]' if z % 3 == 0 else 'rail[shape=north_south]')
    for x in (-2, 2):
        for z in (24, 28, 32): b.p(x, 1, z, 'crafter'); b.p(x, 2, z, 'hopper[facing=down]')
    def engrenage(z, cx, cy, r, bloc, face):
        for x in range(cx - r - 1, cx + r + 2):
            for y in range(cy - r - 1, cy + r + 2):
                d = math.hypot(x - cx, y - cy); a = math.degrees(math.atan2(y - cy, x - cx)) % 45
                if y > 0 and (r - 1.3 < d <= r + .2 or d < 1.2 or d <= r and (x == cx or y == cy) or r < d <= r + 1.3 and a < 20): b.p(x, y, z, bloc)
    engrenage(L - 1, -5, 10, 3, 'waxed_exposed_copper', 'north'); engrenage(L - 1, 5, 10, 3, 'waxed_weathered_copper', 'north')
    for sx in (-1, 1):   # tuyaux le long de la voûte
        for z in range(1, L - 1): b.si(sx * 6, 7 + q[6], z, 'waxed_oxidized_copper' if z % 5 == 2 else 'waxed_copper_grate')
        for z in range(3, L - 3, 10): b.boite(sx * 6, 7, z, sx * 6, 6 + q[6], z, 'waxed_copper_grate') if False else None
    fond(b, P, L, D); rosace(b, L, 10, 1, P); entree(b, P, D, 10, 2, (('bricks', 'brown'), ('border', 'orange')), 'orange')
    # Façades : bandeaux de fenêtres, toit en dents de scie, cheminées qui fument
    top = b.haut + 1
    for z in range(0, L + 1):
        for sx in (-1, 1):
            for y in range(1, top + 1): b.p(sx * (D + 3), y, z, 'waxed_copper_block' if z % 5 == 0 else 'tuff_bricks' if y < 4 else 'orange_stained_glass' if 5 <= y <= 8 and z % 5 in (2, 3) else 'waxed_cut_copper')
            b.p(sx * (D + 2), top, z, 'waxed_cut_copper')
        for x in range(-D - 3, D + 4):
            if z in (0, L):
                for y in range(1, top + 1):
                    if b.v(x, y, z) and not (abs(x) < 2 and y < 4): b.p(x, y, z, 'waxed_copper_block' if x % 5 == 0 else 'tuff_bricks' if y < 4 else 'waxed_cut_copper')
            k = z % 10
            b.p(x, top + 1 + (k + 1) // 2 // 1 if k else top + 1, z, 'waxed_oxidized_cut_copper')
            if k == 0 and z:
                for y in range(top + 1, top + 6): b.p(x, y, z, 'light_blue_stained_glass' if x % 4 else 'waxed_oxidized_copper')
        if z % 10:
            for sx in (-1, 1): b.boite(sx * (D + 3), top + 1, z, sx * (D + 3), top + 1 + (z % 10 + 1) // 2, z, 'waxed_weathered_cut_copper')
    for x, z, h in ((-10, 14, 30), (-10, 44, 26), (10, 30, 28)):
        for y in range(top + 1, h): b.disque(x, y, z, 2, 'bricks' if y % 6 else 'waxed_oxidized_copper', True)
        b.disque(x, h, z, 2, 'waxed_oxidized_copper', True); b.disque(x, h - 1, z, 1, 'campfire[lit=true,signal_fire=true]')
    b.boite(-4, 0, -4, 4, 0, -1, 'polished_tuff'); b.boite(-3, 1, -1, 3, 6, -1, 'waxed_copper_block'); b.boite(-1, 1, -1, 1, 3, -1, 'air'); b.boite(-2, 5, -1, 2, 5, -1, 'orange_stained_glass')
    for x in (-3, 3): b.p(x, 1, -4, 'waxed_copper_block'); b.p(x, 2, -4, 'waxed_copper_lantern')
    b.ecrire('usine_cuivre')

# ───────── Palais d'améthyste ─────────
def palais_amethyste():
    b = B(7); c = 30; R0 = 13; MB = b.melange(*['calcite'] * 5, 'smooth_quartz')
    P = pal(sol=lambda u, z: 'amethyst_block' if u == 1 else 'purpur_block' if u == 3 and z % 5 == 0 else 'smooth_quartz' if (u + z) % 2 else 'calcite', vitre='purple_stained_glass', lampe='pearlescent_froglight[axis=y]', marche='smooth_quartz', marche_esc='smooth_quartz', rebord='purpur_block', mur=MB, pilier='purpur_pillar[axis=y]', fond='amethyst_block', vitrail='purple_stained_glass', arc='purpur',
            voute='calcite', nervure='purpur_block', lanterne='lantern[hanging=true]', accent='amethyst_block', machine='smooth_quartz', dalle='pearlescent_froglight[axis=y]', dalle_bord='amethyst_block', dalle_slab='purpur_slab[type=bottom]', bois='crimson', encre='white', niche='purple_candle[candles=4,lit=true]', boites=('purple', 'magenta', 'white'),
            armure=lambda: dict(garniture=('amethyst', b.r.choice(['silence', 'eye', 'spire'])), tete=b.r.choice([None, None, 'dragon_head']), ailes=b.r.random() < .4))
    terrain(b, -36, 0, 36, 58, 'grass_block', ['short_grass', 'allium', None, None, None, None, None, None, None, None])
    b.boite(-3, 0, 0, 3, 0, 12, lambda: b.r.choice(['smooth_quartz', 'calcite', 'polished_diorite'])); b.boite(-3, 1, 0, 3, 1, 12, 'air'); b.boite(0, 0, 0, 0, 0, 12, 'amethyst_block')
    # Ailes : deux stashs latéraux et une abside au sud
    for q_, L in ((1, 20), (3, 20)):
        ox = -R0 if q_ == 1 else R0
        v = b.vue(ox, 0, c, q_); D, q = nef(v, P, L, mur=7, h=5, forme='tonneau', gradins=((1, 17),)); niches_garnies(v, P, 0, 17, D, 4, bois='crimson')
        rosace(v, L, 9, 2, P); v.tresor(0, 1, L - 2, 2, ('amethyst_block', 'diamond_block')); v.boite(-3, 1, 0, 3, 5, 0, 'air')
        for x in range(-D - 3, D + 4):   # peau extérieure
            for z in range(1, L + 3):
                if abs(x) == D + 3 or z == L + 2:
                    for y in range(1, 10): v.p(x, y, z, 'purpur_pillar[axis=y]' if (z % 5 == 0 if abs(x) == D + 3 else x % 5 == 0) else 'purple_stained_glass' if 4 <= y <= 6 and (z if abs(x) == D + 3 else x) % 5 in (2, 3) else MB)
                    v.p(x, 10, z, 'smooth_quartz'); v.p(x, 11, z, 'smooth_quartz_slab[type=bottom]') if (x + z) % 2 else None
                elif abs(x) > D + 1 or z > L: v.p(x, 9, z, 'smooth_quartz')
    v = b.vue(0, 0, c + R0); D, q = nef(v, P, 13, allee=3, mur=7, h=5, forme='tonneau', gradins=()); v.station(0, 10, P); rosace(v, 13, 10, 2, P); v.boite(-3, 1, 0, 3, 5, 0, 'air')
    for x in range(-D + 1, D):
        if v.v(x, 1, 12): v.boite(x, 1, 12, x, 4, 12, MB)
    for sx in (-1, 1):
        for z in (3, 6): v.cage(sx * 5, z, {**P, 'accent': 'amethyst_block'}, h=2)
    # Rotonde centrale et son dôme violet
    oct_ = lambda x, z: max(abs(x), abs(z), (abs(x) + abs(z)) * .72)
    for x in range(-R0 - 1, R0 + 2):
        for z in range(c - R0 - 1, c + R0 + 2):
            d = oct_(x, z - c)
            if d <= R0 + .4:
                r = math.hypot(x, z - c)
                b.p(x, 0, z, 'purple_stained_glass' if 5.5 < r < 6.6 else 'amethyst_block' if x == 0 or z == c or 4.6 < r <= 5.5 else 'purpur_block' if int(d) % 4 == 3 else 'smooth_quartz' if (x + z) % 2 else 'calcite')
                if 5.5 < r < 6.6: b.p(x, -1, z, 'pearlescent_froglight[axis=y]')
                bord = d > R0 - .6
                for y in range(1, 15):
                    if bord:
                        porte = (abs(x) <= 3 or abs(z - c) <= 3) and y <= 5
                        b.p(x, y, z, 'air' if porte else 'purpur_block' if y in (6, 14) else 'purpur_pillar[axis=y]' if abs(x) == 4 or abs(z - c) == 4 else 'purple_stained_glass' if 8 <= y <= 12 and (abs(x) <= 2 or abs(z - c) <= 2 or 6 <= min(abs(x), abs(z - c)) <= 9) else MB)
                    else: b.p(x, y, z, 'air')
    for y in range(0, 16):
        for x in range(-R0 - 1, R0 + 2):
            for z in range(c - R0 - 1, c + R0 + 2):
                d = math.sqrt(math.hypot(x, z - c) ** 2 + (y * .93) ** 2); a = (math.degrees(math.atan2(z - c, x)) + 360) % 30
                if R0 - .7 < d <= R0 + .4: b.p(x, 15 + y, z, 'purpur_block' if a < 3 or a > 27 or y == 0 else 'pearlescent_froglight[axis=y]' if b.r.random() < .05 else 'purple_stained_glass' if y < 11 else 'amethyst_block')
                elif y == 0 and d > R0 and oct_(x, z - c) <= R0 + .4: b.p(x, 15, z, 'smooth_quartz')
    b.boite(0, 29, c, 0, 33, c, 'amethyst_block'); b.p(0, 34, c, 'amethyst_cluster[facing=up]')
    # Fontaine de cristal, balise, lustre
    b.disque(0, 1, c, 3, 'smooth_quartz', True); b.disque(0, 1, c, 2, 'purple_stained_glass'); b.p(0, 1, c, 'amethyst_block'); b.boite(0, 2, c, 0, 4, c, 'amethyst_block'); b.p(0, 5, c, 'beacon')
    for i, k, f in ((1, 0, 'east'), (-1, 0, 'west'), (0, 1, 'south'), (0, -1, 'north')): b.p(i, 2, c + k, 'amethyst_block'); b.p(i, 3, c + k, 'amethyst_cluster[facing=up]'); b.p(2 * i, 2, c + 2 * k, f'large_amethyst_bud[facing=up]'); b.p(i, 4, c + k, f'amethyst_cluster[facing={f}]')
    b.boite(0, 20, c, 0, 28, c, 'iron_chain[axis=y]'); b.disque(0, 19, c, 3, 'purpur_block', True); b.p(0, 19, c, 'pearlescent_froglight[axis=y]')
    for i, k in ((3, 0), (-3, 0), (0, 3), (0, -3)): b.p(i, 18, c + k, 'lantern[hanging=true]'); b.boite(i * 2 // 3, 19, c + k * 2 // 3, i // 3, 19, c + k // 3, 'purpur_block')
    for sx in (-1, 1):
        for sz in (-1, 1): b.armure(sx * 7, 1, c + sz * 7, 45 * (3 if sx > 0 and sz > 0 else 1 if sx < 0 < 1 and sz < 0 and False else -45 // 45) if False else LACET['west' if sx > 0 else 'east'], ('amethyst', 'silence'), main=epee(), ailes=sz > 0); b.p(sx * 9, 1, c + sz * 6, 'amethyst_block'); b.p(sx * 9, 2, c + sz * 6, 'amethyst_cluster[facing=up]')
    # Porche, minarets, bassins
    b.boite(-5, 1, c - R0 - 4, 5, 8, c - R0 - 1, MB); b.boite(-3, 1, c - R0 - 4, 3, 5, c - R0 + 1, 'air'); b.boite(-6, 9, c - R0 - 5, 6, 9, c - R0 - 1, 'purpur_block'); b.boite(-3, 0, 12, 3, 0, c - R0, 'smooth_quartz'); b.boite(0, 0, 0, 0, 0, c - R0 - 1, 'amethyst_block'); b.boite(-3, 1, 12, 3, 1, c - R0 - 5, 'air')
    for x in (-5, -2, 2, 5): b.boite(x, 1, c - R0 - 5, x, 8, c - R0 - 5, 'purpur_pillar[axis=y]') if abs(x) != 2 else b.boite(x, 6, c - R0 - 5, x, 8, c - R0 - 5, 'purpur_pillar[axis=y]')
    b.boite(-2, 6, c - R0 - 4, 2, 8, c - R0 - 4, 'purple_stained_glass')
    for x, z in ((-20, 12), (20, 12), (-20, 48), (20, 48)):
        for y in range(1, 26): b.disque(x, y, z, 2, 'purpur_block' if y % 8 == 0 else MB, True)
        b.disque(x, 0, z, 3, 'smooth_quartz'); b.disque(x, 21, z, 3, 'purpur_block', True)
        for i in range(5): b.disque(x, 26 + i, z, [2.6, 2.6, 2, 1.2, 0.3][i], 'amethyst_block')
        b.p(x, 31, z, 'end_rod[facing=up]')
    for sx in (-1, 1):
        for x in range(6, 15):
            for z in range(3, 11): b.p(sx * x, 1, z, 'smooth_quartz' if x in (6, 14) or z in (3, 10) else 'air'); b.p(sx * x, 0, z, 'smooth_quartz' if x in (6, 14) or z in (3, 10) else 'water[level=0]'); b.p(sx * x, -1, z, 'purple_concrete' if (x + z) % 3 else 'pearlescent_froglight[axis=y]') if x not in (6, 14) and z not in (3, 10) else None
        b.boite(sx * 10, 0, 6, sx * 10, 3, 6, 'amethyst_block'); b.p(sx * 10, 4, 6, 'amethyst_cluster[facing=up]')
    b.arrivee = (0, 1, c - R0 - 2, 'south'); b.ecrire('palais_amethyste')

# ───────── Cathédrale d'or ─────────
def base_gilded():
    b = B(17); L = 64
    M = b.melange(*['polished_blackstone_bricks'] * 5, 'cracked_polished_blackstone_bricks', *['gilded_blackstone'] * 2)
    P = pal(sol=lambda u, z: 'gold_block' if u == 1 or u == 5 and z % 5 == 0 else 'gilded_blackstone' if (u + z) % 5 == 0 else 'polished_blackstone' if u < 5 else 'polished_blackstone_bricks', vitre='orange_stained_glass', lampe='shroomlight', marche='polished_blackstone_bricks', marche_esc='polished_blackstone_brick', rebord='gold_block', mur=M, pilier='gilded_blackstone', fond='raw_gold_block',
            vitrail='orange_stained_glass', arc='polished_blackstone_brick', voute=b.melange(*['polished_blackstone_bricks'] * 4, 'gilded_blackstone'), nervure='gold_block', lanterne='lantern[hanging=true]', chaine=3, accent='gold_block', machine='polished_blackstone_bricks', dalle='shroomlight', dalle_bord='gold_block', dalle_slab='polished_blackstone_brick_slab[type=bottom]', bois='dark_oak',
            encre='yellow', niche='yellow_candle[candles=4,lit=true]', boites=('yellow', 'orange', 'black'), lampe_rosace='shroomlight', trophee='dragon', armure=lambda: dict(garniture=('gold', b.r.choice(['silence', 'snout', 'ward', 'rib'])), tete=b.r.choice([None, 'dragon_head', 'piglin_head', 'wither_skeleton_skull']), ailes=b.r.random() < .35))
    D, q = nef(b, P, L, allee=5, mur=10, h=11, forme='ogive', gradins=((1, 19), (41, 57)), lampes=False)
    niches_garnies(b, P, 0, 19, D, 4); niches_garnies(b, P, 40, 57, D, 4)
    # Colonnes jumelles adossées, lustres d'or
    for z in range(5, L - 5, 5):
        for sx in (-1, 1):
            if z not in (25, 30, 35): b.p(sx * (D - 1), 4, z, 'polished_blackstone_wall') ; b.boite(sx * (D - 1), 5, z, sx * (D - 1), 9, z, 'gilded_blackstone'); b.p(sx * (D - 1), 7, z, 'shroomlight')
    for z in range(10, L - 6, 10):
        y = 10 + q[0]
        for i in range(5): b.p(0, y - 1 - i, z, 'iron_chain[axis=y]')
        for i in range(-2, 3): b.p(i, y - 6, z, 'gold_block'); b.p(0, y - 6, z + i, 'gold_block')
        b.p(0, y - 6, z, 'shroomlight')
        for i, k in ((2, 0), (-2, 0), (0, 2), (0, -2)): b.p(i, y - 7, z + k, 'lantern[hanging=true]')
    # Croisée : trésor, chapelles, dragon doré
    c = 30
    for sx, k in ((-1, 'lingots'), (1, 'spawners')): chapelle(b, P, sx, c, D, k)
    b.disque(0, 0, c, 6, 'gold_block', True); b.disque(0, 0, c, 4, 'shroomlight', True); b.disque(0, 1, c, 4, 'polished_blackstone_brick_slab[type=bottom]')
    b.tresor(0, 1, c, 4, ('gilded_blackstone', 'gold_block', 'netherite_block', 'diamond_block'))
    for i in (-1, 1):
        for k in (-1, 1): b.boite(4 * i, 1, c + 4 * k, 4 * i, 4, c + 4 * k, 'gilded_blackstone'); b.p(4 * i, 5, c + 4 * k, 'gold_block'); b.p(4 * i, 6, c + 4 * k, 'lantern')
    for sx in (-1, 1):
        for z in (c - 6, c + 6): b.boite(sx * 8, 1, z, sx * 9, 12, z, 'gilded_blackstone'); b.p(sx * 7, 6, z, 'dragon_wall_head[facing=' + ('west' if sx > 0 else 'east') + ']'); b.p(sx * 8, 4, z, 'shroomlight'); b.p(sx * 8, 9, z, 'shroomlight')
    fond(b, P, L, D); rosace(b, L, 13, 4, P, 'shroomlight'); entree(b, P, D, 13, 4, (('gradient', 'orange'), ('piglin', 'yellow'), ('border', 'yellow')), 'black')
    # Extérieur : contreforts, tours jumelles, portail
    haut = b.haut
    for z in range(0, L + 1, 5):
        for sx in (-1, 1):
            if abs(z - c) < 7: continue
            b.boite(sx * (D + 2), 1, z, sx * (D + 4), 6, z, M); b.boite(sx * (D + 2), 7, z, sx * (D + 3), 11, z, M); b.boite(sx * (D + 2), 12, z, sx * (D + 2), 14, z, 'gilded_blackstone'); b.p(sx * (D + 4), 7, z, 'gold_block'); b.p(sx * (D + 3), 12, z, 'gold_block'); b.p(sx * (D + 2), 15, z, 'lantern')
    for z in range(0, L + 1):
        for sx in (-1, 1):
            b.boite(sx * (D + 2), 1, z, sx * (D + 2), 2, z, M) if z % 5 and abs(z - c) > 6 else None
        b.p(0, haut + 1, z, 'gold_block') if z % 2 == 0 else b.p(0, haut + 1, z, 'polished_blackstone_wall')
    for sx in (-1, 1):
        x0 = sx * 10
        for y in range(0, 30): b.murs(x0 - 3, y, -6, x0 + 3, y, 0, 'gold_block' if y in (10, 20, 29) else M) if y else b.boite(x0 - 3, 0, -6, x0 + 3, 0, 0, 'polished_blackstone')
        for y in (13, 23): b.boite(x0 - 1, y, -6, x0 + 1, y + 4, -6, 'orange_stained_glass'); b.boite(x0 - 1, y, -5, x0 + 1, y + 4, -5, 'shroomlight')
        for i in range(8): b.boite(x0 - 3 + i // 2, 30 + i, -6 + i // 2, x0 + 3 - i // 2, 30 + i, 0 - i // 2, 'gilded_blackstone' if i % 3 else 'gold_block')
        b.p(x0, 38, -3, 'lightning_rod[facing=up]')
        for dx in (-3, 3):
            for z in (-6, 0): b.boite(x0 + dx, 30, z, x0 + dx, 32, z, 'polished_blackstone_wall')
    b.boite(-6, 0, -6, 6, 0, -1, 'polished_blackstone'); b.boite(0, 0, -6, 0, 0, -1, 'gold_block'); b.boite(-6, 1, -1, 6, 20, -1, M); b.boite(-1, 1, -1, 1, 3, -1, 'air')
    for i, k in ((4, 'gold_block'), (3, 'gilded_blackstone'), (2, 'gold_block')):
        b.boite(-i, 1, -1, -i, 5 + i, -1, k); b.boite(i, 1, -1, i, 5 + i, -1, k); b.boite(-i, 5 + i, -1, i, 5 + i, -1, k)
    b.boite(-1, 4, -1, 1, 6, -1, 'orange_stained_glass'); b.rond(0, 14, -1, 5, 'gold_block'); b.rond(0, 14, -1, 4, 'orange_stained_glass'); b.boite(-4, 14, -1, 4, 14, -1, 'gold_block'); b.boite(0, 10, -1, 0, 18, -1, 'gold_block')
    for x in (-5, 5): b.boite(x, 1, -4, x, 3, -4, 'polished_blackstone_brick_wall'); b.p(x, 4, -4, 'soul_campfire[lit=true]')
    b.ecrire('base_gilded')

# ───────── Rotonde de cuivre ─────────
def base_copper():
    b = B(18); c = 32; R0 = 19; AGES = ['', 'exposed_', 'weathered_', 'oxidized_']
    cu = lambda n, piece: 'waxed_' + AGES[max(0, min(3, n))] + piece
    age = lambda y: (lambda: cu(int(y / 9 + b.r.random() * .9), 'cut_copper'))
    P = pal(sol=lambda u, z: 'waxed_chiseled_copper' if u == 1 and z % 5 == 0 else 'waxed_cut_copper' if u in (1, 3) else 'tuff_bricks', vitre='light_blue_stained_glass', lampe='sea_lantern', marche='polished_tuff', marche_esc='polished_tuff', rebord='waxed_copper_block', mur=b.melange(*['tuff_bricks'] * 4, 'polished_tuff'), pilier='waxed_oxidized_copper', fond='waxed_weathered_cut_copper', vitrail='light_blue_stained_glass',
            arc='waxed_oxidized_cut_copper', voute=b.melange('waxed_oxidized_cut_copper', 'waxed_oxidized_cut_copper', 'waxed_weathered_cut_copper'), nervure='waxed_copper_block', lanterne='waxed_copper_lantern[hanging=true]', accent='waxed_chiseled_copper', machine='polished_tuff', dalle='sea_lantern', dalle_bord='waxed_copper_block', dalle_slab='waxed_cut_copper_slab[type=bottom]',
            bois='mangrove', encre='white', niche='waxed_copper_bulb[lit=true]', boites=('orange', 'cyan'), coffre=lambda t: ['waxed_copper_chest', 'waxed_weathered_copper_chest', 'waxed_oxidized_copper_chest'][t % 3], armure=lambda: dict(garniture=('copper', b.r.choice(['flow', 'bolt', 'wayfinder'])), tete=b.r.choice([None, None, 'dragon_head']), ailes=b.r.random() < .4))
    # Trois ailes voûtées ; la station est dans celle du fond
    for q_, L, st in ((1, 22, False), (3, 22, False), (0, 27, True)):
        ox, oz = {1: (-R0 + 1, c), 3: (R0 - 1, c), 0: (0, c + R0 - 1)}[q_]
        v = b.vue(ox, 0, oz, q_); D, q = nef(v, P, L, mur=7, h=6, forme='tonneau', gradins=((1, 18 if not st else 20),)); niches_garnies(v, P, 0, 18 if not st else 20, D, 4, bois='mangrove')
        if st: v.station(0, L - 3, P); rosace(v, L, 10, 2, P)
        else: rosace(v, L, 9, 2, P); v.tresor(0, 1, L - 3, 3, ('waxed_copper_block', 'emerald_block', 'diamond_block'))
        for x in range(-D + 1, D):
            if st and v.v(x, 1, L - 1): v.boite(x, 1, L - 1, x, 4, L - 1, P['mur'])
        for x in (-D - 3, D + 3):
            for z in range(3, L + 1, 5): v.boite(x, 1, z, x, 6, z, 'waxed_copper_block'); v.p(x, 7, z, 'waxed_oxidized_lightning_rod[facing=up]'); v.boite(x, 1, z + 1, x, 3, min(L, z + 4), 'tuff_bricks')
    # Rotonde
    for x in range(-R0, R0 + 1):
        for z in range(c - R0, c + R0 + 1):
            d = math.hypot(x, z - c)
            if d <= R0 + .3:
                b.boite(x, 1, z, x, 15, z, 'air')
                b.p(x, 0, z, 'light_blue_stained_glass' if 8.5 < d < 9.6 or (x == 0 or z == c) and d > 9 else 'waxed_copper_block' if round(d) in (7, 14) else 'waxed_chiseled_copper' if abs(x) == 1 or abs(z - c) == 1 else 'polished_tuff' if round(d) % 2 else 'tuff_bricks')
                if 8.5 < d < 9.6 or (x == 0 or z == c) and d > 9: b.p(x, -1, z, 'sea_lantern')
    for y in range(1, 15):
        for x in range(-R0, R0 + 1):
            for z in range(c - R0, c + R0 + 1):
                d = math.hypot(x, z - c)
                if R0 - .75 < d <= R0 + .3:
                    porte = (abs(x) <= 3 or abs(z - c) <= 3) and y <= 6 - (max(0, min(abs(x), abs(z - c)) - 1))
                    b.p(x, y, z, 'air' if porte else 'tuff_bricks' if y < 3 else age(y))
    for y in range(0, R0 + 2):
        for x in range(-R0 - 1, R0 + 2):
            for z in range(c - R0 - 1, c + R0 + 2):
                d = math.sqrt(x * x + (y * 1.25) ** 2 + (z - c) ** 2)
                if R0 - .75 < d <= R0 + .35: a = (math.degrees(math.atan2(z - c, x)) + 360) % 45; b.p(x, 14 + y, z, cu(3, 'copper') if a < 4 or a > 41 or y % 6 == 0 else 'light_blue_stained_glass' if y < 11 else age(14 + y))
    # Galerie haute : garde-corps, coffres, armures, échelles
    for x in range(-R0, R0 + 1):
        for z in range(c - R0, c + R0 + 1):
            d = math.hypot(x, z - c)
            if 15 <= d < R0 - .6: b.p(x, 8, z, 'waxed_copper_grate' if int(d) == 17 else 'waxed_cut_copper')
            if 14.4 <= d < 15.4: b.p(x, 8, z, 'waxed_copper_block'); b.p(x, 9, z, 'tuff_brick_wall')
    for a in range(15, 360, 30):
        x, z = round(15 * math.cos(math.radians(a))), c + round(15 * math.sin(math.radians(a))); b.boite(x, 1, z, x, 7, z, 'waxed_copper_block'); b.p(x, 4, z, 'waxed_copper_bulb[lit=true]'); b.p(x, 9, z, 'waxed_chiseled_copper'); b.p(x, 10, z, 'waxed_copper_lantern')
    for k in (-6, -4, 3, 5):
        for y in (9, 10):
            for sx, f in ((-1, 'east'), (1, 'west')): b.double(sx * 17, y, c + k, f, P['coffre'](y % 3))
            b.double(k, y, c + 17, 'north', P['coffre'](y % 3)); b.double(k, y, c - 17, 'south', P['coffre'](y % 3))
        for sx, f in ((-1, 'east'), (1, 'west')): b.cadre(sx * 16, 10, c + k, f)
        b.cadre(k, 10, c + 16, 'north'); b.cadre(k, 10, c - 16, 'south')
    for sx in (-1, 1):
        for sz in (-1, 1):
            for y in range(1, 9): b.p(sx * 13, y, c + sz * 12, 'waxed_copper_block'); b.p(sx * 12, y, c + sz * 12, f"ladder[facing={'west' if sx > 0 else 'east'}]")
            b.p(sx * 12, 9, c + sz * 12, 'air')
            x, z = sx * 9, c + sz * 9; b.cage(x, z, {**P, 'accent': 'waxed_chiseled_copper'}, h=2)
    for x, z, f in ((-17, c, 'east'), (17, c, 'west'), (0, c + 17, 'north'), (0, c - 17, 'south')): b.armure(x, 9, z, f, ('copper', 'bolt'), ailes=True, main=masse())
    # Réacteur central
    b.disque(0, 1, c, 6, 'waxed_cut_copper_slab[type=bottom]'); b.disque(0, 1, c, 4, 'waxed_exposed_cut_copper')
    for y in range(2, 26): b.disque(0, y, c, 2, 'waxed_copper_grate' if y % 5 else 'waxed_copper_block', True); b.p(0, y, c, 'pearlescent_froglight[axis=y]' if y % 2 else 'verdant_froglight[axis=y]')
    for y in (9, 14, 19):
        b.disque(0, y, c, 4, cu(y // 6, 'cut_copper'), True)
        for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)): b.p(3 * i, y, c + 3 * k, 'waxed_copper_block')
    b.boite(0, 26, c, 0, 30, c, cu(3, 'copper')); b.p(0, max(y for x, y, z in b.m if x == 0 and z == c) + 1, c, 'waxed_oxidized_lightning_rod[facing=up]')
    # Entrée au nord
    e = c - R0
    b.boite(-5, 1, e - 4, 5, 9, e + 1, 'waxed_cut_copper'); b.boite(-5, 10, e - 5, 5, 10, e + 1, 'waxed_oxidized_cut_copper'); b.boite(-2, 1, e - 4, 2, 6, e + 2, 'air'); b.boite(-5, 0, 0, 5, 0, e, 'polished_tuff'); b.boite(-1, 0, 0, 1, 0, e, 'waxed_chiseled_copper'); b.boite(0, 0, 0, 0, 0, e + 1, 'waxed_copper_grate')
    for x in (-4, 4):
        b.boite(x, 1, e - 5, x, 7, e - 5, 'waxed_copper_block'); b.p(x, 5, e - 5, 'waxed_copper_bulb[lit=true]'); b.p(x, 11, e - 4, 'waxed_oxidized_lightning_rod[facing=up]')
        for z in range(2, e - 6, 5): b.p(x, 1, z, 'tuff_brick_wall'); b.p(x, 2, z, 'waxed_copper_lantern')
    b.arrivee = (0, 1, e - 2, 'south'); b.ecrire('base_copper')

if __name__ == '__main__':
    import sys
    os.makedirs(R, exist_ok=True)
    TOUTES = [v for k, v in list(globals().items()) if callable(v) and getattr(v, '__module__', '') == '__main__' and k in NOMS]
    for f in TOUTES:
        if len(sys.argv) < 2 or f.__name__ in sys.argv[1:]: f()
