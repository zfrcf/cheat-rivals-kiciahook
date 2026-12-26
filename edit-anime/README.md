# Édit animé — moteur de montage

Monte **tes propres images ou extraits** sur le rythme de la vidéo de référence : 30 plans en 12,5 s, 131,2 BPM, 60 i/s, coupes calées sur les temps de la musique.

```bash
pip install opencv-python-headless numpy pillow        # ffmpeg est aussi requis
python3 edit.py tous --audio musique.mp3               # les 3 édits en vertical 9:16, dans rendus/
python3 edit.py gojo --brouillon                       # aperçu rapide
python3 edit.py gojo --format 1:1                      # carré
python3 edit.py gojo --filigrane "monNom"              # « ykSolo » par défaut, "" pour l'enlever
```

## Ajouter un personnage

1. Dépose ses images (ou vidéos) dans `medias/<nom>/`. Sans autre fichier, les plans sont choisis automatiquement.
2. `agrandir.py` les agrandit x4, puis `detourer.py` sépare le personnage du décor (mode d'emploi en tête de chaque fichier). C'est ce qui permet la profondeur, l'aura et le titre placé derrière la tête.
3. `plan-9x16.txt` et `plan.txt` (carré) : un cadre par ligne, `fichier | x y largeur | x y largeur`, au début puis à la fin du plan, en pixels de l'image. Ajoute `| étendre` pour prolonger le décor au-delà de l'image.
4. `reglages.txt`, commun aux deux formats :
   - `titre | NOM`
   - `yeux | fichier | x y | x y` : position des yeux, pour les éclats lumineux
   - `plat | a.jpg, b.jpg` : images dont le détourage est mauvais, à laisser telles quelles
   - `ton | fichier | lumière saturation teinte` : pour accorder une image aux autres
   - `ajoute` / `retire | fichier | x y x y …` : retouche du détourage par polygone
5. `agrandir.py … --plan plan-9x16.txt` refait une passe sur les gros plans pour qu'ils restent nets.

Les couleurs de chaque édit sont dans `THEMES`, le rythme et les transitions dans `MONTAGE` (en haut de `edit.py`).

Les images, la musique et les rendus ne sont jamais envoyés sur GitHub. Polices : Anton et Exo 2 (licence OFL, dans `polices/`).
