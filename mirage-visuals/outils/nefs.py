"""Grandes nefs : colonnes, bas-côtés garnis, vitraux éclairés par derrière, sol en mosaïque, monument au fond.
La cathédrale et les stashs sortent du même moteur ; chacun choisit ses piliers, ses arcs, sa voûte, ses matières et sa statue.

Repère : façade en z = 0, on avance vers le chœur. Colonnes tous les T blocs, à |x| = 9 ; murs extérieurs à |x| = 16.
"""
from schem import *
import statues

T, Z0, N = 8, 3, 7                # travée, première colonne, nombre de travées
ZA = Z0 + T * N                   # dernière colonne : centre du chœur en demi-cercle
RESSAUT, CLEF = 18, 34            # départ et sommet de la voûte
MUR, FAITE = 28, 38               # hauteur des murs de la nef et faîte du toit

def regler(n=7, ressaut=18, clef=34, mur=28):
    global N, ZA, RESSAUT, CLEF, MUR, FAITE
    N, ZA, RESSAUT, CLEF, MUR, FAITE = n, Z0 + T * n, ressaut, clef, mur, max(clef + 4, mur + 10)

def cote(sx): return 'west' if sx > 0 else 'east'      # vers la nef
def dehors(sx): return 'east' if sx > 0 else 'west'

def voute_nef(u, w):
    """Hauteur du plafond à la distance u de l'axe et w du milieu de la travée : deux ogives qui se croisent."""
    a = RESSAUT + (CLEF - RESSAUT) * (1 - (u / 8.7) ** 1.65)
    c = RESSAUT + 10 * (1 - (w / 4.15) ** 1.65)
    return a, c

def milieu(z):
    """Milieu de la travée où se trouve z, et distance à ce milieu."""
    k = min(N - 1, max(0, (z - Z0) // T)); c = Z0 + T * k + T // 2
    return c, abs(z - c)

def sol(b, P, medaillons):
    R_ = random.Random(5)
    def case(x, z):
        u = abs(x)
        for zc, r in medaillons:
            d = math.hypot(x, z - zc)
            if d <= r + .35:
                if d > r - .65: return P['cercle']
                if d < .9: return P['clair']
                a = math.degrees(math.atan2(z - zc, x)) % 45; a = min(a, 45 - a)
                if d <= (r - .7) * (1 - .62 * a / 22.5): return P['clair'] if a < 11 or d < 2 else P['gris']
                return P['verre'] if d < r - 1.4 else P['fonce']
        if P.get('canal') and u <= P.get('canal_large', 0) and 0 < z < ZA - 6: return P['canal'][0]
        if u == 8 and z % 2: return P['fonce']
        if (x + z) % 2 == 0: return P['clair'] if R_.random() < .86 else P['gris']
        q = R_.random()
        if q < .24: return P['verre']
        if q < .44: return P['cercle']
        if q < .60 and u > 2: return P['relief']
        return P['gris'] if q < .88 else P['fonce']
    for z in range(-2, ZA + 12):
        for x in range(-18, 19):
            if z > ZA + 3 and math.hypot(x, z - ZA) > 11: continue
            k = case(x, z); b.p(x, 0, z, k); b.p(x, -1, z, P['canal'][1] if P.get('canal') and k == P['canal'][0] and abs(x) <= P.get('canal_large', 0) else P['lampe'] if k == P['verre'] else P['dessous'])

CROIX = [(1, 0), (-1, 0), (0, 1), (0, -1)]; COINS = [(i, k) for i in (-1, 1) for k in (-1, 1)]

def chapiteau(b, P, x, z, sx, y=15):
    """Encorbellement de deux rangs sous les arcs."""
    b.boite(x - 1, y, z - 1, x + 1, y + 2, z + 1, P['bois']); b.boite(x - 1, y + 1, z - 1, x + 1, y + 1, z + 1, P['cisele'])
    for i in (-1, 0, 1):
        b.p(x - 2, y, z + i, f"{P['esc']}_stairs[facing=east,half=top]"); b.p(x + 2, y, z + i, f"{P['esc']}_stairs[facing=west,half=top]")
        b.p(x + i, y, z - 2, f"{P['esc']}_stairs[facing=south,half=top]"); b.p(x + i, y, z + 2, f"{P['esc']}_stairs[facing=north,half=top]")
        b.p(x - 2 * sx, y + 1, z + i, f"{P['esc']}_slab[type=bottom]")

def colonne(b, P, sx, z):
    """Colonne ronde à base et chapiteau dorés."""
    x = sx * 9
    b.boite(x - 1, 1, z - 1, x + 1, 1, z + 1, P['socle']); b.boite(x - 1, 2, z - 1, x + 1, 2, z + 1, P['cisele'])
    for i, k in COINS: b.p(x + i, 2, z + k, f"{P['esc_clair']}_slab[type=bottom]")
    for y in range(2, RESSAUT + 1):
        b.p(x, y, z, P['fut'])
        for i, k in CROIX: b.p(x + i, y, z + k, P['accent'] if y in (3, 14) else P['fut'])
        for i, k in COINS:
            if y == 14: b.p(x + i, y, z + k, f"{P['esc_clair']}_slab[type=top]")
    chapiteau(b, P, x, z, sx)
    for y in range(18, RESSAUT + 1): b.p(x - sx, y, z, P['fut'])

def pylone(b, P, sx, z):
    """Pile carrée : arêtes massives, faces en creux et veilleuses superposées."""
    x = sx * 9
    for y in range(1, RESSAUT + 1):
        for i, k in COINS: b.p(x + i, y, z + k, P['fut'])
        b.p(x, y, z, P['fonce'])
        for i, k in CROIX: b.p(x + i, y, z + k, P['fonce'] if y < 2 else P['lampe'] if y % 5 == 4 else P['cisele'] if y % 5 in (3, 0) else P['demi'])
    b.p(x + 2 * sx, 1, z, f"{P['esc_fonce']}_stairs[facing={cote(sx)}]")
    chapiteau(b, P, x, z, sx)

def tronc_(b, P, sx, z):
    """Arbre : racines qui courent au sol, écorce irrégulière, branches et boules de feuillage."""
    x = sx * 9; E, F = P['ecorce'], P['feuille']
    for y in range(1, RESSAUT + 2):
        b.p(x, y, z, E)
        for i, k in CROIX: b.p(x + i, y, z + k, E)
        for i, k in COINS:
            if y < 3 or b.r.random() < .55 - .03 * y: b.p(x + i, y, z + k, E)
    for a in range(0, 360, 45):
        i, k = round(2.1 * math.cos(math.radians(a))), round(2.1 * math.sin(math.radians(a)))
        if b.r.random() < .75 and b.v(x + i, 1, z + k): b.p(x + i, 1, z + k, E)
    for a, y, n in ((90 if sx < 0 else 270, 13, 4), (40, 12, 4), (140, 12, 4), (220, 14, 4), (320, 14, 4)):
        a += b.r.randint(-15, 15); dx, dz = math.sin(math.radians(a)) * (-1 if sx > 0 and a in range(75, 106) else 1), math.cos(math.radians(a))
        for j in range(1, n + 1): b.si(round(x + dx * j), y + (j + 1) // 2, round(z + dz * j), E)
        X, Y, Z = round(x + dx * n), y + (n + 1) // 2 + 1, round(z + dz * n)
        for i in range(-3, 4):
            for j in range(-2, 3):
                for k in range(-3, 4):
                    if i * i + 2.2 * j * j + k * k <= 8.5 + b.r.random() * 3 and 5 < abs(X + i) < 16: b.si(X + i, Y + j, Z + k, F)

def cristal(b, P, sx, z):
    """Aiguille d'améthyste facettée, hérissée de pousses."""
    x = sx * 9
    for y in range(1, RESSAUT + 1):
        r = 2.3 - 1.3 * min(1, abs(y - 3) / 9) if y < 12 else 1 + 1.4 * max(0, (y - 14) / (RESSAUT - 14))
        for i in range(-2, 3):
            for k in range(-2, 3):
                if abs(i) + abs(k) * .9 <= r + .35: b.p(x + i, y, z + k, P['fut'] if (i + k + y) % 3 else P['demi'])
    for y in range(3, RESSAUT, 1):
        for f, (i, k) in PAS.items():
            j = 1
            while not b.v(x + i * j, y, z + k * j) and j < 5: j += 1
            if j < 4 and b.r.random() < .3: b.p(x + i * j, y, z + k * j, f"{b.r.choice(['amethyst_cluster', 'large_amethyst_bud', 'medium_amethyst_bud'])}[facing={f}]")

def sucre(b, P, sx, z):
    """Sucre d'orge : rayures en spirale."""
    x = sx * 9; tour = [(1, 0), (1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1)]
    for y in range(1, RESSAUT + 1):
        b.p(x, y, z, P['demi'])
        for n, (i, k) in enumerate(tour): b.p(x + i, y, z + k, P['fut'] if (n + y) % 4 < 2 else P['demi'])
    b.boite(x - 1, 1, z - 1, x + 1, 1, z + 1, P['socle']); chapiteau(b, P, x, z, sx)

def pilier(b, P, sx, z): {'faisceau': faisceau, 'colonne': colonne, 'pylone': pylone, 'tronc': tronc_, 'cristal': cristal, 'sucre': sucre}[P.get('pilier', 'faisceau')](b, P, sx, z)

def faisceau(b, P, sx, z):
    """Faisceau : noyau, quatre demi-colonnes et quatre colonnettes, chapiteau en encorbellement."""
    x = sx * 9; coins = [(i, k) for i in (-1, 1) for k in (-1, 1)]; croix = [(1, 0), (-1, 0), (0, 1), (0, -1)]
    b.boite(x - 1, 1, z - 1, x + 1, 1, z + 1, P['fonce'])
    b.p(x, 2, z, P['fut'])
    for i, k in croix: b.p(x + i, 2, z + k, P['cisele'])
    for i, k in coins: b.p(x + i, 2, z + k, P['socle'])
    for y in range(3, max(21, RESSAUT + 1)):
        b.p(x, y, z, P['fut'])
        for i, k in croix: b.p(x + i, y, z + k, P['cisele'] if y in (8, 9) else P['fut'] if i else P['demi'])
        for i, k in coins: b.p(x + i, y, z + k, P['bague'] if y == 8 else P['colonnette']) if y < 15 else None
    chapiteau(b, P, x, z, sx)

def vitrail(b, P, plan, z, y0, hauts, sx, dedans=-1):
    """Fenêtre en ogive dans le mur x = sx * plan : verre devant, pierre ciselée et lampes derrière."""
    for w in range(-2, 3):
        t = hauts[abs(w)]
        for y in range(y0, t + 1):
            r = (w + y) % 2
            b.p(sx * plan, y, z + w, P['verre'] if r else P['verre2']); b.p(sx * (plan + 1), y, z + w, P['derriere'](y, w) if P.get('derriere') else P['lampe'] if r and (y + 2 * w) % 4 == 1 else P['rosette'])
            if P.get('derriere'): b.p(sx * (plan + 2), y, z + w, P['fond_vitrail'])
        if abs(w) == 2 and hauts[2] < hauts[0]: b.p(sx * plan, t + 1, z + w, f"{P['esc']}_stairs[facing={'north' if w < 0 else 'south'},half=top]")
        else: b.p(sx * plan, t + 1, z + w, P['bois'])
    # Meneau : une fine colonne et une traverse devant le verre
    x = sx * (plan + dedans)
    for y in range(y0, hauts[0] - 1): b.p(x, y, z, P['meneau'])

def arcade(b, P, sx, zc):
    """Grande arche entre deux colonnes, galerie aveugle au-dessus, fenêtre haute."""
    arc = P.get('arc', 'ogive'); bas = {'ogive': [14, 13, 11], 'rond': [14, 14, 13], 'linteau': [13, 13, 13]}[arc]
    for x in (sx * 9, sx * 10):
        for w in range(-2, 3):
            s = bas[abs(w)]
            b.boite(x, s, zc + w, x, 19, zc + w, P['mur']); b.p(x, s, zc + w, P['bois'])
            if abs(w) == 2 or w and arc == 'ogive': b.p(x, s - 1, zc + w, f"{P['esc']}_stairs[facing={'north' if w < 0 else 'south'},half=top]")
        if arc == 'ogive': b.p(x, 13, zc, f"{P['esc']}_slab[type=top]")
    # Galerie : colonnettes devant un fond sombre
    for w in range(-2, 3):
        b.p(sx * 8, 15, zc + w, f"{P['esc']}_slab[type=top]")
        b.p(sx * 10, 16, zc + w, P['fonce']); b.p(sx * 10, 17, zc + w, P['fonce'])
        b.p(sx * 9, 16, zc + w, P['colonnette'] if w % 2 else P['bougie']); b.p(sx * 9, 17, zc + w, P['colonnette'] if w % 2 else f"{P['esc']}_slab[type=top]")
        b.p(sx * 8, 18, zc + w, f"{P['esc']}_stairs[facing={dehors(sx)},half=top]"); b.p(sx * 9, 18, zc + w, P['bois'])
    b.p(sx * 9, bas[0] - 1, zc, 'iron_chain[axis=y]'); b.p(sx * 9, bas[0] - 2, zc, P['lanterne'])
    for z in range(zc - 4, zc + 5):
        for y in range(19, MUR + 1):
            for x in (sx * 9, sx * 10): b.si(x, y, z, P['mur'])
    vitrail(b, P, 9, zc, 20, [26, 25, 23] if arc == 'ogive' else [RESSAUT - 2] * 3 if arc == 'linteau' else [RESSAUT - 1, RESSAUT - 1, RESSAUT - 2], sx) if RESSAUT > 22 or arc == 'ogive' else None

def bruit(x, z): return 1.1 * math.sin(x * .9 + z * .37) + .9 * math.sin(z * .71 - x * .33) + .5 * math.sin(x * 1.7 + z * 1.3)

def profil_nef(forme, u, x, z):
    H = CLEF - RESSAUT
    if forme == 'caissons': return CLEF
    if forme == 'charpente': return RESSAUT + H * (1 - u / 9)
    if forme == 'grotte': return RESSAUT + H * math.sqrt(max(0, 1 - (u / 9.3) ** 2)) + bruit(x, z)
    return RESSAUT + H * math.sqrt(max(0, 1 - (u / 9.1) ** 2))

def voute(b, P):
    """Couvre la nef et le chœur, puis y suspend lanternes et feuillages."""
    forme = P.get('voute', 'arete')
    if forme == 'arete': voute_arete(b, P); return
    h = {}
    for z in range(1, ZA + 11):
        for x in range(-9, 10):
            r = math.hypot(x, z - ZA) if z > ZA else abs(x)
            if r <= 9.4: h[(x, z)] = min(round(profil_nef(forme, min(r, 9), x, z)), round(FAITE - r) - 3)
    for (x, z), y in h.items():
        w = milieu(z)[1]; haut = max([y] + [h[q] for q in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)) if q in h]); u = abs(x)
        for j in range(y, haut + 1): b.p(x, j, z, P['voutain'])
        if forme == 'caissons':
            b.p(x, y + 1, z, P['mur'])
            if x % 4 == 0 or z % 4 == 3: b.p(x, y - 1, z, P['nervure']); b.p(x, y - 2, z, P['nervure']) if x % 8 == 0 and z % 4 == 3 else None
            elif x % 4 == 2 and z % 4 == 1: b.p(x, y, z, P['lampe'])
            elif (x % 4 == 2) != (z % 4 == 1): b.p(x, y, z, P['accent'])
        elif forme == 'charpente':
            if z % 4 == 3: b.p(x, y - 1, z, P['nervure'])
            elif u in (3, 6): b.p(x, y - 1, z, P['poutre_z'])
            if z % 8 == 3 and z <= ZA:
                b.p(x, RESSAUT, z, P['poutre_x']); b.p(x, RESSAUT + 5, z, P['poutre_x']) if u <= 4 else None
                if u == 0: b.boite(0, RESSAUT + 1, z, 0, y - 1, z, P['ecorce'])
                if u in (5, 6): b.p(x, RESSAUT + 6 - u + (1 if u == 5 else 0), z, f"{P['esc']}_stairs[facing={'east' if x > 0 else 'west'},half=top]") if False else None
        elif forme in ('tonneau', 'verriere'):
            if z % 4 == 3 or u in (0, 5) and z <= ZA: b.p(x, y, z, P['nervure']); b.p(x, y - 1, z, P['nervure']) if z % 8 == 3 else None
    if forme == 'verriere':
        # Un bras de mer passe au-dessus de la verrière.
        for z in range(1, ZA + 11):
            for x in range(-10, 11):
                r = math.hypot(x, z - ZA) if z > ZA else abs(x)
                if r > 10.4: continue
                for y in range(RESSAUT, CLEF + 5):
                    if b.v(x, y, z) and y > h.get((x, z), 99 if r > 9.4 else 0): b.p(x, y, z, P['mur'] if y >= CLEF + 3 or r > 9.4 or z == 1 else 'water[level=0]')
    if forme == 'grotte':
        for (x, z), y in h.items():
            q = b.r.random()
            if q < .05 and z > 2: b.p(x, y, z, P['lampe'])
            elif q < .16 and abs(x) < 8 and z > 2:
                n = b.r.randint(1, 4)
                for j in range(1, n + 1): b.si(x, y - j, z, P['voutain'] if j < n or not P.get('pointe_grotte') else P['pointe_grotte'])
    suspendre(b, P, {q: y - (2 if q[1] % 4 == 3 else 1) for q, y in h.items() if q[1] <= ZA})
    if P.get('feuille') and forme == 'charpente':
        for (x, z), y in h.items():
            if z % 4 != 3 and b.r.random() < .42 and b.v(x, y - 1, z):
                b.p(x, y - 1, z, P['feuille'])
                if b.r.random() < .3 and abs(x) < 8: b.si(x, y - 2, z, P['feuille'])
                if P.get('liane') and b.r.random() < .35 and b.v(x, y - 2, z): P['liane'](x, y - 2, z)

def suspendre(b, P, h):
    """Nuage de lanternes et pendentifs sous le plafond h."""
    for (x, z), y0 in h.items():
        q = b.r.random(); u = abs(x)
        if z < 3 or u > 7 or not b.v(x, y0, z) or not b.lire(x, y0 + 1, z): continue
        if q < P.get('nuage', .13):
            n = b.r.randint(0, 2) if P.get('pendentif') else 0
            for j in range(n): b.p(x, y0 - j, z, P['pendentif'])
            m = b.r.randint(1, max(1, min(9, y0 - n - 17)))
            for j in range(m): b.p(x, y0 - n - j, z, 'iron_chain[axis=y]')
            b.p(x, y0 - n - m, z, P['lanterne'])
        elif q < P.get('nuage', .13) * 1.7 and P.get('pendentif'):
            for j in range(b.r.randint(1, 3)): b.p(x, y0 - j, z, P['pendentif'])
        elif q < P.get('nuage', .13) * 2.3 and P.get('voute', 'arete') == 'arete': b.p(x, y0, z, f"{P['esc']}_stairs[facing={b.r.choice(['north', 'south', 'east', 'west'])},half=top]")

def voute_arete(b, P):
    """Voûte d'arêtes : nervures en travers et en diagonale, clefs pendantes."""
    h = {}
    for z in range(1, ZA + 1):
        _, w = milieu(z)
        for x in range(-8, 9):
            a, c = voute_nef(abs(x), min(w, 4)); h[(x, z)] = (round(max(a, c)), a, c, w)
    for (x, z), (y, a, c, w) in h.items():
        haut = max(h.get((x + i, z + k), (y,))[0] for i, k in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        nerf = w == 4 or abs(a - c) < 1.25 or x == 0
        for j in range(y, max(y, haut) + 1): b.p(x, j, z, P['nervure'] if nerf else P['voutain'])
        if w == 4: b.p(x, y - 1, z, P['nervure'])
        elif abs(a - c) < .8: b.p(x, y - 1, z, P['cisele'] if x % 2 else P['bois'])
    # Chœur : demi-coupole à nervures rayonnantes
    for z in range(ZA + 1, ZA + 10):
        for x in range(-9, 10):
            r = math.hypot(x, z - ZA)
            if r > 9.4: continue
            y = round(RESSAUT + (CLEF - RESSAUT) * (1 - (min(r, 8.6) / 8.7) ** 1.65)); haut = max(round(RESSAUT + (CLEF - RESSAUT) * (1 - (min(max(0, r - 1), 8.6) / 8.7) ** 1.65)), y)
            ang = math.degrees(math.atan2(x, z - ZA)); nerf = min(abs(ang - q) for q in (-72, -36, 0, 36, 72)) * r * .0175 < .55
            for j in range(y, haut + 1): b.p(x, j, z, P['nervure'] if nerf else P['voutain'])
            if nerf and r < 8.4: b.p(x, y - 1, z, P['nervure'])
    suspendre(b, P, {(x, z): y - 2 if w == 4 or abs(a - c) < .8 else y - 1 for (x, z), (y, a, c, w) in h.items()})

def bas_cote(b, P, sx, k):
    """Bas-côté d'une travée : petite voûte, vitrail, et ce qu'on y range."""
    zc = Z0 + T * k + T // 2; f = cote(sx)
    for z in range(zc - 4, zc + 5):
        w = abs(z - zc)
        for x in range(11, 16):
            y = round(max(9 + 4.6 * (1 - (abs(x - 13) / 3.4) ** 1.7), 9 + 4.6 * (1 - (w / 4.3) ** 1.7)))
            b.boite(sx * x, y, z, sx * x, 14, z, P['nervure'] if w == 4 or abs(abs(x - 13) * 1.75 - w) < .8 else P['voutain'])
        for y in range(1, 15): b.p(sx * 16, y, z, P['mur']); b.p(sx * 17, y, z, P['mur'])
        for y in range(1, 4): b.p(sx * 16, y, z, P['fonce'] if y < 3 else P['cisele'])
        if w == 4:
            b.boite(sx * 15, 1, z, sx * 15, 10, z, P['fut']); b.p(sx * 15, 1, z, P['fonce']); b.p(sx * 15, 6, z, P['cisele'])
            b.p(sx * 14, 9, z, f"{P['esc']}_stairs[facing={dehors(sx)},half=top]")
    vitrail(b, P, 16, zc, 4, [11, 10, 8], sx)
    b.p(sx * 13, 12, zc, 'iron_chain[axis=y]'); b.p(sx * 13, 11, zc, 'iron_chain[axis=y]'); b.p(sx * 13, 10, zc, P['lanterne'])
    quoi = P['travees'][(k + (3 if sx > 0 else 0)) % len(P['travees'])]
    if quoi == 'stock':
        # Trois gradins de coffres doubles, un objet annoncé sur chaque coffre du milieu
        for t in range(3):
            x = sx * (13 + t)
            if t: b.boite(x, 1, zc - 3, x, t, zc + 3, P['cisele'])
            for z in (zc - 3, zc - 1, zc + 1): b.double(x, 1 + t, z, f, P['coffre'](t) if P.get('coffre') else 'chest')
            b.p(x, 1 + t, zc + 3, P['bois']); b.p(x, 2 + t, zc + 3, P['bougie'] if t != 1 else P['boite_haut'] if P.get('boite_haut') else P['bougie'])
            if t == 1:
                for i, z in enumerate((zc - 3, zc, zc + 2)): b.cadre(x - sx, 2, z, f)
    elif quoi == 'armurerie':
        for i, z in enumerate((zc - 3, zc - 1, zc + 1, zc + 3)): b.armure(sx * 14, 1, z, f, **{**P['armure'](), 'main': (epee, masse, pioche)[i % 3]()})
        for z in range(zc - 3, zc + 4): b.p(sx * 15, 1, z, P['cisele'] if z % 2 else P['bois']); b.p(sx * 15, 2, z, f"{P['bois_nom']}_shelf[facing={f}]") if z % 2 == zc % 2 else b.p(sx * 15, 2, z, P['bougie'])
        for z in range(zc - 3, zc + 4):
            if z % 2 == zc % 2: b.etagere(sx * 15, 2, z, f, P['bois_nom'])
    elif quoi == 'spawners':
        for z in (zc - 2, zc, zc + 2):
            b.p(sx * 14, 1, z, P['accent']); b.p(sx * 14, 2, z, 'spawner'); b.p(sx * 14, 3, z, 'spawner' if z == zc else P['bougie'])
        for z in range(zc - 3, zc + 4): b.p(sx * 15, 1, z, P['cisele']); b.p(sx * 15, 2, z, f'barrel[facing={f}]' if z % 2 != zc % 2 else P['bois'])
        for z in (zc - 1, zc + 1): b.p(sx * 14, 1, z, f'hopper[facing={dehors(sx)}]')
    elif quoi == 'potions':
        for z in range(zc - 3, zc + 4):
            b.p(sx * 15, 1, z, f'barrel[facing={f}]' if z % 2 == zc % 2 else P['cisele']); b.p(sx * 15, 2, z, 'brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=true]' if z % 2 != zc % 2 else P['bougie'])
        b.p(sx * 13, 1, zc, 'water_cauldron[level=3]')
        for z in (zc - 2, zc + 2): b.p(sx * 13, 1, z, 'lava_cauldron' if z < zc else 'water_cauldron[level=3]')
    elif quoi == 'lingots':
        for i, z in enumerate(range(zc - 3, zc + 4)):
            k = ('gold_block', 'diamond_block', 'emerald_block', 'netherite_block')[i % 4]; h = (2, 1, 3, 1, 3, 1, 2)[i]
            b.boite(sx * 15, 1, z, sx * 15, h, z, k); b.p(sx * 14, 1, z, k if i % 2 == 0 else ('raw_gold_block', 'iron_block', 'lapis_block')[i // 2])
        b.p(sx * 14, 2, zc - 3, P['bougie']); b.p(sx * 14, 2, zc + 3, P['bougie'])
    elif quoi == 'jardin':
        for z in range(zc - 3, zc + 4):
            for x in (13, 14, 15): b.p(sx * x, 0, z, P['terre']); b.p(sx * x, 1, z, b.r.choice(P['plantes']))
        b.arbre(sx * 14, 1, zc, P['ecorce'], P.get('feuille_arbre') or P['feuille'].split('[')[0], 4, 2)
        for z in (zc - 3, zc + 3): b.p(sx * 13, 1, z, P['colonnette']); b.p(sx * 13, 2, z, P['lanterne'].split('[')[0])
    elif quoi == 'coffres':
        for t in (0, 1):
            x = sx * (14 + t)
            if t: b.boite(x, 1, zc - 3, x, 1, zc + 3, P['cisele'])
            for z in (zc - 2, zc + 1): b.double(x, 1 + t, z, f)
            b.p(x, 1 + t, zc, P['cisele'])
            for z in (zc - 3, zc + 3): b.p(x, 1 + t, z, P['bois']); b.p(x, 2 + t, z, P['bougie'])
        for z in (zc - 2, zc + 1): b.cadre(sx * 14, 2, z, f)
        b.p(sx * 14, 2, zc, P['crane'] % (4 if sx > 0 else 12))
    elif quoi == 'banc':
        for z in range(zc - 3, zc + 4):
            b.p(sx * 15, 1, z, f"{P['esc_fonce']}_stairs[facing={dehors(sx)}]")
        for z in (zc - 3, zc + 3): b.p(sx * 15, 1, z, P['fonce']); b.p(sx * 15, 2, z, P['bougie'])
        for z in (zc - 2, zc + 2): b.armure(sx * 14, 1, z, f, **P['armure']())
        b.p(sx * 15, 1, zc, P['cisele']); b.p(sx * 15, 2, zc, f'ender_chest[facing={f}]')
    elif quoi == 'barils':
        for z in range(zc - 3, zc + 4):
            for y in (1, 2): b.p(sx * 15, y, z, f'barrel[facing={f}]' if (z - zc) % 3 else P['fut'])
        for i, z in enumerate((zc - 2, zc - 1, zc + 1, zc + 2)): b.p(sx * 15, 3, z, f"{P['boites'][i % len(P['boites'])]}_shulker_box[facing=up]")
        for z in (zc - 1, zc + 1): b.cadre(sx * 14, 2, z, f)
        b.p(sx * 15, 3, zc, P['bougie'])
    elif quoi == 'enchanter':
        for z in range(zc - 3, zc + 4):
            for y in (1, 2): b.p(sx * 15, y, z, P['biblio'])
            b.p(sx * 15, 3, z, P['bougie'] if (z - zc) % 2 else P['crane'] % (4 if sx > 0 else 12))
        b.p(sx * 13, 1, zc, 'enchanting_table')
        for z, m in ((zc - 3, 'anvil[facing=north]'), (zc + 3, 'grindstone[face=floor,facing=north]')): b.p(sx * 14, 1, z, m)

def autel_spawner(b, P, sx, zc):
    """Entre deux colonnes : spawner encadré de distributeurs, levier, bougies et crâne."""
    x, f = sx * 9, cote(sx); g = 4 if sx > 0 else 12
    for w in range(-2, 3): b.p(x, 1, zc + w, P['pierre'] if abs(w) == 1 else P['cisele'] if w else P['fonce'])
    for w in (-1, 1):
        b.p(x, 2, zc + w, f'dispenser[facing={f}]'); b.p(x, 3, zc + w, P['bougie'])
        b.p(x - sx, 1, zc + w, f"{P['bois_nom']}_wall_sign[facing={f}]") if w < 0 else None
    b.p(x, 2, zc, 'spawner'); b.p(x, 3, zc, P['crane'] % g); b.p(x - sx, 2, zc, f'lever[face=wall,facing={f},powered=false]')
    b.panneau(x - sx, 1, zc, f, ['', P['mot'], ''], P['bois_nom'], P['encre'])
    for w in (-2, 2): b.p(x, 2, zc + w, P['colonnette']); b.p(x, 3, zc + w, P['crane'] % g)

def comptoir(b, P, sx, zc):
    """Entre deux colonnes, face à la nef : deux gradins de coffres doubles, cadres lumineux, boîtes et bougies."""
    f = cote(sx)
    for t in (0, 1):
        x = sx * (8 + t)
        for z in range(zc - 2, zc + 3): b.boite(x, 1, z, x, 4, z, 'air')
        if t: b.boite(x, 1, zc - 2, x, 1, zc + 2, P['cisele'])
        for z in (zc - 2, zc): b.double(x, 1 + t, z, f, P['coffre'](t) if P.get('coffre') else 'chest')
        b.p(x, 1 + t, zc + 2, P['bois'])
    b.p(sx * 8, 2, zc + 2, P['bougie']); b.p(sx * 9, 3, zc + 2, f"{P['boites'][(zc // 8) % len(P['boites'])]}_shulker_box[facing=up]")
    for z in (zc - 1, zc): b.cadre(sx * 8, 2, z, f)

def fontaine(b, P, z):
    """Au milieu de la nef : gradins octogonaux, pierre magnétique et balise."""
    for x in range(-3, 4):
        for k in range(-3, 4):
            d = max(abs(x), abs(k), (abs(x) + abs(k)) * .72)
            if d <= 3.05 and d > 2.2:
                f = ('west' if x > 0 else 'east') if abs(x) >= abs(k) else ('north' if k > 0 else 'south')
                b.p(x, 1, z + k, f"{P['esc_clair']}_stairs[facing={f}]"); b.decoratifs.add((x, 1, z + k))
            elif d <= 2.2: b.p(x, 1, z + k, P['statue'] if (x + k) % 2 else P['clair'])
    for x, k in ((1, 0), (-1, 0), (0, 1), (0, -1)): b.p(x, 2, z + k, P['crane'] % {(1, 0): 12, (-1, 0): 4, (0, 1): 0, (0, -1): 8}[(x, k)])
    for x in (-1, 1):
        for k in (-1, 1): b.p(x, 2, z + k, P['bougie'])
    b.p(0, 2, z, P['statue']); b.p(0, 3, z, P['pierre']); b.p(0, 4, z, 'beacon')

def crane_geant(b, P, y, z, couronne=True):
    """Crâne monumental tourné vers la nef : orbites creuses où brûle une flamme bleue, dents, couronne d'or."""
    os_, ombre = P['statue'], P['statue_ombre']
    def forme(i, k, j):
        """i vers la droite, k vers le haut, j vers le fond ; vrai dans l'os."""
        crane = (i / 6.6) ** 2 + ((k - 10) / 5.6) ** 2 + ((j - 1) / 6.2) ** 2 <= 1
        joue = abs(i) <= 5 and 3 <= k <= 8 and -3.4 + max(0, abs(i) - 3) * .9 <= j <= 4
        machoire = abs(i) <= 3.6 and 0 <= k <= 4 and -3.6 + max(0, abs(i) - 2) * .8 <= j <= 2
        arcade = 9 <= k <= 10 and abs(i) <= 5 and j >= -5.2 + max(0, abs(i) - 3) * .8 and j <= 0
        return crane or joue or machoire or arcade
    def vide(i, k, j):
        for s_ in (-1, 1):
            if ((i - 3 * s_) / 2.1) ** 2 + ((k - 7.6) / 1.9) ** 2 <= 1.02 and j < 1: return True      # orbites
        if j < -1 and (abs(i) <= 1 and k == 4 or i == 0 and k in (5, 6)): return True               # nez
        return False
    M = {}
    for i in range(-7, 8):
        for k in range(0, 17):
            for j in range(-6, 8):
                if forme(i, k, j) and not vide(i, k, j): M[(i, k, j)] = 1
    for (i, k, j) in M:
        if all((i + a, k + c, j + d) in M for a, c, d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))): continue
        dent = k in (1, 2) and j < 0 and abs(i) <= 4
        if dent and i % 2: b.p(i, y + k, z + j, P['trou']) if k == 2 else b.p(i, y + k, z + j, f"{P['esc_clair']}_slab[type=bottom]") if (i, k, j - 1) not in M else b.p(i, y + k, z + j, os_)
        elif dent: b.p(i, y + k, z + j, P['dent'])
        else: b.p(i, y + k, z + j, ombre if k < 4 or (i * 7 + k * 13 + j * 5) % 11 == 0 else os_)
    # Fond des orbites et du nez, flammes
    for s_ in (-1, 1):
        for i in range(1, 6):
            for k in range(6, 10):
                if (s_ * i, k, 1) in M and ((i - 3) / 2.1) ** 2 + ((k - 7.6) / 1.9) ** 2 <= 1.02: b.p(s_ * i, y + k, z + 1, P['trou'])
        b.p(s_ * 3, y + 6, z - 1, P['braise']); b.p(s_ * 3, y + 7, z - 1, P['flamme'])
        b.p(s_ * 2, y + 6, z - 1, P['trou']); b.p(s_ * 4, y + 6, z - 1, P['trou'])
    for i, k in ((-1, 4), (0, 4), (1, 4), (0, 5), (0, 6)):
        fond_ = min((j for (a, c, j) in M if a == i and c == k), default=0); b.p(i, y + k, z + fond_, P['trou'])
    # Sourcils
    for s_ in (-1, 1):
        for i, k in ((1, 9), (2, 9), (3, 10), (4, 10)): b.p(s_ * i, y + k, z - 5, f"{P['esc_clair']}_stairs[facing=south,half=top]") if (s_ * i, k, -5) not in M else None
    if couronne:
        for i in range(-6, 7):
            for j in range(-5, 8):
                d = math.hypot(i / 1.0, (j - 1))
                if 4.4 < d <= 5.5:
                    a = round(math.degrees(math.atan2(j - 1, i)) / 30)
                    b.p(i, y + 14, z + j, P['or']); b.p(i, y + 15, z + j, P['joyaux'][(i * 3 + j) % len(P['joyaux'])] if (i + j) % 3 == 0 else P['or'])
                    if (i + j) % 2 == 0: b.p(i, y + 16, z + j, P['or'])
                    if (i + j) % 4 == 0: b.p(i, y + 17, z + j, P['pointe'])

def orgue(b, P):
    """Tribune au-dessus du portail : balustrade, buffet et tuyaux de part et d'autre de la rosace."""
    for x in range(-7, 8):
        for z in (1, 2, 3): b.p(x, 10, z, P['bois'] if z < 3 else P['cisele'])
        b.p(x, 9, 3, f"{P['esc']}_stairs[facing=north,half=top]"); b.p(x, 9, 2, f"{P['esc']}_slab[type=top]")
        b.p(x, 11, 3, P['colonnette'] if x % 2 else P['bougie'])
        if abs(x) <= 2: b.p(x, 11, 1, P['bois']); b.p(x, 12, 1, P['cisele'])
    for s_ in (-1, 1):
        for i, x in enumerate(range(2, 8)):
            h = [13, 15, 17, 18, 19, 20][i]
            b.p(s_ * x, 11, 1, P['bois']); b.p(s_ * x, 11, 2, f"{P['esc']}_stairs[facing=north]") if x > 2 else None
            for y in range(11, h + 3): b.p(s_ * x, y, 0, P['fond'])
            for y in range(12, h + 1): b.p(s_ * x, y, 1, P['tuyau'][i % 2])
            b.p(s_ * x, h + 1, 1, P['colonnette']); b.p(s_ * x, h + 2, 1, f"{P['esc_clair']}_slab[type=bottom]")
        b.p(s_ * 6, 11, 2, P['bougie'])
    b.p(0, 13, 1, P['crane'] % 0)

def soleil(b, P, cy=17, r=6, dz=5):
    """Grand vitrail rond à contre-jour, derrière la statue."""
    A, C = P['soleil']; z = ZA + dz
    for x in range(-r - 1, r + 2):
        for y in range(cy - r - 1, cy + r + 2):
            d = math.hypot(x, y - cy)
            if d > r + 1.35: continue
            a = math.degrees(math.atan2(y - cy, x)) % 30
            b.p(x, y, z, P['bois'] if d > r + .35 else (A if (a < 15) != (d < r * .55) else C)); b.p(x, y, z + 1, P['lampe'])

def choeur(b, P):
    """Fond arrondi : estrade, lancettes, statue au-dessus de la station de rééquipement."""
    for z in range(ZA - 1, ZA + 12):
        for x in range(-11, 12):
            d = math.hypot(x, max(0, z - ZA))
            if z <= ZA and abs(x) > 8: continue
            if z > ZA and 8.5 < d <= 10.4:
                ang = math.degrees(math.atan2(x, z - ZA)); e = min(abs(ang - q) for q in (-72, -36, 0, 36, 72)); fen = e * d * .0175 > 1.35 and abs(ang) < 88
                for y in range(1, MUR + 1):
                    haut = 17 if e * d * .0175 > 2 else 16
                    if fen and 6 <= y <= haut: b.p(x, y, z, (P['verre'] if (x + y + z) % 2 else P['verre2']) if d <= 9.5 else P['lampe'] if (x + y) % 3 == 0 else P['rosette'])
                    else: b.p(x, y, z, P['bois'] if fen and y in (5, haut + 1) else P['nervure'] if e * d * .0175 < 1 else P['etoile'] if P.get('etoile') and b.r.random() < .07 else P['fond'])
            elif d <= 8.5 and z > ZA - 1:
                b.boite(x, 1, z, x, 4, z, P['mur']); b.p(x, 5, z, P['cisele'] if d > 7.4 else P['clair'] if (x + z) % 2 else P['gris'])
    for x in range(-8, 9): b.boite(x, 1, ZA, x, 5, ZA, P['mur'])
    b.station(0, ZA - 4, P)
    for sx in (-1, 1):
        b.boite(sx * 8, 1, ZA - 3, sx * 8, 5, ZA - 2, P['fut']); b.p(sx * 8, 6, ZA - 3, P['bougie'])
        b.p(sx * 7, 6, ZA + 2, P['colonnette']); b.p(sx * 7, 7, ZA + 2, P['crane'] % 8)
    # Statue et veilleuses
    if P.get('soleil'): soleil(b, P)
    b.statue(b, P)
    for x in range(-7, 8):
        for k in range(0, 8):
            if b.v(x, 6, ZA + k) and b.lire(x, 5, ZA + k) and math.hypot(x, k) < 7.6 and b.r.random() < .3: b.p(x, 6, ZA + k, P['bougie'])

def facade(b, P):
    """Entrée : portail, rosace, pignon, fenêtres des bas-côtés."""
    for x in range(-17, 18):
        u = abs(x)
        for z in (-1, 0):
            for y in range(1, 15 if u > 10 else FAITE + 1 - u): b.p(x, y, z, P['mur'] if (u not in (9, 10, 17)) else P['fut'])
    b.rond(0, 23, 0, 6, P['bois']); b.rond(0, 23, 0, 5, P['verre'])
    for x in range(-5, 6):
        for y in range(18, 29):
            d = math.hypot(x, y - 23)
            if d > 5.3: continue
            a = math.degrees(math.atan2(y - 23, x)) % 45; a = min(a, 45 - a)
            b.p(x, y, 0, P['bois'] if d > 1.2 and a * d * .0175 < .45 or 2.5 < d < 3.4 and a > 10 else P['cisele'] if d < 1.2 else P['verre2'] if d < 3 else P['verre'])
            b.p(x, y, -1, P['lampe'] if (x + y) % 2 else P['verre'])
    b.boite(-1, 1, -1, 1, 4, 0, 'air'); b.p(0, 5, 0, 'air'); b.p(0, 5, -1, 'air')
    for z in (-2, 1):
        for sx in (-1, 1):
            b.boite(sx * 2, 1, z, sx * 2, 4, z, P['colonnette']); b.p(sx * 3, 1, z, P['cisele']); b.boite(sx * 3, 2, z, sx * 3, 5, z, P['fut'])
            b.p(sx * 2, 5, z, f"{P['esc']}_stairs[facing={dehors(sx)},half=top]"); b.p(sx * 1, 6, z, f"{P['esc']}_stairs[facing={dehors(sx)},half=top]"); b.p(sx * 2, 6, z, P['bois']); b.p(sx * 1, 7, z, P['bois']); b.p(sx * 3, 6, z, P['bois']); b.p(sx * 2, 7, z, f"{P['esc']}_slab[type=bottom]"); b.p(sx * 3, 7, z, P['bougie'])
        b.p(0, 7, z, P['cisele']); b.p(0, 8, z, P['crane'] % (8 if z < 0 else 0))
    # Dehors : second rang de voussures, gâble et marches
    for sx in (-1, 1):
        b.boite(sx * 4, 1, -3, sx * 4, 6, -3, P['fut']); b.p(sx * 4, 1, -3, P['cisele']); b.p(sx * 4, 0, -3, P['fonce']); b.p(sx * 5, 0, -3, P['fonce']); b.boite(sx * 5, 1, -3, sx * 5, 5, -3, P['colonnette']); b.p(sx * 5, 6, -3, P['bougie'])
        b.boite(sx * 4, 1, -2, sx * 4, 9, -2, P['mur'])
        for x, y in ((3, 7), (2, 8), (1, 9)): b.p(sx * x, y, -3, f"{P['esc']}_stairs[facing={dehors(sx)},half=top]"); b.p(sx * x, y + 1, -3, P['bois']); b.p(sx * x, y + 2, -3, f"{P['esc_clair']}_stairs[facing={cote(sx)}]"); b.boite(sx * x, 8 if x < 3 else 7, -2, sx * x, y + 1, -2, P['mur']) if y > 7 else None
        b.p(sx * 4, 7, -3, P['bois']); b.p(sx * 4, 8, -3, f"{P['esc_clair']}_stairs[facing={cote(sx)}]")
    b.p(0, 10, -3, P['bois']); b.p(0, 11, -3, P['cisele']); b.p(0, 12, -3, f"{P['esc_clair']}_slab[type=bottom]"); b.boite(0, 9, -2, 0, 11, -2, P['mur']); b.p(0, 10, -4, 'iron_chain[axis=y]'); b.p(0, 9, -4, P['lanterne'])
    b.p(0, 11, -4, P['cisele'])
    for x in range(-5, 6): b.p(x, 0, -3, P['fonce'] if abs(x) > 2 else P['clair'])
    for sx in (-1, 1):
        for x in (12, 13, 14):
            for y in range(4, 11 if x == 13 else 10): b.p(sx * x, y, 0, P['verre'] if (x + y) % 2 else P['verre2']); b.p(sx * x, y, -1, P['lampe'] if y % 2 else P['rosette'])
        b.banniere(sx * 6, 8, 1, 'south', *P['banniere']); b.banniere(sx * 6, 8, -2, 'north', *P['banniere'])
        b.armure(sx * 4, 1, 2, 'south', **{**P['armure'](), 'main': epee()}); b.p(sx * 6, 1, 1, P['cisele']); b.p(sx * 6, 2, 1, f'ender_chest[facing=south]')
        b.mur_coffres(sx * 13 - (0 if sx > 0 else 1), 1, 1, 'south', 1, 2, cadres=True); b.p(sx * 15 if sx > 0 else -15, 1, 1, P['cisele'])

def toiture(b, P):
    """Vu du dehors : toits en ardoise, contreforts, arcs-boutants et pinacles."""
    E = P['ardoise']
    for z in range(-1, ZA + 1):
        for u in range(0, 11):
            y = FAITE - u
            if u == 0: b.p(0, y + 1, z, f'{E}_slab[type=bottom]'); b.p(0, y, z, P['ardoise_plein'])
            else:
                for sx in (-1, 1): b.p(sx * u, y, z, f'{E}_stairs[facing={cote(sx)}]'); b.si(sx * u, y - 1, z, P['ardoise_plein'])
        for u in range(11, 18):
            for sx in (-1, 1): y = 15 + (17 - u) // 2; b.p(sx * u, y, z, P['ardoise_plein'] if u % 2 else f'{E}_slab[type=top]'); b.boite(sx * u, 15, z, sx * u, y - 1, z, P['ardoise_plein']) if y > 15 else None
        for sx in (-1, 1): b.boite(sx * 11, 19, z, sx * 11, 19, z, P['cisele'])
    for x in range(-10, 11):
        for y in range(MUR, FAITE - abs(x)): b.si(x, y, ZA, P['mur']) if abs(x) > 8 or y > CLEF else None
    for z in range(ZA + 1, ZA + 12):
        for x in range(-11, 12):
            r = math.hypot(x, z - ZA)
            if r <= 10.5: y = round(FAITE - r * .95); b.p(x, y, z, P['ardoise_plein']); b.si(x, y - 1, z, P['ardoise_plein'])
    for z in range(Z0, ZA + 1, T):
        for sx in (-1, 1):
            b.boite(sx * 18, 0, z, sx * 18, 11, z, P['fut']); b.p(sx * 18, 12, z, P['cisele']); b.p(sx * 18, 13, z, P['colonnette']); b.p(sx * 18, 14, z, P['colonnette']); b.p(sx * 18, -1, z, P['dessous'])
            for i in range(7): b.p(sx * (17 - i), 17 + i, z, f"{P['esc_clair']}_stairs[facing={cote(sx)}]"); b.p(sx * (17 - i), 16 + i, z, P['mur']) if i > 1 else b.p(sx * (17 - i), 16 + i, z, P['fut'])
    for sx in (-1, 1):
        for x in (10, 17):
            h = 30 if x == 10 else 16
            b.boite(sx * x, 1, -2, sx * x, h, -2, P['fut']); b.boite(sx * x, h + 1, -2, sx * x, h + 3, -2, P['colonnette']); b.p(sx * x, h + 4, -2, P['bougie'])

def tours(b, P):
    """Deux clochers encadrent la façade ; leur base prolonge les bas-côtés."""
    E = P['ardoise']
    for sx in (-1, 1):
        cx, cz = sx * 14, 1
        for y in range(15, 45):
            for x in range(-4, 5):
                for k in range(-4, 5):
                    m = max(abs(x), abs(k)); coin = abs(x) >= 3 and abs(k) >= 3
                    if m != 4: continue
                    baie = min(abs(x), abs(k)) <= 1 and (20 <= y <= 27 or 33 <= y <= 41); haut = y in (27, 41)
                    if sx * x < -2 and y < 34 and abs(cx + x) < 10: continue
                    b.p(cx + x, y, cz + k, P['fut'] if coin else (P['colonnette'] if min(abs(x), abs(k)) == 0 else P['bois'] if haut else 'air' if y > 30 else P['verre']) if baie else P['cisele'] if y in (16, 30, 43) else P['mur'])
            if y in (30, 43): b.boite(cx - 5, y, cz - 5, cx + 5, y, cz - 5, f'{E}_slab[type=top]'); b.boite(cx - 5, y, cz + 5, cx + 5, y, cz + 5, f'{E}_slab[type=top]'); b.boite(cx - 5, y, cz - 5, cx - 5, y, cz + 5, f'{E}_slab[type=top]'); b.boite(cx + 5, y, cz - 5, cx + 5, y, cz + 5, f'{E}_slab[type=top]')
        b.boite(cx - 3, 31, cz - 3, cx + 3, 31, cz + 3, P['bois']); b.p(cx, 40, cz, 'bell[attachment=ceiling,facing=north]'); b.boite(cx - 3, 41, cz, cx + 3, 41, cz, P['bois'])
        for i in range(0, 9):
            r = 4 - i // 2
            if r < 0: break
            for x in range(-r, r + 1):
                for k in range(-r, r + 1):
                    if max(abs(x), abs(k)) == r: b.p(cx + x, 44 + i, cz + k, P['ardoise_plein'])
        b.p(cx, 53, cz, P['colonnette']); b.p(cx, 54, cz, P['colonnette']); b.p(cx, 55, cz, P['pointe'])
        for x in (-4, 4):
            for k in (-4, 4): b.p(cx + x, 45, cz + k, P['colonnette']); b.p(cx + x, 46, cz + k, P['bougie'])

def grande_nef(nom, P, graine, statue, medaillons=((15, 4), (31, 5), (47, 4)), centre=None, avant=None):
    """avant : retouches propres au lieu, juste avant l'écriture."""
    b = B(graine); b.statue = statue; b.decoratifs = set(); b.entree = 0
    sol(b, P, medaillons)
    for sx in (-1, 1):
        for k in range(N): arcade(b, P, sx, Z0 + T * k + T // 2); bas_cote(b, P, sx, k)
        for z in range(1, Z0):
            b.boite(sx * 9, 1, z, sx * 10, MUR, z, P['mur']); b.boite(sx * 11, 12, z, sx * 15, 14, z, P['voutain']); b.boite(sx * 16, 1, z, sx * 17, 14, z, P['mur'])
        b.boite(sx * 10, 1, ZA + 1, sx * 17, 14, ZA + 2, P['mur'])
    voute(b, P)
    for z in range(Z0, ZA + 1, T):
        for sx in (-1, 1): pilier(b, P, sx, z)
    facade(b, P)
    if P.get('orgue', True): orgue(b, P)
    choeur(b, P); toiture(b, P)
    if P.get('tours'): tours(b, P)
    for k in P.get('autels', ()):
        for sx in (-1, 1): autel_spawner(b, P, sx, Z0 + T * k + T // 2)
    for k in P.get('comptoirs', ()):
        for sx in (-1, 1): comptoir(b, P, sx, Z0 + T * k + T // 2)
    (centre or fontaine)(b, P, medaillons[len(medaillons) // 2][0])
    # Au pied des colonnes, côté nef
    for i, z in enumerate(range(Z0 + T, ZA - T + 1, T)):
        for sx in (-1, 1):
            x, f, g = sx * 7, cote(sx), 4 if sx > 0 else 12; j = (i + (sx > 0)) % 3
            for k in (-1, 0, 1): b.boite(x, 1, z + k, x, 3, z + k, 'air')
            if j == 0: b.p(x, 1, z, P['cisele']); b.p(x, 2, z, f'ender_chest[facing={f}]')
            elif j == 1: b.armure(x, 1, z, f, **P['armure']())
            else: b.p(x, 1, z, P['colonnette']); b.p(x, 2, z, P['crane'] % g)
            for k in (-1, 1): b.p(x, 1, z + k, P['bougie']) if j != 1 else b.p(x, 1, z + k, P['colonnette'])
            if P.get('pilier', 'faisceau') not in ('tronc', 'cristal'): b.banniere(sx * 7, 13, z, f, *P['banniere'])
    if avant: avant(b, P)
    b.arrivee = (0, 1, P.get('entree', 11), 'south')
    b.ecrire(nom)
    return b

def cathedrale_pale():
    r = random.Random(9)
    P = dict(clair='polished_diorite', gris='polished_andesite', fonce='polished_deepslate', cercle='chiseled_deepslate', verre='light_gray_stained_glass', verre2='white_stained_glass', relief='polished_tuff_slab[type=bottom]', dessous='deepslate_tiles', lampe='sea_lantern',
             fut='polished_tuff', demi='diorite', cisele='chiseled_tuff_bricks', socle='polished_diorite', bague='chiseled_tuff', colonnette='diorite_wall', bois='pale_oak_planks', esc='pale_oak', esc_clair='smooth_quartz', esc_fonce='polished_deepslate', mur='calcite', fond='deepslate_tiles', rosette='chiseled_tuff_bricks',
             meneau='pale_oak_fence', nervure='stripped_pale_oak_wood[axis=y]', voutain=lambda: r.choice(['deepslate_tiles'] * 5 + ['deepslate_bricks'] * 2 + ['tuff_bricks']), pendentif='deepslate_tile_wall', lanterne='soul_lantern[hanging=true]', bougie=lambda: f'candle[candles={r.randint(2, 4)},lit=true]', crane='skeleton_skull[rotation=%d]',
             pierre='lodestone', biblio='bookshelf', boites=('white', 'light_gray', 'gray', 'cyan'), travees=('coffres', 'banc', 'barils', 'coffres', 'banc', 'enchanter', 'coffres'), mot='SKELETON', encre='black', banniere=('light_gray', ('gradient_up', 'gray'), ('cross', 'white'), ('border', 'gray')),
             statue='bone_block[axis=y]', statue_ombre='calcite', plume='white_concrete', trou='black_concrete', dent='smooth_quartz', braise='soul_soil', flamme='soul_fire', pointe='end_rod[facing=up]', joyaux=('diamond_block', 'emerald_block', 'redstone_block', 'lapis_block'), tuyau=('quartz_pillar[axis=y]', 'polished_diorite'), **{'or': 'gold_block'}, ardoise='deepslate_tile', ardoise_plein='deepslate_tiles',
             armure=lambda: dict(garniture=(r.choice(['quartz', 'iron', 'diamond']), r.choice(['silence', 'ward', 'spire', 'flow'])), tete=r.choice([None, None, 'skeleton_skull', 'dragon_head']), ailes=r.random() < .35),
             # station
             accent='chiseled_tuff_bricks', machine='tuff_bricks', dalle='sea_lantern', dalle_bord='chiseled_deepslate', dalle_slab='pale_oak_slab[type=bottom]', bois_nom='pale_oak', tours=True, autels=(1, 3, 5))
    S = {**P, 'bois': 'pale_oak'}
    station = B.station
    regler()
    return grande_nef('cathedrale', P, 71, lambda b, P: crane_geant(b, P, 6, ZA + 5))

if __name__ == '__main__':
    import sys
    os.makedirs(R, exist_ok=True)
    for f in (cathedrale_pale,):
        if len(sys.argv) < 2 or f.__name__ in sys.argv[1:]: f()
