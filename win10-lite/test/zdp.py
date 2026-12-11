# Détecte l'écran OOBE « Pourquoi mon PC a-t-il redémarré ? » (fond bleu, titre + texte en haut à gauche)
import sys
from PIL import Image
im = Image.open(sys.argv[1]).convert('RGB'); W, H = im.size
px = im.resize((W // 4, H // 4)).load(); w, h = W // 4, H // 4
blue = sum(1 for x in range(w) for y in range(h) if abs(px[x, y][0] - 0) < 25 and abs(px[x, y][1] - 90) < 25 and abs(px[x, y][2] - 158) < 30)
fp = im.load()
white = sum(1 for x in range(int(W * .04), int(W * .7)) for y in range(int(H * .17), int(H * .45)) if min(fp[x, y]) > 200)
zdp = blue > .8 * w * h and white > 1500
print(('ZDP' if zdp else 'non'), round(blue / (w * h), 2), white)
sys.exit(0 if zdp else 1)
