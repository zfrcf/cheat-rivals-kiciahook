"""Stashs originaux dans l'esprit de DonutSMP : salles enterrées, gradins de coffres, présentoirs, auto regear."""
from schem import *

def pal(**k): return k

def nef(b, P, L, allee=3, etages=3, mur=7, h=5, forme='tonneau', pas=5, verriere=None, larg_verriere=1, gradins=((1, None),), niches=True, lampes=True):
    """Grande salle le long de z, entrée en z = 0 : allée décorée, gradins, niches entre pilastres, voûte nervurée."""
    D = allee + etages + 2
    for z in range(0, L + 1):
        t = z % pas
        for x in range(-D - 1, D + 2): b.p(x, 0, z, P['sol'](abs(x), z) if abs(x) <= allee else P['marche'])
        if P.get('vitre') and 0 < z < L: b.p(0, 0, z, P['vitre']); b.p(0, -1, z, P['lampe'])
        for sx in (-1, 1):
            f = 'west' if sx > 0 else 'east'
            for y in range(1, mur + 1):
                creux = niches and t and etages < y < mur and 0 < z < L
                b.p(sx * D, y, z, P['pilier'] if not t else 'air' if creux else P['mur'])
                b.p(sx * (D + 1), y, z, (P['vitrail'] if t in (2, 3) and P.get('vitrail') else P['fond']) if creux else P['mur'])
                if creux and t in (2, 3) and P.get('vitrail'): b.p(sx * (D + 2), y, z, P['lampe'])
            if niches and P.get('arc') and 0 < z < L:
                if t == 1: b.p(sx * D, mur - 1, z, f"{P['arc']}_stairs[facing=north,half=top]")
                if t == pas - 1: b.p(sx * D, mur - 1, z, f"{P['arc']}_stairs[facing=south,half=top]")
    q = b.voute(0, D, mur + 1, h, 0, L, forme, P['voute'], P['nervure'], pas, verriere, larg_verriere)
    if verriere:
        for z in range(1, L):
            for x in range(-larg_verriere, larg_verriere + 1): b.p(x, mur + 2 + q[abs(x)], z, P['lampe'])
    for z in range(0, L + 1):
        for sx in (-1, 1): b.boite(sx * D, mur + 1, z, sx * D, mur + q[D], z, P['nervure'] if z % pas == 0 else P['mur']); b.p(sx * (D + 1), mur + 1, z, P['mur'])
    # Pignons
    for z in (0, L):
        for x in range(-D, D + 1): b.boite(x, 1, z, x, mur + q[abs(x)], z, P['mur'])
    b.boite(-1, 1, 0, 1, 3, 0, 'air')
    for sx in (-1, 1): b.boite(sx * 2, 1, 0, sx * 2, 4, 0, P['pilier'])
    b.boite(-2, 4, 0, 2, 4, 0, P['accent'])
    for z0, z1 in gradins:
        z1 = L - 7 if z1 is None else z1
        for sx in (-1, 1): b.gradins(sx * (allee + 1), pas * math.ceil(z0 / pas), z1, sx, P, etages)
    if lampes:
        for z in range(pas, L, pas):
            for sx in (-1, 1): b.chaine(sx * (allee + 1), mur + q[allee + 1] - 1, z, P.get('chaine', 1), P['lanterne'])
    b.D, b.q, b.haut = D, q, mur + 1 + max(q)
    return D, q

def rosace(b, z, cy, r, P, lampe=None, dz=1, cx=0):
    """Fenêtre ronde éclairée par derrière."""
    b.rond(cx, cy, z, r + 1, P['accent']); b.rond(cx, cy, z, r, P['vitrail']); b.rond(cx, cy, z + dz, r + 1, lampe or P['lampe'])
    for i in range(-r, r + 1): b.p(cx + i, cy, z, P['accent']); b.p(cx, cy + i, z, P['accent'])

def entree(b, P, D, cy=8, r=2, motifs=(), couleur='black', gardes=True):
    """Côté intérieur de l'entrée : fenêtre ronde, bannières, trophées et gardes ; on arrive ici."""
    if r: rosace(b, 0, cy, r, P, P.get('lampe_rosace'), -1)
    for sx in (-1, 1):
        for x in (4, D - 1): b.boite(sx * x, 1, 0, sx * x, b.q[x] + 6, 0, P['pilier'])
        b.banniere(sx * 5, 5, 1, 'south', couleur, *motifs)
        if D > 7: b.p(sx * 4, 6, 1, f"{P.get('trophee', 'dragon')}_wall_{'skull' if 'skeleton' in P.get('trophee', '') else 'head'}[facing=south]")
        if gardes: b.armure(sx * 3, 1, 1, 'south', **{**(P['armure']() if callable(P.get('armure')) else {}), 'tete': None, 'ailes': False, 'main': epee()})
        b.p(sx * 5, 1, 1, P['accent']); b.p(sx * 5, 2, 1, P['lanterne'].split('[')[0])
    if D > 11:
        for sx in (-1, 1):
            x = sx * (D + 5) // 2 if sx > 0 else -((D + 5) // 2)
            b.boite(x - 2, 4, 0, x + 2, 9, 0, P['accent']); b.boite(x - 1, 5, 0, x + 1, 8, 0, P['vitrail']); b.boite(x - 1, 5, -1, x + 1, 8, -1, P.get('lampe_rosace', P['lampe'])); b.boite(x, 5, 0, x, 8, 0, P['accent']); b.boite(x - 1, 7, 0, x + 1, 7, 0, P['accent'])
            b.mur_coffres(x - 1, 1, 1, 'south', 1, 2, cadres=True); b.p(x + (1 if sx > 0 else -2), 1, 1, P['accent']); b.p(x + (1 if sx > 0 else -2), 2, 1, P['lanterne'].split('[')[0])
    b.arrivee = (0, 1, 3, 'south')

def niches_garnies(b, P, z0, z1, D, y, pas=5, bois='dark_oak'):
    """Dans une travée sur deux : étagères remplies et bougies ; au-dessus des armures, un trophée."""
    for i, z in enumerate(range(z0, z1, pas)):
        for sx in (-1, 1):
            f = 'west' if sx > 0 else 'east'
            if z + pas - 1 > z1 + 1: continue
            if i % 2:
                for k in range(1, pas): b.etagere(sx * D, y + 1, z + k, f, bois)
                for k in (1, pas - 1): b.p(sx * D, y, z + k, P.get('niche'))
                b.shulkers(sx * D, y, z + 2, 2, 'z', P.get('boites', ('purple', 'magenta')))
            else:
                for k in (1, pas - 1): b.p(sx * D, y, z + k, P.get('niche'))

def autel(b, x, y, z, P, f='north'):
    """Coffre de l'Ender sur son socle, encadré de bougies."""
    b.p(x, y, z, P['accent']); b.p(x, y + 1, z, f'ender_chest[facing={f}]')

def fond(b, P, L, D, titre=None):
    """Mur du fond : station d'auto regear, coffres de l'Ender, rosace."""
    b.station(0, L - 3, P)
    for x in range(-D + 1, D):
        if b.v(x, 1, L - 1): b.boite(x, 1, L - 1, x, 4, L - 1, P['mur'])

# ───────── 1. Quartz ─────────
def stash_quartz():
    b = B(31); L = 52
    P = pal(sol=lambda u, z: 'gold_block' if u == 1 and z % 5 == 0 else 'smooth_quartz' if u == 1 else 'chiseled_quartz_block' if u == 3 and z % 5 == 0 else 'quartz_bricks' if u == 2 else 'smooth_quartz',
            vitre='white_stained_glass', lampe='ochre_froglight[axis=y]', marche='smooth_quartz', marche_esc='smooth_quartz', rebord='quartz_bricks', mur='quartz_bricks', pilier='quartz_pillar[axis=y]', fond='white_concrete',
            vitrail='yellow_stained_glass', arc='quartz', voute='white_concrete', nervure='smooth_quartz', lanterne='lantern[hanging=true]', accent='gold_block', machine='quartz_bricks', dalle='gold_block', dalle_bord='chiseled_quartz_block',
            dalle_slab='smooth_quartz_slab[type=bottom]', bois='birch', encre='black', niche='potted_azalea_bush', boites=('white', 'yellow'),
            armure=lambda: dict(garniture=('gold', b.r.choice(['silence', 'spire', 'eye'])), tete=b.r.choice([None, None, 'dragon_head']), ailes=b.r.random() < .3))
    D, q = nef(b, P, L, mur=7, h=6, verriere='white_stained_glass', gradins=((1, 19), (31, 45)))
    niches_garnies(b, P, 0, 19, D, 4, bois='birch'); niches_garnies(b, P, 30, 45, D, 4, bois='birch')
    # Croisée : coupole vitrée, fontaine de lumière et deux chapelles
    c = 25
    for x in range(-D, D + 1):
        for z in range(c - 5, c + 6):
            d = math.hypot(x, z - c)
            if d <= 5.4: b.boite(x, 8, z, x, b.haut + 1, z, 'air')
    for y in range(0, 6):
        r = 5.4 * math.sqrt(1 - (y / 6) ** 2) if y else 5.4
        for x in range(-6, 7):
            for z in range(c - 6, c + 7):
                d = math.hypot(x, z - c)
                if r - 1 < d <= r + .35 or y == 5 and d <= r + .35: b.p(x, 14 + y, z, 'gold_block' if y == 0 else 'smooth_quartz' if x == 0 or z == c else 'yellow_stained_glass' if y < 5 else 'ochre_froglight[axis=y]')
                if y == 0 and d <= 6.3 and d > 5.2:
                    for h in range(8, 15): b.si(x, h, z, 'smooth_quartz') if h > 12 else None
    b.disque(0, 0, c, 4, 'gold_block', True); b.disque(0, 0, c, 3, 'chiseled_quartz_block'); b.disque(0, 1, c, 2, 'smooth_quartz_slab[type=bottom]')
    b.p(0, 1, c, 'gold_block'); b.boite(0, 2, c, 0, 3, c, 'quartz_pillar[axis=y]'); b.p(0, 4, c, 'beacon')
    for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)): b.p(i, 2, c + k, f"quartz_stairs[facing={ {(1,0):'west',(-1,0):'east',(0,1):'north',(0,-1):'south'}[(i,k)] }]")
    b.decoratifs = {(1, 2, c), (-1, 2, c), (0, 2, c + 1), (0, 2, c - 1)}
    for sx, quoi in ((-1, 'enchanter'), (1, 'spawners')): chapelle(b, P, sx, c, D, quoi)
    fond(b, P, L, D); rosace(b, L, 10, 2, P)
    entree(b, P, D, 9, 2, (('gradient', 'yellow'), ('flower', 'white'), ('border', 'orange')), 'white')
    b.colline(); b.ecrire('stash_quartz')

def chapelle(b, P, sx, zc, D, quoi, prof=9, demi=4, mur=5):
    """Salle latérale voûtée, perpendiculaire à la nef."""
    v = b.vue(sx * D, 0, zc, 1 if sx < 0 else 3)   # dans ce repère, on entre par z = 0 et on avance vers les z croissants
    for z in range(0, prof + 1):
        for x in range(-demi - 1, demi + 2):
            v.p(x, 0, z, P['accent'] if abs(x) == 2 and z % 3 == 1 else P['dalle_bord'] if (x + z) % 2 else P['marche'])
            for y in range(1, mur + 1):
                bord = abs(x) == demi + 1 or z == prof
                if bord and z: v.p(x, y, z, P['pilier'] if abs(x) == demi + 1 and z % 3 == 0 else P['mur'])
                elif abs(x) <= demi: v.p(x, y, z, 'air')
                else: v.p(x, y, z, P['pilier'])
    q = v.voute(0, demi + 1, mur + 1, 4, 0, prof, 'tonneau', P['voute'], P['nervure'], 3)
    for x in range(-demi - 1, demi + 2):
        for k in range(0, q[abs(x)]): v.p(x, mur + 1 + k, prof, P['mur']); v.p(x, mur + 1 + k, 0, 'air' if abs(x) <= demi else P['mur'])
    v.chaine(0, mur + 4, prof - 3, 1, P['lanterne'])
    if quoi == 'enchanter':
        v.enchantement(0, 1, prof - 4, P.get('biblio', 'bookshelf'), 'north')
        for x in (-demi, demi): v.p(x, 1, 2, 'anvil[facing=north]'); v.p(x, 1, 4, 'grindstone[face=floor,facing=north]')
        v.mur_coffres(-demi, 1, prof - 1, 'north', 1, 3); v.mur_coffres(demi - 1, 1, prof - 1, 'north', 1, 3)
    elif quoi == 'spawners':
        for x in (-2, 2):
            for z in (3, 7): v.cage(x, z, P, h=2)
        v.mur_coffres(-1, 1, prof - 1, 'north', 1, 3)
        for x in (-demi, demi): v.p(x, 1, prof - 1, 'hopper[facing=down]')
    elif quoi == 'tresor':
        v.tresor(0, 1, prof - 4, 3); v.mur_coffres(-demi, 1, prof - 1, 'north', 4, 2, cadres=False)
        for x in (-demi, demi): v.armure(x, 1, 3, 'east' if x < 0 else 'west', **(P['armure']() if callable(P.get('armure')) else {}))
    elif quoi == 'jardin':
        for x in range(-demi, demi + 1):
            for z in range(1, prof):
                v.p(x, 0, z, 'moss_block' if abs(x) > 1 or z > 3 else 'smooth_stone')
                if (abs(x) > 1 or z > 3) and v.r.random() < .5: v.p(x, 1, z, v.r.choice(['pink_petals[facing=north,flower_amount=4]', 'pink_petals[facing=south,flower_amount=3]', 'short_grass', 'azalea']))
        v.arbre(0, 1, prof - 4, 'cherry_log[axis=y]', 'cherry_leaves', 5, 3)
        for x in (-3, 3): v.p(x, 1, 2, 'cherry_fence'); v.p(x, 2, 2, 'lantern')
    elif quoi == 'portail':
        for x in range(-2, 2): v.boite(x, 1, prof - 1, x, 5, prof - 1, 'obsidian')
        v.boite(-1, 2, prof - 1, 0, 4, prof - 1, 'nether_portal[axis=x]'); v.boite(-1, 2, prof - 2, 0, 4, prof - 2, 'iron_bars[east=true,west=true]')
        for x in (-2, 1): v.boite(x, 1, prof - 2, x, 4, prof - 2, 'crying_obsidian')
        v.boite(-1, 1, prof - 2, 0, 1, prof - 2, 'crying_obsidian')
        for x in (-demi, demi): v.boite(x, 1, 4, x, 2, 4, P['accent']); v.p(x, 3, 4, 'wither_skeleton_skull[rotation=0]'); v.armure(x, 1, 2, 'east' if x < 0 else 'west', **P['armure']())
        v.mur_coffres(2, 1, prof - 1, 'north', 1, 3)
    elif quoi == 'commandement':
        # Mur d'écrans, pupitres et fauteuils
        for x in range(-3, 4):
            for y in range(2, 5): v.p(x, y, prof - 1, 'black_concrete' if x in (-3, 0, 3) and y != 3 else v.r.choice(['lime_stained_glass', 'light_blue_stained_glass', 'lime_stained_glass']))
            v.boite(x, 2, prof, x, 4, prof, 'sea_lantern'); v.p(x, 1, prof - 1, 'black_concrete')
            v.p(x, 1, prof - 4, 'smooth_stone_slab[type=top]' if x % 2 else 'black_concrete')
        for x, k in ((-3, 'lever[face=floor,facing=north,powered=false]'), (-1, 'stone_button[face=floor,facing=north]'), (1, 'lectern[facing=south]'), (3, 'daylight_detector')): v.p(x, 2, prof - 4, k)
        for x in (-2, 0, 2): v.p(x, 1, prof - 6, 'dark_oak_stairs[facing=north]')
        for x in (-demi, demi): v.boite(x, 1, 2, x, 3, 2, 'redstone_lamp[lit=true]')
    elif quoi == 'dortoir':
        for x in (-demi, demi):
            for i, z in enumerate((2, 5)): v.lit(x, 1, z, 'south', 'gray'); v.p(x, 3, z, 'dark_oak_slab[type=bottom]'); v.p(x, 3, z + 1, 'dark_oak_slab[type=bottom]')
        for x in (-3, -2, 2, 3): v.p(x, 1, prof - 1, 'barrel[facing=north]'); v.p(x, 2, prof - 1, 'barrel[facing=north]')
        v.armure(0, 1, prof - 1, 'north', ('iron', 'sentry'))
    elif quoi == 'generateur':
        v.boite(-2, 1, prof - 5, 2, 4, prof - 2, 'waxed_copper_block'); v.boite(-1, 2, prof - 5, 1, 3, prof - 5, 'redstone_lamp[lit=true]')
        for x in (-3, 3): v.boite(x, 1, prof - 4, x, 5, prof - 4, 'waxed_copper_grate'); v.p(x, 1, prof - 2, 'redstone_block'); v.p(x, 2, prof - 2, 'waxed_lightning_rod[facing=up]')
        for x in (-demi, demi): v.p(x, 1, 2, 'barrel[facing=up]'); v.p(x, 2, 2, 'redstone_torch'); v.p(x, 1, 4, 'crafter')
    elif quoi == 'armurerie':
        for x in (-demi, demi):
            for z in range(2, prof - 1, 2): v.armure(x, 1, z, 'east' if x < 0 else 'west', **P['armure']())
        for x in range(-demi + 1, demi): v.etagere(x, 3, prof - 1, 'north', P['bois'], [epee(), pioche(), masse()] if x % 2 else [elytres(), 'totem_of_undying', piece('chest')]); v.etagere(x, 4, prof - 1, 'north', P['bois'])
        v.mur_coffres(-2, 1, prof - 1, 'north', 2, 2)
    elif quoi == 'lingots':
        for z in range(2, prof - 1, 2):
            for x, k in ((-demi, 'gold_block'), (demi, 'netherite_block')): v.boite(x, 1, z, x, 1 + z // 3, z, k); v.p(x, 1, z + 1, k)
        v.tresor(0, 1, prof - 4, 2, ('diamond_block', 'emerald_block')); v.mur_coffres(-demi, 1, prof - 1, 'north', 4, 3, cadres=True)
    elif quoi == 'potions':
        for x in (-demi, demi):
            for z in range(2, prof - 1, 2): v.p(x, 1, z, P['accent']); v.p(x, 2, z, 'brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=true]')
        v.mur_coffres(-2, 1, prof - 1, 'north', 2, 3); v.p(0, 1, prof - 4, 'water_cauldron[level=3]')

# ───────── 2. Abysses ─────────
def stash_abysses():
    b = B(32); L = 55
    P = pal(sol=lambda u, z: 'gilded_blackstone' if u == 1 and z % 5 == 0 else 'polished_deepslate' if u == 1 else b.r.choice(['sculk', 'deepslate_tiles', 'deepslate_tiles', 'cracked_deepslate_tiles']) if u == 2 else 'chiseled_deepslate' if z % 5 == 0 else 'deepslate_tiles',
            vitre='cyan_stained_glass', lampe='sea_lantern', marche='polished_deepslate', marche_esc='polished_deepslate', rebord='chiseled_deepslate', mur=b.melange(*['deepslate_bricks'] * 5, 'cracked_deepslate_bricks', 'deepslate_tiles'),
            pilier='reinforced_deepslate', fond='sculk', vitrail='cyan_stained_glass', arc='deepslate_brick', voute=b.melange(*['deepslate_tiles'] * 5, 'cracked_deepslate_tiles', 'sculk'), nervure='polished_deepslate', lanterne='soul_lantern[hanging=true]', chaine=2,
            accent='gilded_blackstone', machine='deepslate_bricks', dalle='crying_obsidian', dalle_bord='gilded_blackstone', dalle_slab='polished_deepslate_slab[type=bottom]', bois='warped', encre='cyan', niche='cyan_candle[candles=4,lit=true]', boites=('cyan', 'black'),
            armure=lambda: dict(garniture=('diamond', b.r.choice(['ward', 'silence', 'flow'])), tete=b.r.choice([None, 'dragon_head', 'wither_skeleton_skull']), ailes=b.r.random() < .3), trophee='dragon')
    D, q = nef(b, P, L, mur=8, h=8, forme='ogive', gradins=((1, 19), (31, 48)))
    niches_garnies(b, P, 0, 19, D, 4, bois='warped'); niches_garnies(b, P, 30, 48, D, 4, bois='warped')
    # Le portail de la cité : un cadre géant que l'on traverse
    for z in (25, 26):
        for sx in (-1, 1): b.boite(sx * 5, 1, z, sx * 6, 11, z, 'reinforced_deepslate')
        b.boite(-6, 11, z, 6, 12, z, 'reinforced_deepslate')
        for x in range(-4, 5): b.p(x, 10, z, 'sculk' if (x + z) % 3 else 'air')
    for sx in (-1, 1):
        for z in (22, 23, 28, 29):
            b.p(sx * 6, 0, z, 'soul_sand'); b.p(sx * 6, 1, z, 'soul_fire'); b.p(sx * 5, 1, z, 'polished_blackstone_brick_wall'); b.p(sx * 7, 1, z, 'sculk')
        b.p(sx * 7, 2, 22, 'sculk_shrieker[can_summon=true]'); b.p(sx * 7, 2, 29, 'sculk_sensor'); b.p(sx * 7, 1, 25, 'sculk_catalyst[bloom=true]'); b.p(sx * 7, 1, 26, 'sculk_catalyst[bloom=true]')
        for y in range(4, 9):
            for z in range(21, 31):
                if b.r.random() < .5 and b.v(sx * 7, y, z) and b.est(sx * 8, y, z, 'sculk', 'deepslate'): b.p(sx * 7, y, z, f"sculk_vein[{'east' if sx > 0 else 'west'}=true]")
    fond(b, P, L, D); rosace(b, L, 11, 3, P)
    entree(b, P, D, 10, 2, (('gradient_up', 'cyan'), ('skull', 'light_blue'), ('border', 'black')), 'black')
    b.colline('deepslate[axis=y]', ('deepslate[axis=y]', 'tuff', 'cobbled_deepslate'), (None, None, None, 'sculk_vein[down=true]'), 'dark_oak', 'soul_lantern'); b.ecrire('stash_abysses')

# ───────── 3. Océan ─────────
CORAUX = ('tube', 'brain', 'bubble', 'fire', 'horn')
def stash_ocean():
    b = B(33); L = 50; C = lambda: b.r.choice(CORAUX)
    P = pal(sol=lambda u, z: 'sea_lantern' if u == 3 and z % 5 == 0 else 'dark_prismarine' if u in (1, 3) else 'prismarine_bricks', vitre='light_blue_stained_glass', lampe='sea_lantern', marche='prismarine_bricks', marche_esc='prismarine_brick', rebord='dark_prismarine',
            mur='prismarine_bricks', pilier='dark_prismarine', fond='glass', vitrail='glass', arc='dark_prismarine', voute='glass', nervure='dark_prismarine', lanterne='waxed_oxidized_copper_lantern[hanging=true]', accent='dark_prismarine', machine='prismarine_bricks',
            dalle='sea_lantern', dalle_bord='dark_prismarine', dalle_slab='dark_prismarine_slab[type=bottom]', bois='warped', encre='white', niche='blue_candle[candles=3,lit=true]', boites=('light_blue', 'blue'), lampe_rosace='sea_lantern',
            armure=lambda: dict(garniture=(b.r.choice(['lapis', 'diamond']), b.r.choice(['tide', 'coast', 'flow'])), tete=b.r.choice([None, 'dragon_head', 'turtle_helmet']), ailes=b.r.random() < .25))
    D, q = nef(b, P, L, mur=7, h=6, gradins=((1, 43),)); H = 8 + 6 + 3
    niches_garnies(b, P, 0, 43, D, 4, bois='warped')
    # Tunnel de verre : de l'eau au-dessus de la voûte et derrière chaque niche
    for z in range(0, L + 1):
        for x in range(-D - 1, D + 2):
            u = abs(x); b.p(x, H, z, 'sea_lantern' if (x + z) % 3 == 0 else 'prismarine')
            for y in range(8, H):
                if b.v(x, y, z) and (u > D or y > 8 + q[min(u, D)]): b.p(x, y, z, 'prismarine' if z in (0, L) or u == D + 1 else 'water[level=0]')
    for sx in (-1, 1):
        for z in range(1, L):
            if z % 5 == 0: continue
            for d in (2, 3):
                x = sx * (D + d); b.p(x, 3, z, b.r.choice(['sand', 'sand', C() + '_coral_block']))
                for y in range(4, 7): b.p(x, y, z, 'water[level=0]')
                b.p(x, 4, z, b.r.choice(['water[level=0]', 'seagrass', C() + '_coral[waterlogged=true]', C() + '_coral_fan[waterlogged=true]', 'sea_pickle[pickles=4,waterlogged=true]', C() + '_coral_block']))
                b.p(x, 7, z, 'sea_lantern' if d == 3 else 'prismarine')
            for y in range(3, 8): b.p(sx * (D + 4), y, z, b.r.choice(['prismarine', 'prismarine', 'dark_prismarine', C() + '_coral_block']))
    fond(b, P, L, D); rosace(b, L, 9, 2, {**P, 'vitrail': 'light_blue_stained_glass'})
    entree(b, {**P, 'vitrail': 'light_blue_stained_glass'}, D, 9, 2, (('gradient_up', 'blue'), ('triangles_bottom', 'light_blue'), ('circle', 'white')), 'cyan')
    b.colline('sand', ('sandstone', 'sandstone', 'stone', 'prismarine'), (None, None, None, 'short_dry_grass'), 'warped', 'lantern'); b.ecrire('stash_ocean')

# ───────── 4. Cerisier ─────────
def stash_cerisier():
    b = B(34); L = 52; petales = lambda: f"pink_petals[facing={b.r.choice(['north', 'south', 'east', 'west'])},flower_amount={b.r.randint(1, 4)}]"
    P = pal(sol=lambda u, z: 'stripped_cherry_log[axis=z]' if u == 1 else 'cherry_planks' if u == 2 else 'white_concrete' if z % 5 else 'stripped_cherry_log[axis=z]', vitre='pink_stained_glass', lampe='pearlescent_froglight[axis=y]', marche='cherry_planks', marche_esc='cherry', rebord='stripped_cherry_wood[axis=z]',
            mur='cherry_planks', pilier='cherry_log[axis=y]', fond='white_concrete', vitrail='pink_stained_glass', arc='cherry', voute='cherry_planks', nervure='cherry_wood[axis=x]', lanterne='lantern[hanging=true]', accent='pink_concrete', machine='white_concrete',
            dalle='pearlescent_froglight[axis=y]', dalle_bord='pink_concrete', dalle_slab='cherry_slab[type=bottom]', bois='cherry', encre='white', niche='potted_cherry_sapling', boites=('pink', 'white', 'magenta'),
            armure=lambda: dict(garniture=(b.r.choice(['amethyst', 'quartz', 'redstone']), b.r.choice(['raiser', 'shaper', 'host'])), tete=b.r.choice([None, None, 'dragon_head']), ailes=b.r.random() < .35))
    D, q = nef(b, P, L, mur=7, h=8, forme='toit', gradins=((1, 19), (31, 45)))
    niches_garnies(b, P, 0, 19, D, 4, bois='cherry'); niches_garnies(b, P, 30, 45, D, 4, bois='cherry')
    for z in range(1, L):
        for u in (2, 3):
            for x in (-u, u):
                if b.v(x, 1, z) and b.r.random() < .16: b.p(x, 1, z, petales())
    # Feuillage sous le faîtage, lampions
    for z in range(3, L - 3):
        for x in range(-3, 4):
            if b.r.random() < .55 - abs(x) * .1 and z % 5: b.si(x, 7 + q[abs(x)], z, 'cherry_leaves[persistent=true]')
    # Torii à la croisée, jardins des deux côtés
    c = 25
    for z in (c - 3, c + 3):
        for x in (-4, 4): b.boite(x, 1, z, x, 7, z, 'red_concrete')
        b.boite(-6, 8, z, 6, 8, z, 'red_concrete'); b.boite(-5, 6, z, 5, 6, z, 'red_concrete'); b.p(0, 7, z, 'gold_block')
        for x in (-6, 6): b.p(x, 9, z, 'red_nether_brick_slab[type=bottom]')
        for x in (-3, 3): b.p(x, 5, z, 'lantern[hanging=true]')
    for sx in (-1, 1):
        chapelle(b, P, sx, c, D, 'jardin' if sx < 0 else 'enchanter')
    fond(b, P, L, D); rosace(b, L, 9, 2, P)
    entree(b, P, D, 9, 2, (('flower', 'pink'), ('circle', 'red'), ('border', 'magenta')), 'white')
    b.colline(herbe=('pink_petals[facing=north,flower_amount=4]', 'pink_petals[facing=east,flower_amount=2]', 'short_grass', None, None, None), porte='cherry')
    b.ecrire('stash_cerisier')

# ───────── 5. Sous-bois ─────────
def stash_foret():
    b = B(35); L = 54
    P = pal(sol=lambda u, z: 'dark_oak_planks' if u in (2, 3) else 'moss_block' if u == 1 else 'stripped_dark_oak_log[axis=z]', vitre='orange_stained_glass', lampe='shroomlight', marche='spruce_planks', marche_esc='spruce', rebord='dark_oak_planks',
            mur='spruce_planks', pilier='dark_oak_log[axis=y]', fond='bookshelf', vitrail='orange_stained_glass', arc='dark_oak', voute='dark_oak_planks', nervure='stripped_dark_oak_wood[axis=x]', lanterne='lantern[hanging=true]', accent='stripped_dark_oak_log[axis=y]', machine='mossy_stone_bricks',
            dalle='shroomlight', dalle_bord='mossy_stone_bricks', dalle_slab='dark_oak_slab[type=bottom]', bois='dark_oak', encre='white', niche='potted_fern', boites=('green', 'brown', 'lime'),
            armure=lambda: dict(garniture=(b.r.choice(['emerald', 'copper', 'gold']), b.r.choice(['wild', 'sentry', 'dune'])), tete=b.r.choice([None, None, 'dragon_head', 'creeper_head']), ailes=b.r.random() < .25), trophee='dragon')
    D, q = nef(b, P, L, allee=4, mur=12, h=7, forme='toit', niches=False, gradins=((15, None),), lampes=False)
    # Mezzanine : plancher, poutres, garde-corps, second rang de coffres et râteliers
    for sx in (-1, 1):
        X = lambda u: sx * u
        for z in range(11, L - 3):
            t = z % 5
            for u in (6, 7, 8): b.p(X(u), 7, z, 'dark_oak_planks' if u > 6 else 'stripped_dark_oak_log[axis=z]')
            if t == 0:
                b.p(X(8), 6, z, 'dark_oak_log[axis=x]'); b.p(X(7), 6, z, f"dark_oak_stairs[facing={'east' if sx > 0 else 'west'},half=top]"); b.boite(X(9), 8, z, X(9), 12, z, 'dark_oak_log[axis=y]'); b.p(X(6), 8, z, 'dark_oak_fence[north=true,south=true]'); b.p(X(6), 9, z, 'lantern')
            else: b.p(X(6), 8, z, 'dark_oak_fence[north=true,south=true]')
            if t in (1, 3) and z + 1 < L - 3:
                f = 'west' if sx > 0 else 'east'
                for y in (8, 9): b.double(X(8), y, z, f)
                b.cadre(X(7), 9, z + (t == 3), f)
        b.escalier(X(8) if sx < 0 else 7, 1, 4, 'south', 7, 2, 'spruce', 'spruce_planks')
        for z in range(4, 11): b.boite(X(6), z - 3, z, X(6), z - 3, z, 'spruce_planks') if z > 4 else None
        for z in range(4, 11): b.p(X(6), z - 2, z, 'dark_oak_fence')
        for z in range(5, 10):
            if z < 9: b.etagere(X(5), max(1, z - 4), z, 'west' if sx > 0 else 'east', 'dark_oak') if z > 5 else None
        b.boite(X(5), 1, 11, X(5), 1, 12, 'dark_oak_planks'); b.p(X(5), 2, 11, 'potted_fern'); b.p(X(5), 2, 12, 'lantern')
        # Entre deux armures, des râteliers sur le mur du bas
        for z in range(21, L - 8, 10):
            for k in range(4): b.etagere(X(8), 5, z + k, 'west' if sx > 0 else 'east', 'dark_oak')
            b.shulkers(X(8), 4, z + 1, 2, 'z', ('green', 'brown'))
    # Charpente apparente, feuillages et baies lumineuses
    for z in range(5, L, 5):
        b.boite(-8, 13, z, 8, 13, z, 'dark_oak_log[axis=x]'); b.boite(0, 14, z, 0, 12 + q[0], z, 'dark_oak_log[axis=y]')
        if z % 10 == 0: b.lustre(0, 12, z, 'dark_oak', r=2, chaine=1)
    for z in range(2, L - 2):
        for x in range(-8, 9):
            u = abs(x)
            if z % 5 and b.r.random() < .34 + (.25 if z % 5 in (1, 4) else 0) and b.v(x, 12 + q[u], z):
                b.p(x, 12 + q[u], z, b.r.choice(['oak_leaves[persistent=true]', 'azalea_leaves[persistent=true]', 'flowering_azalea_leaves[persistent=true]']))
                if u < 6 and b.r.random() < .45: b.lianes(x, 11 + q[u], z, b.r.randint(2, 5))
    for z in range(6, L - 5):
        for x in (-2, 2, -3, 3):
            if b.r.random() < .1: b.si(x, 1, z, 'moss_carpet')
    fond(b, P, L, D); rosace(b, L, 10, 3, P)
    entree(b, P, D, 10, 3, (('creeper', 'lime'), ('border', 'brown')), 'green'); b.arrivee = (0, 1, 3, 'south')
    b.colline(herbe=('fern', 'short_grass', 'bush', 'azalea', 'leaf_litter[facing=north,segment_amount=3]', None, None, None)); b.ecrire('stash_foret')

# ───────── 6. Nether ─────────
def stash_nether():
    b = B(36); L = 54
    P = pal(sol=lambda u, z: 'gold_block' if u == 1 and z % 5 == 0 else 'polished_blackstone' if u == 1 else 'crimson_planks' if u == 2 else 'chiseled_polished_blackstone' if z % 5 == 0 else 'polished_blackstone_bricks', vitre='orange_stained_glass', lampe='lava[level=0]',
            marche='polished_blackstone_bricks', marche_esc='polished_blackstone_brick', rebord='gilded_blackstone', mur=b.melange(*['red_nether_bricks'] * 5, 'nether_bricks', 'cracked_nether_bricks'), pilier='polished_basalt[axis=y]', fond='nether_wart_block', vitrail='orange_stained_glass', arc='red_nether_brick',
            voute=b.melange(*['nether_bricks'] * 4, 'red_nether_bricks'), nervure='polished_blackstone_bricks', lanterne='lantern[hanging=true]', chaine=2, accent='gilded_blackstone', machine='polished_blackstone_bricks', dalle='shroomlight', dalle_bord='gold_block', dalle_slab='polished_blackstone_brick_slab[type=bottom]',
            bois='crimson', encre='yellow', niche='red_candle[candles=4,lit=true]', boites=('red', 'orange', 'black'), lampe_rosace='shroomlight', trophee='wither_skeleton', biblio='bookshelf',
            armure=lambda: dict(garniture=(b.r.choice(['gold', 'redstone']), b.r.choice(['snout', 'rib', 'eye'])), tete=b.r.choice([None, 'wither_skeleton_skull', 'dragon_head', 'piglin_head']), ailes=b.r.random() < .25))
    D, q = nef(b, P, L, mur=8, h=8, forme='ogive', gradins=((1, 19), (31, 47)))
    niches_garnies(b, P, 0, 19, D, 4, bois='crimson'); niches_garnies(b, P, 30, 47, D, 4, bois='crimson')
    c = 25
    for sx, quoi in ((-1, 'portail'), (1, 'spawners')): chapelle(b, P, sx, c, D, quoi)
    # Cascades de lave derrière des grilles, chaînes et lianes pleureuses
    for sx in (-1, 1):
        for z in (c - 5, c + 5):
            b.boite(sx * 7, 1, z, sx * 7, 11, z, 'polished_blackstone_bricks'); b.boite(sx * 6, 1, z, sx * 6, 8, z, 'gilded_blackstone'); b.p(sx * 6, 4, z, 'shroomlight'); b.p(sx * 6, 9, z, 'polished_blackstone_wall'); b.p(sx * 6, 10, z, 'lantern')
    for z in range(3, L - 2):
        for x in range(-6, 7):
            y = 8 + q[abs(x)]
            if z % 5 and b.v(x, y, z) and b.r.random() < .13:
                n = b.r.randint(1, 4)
                for i in range(n): b.p(x, y - i, z, 'weeping_vines_plant' if i < n - 1 else 'weeping_vines[age=25]')
    for z in range(10, L - 5, 10): b.lustre(0, 6 + q[0], z, 'crimson', r=1, chaine=4)
    fond(b, P, L, D); rosace(b, L, 11, 3, P, 'shroomlight')
    entree(b, P, D, 10, 2, (('gradient_up', 'orange'), ('skull', 'yellow'), ('border', 'black')), 'red')
    b.colline('netherrack', ('netherrack', 'netherrack', 'blackstone', 'nether_gold_ore'), ('crimson_roots', 'crimson_fungus', None, None, None, None), 'crimson'); b.ecrire('stash_nether')

# ───────── 7. Géode ─────────
def stash_amethyste():
    b = B(37); ax, ay, az, cy, c = 18, 15, 21, 4, 22
    P = pal(sol=None, lampe='pearlescent_froglight[axis=y]', marche='smooth_basalt', marche_esc='polished_deepslate', rebord='calcite', mur='calcite', pilier='polished_basalt[axis=y]', vitrail='purple_stained_glass', nervure='smooth_basalt', accent='amethyst_block', machine='calcite',
            dalle='pearlescent_froglight[axis=y]', dalle_bord='purpur_block', dalle_slab='purpur_slab[type=bottom]', bois='crimson', encre='white', lanterne='lantern[hanging=true]', boites=('purple', 'magenta'),
            armure=lambda: dict(garniture=('amethyst', b.r.choice(['silence', 'spire', 'wayfinder'])), tete=b.r.choice([None, None, 'dragon_head']), ailes=b.r.random() < .35))
    dist = lambda x, y, z: math.sqrt((x / ax) ** 2 + ((y - cy) / ay) ** 2 + ((z - c) / az) ** 2)
    for x in range(-ax - 3, ax + 4):
        for z in range(c - az - 3, c + az + 4):
            for y in range(0, cy + ay + 4):
                d = dist(x, y, z); e = (d - 1) * min(ax, ay)
                if y == 0 and e < 2.6: b.p(x, 0, z, 'calcite' if (x + z) % 7 or b.r.random() < .3 else 'amethyst_block')
                elif 0 <= e < 1: b.p(x, y, z, b.r.choice(['amethyst_block'] * 7 + ['budding_amethyst', 'purple_stained_glass', 'pearlescent_froglight[axis=y]']))
                elif 1 <= e < 1.9: b.p(x, y, z, 'calcite')
                elif 1.9 <= e < 2.8: b.p(x, y, z, 'smooth_basalt')
    # Allées lumineuses en croix et anneau
    for x in range(-ax, ax + 1):
        for z in range(c - az, c + az + 1):
            r = math.hypot(x, z - c)
            if x == 0 and 5 < abs(z - c) < az - 1 or 5.6 < r < 6.5: b.p(x, 0, z, 'purple_stained_glass'); b.p(x, -1, z, 'pearlescent_froglight[axis=y]')
            elif abs(x) == 1 and abs(z - c) > 6 or 4.6 < r <= 5.6 or 6.5 <= r < 7.4: b.p(x, 0, z, 'purpur_block')
    # Cristal géant penché
    for y in range(0, 14):
        r = 2.7 * (1 - y / 15); dx, dz = y * .16, y * .1
        for x in range(-4, 7):
            for z in range(c - 4, c + 7):
                e = math.hypot(x - dx, z - c - dz)
                if e <= r + .25: b.p(x, 1 + y, z, 'pearlescent_froglight[axis=y]' if e < .8 and y < 12 else b.r.choice(['amethyst_block', 'amethyst_block', 'purple_stained_glass']))
    for x0, z0, h in ((-4, c - 2, 5), (3, c - 4, 4), (-2, c + 4, 6), (5, c + 1, 3)):
        b.boite(x0, 1, z0, x0, h, z0, 'amethyst_block'); b.p(x0, h + 1, z0, 'amethyst_cluster[facing=up]'); b.p(x0 + (1 if x0 < 0 else -1), 1, z0, 'amethyst_cluster[facing=up]'); b.p(x0, 2, z0, 'pearlescent_froglight[axis=y]')
    # Gradins à gauche et à droite, station au fond
    for sx in (-1, 1): b.gradins(sx * 9, c - 10, c + 10, sx, P, 3)
    b.station(0, c + 15, P)
    for x in range(-9, 10):
        for y in range(1, 6): b.si(x, y, c + 17, 'calcite')
    # Grappes tournées vers l'intérieur
    DIR = {'up': (0, 1, 0), 'down': (0, -1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'east': (1, 0, 0), 'west': (-1, 0, 0)}
    for (x, y, z), v in list(b.m.items()):
        if v == 'minecraft:amethyst_block' and y > 5 and dist(x, y, z) > .98 and b.r.random() < .3:
            for f, (i, j, k) in sorted(DIR.items(), key=lambda q: dist(x + q[1][0], y + q[1][1], z + q[1][2])):
                if b.v(x + i, y + j, z + k) and dist(x + i, y + j, z + k) < 1: b.p(x + i, y + j, z + k, f"{b.r.choice(['amethyst_cluster', 'amethyst_cluster', 'large_amethyst_bud'])}[facing={f}]"); break
    # Couloir d'entrée
    e = c - az - 4
    b.boite(-2, 0, e, 2, 5, c - az + 2, 'polished_deepslate'); b.boite(-1, 1, e, 1, 4, c - az + 2, 'air'); b.boite(0, 0, e, 0, 0, c - az + 2, 'purple_stained_glass'); b.boite(0, -1, e, 0, -1, c - az + 2, 'pearlescent_froglight[axis=y]')
    for sx in (-1, 1):
        b.armure(sx * 3, 1, c - az + 4, 'south', ('amethyst', 'silence'), main=epee())
        for z, n in ((c - 13, 3), (c + 12, 3)): b.cage(sx * 9, z, {**P, 'accent': 'amethyst_block'}, h=2)
    b.arrivee = (0, 1, c - az + 3, 'south')
    b.colline('moss_block', ('stone', 'andesite', 'tuff', 'calcite'), ('moss_carpet', 'azalea', 'short_grass', None, None, None), 'crimson', bord=3); b.ecrire('stash_amethyste')

# ───────── 8. Noël ─────────
def stash_noel():
    b = B(38); L = 40; c = 16
    P = pal(sol=lambda u, z: 'red_concrete' if u in (1, 5) else 'white_concrete' if u == 0 or (u + z) % 2 else 'spruce_planks', marche='spruce_planks', marche_esc='spruce', rebord='stripped_spruce_log[axis=z]', mur='spruce_planks', pilier='spruce_log[axis=y]', fond='snow_block', vitrail='light_blue_stained_glass',
            lampe='sea_lantern', arc='spruce', voute='spruce_planks', nervure='stripped_spruce_wood[axis=x]', lanterne='lantern[hanging=true]', accent='red_concrete', machine='stripped_spruce_log[axis=y]', dalle='gold_block', dalle_bord='red_concrete', dalle_slab='spruce_slab[type=bottom]', bois='spruce', encre='white',
            niche='red_candle[candles=3,lit=true]', boites=('red', 'white', 'green'), armure=lambda: dict(garniture=(b.r.choice(['redstone', 'emerald', 'gold']), b.r.choice(['coast', 'host', 'bolt'])), tete=b.r.choice([None, 'carved_pumpkin', 'dragon_head']), ailes=b.r.random() < .3))
    D, q = nef(b, P, L, allee=8, mur=9, h=9, forme='toit', gradins=((1, 28),), lampes=False)
    niches_garnies(b, P, 0, 28, D, 4, bois='spruce')
    # Le grand sapin, ses boules, ses guirlandes et les cadeaux au pied
    b.boite(0, 1, c, 0, 15, c, 'spruce_log[axis=y]')
    for y in range(3, 16):
        k = (y - 3) % 4; r = 5.4 - (y - 3) * .36 - k * .45
        for x in range(-6, 7):
            for z in range(c - 6, c + 7):
                e = math.hypot(x, z - c)
                if .5 < e <= r:
                    bord = e > r - 1; a = b.r.random()
                    b.p(x, y, z, 'spruce_leaves[persistent=true]' if not bord or a < .7 or (x + y + z) % 2 else ['red_concrete', 'gold_block', 'sea_lantern', 'ochre_froglight[axis=y]', 'light_blue_concrete', 'redstone_block'][(x * 7 + y * 3 + z * 5) % 6])
    b.p(0, 16, c, 'ochre_froglight[axis=y]'); b.p(0, 17, c, 'end_rod[facing=up]')
    for i, f in ((1, 'east'), (-1, 'west')): b.p(i, 16, c, f'end_rod[facing={f}]')
    b.disque(0, 0, c, 5, 'red_wool'); b.disque(0, 0, c, 5, 'white_wool', True)
    for x, z, f in ((-3, c - 1, 'west'), (3, c, 'east'), (-1, c - 3, 'north'), (1, c + 3, 'south'), (-2, c + 2, 'south'), (2, c - 2, 'north')): b.p(x, 1, z, f'chest[facing={f},type=single]')
    for x, z, k in ((-2, c - 2, 'red'), (2, c + 2, 'green'), (-3, c + 1, 'white'), (3, c - 1, 'lime'), (0, c - 4, 'red'), (-4, c, 'green'), (4, c + 1, 'white'), (0, c + 4, 'red')): b.p(x, 1, z, f'{k}_shulker_box[facing=up]')
    # Sucres d'orge, guirlandes de feuilles et lampions
    for z in range(5, L, 5):
        for sx in (-1, 1):
            for y in range(4, 10): b.p(sx * D, y, z, 'red_concrete' if (y + z // 5) % 2 else 'white_concrete')
        b.boite(-D + 1, 10, z, D - 1, 10, z, 'spruce_log[axis=x]')
        for x in range(-D + 2, D - 1):
            if x % 4 == 0 and not (abs(x) < 6 and abs(z - c) < 6): b.p(x, 9, z, 'lantern[hanging=true]')
            elif not (abs(x) < 6 and abs(z - c) < 6): b.si(x, 9, z, 'spruce_leaves[persistent=true]') if x % 4 != 2 else None
        for x in range(-5, 6):
            if abs(z - c) < 6: b.p(x, 10, z, 'air') if b.est(x, 10, z, 'spruce_log') else None
    # Cheminée à gauche de la station, coin des potions à droite
    for sx in (-1, 1):
        x0 = sx * 11
        b.boite(x0 - 2, 1, L - 4, x0 + 2, 5, L - 1, 'bricks'); b.boite(x0 - 1, 1, L - 4, x0 + 1, 2, L - 3, 'air'); b.boite(x0 - 1, 0, L - 3, x0 + 1, 0, L - 3, 'netherrack')
        for i in (-1, 0, 1): b.p(x0 + i, 1, L - 3, 'campfire[lit=true]'); b.banniere(x0 + i, 4, L - 5, 'north', 'red', ('stripe_top', 'white'))
        b.boite(x0 - 1, 6, L - 3, x0 + 1, 13, L - 1, 'bricks'); b.boite(x0 - 2, 6, L - 4, x0 + 2, 6, L - 4, 'spruce_slab[type=bottom]')
        for i, t in ((-2, 'lantern'), (-1, 'red_candle[candles=4,lit=true]'), (1, 'green_candle[candles=4,lit=true]'), (2, 'lantern')): b.p(x0 + i, 7, L - 4, 'air')
    fond(b, P, L, D); rosace(b, L, 11, 3, {**P, 'vitrail': 'light_blue_stained_glass'})
    entree(b, {**P, 'pilier': 'spruce_log[axis=y]'}, D, 11, 3, (('gradient_up', 'green'), ('border', 'white')), 'red')
    b.colline('snow_block', ('stone', 'stone', 'packed_ice', 'andesite'), ('snow[layers=1]', 'snow[layers=1]', 'snow[layers=2]'), 'spruce'); b.ecrire('stash_noel')

# ───────── 9. Chêne pâle ─────────
def stash_pale():
    b = B(39); L = 50
    P = pal(sol=lambda u, z: 'chiseled_resin_bricks' if u == 1 and z % 5 == 0 else 'stripped_pale_oak_log[axis=z]' if u in (1, 3) else 'pale_oak_planks', vitre='lime_stained_glass', lampe='verdant_froglight[axis=y]', marche='pale_oak_planks', marche_esc='pale_oak', rebord='stripped_pale_oak_log[axis=z]', mur='pale_oak_planks',
            pilier='pale_oak_log[axis=y]', fond='pale_moss_block', vitrail='green_stained_glass', arc='pale_oak', voute='pale_oak_planks', nervure='pale_oak_wood[axis=x]', lanterne='lantern[hanging=true]', accent='resin_bricks', machine='chiseled_resin_bricks', dalle='verdant_froglight[axis=y]', dalle_bord='resin_bricks',
            dalle_slab='pale_oak_slab[type=bottom]', bois='pale_oak', encre='orange', niche='potted_open_eyeblossom', boites=('lime', 'green', 'orange'), armure=lambda: dict(garniture=(b.r.choice(['resin', 'emerald']), b.r.choice(['bolt', 'flow', 'vex'])), tete=b.r.choice([None, 'dragon_head', 'creeper_head']), ailes=b.r.random() < .3), trophee='creeper')
    D, q = nef(b, P, L, mur=7, h=7, forme='gradins', verriere='lime_stained_glass', gradins=((1, 19), (31, 43)))
    niches_garnies(b, P, 0, 19, D, 4, bois='pale_oak'); niches_garnies(b, P, 30, 43, D, 4, bois='pale_oak')
    c = 25
    for sx, quoi in ((-1, 'potions'), (1, 'tresor')): chapelle(b, P, sx, c, D, quoi)
    # Arbres pâles à la croisée, cœurs qui brillent, mousse qui pend
    for sx in (-1, 1):
        for z in (c - 6, c + 6):
            b.boite(sx * 6, 1, z, sx * 6, 7 + q[6], z, 'pale_oak_log[axis=y]'); b.p(sx * 6, 4, z, 'creaking_heart[axis=y,creaking_heart_state=awake,natural=false]'); b.p(sx * 6, 1, z, 'pale_oak_wood[axis=y]')
            for i in (-1, 1): b.si(sx * 6 - sx, 1, z + i, 'pale_moss_block')
    for z in range(2, L - 2):
        for x in range(-D + 1, D):
            y = 7 + q[abs(x)]
            if z % 5 and abs(x) > 1 and b.v(x, y, z) and b.r.random() < .26:
                n = b.r.randint(1, 3)
                for i in range(n): b.p(x, y - i, z, f"pale_hanging_moss[tip={'true' if i == n - 1 else 'false'}]")
    b.disque(0, 0, c, 4, 'resin_bricks', True); b.disque(0, 0, c, 2, 'verdant_froglight[axis=y]', True); b.tresor(0, 1, c, 2, ('chiseled_resin_bricks', 'resin_block'))
    fond(b, P, L, D); rosace(b, L, 9, 2, P)
    entree(b, P, D, 9, 2, (('gradient_up', 'lime'), ('creeper', 'white'), ('border', 'green')), 'gray')
    b.colline('pale_moss_block', herbe=('pale_moss_carpet[bottom=true]', 'open_eyeblossom', 'short_grass', None, None, None), porte='pale_oak'); b.ecrire('stash_pale')

if __name__ == '__main__':
    import sys
    os.makedirs(R, exist_ok=True)
    tous = [v for k, v in list(globals().items()) if k.startswith('stash_')]
    for f in tous:
        if len(sys.argv) < 2 or f.__name__ in sys.argv[1:]: f()
