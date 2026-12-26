Moteurs Java (OpenJDK 17, 21 et 25) compilés pour Android, téléchargés à la demande par l'application CraftLibre.

- **OpenJDK** — GPL v2 avec l'exception Classpath. Sources : https://github.com/openjdk et correctifs Android de Termux : https://github.com/termux/termux-packages/tree/master/packages (openjdk-17, openjdk-21, openjdk-25).
- Bibliothèques jointes (dossier `lib/deps`), issues des paquets Termux : zlib, libiconv (LGPL 2.1), littlecms (MIT), libjpeg-turbo (BSD), FreeType (FTL), libpng, brotli (MIT), bzip2, libandroid-shmem et libandroid-spawn (BSD).
- Réduction aux modules utiles avec `jlink` : voir `craftlibre/moteurs/construire.py` dans ce dépôt.
