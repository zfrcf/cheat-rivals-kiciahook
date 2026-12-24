"""Police d'icônes de Mirage : pictogrammes originaux de 8 × 8 pixels, teintés par la couleur du texte."""
import json, os
from PIL import Image

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'mirage')
ICONES = {
    '$': ['..##....', '.#####..', '##......', '.####...', '....##..', '#####...', '..##....', '........'],
    '★': ['...#....', '..###...', '#######.', '.#####..', '.#####..', '.##.##..', '#.....#.', '........'],
    '🗡': ['......##', '.....###', '....###.', '.#.###..', '.####...', '..##....', '.#.##...', '#.......'],
    '☠': ['.#####..', '#######.', '#..#..#.', '#..#..#.', '###.###.', '.#####..', '.#.#.#..', '........'],
    '⌚': ['.#####..', '#..#..#.', '#..#..#.', '#..##.#.', '#.....#.', '#.....#.', '.#####..', '........'],
    '🎥': ['......#.', '#..####.', '########', '######.#', '########', '#.#####.', '........', '........'],
    '👑': ['...#....', '#..#..#.', '##.#.##.', '#######.', '#######.', '.#####..', '........', '........'],
    '+': ['........', '..#.....', '..#.....', '#####...', '..#.....', '..#.....', '........', '........'],
    '❖': ['...#....', '..#.#...', '.#.#.#..', '#.###.#.', '.#.#.#..', '..#.#...', '...#....', '........'],
}
im = Image.new('RGBA', (8 * len(ICONES), 8), (0, 0, 0, 0))
for k, lignes in enumerate(ICONES.values()):
    assert len(lignes) == 8 and all(len(r) == 8 for r in lignes)
    for y, r in enumerate(lignes):
        for x, c in enumerate(r):
            if c == '#': im.putpixel((8 * k + x, y), (255, 255, 255, 255))
os.makedirs(os.path.join(A, 'textures', 'font'), exist_ok=True); im.save(os.path.join(A, 'textures', 'font', 'icones.png'))
os.makedirs(os.path.join(A, 'font'), exist_ok=True)
json.dump({'providers': [{'type': 'bitmap', 'file': 'mirage:font/icones.png', 'ascent': 7, 'height': 8, 'chars': [''.join(ICONES)]}]},
          open(os.path.join(A, 'font', 'icones.json'), 'w', encoding='utf8'), ensure_ascii=False, indent=1)
print(len(ICONES), 'icônes')
