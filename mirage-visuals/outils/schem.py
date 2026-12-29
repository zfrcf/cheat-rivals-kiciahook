"""Boîte à outils des constructions : écriture des .schem (Sponge v2), mobilier, salles et vérifications.

Repère : entrée côté z = 0, sol en y = 0, on avance vers les z croissants (sud).
"""
import collections, gzip, json, math, os, random, struct

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'schematics')
OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
PAS = {'north': (0, -1), 'south': (0, 1), 'east': (1, 0), 'west': (-1, 0)}
FACE = {'down': 0, 'up': 1, 'north': 2, 'south': 3, 'west': 4, 'east': 5}
LACET = {'south': 0.0, 'west': 90.0, 'north': 180.0, 'east': -90.0}

# ───────── NBT ─────────
class Octet(int): pass
class Court(int): pass
class Flottant(float): pass
class Entiers(list): pass

def _t(v):
    for c, n in ((bool, 1), (Octet, 1), (Court, 2), (int, 3), (Flottant, 5), (float, 6), ((bytes, bytearray), 7), (str, 8), (Entiers, 11), ((list, tuple), 9), (dict, 10)):
        if isinstance(v, c): return n
    raise TypeError(v)
def _s(s): b = s.encode(); return struct.pack('>H', len(b)) + b
def _nbt(v):
    t = _t(v)
    if t == 1: return struct.pack('>b', int(v))
    if t == 2: return struct.pack('>h', v)
    if t == 3: return struct.pack('>i', v)
    if t == 5: return struct.pack('>f', v)
    if t == 6: return struct.pack('>d', v)
    if t == 7: return struct.pack('>i', len(v)) + bytes(v)
    if t == 8: return _s(v)
    if t == 11: return struct.pack(f'>i{len(v)}i', len(v), *v)
    if t == 9: return struct.pack('>bi', _t(v[0]) if v else 0, len(v)) + b''.join(_nbt(x) for x in v)
    return b''.join(struct.pack('>b', _t(x)) + _s(k) + _nbt(x) for k, x in v.items()) + b'\0'

# ───────── Objets ─────────
def objet(i, n=1, **c):
    d = {'id': 'minecraft:' + i, 'count': n}
    if c: d['components'] = {'minecraft:' + k: v for k, v in c.items()}
    return d
def ench(**e): return {'minecraft:' + k: v for k, v in e.items()}
PIECES = {'head': ('helmet', dict(protection=4, unbreaking=3, mending=1, respiration=3)), 'chest': ('chestplate', dict(protection=4, unbreaking=3, mending=1)),
          'legs': ('leggings', dict(blast_protection=4, unbreaking=3, mending=1, swift_sneak=3)), 'feet': ('boots', dict(protection=4, unbreaking=3, mending=1, feather_falling=4))}
def piece(emplacement, matiere='netherite', garniture=None):
    nom, e = PIECES[emplacement]; c = {'enchantments': ench(**e)}
    if garniture: c['trim'] = {'material': 'minecraft:' + garniture[0], 'pattern': 'minecraft:' + garniture[1]}
    return objet(f'{matiere}_{nom}', **c)
def epee(): return objet('netherite_sword', enchantments=ench(sharpness=5, unbreaking=3, mending=1))
def pioche(): return objet('netherite_pickaxe', enchantments=ench(efficiency=5, unbreaking=3, mending=1, fortune=3))
def elytres(): return objet('elytra', enchantments=ench(unbreaking=3, mending=1))
def masse(): return objet('mace', enchantments=ench(density=5, unbreaking=3))
# Objets montrés dans les cadres : le coffre derrière contient la même chose.
VITRINE = ['netherite_ingot', piece('chest'), 'end_crystal', 'totem_of_undying', elytres(), 'obsidian', 'enchanted_golden_apple', epee(), 'experience_bottle', 'netherite_block', pioche(), 'ender_pearl',
           'golden_apple', 'purple_shulker_box', 'diamond_block', piece('head'), 'respawn_anchor', 'spawner', masse(), 'ancient_debris', 'beacon', piece('legs'), 'red_shulker_box', 'emerald_block', 'nether_star', piece('feet')]

TOURNE = {'north': 'east', 'east': 'south', 'south': 'west', 'west': 'north'}
def tronc(bois): return bois + ('_stem' if bois in ('warped', 'crimson') else '_block' if bois == 'bamboo' else '_log')
def tourner_etat(b, q):
    """Fait tourner un état de bloc de q quarts de tour dans le sens horaire."""
    i, _, p = b.partition('[')
    if not p or not q: return b
    d = dict(c.split('=') for c in p.rstrip(']').split(','))
    for _ in range(q):
        n = {}
        for k, v in d.items():
            if k in TOURNE: n[TOURNE[k]] = v
            elif k == 'axis': n[k] = {'x': 'z', 'z': 'x'}.get(v, v)
            elif k == 'rotation': n[k] = str((int(v) + 4) % 16)
            elif k == 'facing': n[k] = TOURNE.get(v, v)
            else: n[k] = v
        d = n
    return i + '[' + ','.join(f'{k}={v}' for k, v in d.items()) + ']'

class B:
    def __init__(s, graine=1): s.m = {}; s.r = random.Random(graine); s.ent = []; s.te = {}; s.vit = graine * 5
    # ── blocs ──
    def p(s, x, y, z, b):
        if callable(b): b = b()
        if b is None: return
        s.te.pop((x, y, z), None)
        if b == 'air': s.m.pop((x, y, z), None)
        else: s.m[(x, y, z)] = 'minecraft:' + b
    def lire(s, x, y, z): return s.m.get((x, y, z), '')
    def v(s, x, y, z): return not s.lire(x, y, z)
    def est(s, x, y, z, *mots): return any(k in s.lire(x, y, z) for k in mots)
    def texte(s, x, y, z, i, n): s.te[(x, y, z)] = (i, n)
    def vue(s, ox=0, oy=0, oz=0, q=0): return Vue(s, ox, oy, oz, q)
    def suivant(s): s.vit += 1; return VITRINE[(s.vit - 1) % len(VITRINE)]
    def si(s, x, y, z, b):
        if s.v(x, y, z): s.p(x, y, z, b)
    def boite(s, x0, y0, z0, x1, y1, z1, b):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1): s.p(x, y, z, b)
    def murs(s, x0, y0, z0, x1, y1, z1, b):
        s.boite(x0, y0, z0, x1, y1, z0, b); s.boite(x0, y0, z1, x1, y1, z1, b); s.boite(x0, y0, z0, x0, y1, z1, b); s.boite(x1, y0, z0, x1, y1, z1, b)
    def disque(s, cx, y, cz, r, b, creux=False):
        for x in range(cx - math.ceil(r), cx + math.ceil(r) + 1):
            for z in range(cz - math.ceil(r), cz + math.ceil(r) + 1):
                d = math.hypot(x - cx, z - cz)
                if d <= r + .3 and (not creux or d > r - .75): s.p(x, y, z, b)
    def rond(s, cx, cy, z, r, b, creux=False):
        """Disque vertical, face au nord."""
        for x in range(cx - math.ceil(r), cx + math.ceil(r) + 1):
            for y in range(cy - math.ceil(r), cy + math.ceil(r) + 1):
                d = math.hypot(x - cx, y - cy)
                if d <= r + .3 and (not creux or d > r - .75): s.p(x, y, z, b)
    def sphere(s, cx, cy, cz, r, b, creux=True, bas=-99):
        for x in range(cx - r, cx + r + 1):
            for y in range(max(bas, cy - r), cy + r + 1):
                for z in range(cz - r, cz + r + 1):
                    d = math.sqrt((x - cx) ** 2 + (y - cy) ** 2 + (z - cz) ** 2)
                    if d <= r + .3 and (not creux or d > r - .85): s.p(x, y, z, b)
    def melange(s, *l): return lambda: s.r.choice(l)
    def motif(s, x, y, z, lignes, cles, axe='x'):
        """Dessin vertical, première ligne en haut."""
        for j, l in enumerate(lignes):
            for i, c in enumerate(l):
                if c in cles: s.p(x + (i if axe == 'x' else 0), y + len(lignes) - 1 - j, z + (i if axe == 'z' else 0), cles[c])
    # ── entités et textes ──
    def entite(s, i, x, y, z, **n): s.ent.append((i, (float(x), float(y), float(z)), n))
    def cadre(s, x, y, z, f, item=None, lumineux=True, tour=0, invisible=False):
        """Cadre dans la case (x, y, z), accroché au bloc derrière lui et tourné vers f."""
        if item is None: item = s.suivant()
        if isinstance(item, str): item = objet(item)
        if f in ('up', 'down'): q = (x + .5, y + (.03125 if f == 'up' else .96875), z + .5)
        else: dx, dz = PAS[f]; q = (x + .5 - dx * .46875, y + .5, z + .5 - dz * .46875)
        n = {'Facing': Octet(FACE[f]), 'ItemRotation': Octet(tour), 'Item': item, 'Fixed': Octet(0)}
        if invisible: n['Invisible'] = Octet(1)
        s.entite('glow_item_frame' if lumineux else 'item_frame', *q, **n)
    def armure(s, x, y, z, f, garniture=None, matiere='netherite', tete=None, ailes=False, main=None, socle=True):
        """Présentoir d'armure tourné vers f (nom de face ou angle)."""
        eq = {k: piece(k, matiere, garniture) for k in PIECES}
        if tete: eq['head'] = objet(tete)
        if ailes: eq['chest'] = elytres()
        n = {'Rotation': [Flottant(LACET[f] if isinstance(f, str) else f), Flottant(0)], 'equipment': eq, 'NoBasePlate': Octet(0 if socle else 1)}
        if main: eq['mainhand'] = main if isinstance(main, dict) else objet(main); n['ShowArms'] = Octet(1)
        s.entite('armor_stand', x + .5, y, z + .5, **n)
    def panneau(s, x, y, z, f, lignes, bois='dark_oak', couleur='white', brille=True, pend=False):
        s.p(x, y, z, f"{bois}_wall_{'hanging_' if pend else ''}sign[facing={f}]")
        l = (list(lignes) + [''] * 4)[:4]
        s.texte(x, y, z, 'hanging_sign' if pend else 'sign', {'front_text': {'messages': l, 'color': couleur, 'has_glowing_text': Octet(brille)}, 'is_waxed': Octet(1)})
    def etagere(s, x, y, z, f, bois='dark_oak', items=None):
        """Étagère accrochée au mur, trois objets visibles."""
        s.p(x, y, z, f'{bois}_shelf[facing={f}]')
        l = [s.suivant() for _ in range(3)] if items is None else items
        s.texte(x, y, z, 'shelf', {'Items': [{'Slot': Octet(i), **(objet(o) if isinstance(o, str) else o)} for i, o in enumerate(l) if o], 'align_items_to_bottom': Octet(0)})
    def banniere(s, x, y, z, f, couleur, *motifs):
        """Bannière murale ; motifs = (nom, couleur)."""
        s.p(x, y, z, f'{couleur}_wall_banner[facing={f}]')
        if motifs: s.texte(x, y, z, 'banner', {'patterns': [{'pattern': 'minecraft:' + a, 'color': c} for a, c in motifs]})
    def tresor(s, cx, y, z, r=3, blocs=('netherite_block', 'diamond_block', 'emerald_block', 'gold_block')):
        """Pyramide de blocs précieux surmontée d'une balise."""
        for i in range(r): s.boite(cx - r + i + 1, y + i, z - r + i + 1, cx + r - i - 1, y + i, z + r - i - 1, blocs[i % len(blocs)])
        s.p(cx, y + r - 1, z, 'beacon')
    # ── mobilier ──
    def double(s, x, y, z, f, bloc='chest'):
        """Coffre double occupant x (ou z) et la case suivante, ouvert vers f."""
        dx, dz = (1, 0) if f in ('north', 'south') else (0, 1)
        premier = {'north': 'left', 'south': 'right', 'east': 'left', 'west': 'right'}[f]
        s.p(x, y, z, f'{bloc}[facing={f},type={premier}]')
        s.p(x + dx, y, z + dz, f"{bloc}[facing={f},type={'right' if premier == 'left' else 'left'}]")
    def mur_coffres(s, x, y, z, f, n, h, bloc='chest', cadres=False):
        """n coffres doubles côte à côte sur h étages ; avec cadres, un objet lumineux sur chaque coffre du rang du milieu."""
        dx, dz = (2, 0) if f in ('north', 'south') else (0, 2)
        for j in range(h):
            for i in range(n):
                s.double(x + dx * i, y + j, z + dz * i, f, bloc)
                if cadres and j == min(1, h - 1): s.cadre(x + dx * i + PAS[f][0] + (dx and i % 2), y + j, z + dz * i + PAS[f][1] + (dz and i % 2), f)
    def shulkers(s, x, y, z, n, axe='x', couleurs=('purple', 'magenta', 'black', 'white', 'cyan', 'red', 'lime', 'orange')):
        for i in range(n): s.p(x + (i if axe == 'x' else 0), y, z + (i if axe == 'z' else 0), couleurs[i % len(couleurs)] + '_shulker_box[facing=up]')
    def barils(s, x, y, z, n, h, f, axe='x'):
        for i in range(n):
            for j in range(h): s.p(x + (i if axe == 'x' else 0), y + j, z + (i if axe == 'z' else 0), f'barrel[facing={f}]')
    def porte(s, x, y, z, f, bois='oak', gond='left'):
        for h, q in ((0, 'lower'), (1, 'upper')): s.p(x, y + h, z, f'{bois}_door[facing={f},half={q},hinge={gond}]')
    def escalier(s, x, y, z, f, n, larg, bloc, plein):
        """Monte de n marches vers f."""
        dx, dz = PAS[f]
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
        dx, dz = PAS[f]; s.p(x, y, z, f'{c}_bed[facing={f},part=foot]'); s.p(x + dx, y, z + dz, f'{c}_bed[facing={f},part=head]')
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
    def chaine(s, x, y, z, n, bout='lantern[hanging=true]'):
        """Pend de n maillons sous y, puis la lampe."""
        for i in range(n): s.p(x, y - i, z, 'iron_chain[axis=y]')
        s.p(x, y - n, z, bout)
    def lustre(s, x, y, z, bois='dark_oak', lampe='lantern', r=1, chaine=2):
        """Lustre : chaîne, croix de barrières et lanternes au bout des bras."""
        for i in range(chaine): s.p(x, y - i, z, 'iron_chain[axis=y]')
        y -= chaine
        for i in range(-r, r + 1):
            for a, c in ((x + i, z), (x, z + i)):
                q = dict(east=(a + 1 <= x + r and c == z) or (a == x and False), west=(a - 1 >= x - r and c == z), south=(c + 1 <= z + r and a == x), north=(c - 1 >= z - r and a == x))
                s.p(a, y, c, f'{bois}_fence[' + ','.join(f'{k}={str(bool(w)).lower()}' for k, w in q.items()) + ']')
        s.p(x, y, z, f'{bois}_fence[east=true,north=true,south=true,west=true]')
        for a, c in ((x - r, z), (x + r, z), (x, z - r), (x, z + r)): s.p(a, y - 1, c, f'{lampe}[hanging=true]')
        s.p(x, y - 1, z, f'{lampe}[hanging=true]')
    def pot(s, x, y, z, plante): s.p(x, y, z, 'potted_' + plante)
    def lianes(s, x, y, z, n, baies=True):
        """Lianes lumineuses qui pendent de y vers le bas."""
        for i in range(n): s.p(x, y - i, z, f"cave_vines{'_plant' if i < n - 1 else ''}[{'age=25,' if i == n - 1 else ''}berries={str(baies and s.r.random() < .55).lower()}]")
    def bougies(s, x, y, z, couleur='', n=3): s.p(x, y, z, f"{couleur + '_' if couleur else ''}candle[candles={n},lit=true]")

    # ── modules de stash ──
    def gradins(s, x, z0, z1, sens, P, etages=3, pas=5, cadres=True, armures=True):
        """Coffres doubles en gradins le long de z. x = premier rang, côté allée ; sens = +1 quand le mur est vers +x."""
        f = 'west' if sens > 0 else 'east'
        for z in range(z0, z1 + 1):
            k = (z - z0) % pas; fin = z == z1 and k != pas - 1 and k != 0
            for t in range(etages):
                a, y = x + sens * t, 1 + t
                for h in range(1, y): s.p(a, h, z, P['marche'])
                if k == 0: s.p(a, y, z, f"{P['marche_esc']}_stairs[facing={OPP[f]}]")
                elif k % 2 == 1 and z + 1 <= z1:
                    s.double(a, y, z, f, P['coffre'](t) if callable(P.get('coffre')) else P.get('coffre', 'chest'))
                    if cadres and t == min(1, etages - 1): s.cadre(a - sens, y, z + (0 if k == 1 else 1), f)
                elif k % 2 == 1: s.p(a, y, z, P['marche'])
            a = x + sens * etages
            for h in range(1, etages + 1): s.p(a, h, z, P['rebord'])
            y = etages + 1
            if k and armures and k == 2 and z + 1 <= z1 and ((z - z0) // pas) % 2 == 0: s.armure(a, y, z + .5, f, **(P['armure']() if callable(P.get('armure')) else P.get('armure', {})))
            if k in (1, 4) and P.get('sur_rebord') and s.v(a, y, z): s.p(a, y, z, P['sur_rebord'])
    def station(s, cx, z, P, y=0, large=True):
        """Auto regear face au nord : on se place sur la dalle (cx, z) et on frappe le bloc musical."""
        A, M = P['accent'], P['machine']
        for dx in range(-1, 2):
            for dz in range(-1, 1): s.p(cx + dx, y, z + dz, P['dalle_bord'])
        s.p(cx, y, z, P['dalle'])
        for dx in (-1, 0, 1):
            s.p(cx + dx, y + 1, z + 1, 'dispenser[facing=north]'); s.p(cx + dx, y + 3, z + 1, 'dispenser[facing=north]')
            s.p(cx + dx, y + 4, z + 1, P['lampe'])
            for h in range(1, 5): s.p(cx + dx, y + h, z + 2, M)
        s.p(cx, y + 2, z + 1, 'note_block'); s.p(cx - 1, y + 2, z + 1, 'observer[facing=east]'); s.p(cx + 1, y + 2, z + 1, 'observer[facing=west]')
        for sx in (-1, 1):
            s.boite(cx + 2 * sx, y + 1, z + 1, cx + 2 * sx, y + 4, z + 2, A)
        etiquettes = {-1: ('Casque', 'Plastron', 'Totems'), 1: ('Jambières', 'Bottes', 'Barre')}
        n = 2 if large else 1
        for sx in (-1, 1):
            for j in range(3):
                x0 = cx + 3 if sx > 0 else cx - 4
                s.double(x0, y + 1 + j, z + 1, 'north'); s.boite(x0, y + 1 + j, z + 2, x0 + 1, y + 1 + j, z + 2, M)
                s.panneau(cx + 2 * sx, y + 1 + j, z, 'north', ['', etiquettes[sx][j]], P.get('bois_nom', P.get('bois', 'dark_oak')), P.get('encre', 'white'))
                if n > 1:
                    x1 = cx + 6 if sx > 0 else cx - 7
                    s.boite(cx + 5 * sx, y + 1, z + 1, cx + 5 * sx, y + 4, z + 2, A)
                    s.double(x1, y + 1 + j, z + 1, 'north'); s.boite(x1, y + 1 + j, z + 2, x1 + 1, y + 1 + j, z + 2, M)
                    s.panneau(cx + 5 * sx, y + 1 + j, z, 'north', ['', {-1: ('Inventaire', 'Cristaux', 'Obsidienne'), 1: ('Inventaire', 'Pommes', 'Bouteilles')}[sx][j]], P.get('bois_nom', P.get('bois', 'dark_oak')), P.get('encre', 'white'))
            s.boite(cx + 3 * sx, y + 4, z + 2, cx + (7 if n > 1 else 4) * sx, y + 4, z + 2, A); s.boite(cx + 3 * sx, y + 4, z + 1, cx + (7 if n > 1 else 4) * sx, y + 4, z + 1, P['dalle_slab'].replace('bottom', 'top'))
        s.boite(cx - 1, y + 5, z + 1, cx + 1, y + 5, z + 2, A)
        s.panneau(cx, y + 4, z, 'north', ['', 'AUTO REGEAR', 'Frappe la note', ''], P.get('bois_nom', P.get('bois', 'dark_oak')), P.get('encre', 'white'))
    def cage(s, x, z, P, y=1, h=1):
        """Socle et spawner, avec une bordure basse."""
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if dx or dz: s.p(x + dx, y, z + dz, P['dalle_slab'])
        s.p(x, y, z, P['accent'])
        for i in range(h): s.p(x, y + 1 + i, z, 'spawner')
    def enchantement(s, x, y, z, bois='bookshelf', f='north'):
        """Table d'enchantement au centre d'un U de bibliothèques, ouvert vers f."""
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                if max(abs(dx), abs(dz)) == 2 and not (dx * PAS[f][0] + dz * PAS[f][1] == 2 and max(abs(dx * PAS[f][1]), abs(dz * PAS[f][0])) < 2):
                    for h in (0, 1): s.p(x + dx, y + h, z + dz, bois)
        s.p(x, y, z, 'enchanting_table')

    # ── gros œuvre ──
    def profil(s, demi, h, forme):
        """Hauteur du plafond à chaque distance u de l'axe."""
        if forme == 'tonneau': return [round(h * math.sqrt(max(0, 1 - (u / (demi + .6)) ** 2))) for u in range(demi + 1)]
        if forme == 'ogive': return [round(h * (1 - (u / (demi + .4)) ** 1.5)) for u in range(demi + 1)]
        if forme == 'toit': return [max(0, h - round(u * h / demi)) for u in range(demi + 1)]
        if forme == 'gradins': return [max(0, h - 2 * (u // 3)) for u in range(demi + 1)]
        return [h] * (demi + 1)
    def voute(s, cx, demi, y, h, z0, z1, forme, bloc, nervure=None, pas=5, verriere=None, largeur_verriere=1, depart=0):
        """Plafond voûté de l'axe cx, posé sur des murs de hauteur y, avec nervures tous les pas."""
        q = s.profil(demi, h, forme)
        for z in range(z0, z1 + 1):
            for u in range(demi + 1):
                haut = q[u - 1] if u else q[0]
                for sx in ((-1, 1) if u else (1,)):
                    for k in range(q[u], max(q[u], haut) + 1): s.p(cx + sx * u, y + k, z, verriere if verriere and u <= largeur_verriere and k == q[u] else bloc)
                    if nervure and (z - z0 - depart) % pas == 0:
                        bas = q[u] - 1
                        for k in range(bas, max(bas, haut - 1) + 1): s.p(cx + sx * u, y + k, z, nervure)
        return q
    def colline(s, sol='grass_block', roche=('stone', 'stone', 'andesite', 'tuff'), herbe=('short_grass', 'fern', 'short_grass', None, None, None, None), porte='dark_oak', lanterne='lantern', large=1, haut=3, bord=4):
        """Recouvre la construction d'une butte naturelle ; un couloir mène à l'entrée (x = 0, face au nord)."""
        som = {}
        for (x, y, z) in s.m: som[(x, z)] = max(som.get((x, z), -1), y)
        xs = [k[0] for k in som]; zs = [k[1] for k in som]; x0, x1, z0, z1 = min(xs), max(xs), min(zs), max(zs)
        R_ = random.Random(len(s.m)); onde = lambda x, z: 1.2 * math.sin(x * .55 + z * .31) + .8 * math.sin(z * .8 - x * .23)
        for x in range(x0 - bord, x1 + bord + 1):
            for z in range(z0 - 3, z1 + bord + 1):
                cx, cz = min(max(x, x0), x1), min(max(z, z0), z1)
                base = max(som.get((cx + i, cz + k), 0) for i in (-1, 0, 1) for k in (-1, 0, 1))
                d = abs(x - cx) * 2.2 + max(0, z - cz) * 2.2 + max(0, cz - z) * 3.2
                h = round(base + 1.6 - d + onde(x, z)); dedans = (x, z) in som
                bas = som[(x, z)] + 1 if dedans else 0
                if h < bas: h = bas if dedans else 0
                for y in range(bas, h + 1):
                    if z < z0 and abs(x) <= large and 1 <= y <= haut: continue
                    s.p(x, y, z, sol if y == h else R_.choice(roche) if y < h - 1 else 'dirt' if sol == 'grass_block' else sol)
                if z > z0 and s.v(x, h + 1, z): s.p(x, h + 1, z, R_.choice(herbe))
        for z in range(z0 - 3, z0):
            for x in range(-large, large + 1):
                s.p(x, 0, z, 'gravel' if z == z0 - 3 else f'{porte}_planks')
            for x in (-large - 1, large + 1): s.boite(x, 1, z, x, haut, z, f'stripped_{tronc(porte)}[axis=y]')
            for x in range(-large - 1, large + 2): s.p(x, haut + 1, z, f'{tronc(porte)}[axis=x]')
        for x in (-large, large): s.p(x, haut, z0 - 2, f'{lanterne}[hanging=true]')
        s.entree = 0

    # ── écriture ──
    def caves(s):
        """Cases vides sous le sol reliées à la surface : le mod les creuse et laisse le terrain ailleurs."""
        fond = {}
        for x, y, z in s.m: fond[(x, z)] = min(fond.get((x, z), 99), y)
        plein = lambda q: q in s.m and not (_mince(s.m[q]) or any(k in s.m[q] for k in ('stairs', 'slab', 'fence', '_wall', 'door', 'bars', 'pane', 'chest', 'spawner', 'ladder', 'shelf[', 'hopper')))
        file = [(x, 0, z) for x, z in fond if fond[(x, z)] < 0 and not plein((x, 0, z)) and not plein((x, 1, z))]; vus = set(file)
        while file:
            x, y, z = file.pop()
            for i, j, k in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                q = (x + i, y + j, z + k)
                if q in vus or q[1] > 0 or q[1] <= fond.get((q[0], q[2]), 99) or plein(q): continue
                vus.add(q); file.append(q)
        return {q for q in vus if q not in s.m}
    TERRE = ('grass_block', 'moss_block', 'pale_moss_block', 'podzol', 'dirt', 'sand', 'snow_block', 'crimson_nylium', 'netherrack', 'blackstone', 'magma_block', 'mycelium')
    HERBES = ('short_grass', 'fern', 'red_mushroom', 'brown_mushroom', 'crimson_roots', 'crimson_fungus', 'dead_bush', 'allium', 'short_dry_grass')
    def desherber(s):
        """Les plantes semées sur le terrain disparaissent là où l'on a construit."""
        for (x, y, z), v in list(s.m.items()):
            if v[10:] in s.HERBES and s.lire(x, y - 1, z)[10:] not in s.TERRE: del s.m[(x, y, z)]
    def ecrire(s, nom, silencieux=False):
        s.desherber()
        verifier_blocs(s, nom); verifier_escaliers(s, nom)
        xs, ys, zs = zip(*s.m); x0, y0, z0 = min(xs), min(ys), min(zs)
        W, H, L = max(xs) - x0 + 1, max(ys) - y0 + 1, max(zs) - z0 + 1
        pal = {'minecraft:air': 0}; d = bytearray(); creux = s.caves() if y0 < 0 else set()
        for y in range(H):
            for z in range(L):
                for x in range(W):
                    v = pal.setdefault(s.m.get((x + x0, y + y0, z + z0), 'minecraft:cave_air' if (x + x0, y + y0, z + z0) in creux else 'minecraft:air'), len(pal))
                    while v > 127: d.append(v & 127 | 128); v >>= 7
                    d.append(v)
        if getattr(s, 'arrivee', None): x, y, z, cap = s.arrivee; s.ent.append(('mirage:arrivee', (x + .5, float(y), z + .5), {'Rotation': [Flottant(LACET.get(cap, cap)), Flottant(0)]}))
        ents = [{'Id': i if ':' in i else 'minecraft:' + i, 'Pos': [q[0] - x0, q[1] - y0, q[2] - z0], **n} for i, q, n in s.ent]
        tes = [{'Id': 'minecraft:' + t, 'Pos': Entiers([k[0] - x0, k[1] - y0, k[2] - z0]), **n} for k, (t, n) in s.te.items()]
        rac = {'Version': 2, 'Mirage': Octet(1), 'Sol': -y0, 'DataVersion': 4671, 'Width': Court(W), 'Height': Court(H), 'Length': Court(L), 'PaletteMax': len(pal), 'Palette': pal, 'BlockData': d, 'Entities': ents, 'BlockEntities': tes}
        with open(os.path.join(R, nom + '.schem'), 'wb') as f: f.write(gzip.compress(struct.pack('>b', 10) + _s('Schematic') + _nbt(rac), 9, mtime=0))
        cof = sum(any(k in b for k in ('chest[', 'barrel[', 'shulker_box', 'hopper')) for b in s.m.values())
        cadres = sum('frame' in e[0] for e in s.ent); arm = sum('armor' in e[0] for e in s.ent)
        print(f'{nom:22} {W}×{H}×{L}  {len(s.m):6} blocs  {cof} rangements  {cadres} cadres  {arm} armures  {os.path.getsize(os.path.join(R, nom + ".schem")) // 1024} Ko')
        verifier_acces(s, nom); verifier_decor(s, nom)
        if y0 < 0:
            n = [q for q in s.vus if q[1] <= 0 and q not in s.m and q not in creux]
            if n: print(f'  {len(n)} cases de cave non creusées, ex. {sorted(n)[:3]}')

class Vue(B):
    """La même construction dans un repère décalé et tourné de q quarts de tour (sens horaire)."""
    def __init__(s, b, ox, oy, oz, q): s.b0, s.o, s.tours, s.r = b, (ox, oy, oz), q % 4, b.r
    vit = property(lambda s: s.b0.vit, lambda s, v: setattr(s.b0, 'vit', v))
    def _c(s, x, z):
        for _ in range(s.tours): x, z = -z, x
        return x + s.o[0], z + s.o[2]
    def p(s, x, y, z, b):
        if callable(b): b = b()
        if b is not None: a, c = s._c(x, z); s.b0.p(a, y + s.o[1], c, tourner_etat(b, s.tours))
    def lire(s, x, y, z): a, c = s._c(x, z); return s.b0.lire(a, y + s.o[1], c)
    def texte(s, x, y, z, i, n): a, c = s._c(x, z); s.b0.texte(a, y + s.o[1], c, i, n)
    def entite(s, i, x, y, z, **n):
        a, c = s._c(x - .5, z - .5)
        if 'Facing' in n:
            f = [k for k, v in FACE.items() if v == n['Facing']][0]
            for _ in range(s.tours): f = TOURNE.get(f, f)
            n['Facing'] = Octet(FACE[f])
        if 'Rotation' in n: n['Rotation'] = [Flottant(n['Rotation'][0] + 90 * s.tours), n['Rotation'][1]]
        s.b0.entite(i, a + .5, y + s.o[1], c + .5, **n)

# ───────── Vérifications ─────────
# MIRAGE_BLOCS = blocks.json produit par le jeu (net.minecraft.data.Main --reports) : chaque nom et chaque propriété sont contrôlés.
CATALOGUE = json.load(open(os.environ['MIRAGE_BLOCS'])) if os.environ.get('MIRAGE_BLOCS') else None
def verifier_blocs(b, nom):
    if not CATALOGUE: return
    for v in sorted(set(b.m.values())):
        i, _, q = v.partition('['); d = CATALOGUE.get(i)
        if not d: print('  bloc inconnu', nom, v); continue
        for c in filter(None, q.rstrip(']').split(',')):
            k, _, w = c.partition('=')
            if w not in d.get('properties', {}).get(k, ()): print('  propriété inconnue', nom, v, c)
MINCE = ('carpet', 'lantern', 'candle', 'sign', 'button', 'petals', 'fern', 'grass', 'torch', 'vines', 'potted', 'rail', 'lever', 'moss_carpet', 'rod', 'cluster', 'roots', 'snow[', 'head', 'skull', 'banner', 'glow_lichen', 'sculk_vein', 'chain')

def _mince(v): return any(k in v for k in MINCE) and 'sea_lantern' not in v and 'grass_block' not in v and 'jack_o' not in v

def verifier_escaliers(b, nom):
    """Chaque marche praticable doit laisser la place de passer et mener à la suivante ou à un palier."""
    libre = lambda q: q not in b.m or _mince(b.m[q])
    n = 0
    for (x, y, z), v in b.m.items():
        if 'stairs[facing=' not in v or 'half=top' in v or (x, y, z) in getattr(b, 'decoratifs', ()): continue
        dx, dz = PAS[v.split('facing=')[1].split(',')[0].rstrip(']')]
        if not (libre((x, y + 1, z)) and libre((x, y + 2, z))): continue
        if libre((x + dx, y + 1, z + dz)) and libre((x + dx, y, z + dz)) and b.v(x - dx, y, z - dz): n += 1
    if n: print(f'  {n} marches sans palier (décor ?)')

RANGE = ('chest[', 'barrel[', 'shulker_box', 'dropper', 'dispenser')
def parcours(b):
    """Cases où l'on peut se tenir en partant de l'entrée, à pied (saut d'un bloc, échelles, portes)."""
    passe = lambda v: _mince(v) or '_door' in v and 'trapdoor' not in v or 'ladder' in v or 'fence_gate' in v or 'light[' in v
    dur = lambda x, y, z: (x, y, z) in b.m and not passe(b.m[(x, y, z)])
    haut = lambda x, y, z: any(k in b.m.get((x, y, z), '') for k in ('_wall[', '_wall', 'fence')) and 'sign' not in b.m.get((x, y, z), '')
    ech = lambda x, y, z: 'ladder' in b.m.get((x, y, z), '')
    xs, ys, zs = zip(*b.m); X0, X1, z0, z1 = min(xs), max(xs), min(zs), max(zs)
    debout = lambda x, y, z: not dur(x, y, z) and not dur(x, y + 1, z) and (dur(x, y - 1, z) or y == 1 or ech(x, y, z)) and not haut(x, y - 1, z)
    vus, file = set(), collections.deque()
    cx = getattr(b, 'entree', (X0 + X1) // 2)
    for x in range(cx - 1, cx + 2): file.append((x, 1, z0 - 1)); vus.add((x, 1, z0 - 1))
    while file:
        x, y, z = file.popleft()
        for q in ((x, y + 1, z), (x, y - 1, z)):
            if ech(x, y, z) and q not in vus and not dur(*q) and (ech(*q) or q[1] > y) and not dur(q[0], q[1] + 1, q[2]): vus.add(q); file.append(q)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            a, c = x + dx, z + dz
            if not (X0 <= a <= X1 and z0 <= c <= z1): continue
            for dy in (0, 1, -1, -2, -3):
                q = (a, y + dy, c)
                if y + dy < 1 - max(0, -min(ys)) or q in vus or not debout(*q): continue
                if dy == 1 and dur(x, y + 2, z): continue
                if dy < 0 and any(dur(a, h, c) for h in range(y + dy, y + 2)): continue
                vus.add(q); file.append(q)
                break
    return vus

def verifier_acces(b, nom):
    vus = parcours(b); b.vus = vus
    tous = [k for k, v in b.m.items() if any(t in v for t in RANGE)]
    portee = [k for k in tous if any((k[0] + i, k[1] + j, k[2] + n) in vus for i in range(-3, 4) for j in range(-4, 3) for n in range(-3, 4))]
    print(f'  accès : {len(vus)} cases, {len(portee)}/{len(tous)} rangements à portée' + ('' if len(portee) == len(tous) else '  <-- inaccessibles, ex. ' + str(sorted(set(tous) - set(portee))[:4])))

def verifier_decor(b, nom):
    """Un cadre a besoin d'un mur derrière et d'air devant ; une armure, d'un sol et de deux cases libres ; un coffre, de pouvoir s'ouvrir."""
    for i, (x, y, z), n in b.ent:
        if ':' in i:
            if (math.floor(x), math.floor(y), math.floor(z)) not in getattr(b, 'vus', ()): print('  arrivée hors du chemin', nom, x, y, z)
            continue
        q = (math.floor(x), math.floor(y), math.floor(z))
        if 'frame' in i:
            f = [k for k, v in FACE.items() if v == n['Facing']][0]; d = {'up': (0, 1, 0), 'down': (0, -1, 0)}.get(f) or (PAS[f][0], 0, PAS[f][1])
            if (q[0] - d[0], q[1] - d[1], q[2] - d[2]) not in b.m: print('  cadre sans support', nom, q, f)
            if q in b.m and not _mince(b.m[q]): print('  cadre dans un bloc', nom, q, b.m[q])
        elif q in b.m and not _mince(b.m[q]) and 'slab' not in b.m[q] or (q[0], q[1] + 1, q[2]) in b.m and not _mince(b.m[(q[0], q[1] + 1, q[2])]): print('  armure dans un bloc', nom, q, b.m.get(q), b.m.get((q[0], q[1] + 1, q[2])))
        elif (q[0], q[1] - 1, q[2]) not in b.m and q not in b.m: print('  armure en l\'air', nom, q)
    PLEIN = lambda v: not any(k in v for k in ('chest[', 'stairs', 'slab', 'glass', 'hopper', 'trapdoor', 'leaves', 'pane', 'fence', '_wall', 'spawner', 'iron_bars', 'lantern[', 'froglight', 'beacon', 'shelf[')) and not _mince(v)
    n = [k for k, v in b.m.items() if 'chest[' in v and 'ender' not in v and PLEIN(b.m.get((k[0], k[1] + 1, k[2]), 'minecraft:chest['))]
    if n: print(f'  {len(n)} coffres coincés sous un bloc plein, ex. {n[:3]}')
