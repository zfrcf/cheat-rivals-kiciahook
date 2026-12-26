# Edit ykSolo

## Version 3 (dossier `v3/`) : la version à utiliser

Vertical 1080×1920, 60 i/s, 14,2 s, calé sur le son fourni par Antoine. **Aucune IA** : ni image, ni son, ni agrandissement.

| Fichier | Rôle |
|---|---|
| `agrandir.py` | agrandit les images x4 par traitement classique (nettoyage JPEG, Lanczos, filtre de choc) |
| `detourer.py` | sépare le personnage du décor (polygones tracés à la main + GrabCut) et rebouche le décor |
| `base.py` | images, lumière de chaque plan, étalonnage |
| `effets.py` | aura, rayons, particules, pluie, éclairs, éclats, onde de choc, finition, filigrane |
| `edit_v3.py` | événements du son, découpage (`PLANS`), caméra, transitions, rendu |

Images et son ne sont pas dans le dépôt (public). Pour refaire le rendu, mettre les images dans `v3/medias/src/` et le son dans `v3/medias/son.mp3`, puis :

    pip install numpy opencv-python-headless pillow
    cd v3
    python3 agrandir.py medias/src medias/x4
    python3 detourer.py medias/x4 medias/calques
    python3 edit_v3.py                              # environ 6 min, sort sortie/yksolo-v3.mp4
    python3 edit_v3.py plans 4 27                   # refait seulement ces plans, garde les autres
    python3 edit_v3.py apercu dossier 2.8 5.9 11.9  # images isolées pour vérifier

Autre son : mesurer ses temps forts et les reporter dans `COUPS`, `NOTES` et `PLANS`.

## Versions précédentes

Vidéo verticale 1080×1920, 30 i/s, 23 s, calée à 128 BPM.

- `sortie/yksolo-edit.mp4` : version finale avec bande-son originale
- `edit_tiktok.py` : version TikTok sans texte (15,65 s, drop immédiat, boucle), sortie `sortie/yksolo-tiktok.mp4` ; nécessite `images/`
- `musique/` : « Phonk Remix » de HoliznaCC0, licence CC0, déclarée non IA, https://freemusicarchive.org/music/holiznacc0/phonk-aura-farming/phonk-remix/
- `son.py` : génère la bande-son (synthèse, libre de droits)
- `edit.py` : génère la vidéo (coupes, effets, textes, watermark)
- `images/` : images du personnage fournies par Antoine (non versionnées, dépôt public) ; si elles sont là, `edit.py` sort `sortie/yksolo-jinwoo.mp4` avec le plan `PJ`
- `clips/` : mets-y tes propres vidéos ou images, triées par nom ; elles remplacent les photos au même montage

## Refaire le rendu (environ 4 min)

    pip install numpy scipy opencv-python-headless pillow
    python3 son.py && python3 edit.py

Le rendu crée aussi `sortie/yksolo-edit-muet.mp4`, à utiliser avec un son TikTok.
Textes : liste `TXT` dans `edit.py`. Watermark : `WATERMARK`.

## Crédits photos

Licences Unsplash et Pixabay (usage gratuit, y compris commercial).

| Fichier | Auteur | Source |
|---|---|---|
| lune | Daniloart16 | https://pixabay.com/photos/samurai-katana-sword-warrior-ninja-7057873/ |
| templier | darksouls1 | https://pixabay.com/photos/templar-knight-medieval-dark-4298112/ |
| cavalier | darksouls1 | https://pixabay.com/photos/knight-warrior-horse-armor-cloak-6948182/ |
| cape | Willgard | https://pixabay.com/photos/fantasy-cloak-church-night-light-6211656/ |
| eglise | TheDigitalArtist | https://pixabay.com/photos/church-weather-storm-destruction-3331036/ |
| nef | George Katsikiotis | https://unsplash.com/photos/bUjQGVlpr3w |
| foudre1 | David Moum | https://unsplash.com/photos/nbqlWhOVu6k |
| foudre2 | Rahul Viswanath | https://unsplash.com/photos/nwRln_4Hm9M |
| foudre3 | Branimir Balogović | https://unsplash.com/photos/v501xq7qPaI |
| eclipse | Rafael Garcin | https://unsplash.com/photos/G1jzmDzfjzY |
| oeil | Mustafi Numann | https://unsplash.com/photos/w5N3fxIHgvQ |
| casque | Jonathan Kemper | https://unsplash.com/photos/bmX-mpT4Q18 |
| armure | Natasa Grabovac | https://unsplash.com/photos/0GJ2sS-yS2w |
| brume | Joshua Earle | https://unsplash.com/photos/XxVm1FQ12oM |
| statues | Ezgi Deliklitas | https://unsplash.com/photos/4q4Kx2f7vP0 |
| chevalier | Toby | https://unsplash.com/photos/Pr4zpAhlOIg |
