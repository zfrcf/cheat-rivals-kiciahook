# Édit animé — moteur de montage

Reproduit le montage de la vidéo de référence (30 plans en 12,5 s, ~132 BPM, 60 i/s) avec **tes propres extraits**.

1. Dépose tes vidéos ou images dans `medias/gojo`, `medias/sukuna` et `medias/jinwoo`.
   Une seule vidéo longue suffit : les plans sont repérés et choisis automatiquement (idéal : 30 plans différents ou plus).
2. Dépose ta musique sous le nom `medias/audio.mp3` (ou `.mp4`, `.wav`…), ou passe `--audio fichier`.
3. Lance :

```bash
pip install opencv-python-headless numpy      # ffmpeg est aussi requis
python3 edit.py tous                          # les 3 édits, dans rendus/
python3 edit.py gojo --brouillon              # aperçu rapide
python3 edit.py gojo --format 9:16            # vertical TikTok / Reels
```

**Choisir les plans à la main** : crée `medias/gojo/plan.txt`, une ligne par plan (`fichier.mp4 12.5` = à partir de 12,5 s).

**Couleurs** : gojo = bleu glacé, sukuna = rouge, jinwoo = violet nuit (réglables dans `AMBIANCES`).

`python3 demo.py` fabrique des images d'essai originales. Les médias et les rendus ne sont jamais envoyés sur GitHub.
