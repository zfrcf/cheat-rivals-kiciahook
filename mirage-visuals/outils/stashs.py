"""Neuf stashs dans l'esprit des grandes bases de DonutSMP : même plan que la cathédrale, neuf architectures, un monument au fond de chacun."""
import nefs
from nefs import *
from statues import statue

R_ = random.Random(41)
def au_choix(*l): return lambda: R_.choice(l)
def bougies(c, a=2): return lambda: f"{c}candle[candles={R_.randint(a, 4)},lit=true]"
def tenue(mat, mot, tetes=(None, None, 'dragon_head'), ailes=.3): return lambda: dict(garniture=(R_.choice(mat), R_.choice(mot)), tete=R_.choice(tetes), ailes=R_.random() < ailes)

def matieres(**k):
    d = dict(entree=6, comptoirs=(1, 2, 4, 5), crane='skeleton_skull[rotation=%d]', biblio='bookshelf', mot='SKELETON', encre='black', trou='black_concrete', dent='smooth_quartz', pointe='end_rod[facing=up]', pendentif=None, orgue=False, bougie=bougies(''), pierre='lodestone')
    d.update(k)
    for a, z in dict(demi='fut', socle='clair', bague='cisele', esc_clair='esc', esc_fonce='esc', statue='clair', statue_ombre='gris', accent='cercle', machine='mur', dalle='lampe', dalle_bord='cercle', rosette='fond', meneau='colonnette', poutre_x='nervure', poutre_z='nervure', tuyau='fut').items(): d.setdefault(a, d[z])
    d.setdefault('dalle_slab', d['esc'] + '_slab[type=bottom]')
    if isinstance(d['tuyau'], str): d['tuyau'] = (d['tuyau'], d['demi'])
    return d

# ───────── Pièces centrales ─────────
def bassin(b, z, r, bord, fond, eau):
    """Bassin rond à fleur de sol, margelle d'un bloc."""
    for x in range(-r - 1, r + 2):
        for k in range(-r - 1, r + 2):
            d = math.hypot(x, k)
            if d <= r + .3: b.p(x, 0, z + k, eau); b.p(x, -1, z + k, fond)
            elif d <= r + 1.2: b.p(x, 1, z + k, bord)

def autel_sculk(b, P, z):
    b.disque(0, 0, z, 5, 'sculk'); b.disque(0, 1, z, 3, 'polished_deepslate_slab[type=bottom]'); b.disque(0, 1, z, 2, 'sculk'); b.p(0, 2, z, 'sculk_shrieker[can_summon=true]')
    for i, k in ((3, 3), (-3, 3), (3, -3), (-3, -3)):
        b.p(i, 1, z + k, 'reinforced_deepslate'); b.p(i, 2, z + k, 'soul_soil'); b.p(i, 3, z + k, 'soul_fire')
    for i, k in ((2, 0), (-2, 0), (0, 2), (0, -2)): b.p(i, 2, z + k, 'sculk_catalyst[bloom=true]' if i else 'sculk_sensor')
    for i, k in ((4, 0), (-4, 0), (0, 4), (0, -4)): b.p(i, 1, z + k, 'cyan_candle[candles=4,lit=true]')

def conduit(b, P, z):
    bassin(b, z, 4, 'prismarine_brick_slab[type=bottom]', 'sea_lantern', 'water[level=0]')
    for i, k in COINS: b.boite(3 * i, 0, z + 3 * k, 3 * i, 1, z + 3 * k, 'dark_prismarine'); b.p(3 * i, 2, z + 3 * k, 'sea_lantern')
    b.boite(0, 0, z, 0, 1, z, 'prismarine_wall'); b.p(0, 2, z, 'conduit[waterlogged=false]')

def torii(b, z, larg=6, h=9, bloc='red_concrete', faite='black_concrete'):
    for x in (-larg, larg): b.boite(x, 1, z, x, h, z, bloc); b.p(x, 1, z, 'black_concrete'); b.p(x + (1 if x < 0 else -1), h - 3, z, bloc)
    b.boite(-larg - 2, h, z, larg + 2, h, z, bloc); b.boite(-larg - 1, h - 3, z, larg + 1, h - 3, z, bloc); b.boite(-larg - 2, h + 1, z, larg + 2, h + 1, z, faite)
    for x in (-larg - 3, larg + 3): b.p(x, h + 1, z, faite); b.p(x, h + 2, z, 'polished_blackstone_slab[type=bottom]')
    b.boite(-1, h - 2, z, 1, h - 1, z, 'gold_block')
    for x in (-larg + 2, larg - 2): b.p(x, h - 4, z, 'lantern[hanging=true]')

def jardin_zen(b, P, z):
    bassin(b, z, 4, 'mangrove_slab[type=bottom]', 'pearlescent_froglight[axis=y]', 'water[level=0]')
    for i in range(-5, 6): b.p(i, 1, z, 'mangrove_slab[type=bottom]'); b.p(i, 0, z, 'mangrove_planks')
    for i, k in ((-2, 2), (3, -2), (-3, -1), (1, 3)): b.p(i, 1, z + k, 'lily_pad')
    for i, k in COINS: b.p(4 * i, 1, z + 5 * k, 'polished_blackstone_wall'); b.p(4 * i, 2, z + 5 * k, 'lantern')

def clairiere(b, P, z):
    b.disque(0, 0, z, 5, 'moss_block'); b.disque(0, 0, z, 2, 'coarse_dirt'); b.p(0, 1, z, 'campfire[lit=true]')
    for i, k in CROIX: b.p(2 * i, 1, z + 2 * k, f"dark_oak_log[axis={'z' if i else 'x'}]"); b.p(2 * i + (k and 1), 1, z + 2 * k + (i and 1), f"dark_oak_log[axis={'z' if i else 'x'}]")
    for i, k in ((4, 2), (-4, -2), (3, -4), (-3, 4)): b.p(i, 1, z + k, 'red_mushroom'); b.p(-i, 1, z + k, 'brown_mushroom')
    for i, k in ((4, 0), (-4, 0)): b.p(i, 1, z + k, 'azalea')

def forge(b, P, z):
    bassin(b, z, 3, 'polished_blackstone_brick_slab[type=bottom]', 'shroomlight', 'lava[level=0]')
    for i, k in COINS: b.boite(3 * i, 1, z + 3 * k, 3 * i, 4, z + 3 * k, 'gilded_blackstone'); b.p(3 * i, 5, z + 3 * k, 'soul_soil'); b.p(3 * i, 6, z + 3 * k, 'soul_fire')
    b.boite(0, 0, z, 0, 2, z, 'polished_basalt[axis=y]'); b.p(0, 3, z, 'gold_block'); b.p(0, 4, z, 'wither_skeleton_skull[rotation=8]')

def geode(b, P, z):
    b.disque(0, 0, z, 5, 'smooth_basalt'); b.disque(0, 0, z, 4, 'calcite'); b.disque(0, 0, z, 3, 'amethyst_block')
    for x in range(-2, 3):
        for k in range(-2, 3):
            h = round(3 - 1.2 * math.hypot(x * 1.1, k) + b.r.random() * .8)
            if h > 0 and math.hypot(x, k) < 2.6: b.boite(x, 1, z + k, x, h, z + k, 'amethyst_block' if (x + k) % 2 else 'budding_amethyst'); b.p(x, h + 1, z + k, 'amethyst_cluster[facing=up]')
    for i, k in ((3, 1), (-3, -1), (1, -3), (-1, 3), (3, -2), (-3, 2)): b.p(i, 1, z + k, 'large_amethyst_bud[facing=up]')
    b.p(0, max(y for (x, y, k) in b.m if x == 0 and k == z and y < 12) + 1, z, 'end_rod[facing=up]') if False else None

def bonhomme(b, P, z):
    """Deux bonshommes de neige gardent la pile de cadeaux."""
    for s_ in (-1, 1):
        x0 = 5 * s_
        b.sphere(x0, 2, z, 2, 'snow_block', creux=False, bas=1); b.sphere(x0, 5, z, 1, 'snow_block', creux=False); b.p(x0, 7, z, 'carved_pumpkin[facing=north]'); b.p(x0, 8, z, 'black_wool'); b.p(x0, 9, z, 'black_carpet')
        for i, k in CROIX: b.p(x0 + 2 * i, 6, z + 2 * k, 'red_carpet') if False else b.p(x0 + i, 6, z + k, 'red_wool')
        for y in (2, 4): b.p(x0, y, z - (2 if y == 2 else 1), 'coal_block') if y == 2 else b.p(x0, 5, z - 1, 'coal_block')
        b.p(x0 + 2 * s_, 5, z, 'spruce_fence[east=true,west=true]'); b.p(x0 - 2 * s_, 5, z, 'spruce_fence[east=true,west=true]')
    b.disque(0, 0, z, 4, 'red_concrete', True); b.disque(0, 0, z, 3, 'snow_block')
    for i, (x, k) in enumerate(((0, 0), (1, 1), (-1, 1), (0, -2), (2, -1), (-2, -1), (1, 3), (-1, -3))): cadeau(b, x, 1, z + k, i)

CADEAUX = (('red_wool', 'white_wool'), ('lime_wool', 'red_wool'), ('blue_wool', 'yellow_wool'), ('white_wool', 'red_wool'))
def cadeau(b, x, y, z, i): a, r = CADEAUX[i % 4]; b.p(x, y, z, a); b.p(x, y + 1, z, r.replace('wool', 'carpet'))

# ───────── Monuments faits main ─────────
def sapin(b, y, z):
    """Sapin de vingt blocs, guirlandes en spirale, boules et étoile."""
    b.boite(0, y, z, 0, y + 20, z, 'spruce_log[axis=y]')
    for k in range(2, 20):
        r = (20 - k) * .4 + (.9 if k % 4 < 2 else -.3)
        for i in range(-8, 9):
            for j in range(-7, 8):
                d = math.hypot(i, j)
                if d > r + .2 or math.hypot(i, max(0, z + j - ZA)) > 8.2 or d < r - 1.6 and k % 4: continue
                bord = d > r - .9; a = (math.degrees(math.atan2(j, i)) + 360 + k * 34) % 360
                b.p(i, y + k, z + j, 'glowstone' if bord and a < 26 else R_.choice(['red_concrete', 'gold_block', 'light_blue_concrete', 'red_concrete']) if bord and R_.random() < .1 else 'spruce_leaves[persistent=true]')
    for i, j in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1), (2, 0), (-2, 0), (0, 2)): b.p(i, y + 21 + j, z, 'ochre_froglight[axis=y]')
    for i in range(-6, 7, 2): cadeau(b, i, y, z - 5 + abs(i) // 3, i)

# ───────── Les neuf stashs ─────────
STOCK = ('stock', 'stock', 'banc', 'stock', 'enchanter', 'stock', 'lingots')

def stash_quartz():
    regler(7, 24, 31, 32)
    P = matieres(clair='smooth_quartz', gris='quartz_bricks', fonce='chiseled_quartz_block', cercle='gold_block', verre='yellow_stained_glass', verre2='white_stained_glass', relief='smooth_quartz_slab[type=bottom]', dessous='white_concrete', lampe='ochre_froglight[axis=y]',
                 fut='quartz_pillar[axis=y]', cisele='chiseled_quartz_block', colonnette='end_rod[facing=up]', bois='smooth_quartz', esc='smooth_quartz', mur='quartz_bricks', fond='lapis_block', etoile='gold_block', rosette='white_concrete', nervure='quartz_bricks', voutain='smooth_quartz', accent='gold_block',
                 lanterne='lantern[hanging=true]', bougie=bougies('white_'), crane='dragon_head[rotation=%d]', pierre='gold_block', boites=('white', 'yellow', 'orange', 'white'), banniere=('white', ('gradient', 'yellow'), ('flower', 'orange'), ('border', 'yellow')), ardoise='dark_prismarine', ardoise_plein='dark_prismarine', machine='quartz_bricks', dalle='gold_block',
                 armure=tenue(['gold', 'diamond'], ['silence', 'spire', 'eye']), bois_nom='birch', pilier='colonne', arc='linteau', voute='caissons', travees=STOCK, nuage=.05)
    grande_nef('stash_quartz', P, 31, lambda b, P: statue(b, 'totem', 0, 7, nefs.ZA + 2), centre=lambda b, P, z: fontaine(b, P, z))

def stash_abysses():
    regler(7, 24, 36, 28)
    P = matieres(clair='polished_deepslate', gris='deepslate_tiles', fonce='sculk', cercle='chiseled_deepslate', verre='cyan_stained_glass', verre2='light_blue_stained_glass', relief='deepslate_tile_slab[type=bottom]', dessous='sculk', lampe='sea_lantern', fut='reinforced_deepslate', demi='deepslate_bricks', cisele='chiseled_deepslate',
                 colonnette='deepslate_brick_wall', bois='polished_deepslate', esc='polished_deepslate', esc_clair='deepslate_tile', esc_fonce='deepslate_brick', mur=au_choix(*['deepslate_bricks'] * 6, 'cracked_deepslate_bricks', 'deepslate_tiles', 'sculk'), fond='deepslate_tiles', etoile='sculk', rosette='sculk', meneau='warped_fence', nervure='polished_deepslate',
                 voutain=au_choix(*['deepslate_tiles'] * 4, 'sculk', 'sculk', 'cracked_deepslate_tiles'), pendentif='deepslate_tile_wall', accent='crying_obsidian', lanterne='soul_lantern[hanging=true]', bougie=bougies('cyan_'), crane='wither_skeleton_skull[rotation=%d]', pierre='crying_obsidian', boites=('cyan', 'black', 'gray', 'blue'),
                 banniere=('black', ('gradient_up', 'cyan'), ('skull', 'light_blue'), ('border', 'cyan')), ardoise='deepslate_tile', ardoise_plein='deepslate_tiles', machine='deepslate_bricks', dalle='sea_lantern', armure=tenue(['diamond', 'amethyst'], ['ward', 'silence', 'flow'], (None, 'dragon_head', 'wither_skeleton_skull')), bois_nom='warped', encre='cyan',
                 pilier='pylone', arc='rond', voute='grotte', soleil=('cyan_stained_glass', 'light_blue_stained_glass'), travees=('stock', 'spawners', 'stock', 'banc', 'stock', 'stock', 'armurerie'), nuage=.1)
    def avant(b, P):
        for (x, y, z), v in list(b.m.items()):
            if 'deepslate' in v and y < 12 and b.r.random() < .05:
                for f, (i, k) in PAS.items():
                    if b.v(x + i, y, z + k) and abs(x) < 16 and 1 < z < nefs.ZA - 6: b.p(x + i, y, z + k, f'sculk_vein[{OPP[f]}=true]'); break
    grande_nef('stash_abysses', P, 32, lambda b, P: statue(b, 'warden', 0, 6, nefs.ZA - 1), centre=autel_sculk, avant=avant)

def stash_ocean():
    regler(7, 22, 31, 28); corail = lambda: R_.choice(('tube', 'brain', 'bubble', 'fire', 'horn'))
    fond_marin = lambda y, w: 'water[level=0]' if R_.random() < .5 else R_.choice(['kelp_plant', 'water[level=0]', corail() + '_coral[waterlogged=true]', corail() + '_coral_fan[waterlogged=true]', 'seagrass'])
    P = matieres(clair='prismarine_bricks', gris='dark_prismarine', fonce='prismarine', cercle='dark_prismarine', verre='light_blue_stained_glass', verre2='glass', relief='dark_prismarine_slab[type=bottom]', dessous='dark_prismarine', lampe='sea_lantern', fut='dark_prismarine', demi='prismarine_bricks', cisele='prismarine', colonnette='prismarine_wall',
                 bois='dark_prismarine', esc='dark_prismarine', esc_clair='prismarine_brick', mur='prismarine_bricks', fond='dark_prismarine', etoile='sea_lantern', nervure='dark_prismarine', voutain=au_choix('glass', 'light_blue_stained_glass'), lanterne='waxed_oxidized_copper_lantern[hanging=true]', bougie=bougies('blue_'), pierre='sea_lantern', accent='gold_block',
                 boites=('light_blue', 'blue', 'cyan', 'white'), banniere=('cyan', ('gradient_up', 'blue'), ('circle', 'white'), ('border', 'light_blue')), ardoise='prismarine_brick', ardoise_plein='prismarine_bricks', armure=tenue(['lapis', 'diamond'], ['tide', 'coast', 'flow'], (None, 'turtle_helmet', 'dragon_head')), bois_nom='warped', encre='white',
                 pilier='pylone', arc='rond', voute='verriere', canal=('light_blue_stained_glass', 'water[level=0]'), canal_large=1, derriere=fond_marin, fond_vitrail=lambda: R_.choice(['prismarine', 'sand', corail() + '_coral_block', 'sea_lantern']), travees=('stock', 'stock', 'banc', 'stock', 'potions', 'stock', 'barils'), nuage=.07)
    def garde(b, P):
        statue(b, 'gardien', 0, 9, nefs.ZA - 11)
        # Œil : on le pose sur la première face rencontrée au centre
        cy = 18; zf = min(z for (x, y, z) in b.m if nefs.ZA - 14 < z < nefs.ZA + 4 and abs(x) in (2, 3) and y in (cy - 1, cy + 1))
        for i in range(-3, 4):
            for j in range(-2, 3):
                if abs(i) + abs(j) < 5: b.p(i, cy + j, zf - 1 if abs(i) + abs(j) < 2 else zf, 'red_concrete' if abs(i) + abs(j) < 2 else 'orange_concrete' if abs(i) + abs(j) == 2 else 'white_concrete')
    grande_nef('stash_ocean', P, 33, garde, centre=conduit)

def stash_cerisier():
    regler(7, 21, 32, 28)
    P = matieres(clair='white_concrete', gris='cherry_planks', fonce='pink_terracotta', cercle='mangrove_planks', verre='pink_stained_glass', verre2='white_stained_glass', relief='cherry_slab[type=bottom]', dessous='mangrove_planks', lampe='pearlescent_froglight[axis=y]', fut='cherry_log[axis=y]', cisele='stripped_cherry_log[axis=y]', colonnette='cherry_fence',
                 bois='mangrove_planks', esc='mangrove', esc_clair='cherry', mur='white_concrete', fond='mangrove_planks', etoile='shroomlight', rosette='white_concrete', nervure='stripped_mangrove_log[axis=x]', voutain='cherry_planks', poutre_x='mangrove_log[axis=x]', poutre_z='stripped_mangrove_log[axis=z]', ecorce=au_choix(*['cherry_wood[axis=y]'] * 14, 'stripped_cherry_wood[axis=y]'), feuille='cherry_leaves[persistent=true]',
                 terre='grass_block', plantes=('pink_petals[facing=north,flower_amount=4]', 'pink_petals[facing=east,flower_amount=3]', 'short_grass', 'azalea'), lanterne='lantern[hanging=true]', bougie=bougies('pink_'), pierre='gold_block', accent='gold_block', boites=('pink', 'white', 'magenta', 'red'), banniere=('white', ('circle', 'red'), ('border', 'pink')),
                 ardoise='dark_oak', ardoise_plein='dark_oak_planks', armure=tenue(['amethyst', 'quartz', 'redstone'], ['raiser', 'shaper', 'host']), bois_nom='cherry', encre='red', machine='white_concrete', pilier='tronc', arc='linteau', voute='charpente', travees=('stock', 'jardin', 'stock', 'stock', 'banc', 'stock', 'enchanter'), nuage=.09)
    def avant(b, P):
        torii(b, nefs.ZA - 7, 7, 21)
        for z in range(2, nefs.ZA - 8):
            for x in (-6, -5, -4, 4, 5, 6):
                if b.v(x, 1, z) and b.est(x, 0, z, 'concrete', 'planks', 'terracotta') and b.r.random() < .22: b.p(x, 1, z, f"pink_petals[facing={b.r.choice(['north', 'south', 'east', 'west'])},flower_amount={b.r.randint(1, 4)}]")
    grande_nef('stash_cerisier', P, 34, lambda b, P: statue(b, 'renard', 0, 6, nefs.ZA - 1, fond=16), centre=jardin_zen, avant=avant)

def liane_foret(b): return lambda x, y, z: b.lianes(x, y, z, b.r.randint(2, 6))
def stash_foret():
    regler(7, 22, 34, 28)
    P = matieres(clair='dark_oak_planks', gris='spruce_planks', fonce='moss_block', cercle='stripped_dark_oak_log[axis=y]', verre='orange_stained_glass', verre2='yellow_stained_glass', relief='spruce_slab[type=bottom]', dessous='dirt', lampe='shroomlight', fut='dark_oak_log[axis=y]', cisele='chiseled_stone_bricks', colonnette='mossy_stone_brick_wall',
                 bois='spruce_planks', esc='spruce', esc_clair='mossy_stone_brick', mur=au_choix(*['stone_bricks'] * 4, *['mossy_stone_bricks'] * 4, 'cracked_stone_bricks', 'moss_block'), fond='dark_oak_planks', etoile='shroomlight', rosette='mossy_stone_bricks', meneau='spruce_fence', nervure='stripped_dark_oak_log[axis=x]', voutain='dark_oak_planks', poutre_x='dark_oak_log[axis=x]', poutre_z='dark_oak_log[axis=z]',
                 ecorce='dark_oak_wood[axis=y]', feuille=au_choix('oak_leaves[persistent=true]', 'oak_leaves[persistent=true]', 'azalea_leaves[persistent=true]', 'flowering_azalea_leaves[persistent=true]'), terre='moss_block', plantes=('fern', 'short_grass', 'red_mushroom', 'moss_carpet', 'azalea', 'flowering_azalea'), lanterne='lantern[hanging=true]', bougie=bougies('green_'), pierre='emerald_block', accent='emerald_block',
                 boites=('green', 'brown', 'lime', 'orange'), banniere=('green', ('creeper', 'lime'), ('border', 'brown')), ardoise='spruce', ardoise_plein='spruce_planks', armure=tenue(['emerald', 'copper', 'gold'], ['wild', 'sentry', 'dune'], (None, None, 'creeper_head', 'dragon_head')), bois_nom='dark_oak', encre='white', machine='mossy_stone_bricks', crane='creeper_head[rotation=%d]',
                 pilier='tronc', arc='rond', voute='charpente', travees=('stock', 'stock', 'jardin', 'stock', 'enchanter', 'stock', 'barils'), nuage=.08)
    P['feuille_arbre'] = 'oak_leaves'
    def avant(b, P):
        for z in range(2, nefs.ZA - 7):
            for x in range(-15, 16):
                if b.v(x, 1, z) and b.est(x, 0, z, 'moss_block') and b.r.random() < .3: b.p(x, 1, z, b.r.choice(['moss_carpet', 'fern', 'short_grass', 'moss_carpet']))
    def poser(b, P): P['liane'] = liane_foret(b); statue(b, 'creeper', 0, 6, nefs.ZA)
    grande_nef('stash_foret', P, 35, poser, centre=clairiere, avant=avant)

def stash_nether():
    regler(7, 18, 33, 28)
    P = matieres(clair='polished_blackstone_bricks', gris='polished_blackstone', fonce='crimson_planks', cercle='gilded_blackstone', verre='orange_stained_glass', verre2='red_stained_glass', relief='polished_blackstone_brick_slab[type=bottom]', dessous='blackstone', lampe='shroomlight', fut='polished_basalt[axis=y]', demi='polished_blackstone_bricks', cisele='chiseled_polished_blackstone',
                 colonnette='red_nether_brick_wall', bois='red_nether_bricks', esc='red_nether_brick', esc_clair='polished_blackstone_brick', esc_fonce='polished_blackstone', mur=au_choix(*['nether_bricks'] * 6, 'cracked_nether_bricks', 'polished_blackstone_bricks'), fond='red_nether_bricks', etoile='shroomlight', rosette='magma_block', meneau='nether_brick_fence', nervure='red_nether_bricks',
                 voutain=au_choix('blackstone', 'blackstone', 'nether_bricks', 'polished_blackstone_bricks'), pendentif='nether_brick_wall', lanterne='lantern[hanging=true]', bougie=bougies('red_'), crane='wither_skeleton_skull[rotation=%d]', pierre='gilded_blackstone', accent='gold_block', boites=('red', 'black', 'orange', 'gray'), mot='BLAZE', encre='orange',
                 banniere=('black', ('gradient_up', 'red'), ('skull', 'orange'), ('border', 'red')), ardoise='blackstone', ardoise_plein='blackstone', armure=tenue(['gold', 'redstone', 'netherite'], ['rib', 'snout', 'spire'], (None, 'wither_skeleton_skull', 'dragon_head')), bois_nom='crimson', machine='polished_blackstone_bricks', dalle='shroomlight',
                 canal=('orange_stained_glass', 'lava[level=0]'), canal_large=1, autels=(1,), comptoirs=(2, 4, 5), soleil=('orange_stained_glass', 'yellow_stained_glass'), travees=('stock', 'spawners', 'stock', 'armurerie', 'stock', 'potions', 'stock'), nuage=.12)
    grande_nef('stash_nether', P, 36, lambda b, P: statue(b, 'wither', 0, 8, nefs.ZA - 5), centre=forge)

def stash_amethyste():
    regler(7, 22, 35, 28)
    P = matieres(clair='calcite', gris='purpur_block', fonce='amethyst_block', cercle='purpur_pillar[axis=y]', verre='purple_stained_glass', verre2='magenta_stained_glass', relief='purpur_slab[type=bottom]', dessous='smooth_basalt', lampe='pearlescent_froglight[axis=y]', fut='amethyst_block', demi='budding_amethyst', cisele='purpur_pillar[axis=y]', colonnette='end_rod[facing=up]',
                 bois='purpur_block', esc='purpur', mur=au_choix(*['smooth_basalt'] * 3, *['calcite'] * 2, 'tuff', 'amethyst_block'), fond='calcite', etoile='amethyst_block', rosette='amethyst_block', nervure='purpur_block', voutain=au_choix(*['amethyst_block'] * 3, 'calcite', 'budding_amethyst', 'purple_concrete'), pointe_grotte='amethyst_cluster[facing=down]',
                 lanterne='soul_lantern[hanging=true]', bougie=bougies('purple_'), crane='dragon_head[rotation=%d]', pierre='crying_obsidian', accent='obsidian', boites=('purple', 'magenta', 'pink', 'black'), banniere=('purple', ('gradient', 'magenta'), ('rhombus', 'pink'), ('border', 'black')), ardoise='purpur', ardoise_plein='purpur_block',
                 armure=tenue(['amethyst'], ['silence', 'ward', 'vex', 'flow'], (None, 'dragon_head'), .4), bois_nom='crimson', encre='magenta', machine='purpur_block', dalle='pearlescent_froglight[axis=y]', pilier='cristal', arc='rond', voute='grotte', soleil=('magenta_stained_glass', 'pink_stained_glass'), travees=('stock', 'stock', 'enchanter', 'stock', 'stock', 'banc', 'lingots'), nuage=.07)
    grande_nef('stash_amethyste', P, 37, lambda b, P: statue(b, 'dragon', 0, 7, nefs.ZA - 14), centre=geode)

def stash_noel():
    regler(7, 22, 34, 28)
    P = matieres(clair='snow_block', gris='red_concrete', fonce='spruce_planks', cercle='white_concrete', verre='light_blue_stained_glass', verre2='white_stained_glass', relief='spruce_slab[type=bottom]', dessous='spruce_planks', lampe='sea_lantern', fut='red_concrete', demi='white_concrete', cisele='stripped_spruce_log[axis=y]', socle='spruce_planks', bague='gold_block', colonnette='spruce_fence',
                 bois='spruce_planks', esc='spruce', mur=au_choix(*['spruce_planks'] * 1), fond='blue_concrete', etoile='sea_lantern', rosette='snow_block', nervure='stripped_spruce_log[axis=x]', voutain='dark_oak_planks', poutre_x='spruce_log[axis=x]', poutre_z='spruce_log[axis=z]', ecorce='spruce_log[axis=y]', feuille='spruce_leaves[persistent=true]', lanterne='lantern[hanging=true]', bougie=bougies('red_'),
                 crane='dragon_head[rotation=%d]', pierre='gold_block', accent='gold_block', boites=('red', 'white', 'lime', 'green'), banniere=('red', ('cross', 'white'), ('border', 'green')), ardoise='spruce', ardoise_plein='snow_block', armure=tenue(['redstone', 'emerald', 'gold'], ['sentry', 'coast', 'shaper'], (None, None, 'dragon_head')), bois_nom='spruce', encre='red', machine='snow_block', dalle='sea_lantern',
                 pilier='sucre', arc='rond', voute='charpente', travees=('stock', 'stock', 'banc', 'stock', 'barils', 'stock', 'enchanter'), nuage=.12)
    grande_nef('stash_noel', P, 38, lambda b, P: sapin(b, 6, nefs.ZA + 3), centre=bonhomme)

def stash_pale():
    regler(7, 22, 35, 28)
    P = matieres(clair='pale_oak_planks', gris='pale_moss_block', fonce='resin_bricks', cercle='chiseled_resin_bricks', verre='orange_stained_glass', verre2='white_stained_glass', relief='pale_oak_slab[type=bottom]', dessous='pale_oak_planks', lampe='ochre_froglight[axis=y]', fut='pale_oak_log[axis=y]', cisele='stripped_pale_oak_log[axis=y]', colonnette='resin_brick_wall',
                 bois='pale_oak_planks', esc='pale_oak', esc_fonce='resin_brick', mur='pale_oak_planks', fond='resin_bricks', etoile='ochre_froglight[axis=y]', rosette='pale_moss_block', meneau='pale_oak_fence', nervure='resin_bricks', voutain='pale_oak_planks', ecorce=au_choix(*['stripped_pale_oak_wood[axis=y]'] * 14, 'pale_oak_wood[axis=y]'), feuille='pale_oak_leaves[persistent=true]', lanterne='lantern[hanging=true]', bougie=bougies('orange_'),
                 crane='creeper_head[rotation=%d]', pierre='resin_block', accent='resin_block', terre='pale_moss_block', plantes=('open_eyeblossom', 'pale_moss_carpet[bottom=true]', 'short_grass', 'open_eyeblossom'), boites=('orange', 'light_gray', 'gray', 'white'), banniere=('gray', ('gradient_up', 'orange'), ('creeper', 'white'), ('border', 'light_gray')),
                 ardoise='resin_brick', ardoise_plein='resin_bricks', armure=tenue(['resin', 'copper'], ['bolt', 'flow', 'vex'], (None, 'creeper_head', 'dragon_head')), bois_nom='pale_oak', encre='orange', machine='chiseled_resin_bricks', dalle='ochre_froglight[axis=y]', pilier='tronc', arc='rond', voute='tonneau', soleil=('orange_stained_glass', 'yellow_stained_glass'), travees=('stock', 'jardin', 'stock', 'potions', 'stock', 'stock', 'banc'), nuage=.09)
    def avant(b, P):
        for (x, y, z), v in list(b.m.items()):
            if y > 10 and abs(x) < 15 and ('pale_oak_leaves' in v or 'pale_oak_planks' in v and y > nefs.RESSAUT) and b.v(x, y - 1, z) and b.r.random() < .28:
                n = b.r.randint(1, 5)
                if all(b.v(x, y - i, z) for i in range(1, n + 2)):
                    for i in range(1, n + 1): b.p(x, y - i, z, f"pale_hanging_moss[tip={'true' if i == n else 'false'}]")
    def souche(b, P, z):
        b.disque(0, 0, z, 5, 'pale_moss_block'); b.disque(0, 1, z, 2, 'pale_oak_wood[axis=y]'); b.disque(0, 2, z, 1, 'pale_oak_wood[axis=y]'); b.p(0, 3, z, 'creaking_heart[axis=y,creaking_heart_state=awake,natural=false]'); b.p(0, 4, z, 'pale_oak_wood[axis=y]')
        for i, k in ((3, 1), (-3, -1), (1, -3), (-1, 3), (4, -2), (-4, 2)): b.p(i, 1, z + k, 'open_eyeblossom')
        for i, k in CROIX: b.p(2 * i, 2, z + 2 * k, 'resin_clump[down=true]'); b.p(4 * i, 1, z + 4 * k, 'orange_candle[candles=4,lit=true]')
    grande_nef('stash_pale', P, 39, lambda b, P: statue(b, 'creaking', 0, 5, nefs.ZA - 1), centre=souche, avant=avant)

if __name__ == '__main__':
    import sys
    os.makedirs(R, exist_ok=True)
    tous = [v for k, v in list(globals().items()) if k.startswith('stash_')]
    for f in tous:
        if len(sys.argv) < 2 or f.__name__ in sys.argv[1:]: f()
